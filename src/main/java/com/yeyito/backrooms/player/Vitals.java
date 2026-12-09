package com.yeyito.backrooms.player;

import com.mojang.serialization.Codec;
import com.yeyito.backrooms.world.Level0;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The player's Backrooms stats beyond vanilla's, saved with the player and synced to them. The HUD, the moodle row
 * (THIRSTY / PARANOID levels) and the Health tab read them.
 *
 * <p>Thirst drains like hunger but without saturation: one half drop every 2.5 min, one more every 30 s of
 * sprinting; at 0 it hurts like starvation. Not in peaceful, creative or spectator.
 * <p>Sanity drains only in Level 0: across 40 min in the light, 10 min in the dark (light 5 or less at the eyes, as
 * the DARK moodle reads it), and in {@link #darkOnly} levels (Level 1) in their dark only. Anywhere else it comes back over 10 min. Below 0.12 the hum gets inside: now and then
 * a sound from behind and the edges of sight darken for a moment.
 */
public final class Vitals {
	/** Sanity, 0-1. */
	public static final AttachmentType<Float> SANITY = AttachmentRegistry.create(id("sanity"), b -> b
			.initializer(() -> 1.0f).persistent(Codec.floatRange(0, 1)).syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));
	/** Thirst in half drops, 0-20, like food. */
	public static final AttachmentType<Integer> THIRST = AttachmentRegistry.create(id("thirst"), b -> b
			.initializer(() -> 20).persistent(Codec.intRange(0, 20)).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	/** Server-only bookkeeping between ticks; not saved (a relog loses at most one half drop's progress). */
	private static final AttachmentType<State> STATE = AttachmentRegistry.create(id("vitals_state"), b -> b.initializer(State::new));

	public static final ResourceKey<DamageType> THIRST_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, id("thirst"));

	/** Half drops of thirst lost per tick: idle, and on top while sprinting. */
	public static final float THIRST_IDLE = 1f / 3000, THIRST_SPRINT = 1f / 600;
	/** Sanity per tick: Level 0 lit, Level 0 dark, recovery outside Level 0. */
	public static final float SANITY_LIT = 1f / 48000, SANITY_DARK = 1f / 12000, SANITY_RECOVER = 1f / 12000;
	public static final int DARK_LIGHT = 5;
	public static final float BREAKING = 0.12f;
	/** Sanity changes are synced in steps this size, not every tick. */
	private static final float SANITY_STEP = 0.002f;

	private static final class State {
		float thirstWear;
		float sanityDelta;
		int hurtTimer;
		int episodeIn = 1200;
	}

	/** Thirst drains this many times faster in a dimension (Level 2 is hot); 1 elsewhere. */
	private static final java.util.Map<ResourceKey<net.minecraft.world.level.Level>, Float> THIRST_SCALE = new java.util.concurrent.ConcurrentHashMap<>();

	private Vitals() {}

	public static void setThirstScale(ResourceKey<net.minecraft.world.level.Level> dimension, float scale) {
		THIRST_SCALE.put(dimension, scale);
	}

	public static float thirstScale(ResourceKey<net.minecraft.world.level.Level> dimension) {
		return THIRST_SCALE.getOrDefault(dimension, 1f);
	}

	/** Per-player multipliers on the thirst drain (a level's own heat relief or gear, e.g. world/Level2Heat). */
	private static final java.util.List<java.util.function.Function<ServerPlayer, Float>> THIRST_FACTORS = new java.util.concurrent.CopyOnWriteArrayList<>();

	public static void thirstFactor(java.util.function.Function<ServerPlayer, Float> f) {
		THIRST_FACTORS.add(f);
	}

	public static float thirstFactor(ServerPlayer p) {
		float f = 1f;
		for (var g : THIRST_FACTORS) f *= g.apply(p);
		return f;
	}

	/** Levels where sanity drains only in the dark and comes back in the light (Level 1: power means safety). */
	private static final java.util.Set<ResourceKey<net.minecraft.world.level.Level>> DARK_ONLY = new java.util.HashSet<>();

	/** Registers a level whose dark drains sanity like Level 0's dark, while its light gives it back. */
	public static void darkOnly(ResourceKey<net.minecraft.world.level.Level> level) {
		DARK_ONLY.add(level);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) tick(p);
		});
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("backrooms", path);
	}

	public static float sanity(Player p) {
		return p.getAttachedOrCreate(SANITY);
	}

	public static int thirst(Player p) {
		return p.getAttachedOrCreate(THIRST);
	}

	public static void setSanity(Player p, float v) {
		p.setAttached(SANITY, Math.max(0, Math.min(1, v)));
	}

	public static void setThirst(Player p, int v) {
		p.setAttached(THIRST, Math.max(0, Math.min(20, v)));
	}

	/** Forgets partial progress toward the next drop, damage or episode (QA starts from a clean clock). */
	public static void resetClocks(Player p) {
		p.removeAttached(STATE);
	}

	public static boolean inDark(Player p) {
		return p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition())) <= DARK_LIGHT;
	}

	/** One server tick of drains. Public so QA can fast-forward. */
	public static void tick(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator()) return;
		State s = p.getAttachedOrCreate(STATE);
		ServerLevel level = p.level();
		Difficulty difficulty = level.getDifficulty();
		boolean exempt = p.getAbilities().invulnerable;

		int thirst = thirst(p);
		if (!exempt && difficulty != Difficulty.PEACEFUL) {
			s.thirstWear += (THIRST_IDLE + (p.isSprinting() ? THIRST_SPRINT : 0)) * thirstScale(level.dimension()) * thirstFactor(p);
			if (s.thirstWear >= 1) {
				s.thirstWear -= 1;
				setThirst(p, --thirst);
			}
		}
		if (thirst <= 0 && !exempt) {
			if (++s.hurtTimer >= 80) {   // starvation's pace and limits
				s.hurtTimer = 0;
				float hp = p.getHealth();
				if (hp > 10 || difficulty == Difficulty.HARD || hp > 1 && difficulty == Difficulty.NORMAL) {
					p.hurtServer(level, new DamageSource(level.damageSources().damageTypes.getOrThrow(THIRST_DAMAGE)), 1);
				}
			}
		} else s.hurtTimer = 0;

		if (exempt) return;
		boolean level0 = level.dimension() == Level0.LEVEL;
		boolean darkOnly = DARK_ONLY.contains(level.dimension());
		float drain = com.yeyito.backrooms.curio.Charms.sanityDrain(p);
		s.sanityDelta += level0 ? -(inDark(p) ? SANITY_DARK : SANITY_LIT) * drain : darkOnly && inDark(p) ? -SANITY_DARK * drain : SANITY_RECOVER;
		float sanity = sanity(p);
		if (Math.abs(s.sanityDelta) >= SANITY_STEP) {
			float next = Math.max(0, Math.min(1, sanity + s.sanityDelta));
			s.sanityDelta = 0;
			if (next != sanity) setSanity(p, sanity = next);
		}
		if ((level0 || darkOnly) && sanity < BREAKING && --s.episodeIn <= 0) {
			s.episodeIn = 1200 + p.getRandom().nextInt(1200);
			episode(p);
		}
	}

	/** A sound behind the player that only they hear, and a moment of darkness at the edges. No icon, no text. */
	private static void episode(ServerPlayer p) {
		Vec3 back = p.getEyePosition().subtract(p.getLookAngle().multiply(6, 0, 6));
		p.connection.send(new ClientboundSoundPacket(SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT, back.x, back.y, back.z,
				0.7f, 0.8f + p.getRandom().nextFloat() * 0.2f, p.getRandom().nextLong()));
		p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, true, false, false));
	}
}
