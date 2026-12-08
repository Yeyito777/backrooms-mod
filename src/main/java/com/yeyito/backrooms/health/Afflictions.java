package com.yeyito.backrooms.health;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.sleep.Sleep;
import com.yeyito.backrooms.sleep.Warmth;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the bad moodles do (design/health/AFFLICTIONS.md) and what a hit feels like. Levels follow the moodles
 * (-1 = none, 0-3). Consequences: tired, hungry, thirsty, cold and feverish players move, mine and swing slower;
 * the very tired or parched can't sprint; nausea makes you retch (losing food and water); bleeding drips; an empty
 * stomach growls, cold teeth chatter. Hits send {@link Hurt} to the hurt player for the screen and play the wound's
 * sound (a crack, a pop, a wet tear) where everyone near hears it.
 */
public final class Afflictions {
	public static final int BLEED = 1, FRACTURE = 2, DISLOCATE = 4, CONCUSS = 8, SHARD = 16;

	/** A hit, for the hurt player's screen: part (-1 none), wound kind, damage after armour, what it did (flags). */
	public record Hurt(int part, int kind, float damage, int flags) implements CustomPacketPayload {
		public static final Type<Hurt> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "hurt"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Hurt> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Hurt::part, ByteBufCodecs.VAR_INT, Hurt::kind, ByteBufCodecs.FLOAT, Hurt::damage,
				ByteBufCodecs.VAR_INT, Hurt::flags, Hurt::new);

		@Override
		public Type<Hurt> type() {
			return TYPE;
		}
	}

	private static final class State {
		int retchIn = 1200, growlIn = 1200, chatterIn = 200;
		/** Ticks left of a retch (stops you in your tracks). */
		int retching;
	}
	private static final WeakHashMap<ServerPlayer, State> STATE = new WeakHashMap<>();
	private static final DustParticleOptions BLOOD = new DustParticleOptions(0x7A0A0C, 0.8f);
	private static final DustParticleOptions SICK = new DustParticleOptions(0x7A7A30, 0.45f);

	private Afflictions() {}

	static void init() {
		BodySounds.init();
		PayloadTypeRegistry.clientboundPlay().register(Hurt.TYPE, Hurt.CODEC);
	}

	// ---------- levels (the same thresholds the moodles show) ----------
	/** Casualties: Unknown's need thresholds (75 / 50-55 / 35 / 15%), on a 0-20 scale. */
	public static int need(int halves) {
		return halves <= 3 ? 3 : halves <= 7 ? 2 : halves <= 11 ? 1 : halves <= 15 ? 0 : -1;
	}

	public static int tired(Player p) {
		float f = Sleep.rest(p).fatigue;
		return f >= 0.92f ? 3 : f >= 0.8f ? 2 : f >= 0.65f ? 1 : f >= 0.5f ? 0 : -1;
	}

	public static int hungry(Player p) {
		return need(p.getFoodData().getFoodLevel());
	}

	public static int thirsty(Player p) {
		return need(Vitals.thirst(p));
	}

	/** Freezing (powder snow) or a cold place: under 8 C feels cold, under 3 colder, under -5 bitter. */
	public static int cold(Player p) {
		float frozen = p.getPercentFrozen();
		int lv = frozen <= 0 ? -1 : p.isFullyFrozen() ? 3 : frozen >= 0.66f ? 2 : frozen >= 0.33f ? 1 : 0;
		float c = Warmth.feelsLike(p);
		return Math.max(lv, c < -5 ? 2 : c < 3 ? 1 : c < 8 ? 0 : -1);
	}

	/** Concussion, a rotting wound or sepsis, or very low blood. */
	public static int nauseous(Body b) {
		int lv = -1;
		int c = b.part(BodyPart.HEAD).concussion;
		if (c > 0) lv = c > 2400 ? 1 : 0;
		boolean rot = false;
		for (Part t : b.parts) rot |= t.rotting() && !t.lost();
		if (rot || b.sepsis > 40) lv = Math.max(lv, 2);
		if (b.volume() < 0.3f) lv = Math.max(lv, 1);
		// a hurt stomach turns
		float gut = b.organs[Body.STOMACH];
		if (gut < 35) lv = Math.max(lv, 1);
		else if (gut < 70) lv = Math.max(lv, 0);
		return lv;
	}

	/** Fever from infection: shows at 25, worse at 50 and 80; rot or sepsis is the worst. */
	public static int feverish(Body b) {
		float inf = 0;
		boolean rot = false;
		for (Part t : b.parts) {
			if (t.lost()) continue;
			if (t.revealedInfection()) inf = Math.max(inf, t.infection);
			rot |= t.rotting();
		}
		if (rot || b.sepsis > 40) return 3;
		return inf >= 80 ? 3 : inf >= 50 ? 2 : inf >= 25 ? 1 : -1;
	}

	// ---------- consequences ----------
	/** Multipliers {move, mine, attack damage, attack speed} from the needs and the cold. */
	static float[] factors(ServerPlayer p, Body b) {
		float[] f = {1, 1, 1, 1};
		scale(f, tired(p), new float[][]{{1, 1, 1, 1}, {0.96f, 0.9f, 1, 0.95f}, {0.92f, 0.8f, 0.95f, 0.9f}, {0.85f, 0.7f, 0.9f, 0.85f}});
		scale(f, hungry(p), new float[][]{{1, 1, 1, 1}, {1, 1, 1, 1}, {1, 0.9f, 0.9f, 1}, {0.95f, 0.8f, 0.75f, 0.95f}});
		scale(f, thirsty(p), new float[][]{{1, 1, 1, 1}, {1, 1, 1, 1}, {1, 0.9f, 1, 1}, {0.92f, 0.85f, 0.9f, 0.95f}});
		scale(f, cold(p), new float[][]{{1, 1, 1, 1}, {1, 0.9f, 1, 0.9f}, {0.95f, 0.8f, 0.95f, 0.85f}, {0.9f, 0.7f, 0.9f, 0.8f}});
		scale(f, feverish(b), new float[][]{{1, 1, 1, 1}, {1, 1, 1, 1}, {0.95f, 0.9f, 0.95f, 1}, {0.9f, 0.8f, 0.9f, 0.95f}});
		float pain = b.pain();
		if (pain > 50) f[1] *= pain > 75 ? 0.8f : 0.9f;
		State s = STATE.get(p);
		if (s != null && s.retching > 0) f[0] *= 0.25f;
		return f;
	}

	private static void scale(float[] f, int level, float[][] table) {
		if (level < 0) return;
		for (int i = 0; i < 4; i++) f[i] *= table[level][i];
	}

	/** Very tired or parched: no sprinting (hunger already stops it, as in vanilla). */
	public static boolean canSprint(Player p) {
		return tired(p) < 3 && thirsty(p) < 3;
	}

	/** Every tick: drips, retching, a growling stomach, chattering teeth. */
	static void tick(ServerPlayer p, Body b) {
		State s = STATE.computeIfAbsent(p, k -> new State());
		ServerLevel level = p.level();
		RandomSource r = p.getRandom();
		if (s.retching > 0) s.retching--;
		boolean asleep = Sleep.asleep(p) || b.unconscious;
		// blood drips from each bleeding part
		for (BodyPart bp : BodyPart.ALL) {
			Part t = b.part(bp);
			float bleed = t.effectiveBleed();
			if (bleed <= 0.004f || r.nextFloat() > Math.min(0.6f, bleed * 4)) continue;
			Vec3 at = partPos(p, bp);
			// head and torso drips would sit inside the bleeder's own camera: only others see those
			boolean nearEyes = bp == BodyPart.HEAD || bp == BodyPart.TORSO;
			for (ServerPlayer o : level.players()) {
				if (o == p && nearEyes || o.distanceToSqr(at) > 48 * 48) continue;
				level.sendParticles(o, BLOOD, false, false, at.x, at.y, at.z, 1, 0.04, 0.02, 0.04, 0);
			}
			if (bleed > 0.05f && r.nextFloat() < 0.08f) play(p, BodySounds.DRIP, 0.4f + bleed, 0.9f + r.nextFloat() * 0.25f);
		}
		// nausea: now and then you retch, losing what you ate and drank
		int sick = nauseous(b);
		if (sick >= 0 && !asleep && --s.retchIn <= 0) {
			s.retchIn = (sick >= 2 ? 900 : sick == 1 ? 1500 : 3000) + r.nextInt(900);
			if (sick >= 1 || r.nextFloat() < 0.4f) retch(p, s);
		}
		// an empty stomach growls
		if (hungry(p) >= 1 && --s.growlIn <= 0) {
			s.growlIn = 1200 + r.nextInt(2400);
			play(p, BodySounds.GROWL, 0.5f, 0.9f + r.nextFloat() * 0.2f);
		}
		// teeth chatter in the cold
		if (--s.chatterIn <= 0) {
			int cold = cold(p);
			s.chatterIn = cold >= 2 ? 120 + r.nextInt(200) : cold == 1 ? 260 + r.nextInt(200) : 100;
			if (cold >= 1) play(p, BodySounds.CHATTER, 0.35f + 0.15f * cold, 0.95f + r.nextFloat() * 0.1f);
		}
	}

	static void retch(ServerPlayer p, State s) {
		var food = p.getFoodData();
		food.setFoodLevel(Math.max(0, food.getFoodLevel() - 3));
		food.setSaturation(0);
		Vitals.setThirst(p, Vitals.thirst(p) - 1);
		s.retching = 40;
		play(p, BodySounds.RETCH, 0.9f, 0.95f + p.getRandom().nextFloat() * 0.1f);
		Vec3 look = p.getLookAngle();
		// it lands on the floor in front of you
		Vec3 h = new Vec3(look.x, 0, look.z).normalize();
		Vec3 spot = p.position().add(h.x * 0.9, 0.15, h.z * 0.9);
		p.level().sendParticles(SICK, spot.x, spot.y, spot.z, 18, 0.2, 0.05, 0.2, 0.01);
	}

	/** Tests: retch now. */
	public static void retchNow(ServerPlayer p) {
		retch(p, STATE.computeIfAbsent(p, k -> new State()));
	}

	private static void play(ServerPlayer p, SoundEvent e, float volume, float pitch) {
		p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), e, SoundSource.PLAYERS, volume, pitch);
	}

	/** Roughly where a part is on the body, for drips. */
	static Vec3 partPos(Player p, BodyPart bp) {
		double yaw = Math.toRadians(p.yBodyRot);
		double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		double side = switch (bp) {
			case RIGHT_ARM -> 0.37;
			case LEFT_ARM -> -0.37;
			case RIGHT_LEG -> 0.12;
			case LEFT_LEG -> -0.12;
			default -> 0;
		};
		double y = switch (bp) {
			case HEAD -> 1.55;
			case TORSO -> 1.05;
			case RIGHT_ARM, LEFT_ARM -> 0.85;
			default -> 0.35;
		};
		if (p.getPose() == net.minecraft.world.entity.Pose.SWIMMING) y = 0.25;
		return new Vec3(p.getX() + rx * side, p.getY() + y, p.getZ() + rz * side);
	}

	// ---------- hits ----------
	/** After a hit landed: tell the player's screen what happened and play the wound's sound for everyone near. */
	public static void hit(ServerPlayer p, Damage.Kind k, float dmg, BodyPart where, Body before, Body after) {
		int flags = 0;
		for (BodyPart bp : BodyPart.ALL) {
			Part a = before.part(bp), b = after.part(bp);
			if (b.bone == Part.BROKEN && a.bone != Part.BROKEN) flags |= FRACTURE;
			if (b.bone == Part.DISLOCATED && a.bone != Part.DISLOCATED) flags |= DISLOCATE;
			if (b.bleed > a.bleed + 0.004f || b.internal > a.internal + 0.004f) flags |= BLEED;
			if (b.shards > a.shards) flags |= SHARD;
		}
		if (after.part(BodyPart.HEAD).concussion > before.part(BodyPart.HEAD).concussion + 200) flags |= CONCUSS;
		RandomSource r = p.getRandom();
		if ((flags & FRACTURE) != 0) play(p, BodySounds.CRACK, 1.0f, 0.9f + r.nextFloat() * 0.2f);
		else if ((flags & DISLOCATE) != 0) play(p, BodySounds.POP, 0.9f, 0.9f + r.nextFloat() * 0.2f);
		if ((flags & BLEED) != 0 && (k == Damage.Kind.CUT || k == Damage.Kind.BITE || k == Damage.Kind.PIERCE))
			play(p, BodySounds.FLESH, Math.min(1, 0.4f + dmg / 8), 0.9f + r.nextFloat() * 0.2f);
		ServerPlayNetworking.send(p, new Hurt(where == null ? -1 : where.ordinal(), k.ordinal(), dmg, flags));
	}
}
