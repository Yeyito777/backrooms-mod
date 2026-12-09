package com.yeyito.backrooms.health;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.phys.Vec3;

/**
 * Where a hit lands and what it does there (HEALTH.md "Where damage lands"). The player mixin calls
 * {@link #pick} instead of vanilla's whole-body armour step, then {@link #apply} instead of taking health.
 */
public final class Damage {
	/** Mobs with teeth: their hits bite (seed infection). */
	public static final TagKey<EntityType<?>> BITERS = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("backrooms", "biters"));

	private Damage() {}

	/** Kinds of hit, by what the wound looks like. Creatures can force one with {@link #aimed}. */
	public enum Kind { CUT, PIERCE, BITE, BLUNT, FALL, BLAST, BURN, FROST, BREATH, STARVE, BLOOD }

	// ---------- aiming (for mod creatures) ----------
	private record Aim(Kind kind, BodyPart[] parts) {}
	private static final ThreadLocal<Aim> AIM = new ThreadLocal<>();

	/**
	 * Runs {@code hit} (e.g. {@code () -> super.doHurtTarget(level, target)}) with its damage aimed: a player hit inside
	 * lands on one of {@code parts} (random, skipping lost ones; none given or all lost = the usual height/side pick),
	 * as wound {@code kind} (null = judged from the source as usual). Returns what {@code hit} returns.
	 * Example: the Sop's bite {@code Damage.aimed(() -> super.doHurtTarget(l, t), Kind.BITE, BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG)}.
	 */
	public static boolean aimed(java.util.function.BooleanSupplier hit, Kind kind, BodyPart... parts) {
		Aim before = AIM.get();
		AIM.set(new Aim(kind, parts));
		try {
			return hit.getAsBoolean();
		} finally {
			if (before == null) AIM.remove();
			else AIM.set(before);
		}
	}

	// ---------- choosing a part ----------
	/** The part this hit lands on; null for hits with no place (drowning, starving, magic). */
	public static BodyPart pick(ServerPlayer p, DamageSource s) {
		Kind k = kind(p, s);
		RandomSource r = p.getRandom();
		Aim aim = AIM.get();
		if (aim != null && aim.parts().length > 0 && k != Kind.BREATH && k != Kind.STARVE && k != Kind.BLOOD && k != Kind.BLAST) {
			Body b = Health.body(p);
			java.util.List<BodyPart> open = new java.util.ArrayList<>();
			for (BodyPart bp : aim.parts()) if (!b.part(bp).lost()) open.add(bp);
			if (!open.isEmpty()) return open.get(r.nextInt(open.size()));
		}
		switch (k) {
			case BREATH, STARVE, BLOOD, BLAST:
				return null;
			case FALL:
				return r.nextBoolean() ? BodyPart.RIGHT_LEG : BodyPart.LEFT_LEG;
			case FROST:
				return BodyPart.ALL[2 + r.nextInt(4)];
			case BURN:
				if (s.is(DamageTypes.HOT_FLOOR) || s.is(DamageTypes.CAMPFIRE)) return r.nextBoolean() ? BodyPart.RIGHT_LEG : BodyPart.LEFT_LEG;
				return null;
			default:
		}
		if (s.is(DamageTypes.FALLING_ANVIL) || s.is(DamageTypes.FALLING_BLOCK) || s.is(DamageTypes.FALLING_STALACTITE)) return BodyPart.HEAD;
		if (s.is(DamageTypes.SWEET_BERRY_BUSH) || s.is(DamageTypes.STALAGMITE)) return r.nextBoolean() ? BodyPart.RIGHT_LEG : BodyPart.LEFT_LEG;
		Entity direct = s.getDirectEntity(), attacker = s.getEntity();
		Vec3 from = s.getSourcePosition();
		double h = p.getBbHeight(), minY = p.getY();
		double frac;
		if (direct instanceof Projectile) {
			frac = (direct.getY() + direct.getBbHeight() / 2 - minY) / h;
		} else if (attacker != null) {
			// melee: a hit lands around the attacker's own chest height, spread a little
			double reach = attacker.getY() + attacker.getBbHeight() * 0.7 - minY;
			frac = reach / h + r.nextGaussian() * 0.22;
		} else {
			frac = r.nextFloat();
		}
		// side: is the source to the player's right or left, and how much from the side rather than the front
		boolean right = r.nextBoolean();
		double sideways = 0;
		if (from != null) {
			Vec3 to = from.subtract(p.position());
			double yaw = Math.toRadians(p.getYRot());
			// player facing (-sin, cos); right-hand side is (-cos, -sin)
			double fx = -Math.sin(yaw), fz = Math.cos(yaw);
			double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
			double len = Math.max(1e-4, Math.hypot(to.x, to.z));
			double side = (to.x * rx + to.z * rz) / len;
			right = side > 0 || side == 0 && right;
			sideways = Math.abs(side);
			if (Math.abs((to.x * fx + to.z * fz) / len) < 0.2) sideways = 1;
		}
		if (frac >= 0.75) return BodyPart.HEAD;
		if (frac >= 0.4) {
			boolean arm = r.nextFloat() < 0.15 + 0.6 * sideways;
			return arm ? right ? BodyPart.RIGHT_ARM : BodyPart.LEFT_ARM : BodyPart.TORSO;
		}
		return right ? BodyPart.RIGHT_LEG : BodyPart.LEFT_LEG;
	}

	static Kind kind(ServerPlayer p, DamageSource s) {
		Aim aim = AIM.get();
		if (aim != null && aim.kind() != null && s.getEntity() != null) return aim.kind();
		if (s.is(DamageTypeTags.IS_FALL) || s.is(DamageTypes.FLY_INTO_WALL)) return s.is(DamageTypes.FLY_INTO_WALL) ? Kind.BLUNT : Kind.FALL;
		if (s.is(DamageTypeTags.IS_EXPLOSION) || s.is(DamageTypes.SONIC_BOOM)) return Kind.BLAST;
		if (s.is(com.yeyito.backrooms.block.level1.BreakerBoxBlock.SHOCK_DAMAGE)) return Kind.BURN;   // a live breaker's bite
		if (s.is(com.yeyito.backrooms.world.Level2Pressure.SCALDED)) return Kind.BURN;   // Level 2's steam
		if (s.is(DamageTypeTags.IS_FIRE) || s.is(DamageTypes.HOT_FLOOR) || s.is(DamageTypes.LIGHTNING_BOLT) || s.is(DamageTypes.DRAGON_BREATH)) return Kind.BURN;
		if (s.is(DamageTypeTags.IS_FREEZING)) return Kind.FROST;
		if (s.is(DamageTypeTags.IS_DROWNING) || s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING)) return Kind.BREATH;
		if (s.is(DamageTypes.STARVE)) return Kind.STARVE;
		if (s.is(DamageTypes.MAGIC) || s.is(DamageTypes.INDIRECT_MAGIC) || s.is(DamageTypes.WITHER) || s.is(DamageTypes.GENERIC)) return Kind.BLOOD;
		if (s.is(DamageTypes.CACTUS) || s.is(DamageTypes.SWEET_BERRY_BUSH)) return Kind.PIERCE;
		if (s.is(DamageTypeTags.IS_PROJECTILE) || s.is(DamageTypes.STING) || s.is(DamageTypes.TRIDENT) || s.is(DamageTypes.STALAGMITE) || s.is(DamageTypes.FALLING_STALACTITE)) return Kind.PIERCE;
		Entity attacker = s.getEntity();
		if (attacker != null && attacker.is(BITERS) && s.getDirectEntity() == attacker) return Kind.BITE;
		if (attacker instanceof LivingEntity le) {
			ItemStack weapon = le.getMainHandItem();
			if (weapon.is(com.yeyito.backrooms.item.Makeshift.SHIV)) return Kind.PIERCE;
			if (weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES) || weapon.is(ItemTags.SPEARS)) return Kind.CUT;
		}
		return Kind.BLUNT;
	}

	// ---------- armour per part ----------
	/** Vanilla's armour step, but only the pieces covering this part count and wear, scaled so the piece guards its part like a full set would. */
	public static float armour(ServerPlayer p, DamageSource s, float dmg, BodyPart part) {
		if (s.is(DamageTypeTags.BYPASSES_ARMOR) || dmg <= 0) return dmg;
		if (part == null) {   // a blast or burn across the body: vanilla's whole-set rule
			wear(p, s, dmg, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);
			return CombatRules.getDamageAfterAbsorb(p, dmg, s, p.getArmorValue(), (float) p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
		}
		EquipmentSlot[] slots = switch (part) {
			case HEAD -> new EquipmentSlot[]{EquipmentSlot.HEAD};
			case TORSO, RIGHT_ARM, LEFT_ARM -> new EquipmentSlot[]{EquipmentSlot.CHEST};
			default -> new EquipmentSlot[]{EquipmentSlot.LEGS, EquipmentSlot.FEET};
		};
		float scale = switch (part) {
			case HEAD -> 20 / 3f;
			case TORSO, RIGHT_ARM, LEFT_ARM -> 20 / 8f;
			default -> 20 / 9f;
		};
		float armour = 0, tough = 0;
		for (EquipmentSlot slot : slots) {
			armour += sum(p.getItemBySlot(slot), slot, Attributes.ARMOR);
			tough += sum(p.getItemBySlot(slot), slot, Attributes.ARMOR_TOUGHNESS);
		}
		wear(p, s, dmg, slots);
		return CombatRules.getDamageAfterAbsorb(p, dmg, s, Math.min(30, armour * scale), tough * 4 / slots.length);
	}

	private static float sum(ItemStack stack, EquipmentSlot slot, Holder<Attribute> attr) {
		if (stack.isEmpty()) return 0;
		float[] out = {0};
		stack.forEachModifier(slot, (a, m) -> {
			if (a.equals(attr) && m.operation() == AttributeModifier.Operation.ADD_VALUE) out[0] += (float) m.amount();
		});
		return out[0];
	}

	private static void wear(ServerPlayer p, DamageSource s, float dmg, EquipmentSlot... slots) {
		int amount = (int) Math.max(1, dmg / 4);
		for (EquipmentSlot slot : slots) {
			ItemStack stack = p.getItemBySlot(slot);
			Equippable eq = stack.get(DataComponents.EQUIPPABLE);
			if (eq != null && eq.damageOnHurt() && stack.isDamageableItem() && stack.canBeHurtBy(s)) stack.hurtAndBreak(amount, p, slot);
		}
	}

	// ---------- the wound ----------
	/** Lands {@code dmg} (health points, after armour) on the body. */
	public static void apply(ServerPlayer p, DamageSource s, float dmg, BodyPart where) {
		Body b = Health.body(p);
		Body before = b.copy();
		RandomSource r = p.getRandom();
		Kind k = kind(p, s);
		switch (k) {
			case BREATH -> Health.damageOrgan(b, Body.LUNGS, dmg * 5, Health.BREATH);
			case STARVE -> Health.damageOrgan(b, Body.STOMACH, dmg * 8, Health.STARVED);
			case BLOOD -> {
				b.blood -= dmg * 0.1f;
				b.part(BodyPart.TORSO).acute += dmg * 2;
			}
			case FROST -> {
				Part t = b.part(where);
				t.frost = Math.min(100, t.frost + dmg * 8);
				t.acute += dmg * 2;
				Health.damageOrgan(b, Body.HEART, dmg * 4, Health.FROZE);
			}
			case BURN -> {
				boolean lava = s.is(DamageTypes.LAVA), lightning = s.is(DamageTypes.LIGHTNING_BOLT);
				if (where != null) burn(b.part(where), dmg * 6);
				else if (lava || lightning) for (Part t : b.parts) burn(t, dmg * 3);
				else for (int i = 0; i < 3; i++) burn(b.part(BodyPart.ALL[r.nextInt(6)]), dmg * 6);
				if (lightning) Health.damageOrgan(b, Body.HEART, dmg * 4, Health.HEART);
			}
			case BLAST -> {
				b.blood -= dmg * 0.05f;
				int hit = 2 + r.nextInt(3);
				for (int i = 0; i < hit; i++) {
					Part t = b.part(BodyPart.ALL[r.nextInt(6)]);
					if (t.lost()) continue;
					cutSkin(t, dmg * 3);
					t.muscle = Math.max(0, t.muscle - dmg * 2);
					burn(t, dmg * 1.5f);
					t.bleed += dmg * 0.008f;
					t.acute += dmg * 3;
					if (r.nextFloat() < 0.5f) t.shards = Math.min(5, t.shards + 1);
					if (t != b.part(BodyPart.HEAD) && t != b.part(BodyPart.TORSO) && dmg >= 8 && r.nextFloat() < (dmg - 6) * 0.04f) t.bone = Part.BROKEN;
				}
				Part head = b.part(BodyPart.HEAD);
				if (dmg >= 4) head.concussion += (int) (dmg * 80);
				if (dmg >= 10) b.part(BodyPart.TORSO).internal += (dmg - 8) * 0.01f;
				if (dmg >= 16) Health.damageOrgan(b, Body.BRAIN, (dmg - 14) * 8, Health.HEAD);
			}
			case FALL -> fall(b, dmg, r);
			default -> hit(b, b.part(where), where, k, dmg, r);
		}
		b.blood = Math.max(0, b.blood);
		Health.markDirty(p);
		Afflictions.hit(p, k, dmg, where, before, b);
	}

	private static void hit(Body b, Part t, BodyPart where, Kind k, float dmg, RandomSource r) {
		if (t.lost()) {   // a stump: the hit lands on the torso instead
			t = b.part(BodyPart.TORSO);
			where = BodyPart.TORSO;
		}
		t.acute += dmg * 4;
		switch (k) {
			case CUT -> {
				cutSkin(t, dmg * 7);
				t.muscle = Math.max(0, t.muscle - dmg * 2);
				t.bleed += dmg * 0.014f;
				b.blood -= dmg * 0.075f;
			}
			case PIERCE -> {
				cutSkin(t, dmg * 4);
				t.muscle = Math.max(0, t.muscle - dmg * 3);
				t.bleed += dmg * 0.012f;
				b.blood -= dmg * 0.06f;
				if (r.nextFloat() < 0.35f) t.shards = Math.min(5, t.shards + 1);
				if (where == BodyPart.TORSO && dmg >= 5) t.internal += dmg * 0.006f;
			}
			case BITE -> {
				cutSkin(t, dmg * 5);
				t.muscle = Math.max(0, t.muscle - dmg * 3);
				t.bleed += dmg * 0.012f;
				b.blood -= dmg * 0.06f;
				t.bitten = 2400;
				t.infection = Math.min(100, t.infection + dmg * 2.5f);
			}
			default -> {   // blunt
				cutSkin(t, dmg * 2);
				t.muscle = Math.max(0, t.muscle - dmg * 6);
				if (dmg >= 3) t.bleed += dmg * 0.005f;
				b.blood -= dmg * 0.04f;
				if (where.limb() && t.bone != Part.BROKEN && dmg >= 5 && r.nextFloat() < (dmg - 4) * 0.06f) t.bone = Part.BROKEN;
				else if (where.limb() && t.bone == Part.OK && dmg >= 4 && r.nextFloat() < 0.06f) t.bone = Part.DISLOCATED;
				if (where == BodyPart.TORSO && dmg >= 7) t.internal += (dmg - 6) * 0.01f;
			}
		}
		if (where == BodyPart.HEAD) {
			if (k == Kind.BLUNT && dmg >= 3) t.concussion += (int) (dmg * 120);
			if (dmg >= 7) Health.damageOrgan(b, Body.BRAIN, (dmg - 6) * 6, Health.HEAD);
		} else if (where == BodyPart.TORSO && dmg >= 10) {
			Health.damageOrgan(b, r.nextBoolean() ? Body.HEART : Body.LUNGS, (dmg - 9) * 5, Health.HEART);
		}
	}

	private static void fall(Body b, float dmg, RandomSource r) {
		for (BodyPart leg : new BodyPart[]{BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG}) {
			Part t = b.part(leg);
			if (t.lost()) continue;
			t.muscle = Math.max(0, t.muscle - dmg * 5);
			cutSkin(t, dmg * 1.5f);
			t.acute += dmg * 5;
			if (t.bone != Part.BROKEN && r.nextFloat() < (dmg - 3) * 0.07f) t.bone = Part.BROKEN;
			else if (t.bone == Part.OK && r.nextFloat() < dmg * 0.04f) t.bone = Part.DISLOCATED;
		}
		b.blood -= dmg * 0.02f;
		if (dmg >= 8) {
			Part torso = b.part(BodyPart.TORSO);
			torso.muscle = Math.max(0, torso.muscle - (dmg - 6) * 4);
			torso.internal += (dmg - 6) * 0.015f;
			torso.acute += dmg * 3;
		}
		if (dmg >= 12) b.part(BodyPart.HEAD).concussion += (int) (dmg * 100);
		if (dmg >= 15) Health.damageOrgan(b, Body.BRAIN, (dmg - 12) * 10, Health.HEAD);
	}

	private static void cutSkin(Part t, float v) {
		t.skin = Math.max(0, t.skin - v);
	}

	private static void burn(Part t, float v) {
		if (t.lost()) return;
		t.burn = Math.min(100, t.burn + v);
		t.skin = Math.max(0, t.skin - v * 0.5f);
		t.acute += v * 0.6f;
	}
}
