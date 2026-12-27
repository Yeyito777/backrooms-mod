package com.yeyito.backrooms.health;

import com.yeyito.backrooms.player.Vitals;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * The health system (design/health/HEALTH.md), server side: the body attachment, the per-tick simulation
 * (bleeding, clotting, healing, infection, organs, consciousness), what injuries do to movement and hands, and
 * deaths with their own causes. Vanilla health is only a mirror of blood: ten hearts = 5.0 L, none = 2.5 L.
 */
public final class Health {
	public static final AttachmentType<Body> BODY = AttachmentRegistry.create(id("body"), b -> b
			.initializer(Body::new).persistent(Body.CODEC).syncWith(Body.STREAM, AttachmentSyncPredicate.all()));

	public static final int TOURNIQUET_SAFE = 9 * 60 * 20;
	/** A dressing is good for 20 minutes, or 4 once the wound under it has closed; after that it festers (Part.soiled). */
	public static final int DRESSING_FRESH = 20 * 60 * 20, DRESSING_CLOSED = 4 * 60 * 20;
	private static final float MIN = 1 / 1200f;   // one tick, in minutes

	/** Death causes: backrooms:&lt;id&gt; damage types (data/backrooms/damage_type). */
	public static final ResourceKey<DamageType> BLED_OUT = key("bleed"), HEART = key("heart"), BREATH = key("breath"),
			HEAD = key("head"), SEPSIS = key("sepsis"), FROZE = key("froze"), STARVED = key("starved"), BURNED = key("burned");
	/** One-based codes saved on a body when an organ stops. Append only. */
	private static final List<ResourceKey<DamageType>> ORGAN_CAUSES = List.of(BLED_OUT, HEART, BREATH, HEAD, SEPSIS, FROZE, STARVED, BURNED);

	private Health() {}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("backrooms", path);
	}

	private static ResourceKey<DamageType> key(String path) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, id(path));
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			for (ServerPlayer p : level.players()) tick(p);
		});
		Treatment.init();
		Afflictions.init();
		HandRules.init();
		Care.init();
	}

	public static Body body(Player p) {
		return p.getAttachedOrCreate(BODY);
	}

	/** Whether the body simulation runs for this player (survival and adventure, alive). */
	public static boolean active(Player p) {
		return !p.isSpectator() && !p.isCreative() && p.isAlive();
	}

	/** Whether the body shows (view effects, moodles): as {@link #active} but also while dying, so nothing snaps off at death. */
	public static boolean shown(Player p) {
		return !p.isSpectator() && !p.isCreative();
	}

	/** Push the body to clients (it is mutated in place on the server; a fresh copy makes Fabric send it). */
	public static void sync(ServerPlayer p) {
		p.setAttached(BODY, body(p).copy());
	}

	private static final java.util.WeakHashMap<ServerPlayer, int[]> STATE = new java.util.WeakHashMap<>();

	public static void markDirty(ServerPlayer p) {
		STATE.computeIfAbsent(p, k -> new int[2])[0] = 1;
	}

	// ---------- per tick ----------
	static void tick(ServerPlayer p) {
		Body b = body(p);
		int[] st = STATE.computeIfAbsent(p, k -> new int[2]);
		st[1]++;
		if (!active(p)) {
			if (st[0] != 0) { sync(p); st[0] = 0; }
			if (st[1] % 10 == 0) Care.tick(p, b);
			return;
		}
		boolean fed = p.getFoodData().getFoodLevel() >= 6 && Vitals.thirst(p) >= 6;
		boolean asleep = p.isSleeping() || b.unconscious || com.yeyito.backrooms.sleep.Sleep.asleep(p);
		float heal = (fed ? 1 : 0.25f) * (asleep ? 4 : 1);
		boolean warm = !p.isInPowderSnow && p.getTicksFrozen() == 0;

		float lost = 0, weeping = 0;
		for (BodyPart bp : BodyPart.ALL) {
			Part t = b.part(bp);
			lost += t.effectiveBleed() * MIN;
			float wept = t.weep();
			weeping += wept;
			lost += wept * MIN;
			// clotting: small wounds stop on their own, big ones need a dressing
			if (t.bleed > 0 && !t.stitched && t.tourniquet == 0) {
				float clot = t.bleed < 0.05f ? 0.5f : t.bleed < 0.15f ? 0.15f : 0.03f;
				clot += 0.6f * t.dressing;
				t.bleed *= 1 - clot * MIN;
			} else if (t.tourniquet > 0) {
				t.bleed *= 1 - 0.1f * MIN;   // a wound under a tourniquet still closes, slowly
			}
			if (t.bleed < 0.002f) t.bleed = 0;
			if (t.internal > 0) {
				lost += t.internal * MIN;
				t.internal *= 1 - 0.08f * MIN;
				if (t.internal < 0.002f) t.internal = 0;
			}
			soak(t);
			if (t.lost()) {
				t.acute = Math.max(0, Math.min(100, t.acute) - 0.04f);
				if (t.tourniquet > 0) t.tourniquet++;
				continue;
			}
			// healing
			boolean infected = t.infection >= 25;
			if (!infected && t.shards == 0 && t.skin < 100) {
				float r = 1.2f * heal * (t.dressed() && !t.soiled() ? 1.5f : 1) * (t.stitched ? 2 : 1) * (t.skin < 10 ? 0.3f : 1) * (t.burn > 40 ? 0.5f : 1);
				t.skin = Math.min(100, t.skin + r * MIN);
			}
			if (t.stitched && t.skin >= 90) t.stitched = false;
			if (t.tourniquetOverdue()) t.muscle = Math.max(0, t.muscle - 6 * MIN);
			else if (t.muscle < muscleCap(t) && !infected) t.muscle = Math.min(muscleCap(t), t.muscle + 0.8f * heal * (t.muscle < 10 ? 0.3f : 1) * MIN);
			if (t.bone == Part.DISLOCATED || t.bone == Part.BROKEN) {
				float minutes = t.bone == Part.DISLOCATED ? 6 : 20;
				t.boneHeal += heal * (t.splint ? 1 + 2 * t.splintQ : 1) * (t.dressed() ? 1.3f : 1) * MIN / minutes;
				if (t.boneHeal >= 1) {
					// a break that knit with no splint, or a poor one, sets crooked; the splint stays on until taken off
					if (t.bone == Part.BROKEN && (!t.splint || t.splintQ < 0.35f)) t.crooked = true;
					t.bone = Part.OK;
					t.boneHeal = 0;
					st[0] = 1;
				}
			}
			if (t.crooked && t.muscle > muscleCap(t)) t.muscle = muscleCap(t);
			t.burn = Math.max(0, t.burn - heal * (t.dressed() && !t.soiled() ? 2 : 1) * MIN);
			if (warm) t.frost = Math.max(0, t.frost - 2 * MIN);
			// deep frostbite kills the skin and lets rot in
			if (t.frost > 60) {
				t.skin = Math.max(0, t.skin - (t.frost - 60) / 40f * 2 * MIN);
				if (t.disinfected == 0) t.infection += 0.5f * MIN;
			}
			if (t.disinfected > 0) t.disinfected--;
			if (t.bitten > 0) t.bitten--;
			if (t.concussion > 0) t.concussion--;
			if (t.tourniquet > 0) t.tourniquet++;
			t.acute = Math.max(0, Math.min(100, t.acute) - 0.06f);
			// infection: open, undressed wounds catch it; disinfection fights it; at 100 the wound turns
			if (t.disinfected > 0) t.infection = Math.max(0, t.infection - 3 * MIN);
			else {
				if (t.skin < 60 && t.dressing < 0.3f && !t.stitched) t.infection += (60 - t.skin) / 60f * 0.8f * MIN;
				// an old dressing left on breeds it, worse over an open wound
				if (t.soiled()) t.infection += (t.skin < 60 ? 1.2f : 0.6f) * MIN;
				if (t.infection > 0) t.infection += (t.infection >= 10 ? 1.6f : 0.6f) * MIN;
			}
			t.infection = Math.min(100, t.infection);
			if (t.rotting()) b.sepsis += 2 * MIN;
		}
		boolean rot = false;
		for (Part t : b.parts) rot |= t.rotting() && !t.lost();
		if (!rot) b.sepsis = Math.max(0, b.sepsis - MIN);

		// blood
		b.blood -= lost;
		if (b.transfusing > 0) {
			float in = Math.min(b.transfusing, 0.375f / 200);
			b.blood += in;
			b.transfusing -= in;
		}
		if (fed && b.bleeding() + weeping < 0.01f) b.blood = Math.min(Body.BLOOD_FULL, b.blood + 0.1f * (asleep ? 3 : 1) * MIN);

		// organs
		float air = p.getMaxAirSupply() > 0 ? Math.max(0, p.getAirSupply()) / (float) p.getMaxAirSupply() : 1;
		float oxygen = b.oxygen(air);
		if (oxygen < 0.3f) damageOrgan(b, Body.BRAIN, 10 * (0.3f - oxygen) / 0.3f * MIN, BREATH);
		if (b.volume() < 0.15f) damageOrgan(b, Body.HEART, 6 * MIN, BLED_OUT);
		if (b.sepsis > 50) damageOrgan(b, Body.HEART, (b.sepsis - 50) / 50f * 3 * MIN, SEPSIS);
		for (int i = 0; i < 4; i++) {
			if (b.organs[i] > 0 && b.organs[i] < 100 && oxygen > 0.6f && b.volume() > 0.3f) b.organs[i] = Math.min(100, b.organs[i] + heal * MIN);
		}

		// drugs
		if (b.painkillers > 0) b.painkillers--;
		if (b.sedatives > 0) b.sedatives--;
		if (b.adrenaline > 0 && --b.adrenaline == 0) b.crash = 1200;
		if (b.crash > 0) b.crash--;

		// consciousness
		float target = b.consciousTarget(oxygen);
		b.conscious += target < b.conscious ? Math.max(target - b.conscious, -0.02f) : Math.min(target - b.conscious, 0.004f);
		if (!b.unconscious && b.conscious <= 0.02f) {
			b.unconscious = true;
			st[0] = 1;
		} else if (b.unconscious && b.conscious >= 0.35f) {
			b.unconscious = false;
			st[0] = 1;
		}

		// hearts mirror the blood
		float health = Math.max(0.01f, p.getMaxHealth() * b.volume());
		if (Math.abs(p.getHealth() - health) > 0.005f) p.setHealth(health);

		// deaths
		ResourceKey<DamageType> cause = null;
		// out of blood mostly through burns (weeping more than bleeding) is a burns death
		if (b.blood <= Body.BLOOD_LETHAL) cause = weeping > b.bleeding() ? BURNED : BLED_OUT;
		else if (b.sepsis >= 100) cause = SEPSIS;
		else {
			for (int i = 0; i < 4 && cause == null; i++) {
				if (b.organs[i] <= 0) cause = organCause(b, i);
			}
		}
		if (cause == null && fatalBurns(b)) cause = BURNED;
		if (cause != null) {
			kill(p, cause);
			return;
		}

		Afflictions.tick(p, b);
		if (st[1] % 10 == 0) {
			applyEffects(p, b);
			Care.tick(p, b);
		}
		if (st[0] != 0 || st[1] % 10 == 0) {
			sync(p);
			st[0] = 0;
		}
	}

	/** A dressing soaks through with what bleeds into it and ages while it is on. */
	private static void soak(Part t) {
		if (!t.dressed()) {
			t.dressing = 0;
			return;
		}
		t.dressAge++;
		t.dressing = Math.max(0, t.dressing - (0.02f + t.bleed * 1.2f) * MIN);
	}

	/** Muscle a crooked bone never gets back. */
	public static float muscleCap(Part t) {
		return t.crooked ? 75 : 100;
	}

	static boolean fatalBurns(Body b) {
		float burn = 0;
		for (Part t : b.parts) burn += t.lost() ? 0 : t.burn;
		return burn / 6 > 85;
	}

	static ResourceKey<DamageType> organCause(Body b, int organ) {
		int code = b.stoppedBy == null ? 0 : b.stoppedBy[organ];
		if (code > 0 && code <= ORGAN_CAUSES.size()) return ORGAN_CAUSES.get(code - 1);
		return switch (organ) {
			case Body.BRAIN -> HEAD;
			case Body.LUNGS -> BREATH;
			case Body.STOMACH -> STARVED;
			default -> HEART;
		};
	}

	public static void damageOrgan(Body b, int organ, float amount, ResourceKey<DamageType> cause) {
		if (amount <= 0 || b.organs[organ] <= 0) return;
		b.organs[organ] = Math.max(0, b.organs[organ] - amount);
		if (b.organs[organ] == 0) {
			if (b.stoppedBy == null) b.stoppedBy = new int[b.organs.length];
			b.stoppedBy[organ] = ORGAN_CAUSES.indexOf(cause) + 1;
		}
	}

	public static void kill(ServerPlayer p, ResourceKey<DamageType> cause) {
		ServerLevel level = p.level();
		Holder<DamageType> type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(cause);
		p.hurtServer(level, new DamageSource(type), Float.MAX_VALUE);
	}

	/** Damage types the health system leaves to vanilla: its own death causes, /kill, the void. */
	public static boolean passThrough(DamageSource s, float amount) {
		return amount >= 1.0E6f || s.typeHolder().unwrapKey().map(k -> k.identifier().getNamespace().equals("backrooms")
				&& !k.equals(com.yeyito.backrooms.block.level1.BreakerBoxBlock.SHOCK_DAMAGE)   // a wound like any other
				&& !k.equals(com.yeyito.backrooms.world.Level2Pressure.SCALDED)   // steam burns (Level 2's jets, vents)
				|| k.equals(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)
				|| k.equals(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)
				|| k.equals(net.minecraft.world.damagesource.DamageTypes.OUTSIDE_BORDER)).orElse(false);
	}

	// ---------- what injuries do ----------
	private static final Identifier MOVE = id("health_move"), MINE = id("health_mine"), ATTACK = id("health_attack"),
			ATTACK_SPEED = id("health_attack_speed"), JUMP = id("health_jump");

	private static void applyEffects(ServerPlayer p, Body b) {
		float move = 1;
		for (BodyPart leg : new BodyPart[]{BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG}) {
			Part t = b.part(leg);
			float f = t.lost() ? (t.peg ? PEG_PACE : 0.5f) : 0.6f + 0.4f * t.muscle / 100f;
			if (t.bone == Part.BROKEN) f *= t.splint ? 0.65f + 0.15f * t.splintQ : 0.55f;
			if (t.bone == Part.DISLOCATED) f *= 0.75f;
			if (t.splintStiff()) f *= 0.85f;
			if (t.crooked) f *= 0.9f;
			move *= f;
		}
		if (crawling(b)) move = Math.min(move, 0.6f);
		if (b.pain() > 60) move *= 0.85f;
		if (b.conscious < 0.5f) move *= 0.6f + 0.8f * b.conscious;
		float[] af = Afflictions.factors(p, b);
		move *= af[0];
		if (Carry.carrying(p)) move *= Carry.PACE;
		if (b.unconscious) move = 0;
		Part arm = b.part(BodyPart.mainArm(p));
		float hand = arm.lost() ? 0.1f : (0.4f + 0.6f * arm.muscle / 100f) * (arm.bone == Part.BROKEN ? 0.3f : arm.bone == Part.DISLOCATED ? 0.6f : 1f)
				* (arm.splintStiff() ? 0.8f : 1) * (arm.crooked ? 0.85f : 1);
		modifier(p, Attributes.MOVEMENT_SPEED, MOVE, move - 1);
		modifier(p, Attributes.BLOCK_BREAK_SPEED, MINE, hand * af[1] - 1);
		modifier(p, Attributes.ATTACK_DAMAGE, ATTACK, hand * af[2] - 1);
		modifier(p, Attributes.ATTACK_SPEED, ATTACK_SPEED, Math.max(-0.6f, hand * af[3] - 1));
		boolean badLeg = false;
		for (BodyPart leg : new BodyPart[]{BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG}) {
			Part t = b.part(leg);
			badLeg |= t.lost() || t.bone == Part.BROKEN;
		}
		modifier(p, Attributes.JUMP_STRENGTH, JUMP, b.unconscious ? -1 : badLeg ? -0.35f : Carry.carrying(p) ? -0.25f : 0);
	}

	private static void modifier(ServerPlayer p, Holder<Attribute> attr, Identifier id, float amount) {
		AttributeInstance inst = p.getAttribute(attr);
		if (inst == null) return;
		if (Math.abs(amount) < 0.001f) inst.removeModifier(id);
		else inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	/** Both legs out (broken or lost), or one leg lost with no peg: down on the floor, crawling. */
	public static boolean crawling(Body b) {
		Part r = b.part(BodyPart.RIGHT_LEG), l = b.part(BodyPart.LEFT_LEG);
		boolean ro = r.lost() && !r.peg || r.bone == Part.BROKEN && !r.splint, lo = l.lost() && !l.peg || l.bone == Part.BROKEN && !l.splint;
		return r.lost() && !r.peg || l.lost() && !l.peg || ro && lo;
	}

	/** Walking pace on a peg leg (two pegs: this squared). */
	public static final float PEG_PACE = 0.8f;

	/** No sprinting on a broken, dislocated or lost leg; a peg runs (checked on the client, which decides sprinting). */
	public static boolean canSprint(Body b) {
		for (BodyPart leg : new BodyPart[]{BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG}) {
			Part t = b.part(leg);
			if (t.lost() ? !t.peg : t.bone != Part.OK || t.splint) return false;
		}
		return !b.unconscious && b.conscious > 0.4f && b.organs[Body.LUNGS] >= 35;
	}

	/** No sprinting with someone on your shoulder either (the client asks, it decides sprinting). */
	public static boolean canSprint(Player p, Body b) {
		return canSprint(b) && !Carry.carrying(p);
	}

	/** The hand on this arm can't hold anything: broken or lost. */
	public static boolean handUseless(Body b, BodyPart arm) {
		Part t = b.part(arm);
		return t.lost() || t.bone == Part.BROKEN && !t.splint;
	}
}
