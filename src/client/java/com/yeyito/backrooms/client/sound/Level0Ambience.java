package com.yeyito.backrooms.client.sound;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Level 0's distant sounds, on top of the hum loop (the dimension's ambient sound): now and then, somewhere out of
 * sight 16-40 blocks off, footsteps on carpet, a door shutting, a light dying, knocking on a wall, water dripping,
 * the building creaking or the vents rumbling (assets/backrooms/sounds/ambient/level_0/, made by
 * tools/level0ambience/gen.py with the distance baked in: muffled, mostly reverb). Client-side only, Ambient category,
 * mono so they sit where they were played and fade with distance by normal linear attenuation (48 blocks, sounds.json).
 *
 * <p>One at a time: the next gap starts when the last sound has finished. Gaps are 25 s plus an exponential 35 s on
 * average (about one a minute). Low sanity (below half) shortens the gaps to as little as 0.4x and pulls the sounds in
 * to 8-26 blocks, and makes footsteps and knocking likelier.
 *
 * <p>Areas bias the kinds through {@link #weights}; spots are open floor columns (nothing to collide with at y 2-3,
 * the height of Level 0's wallpaper walls), preferably ones the player has no line of sight to.
 */
public final class Level0Ambience {
	/** Each kind: its event, how likely it is anywhere, the height it is heard at, and its longest file in ticks. */
	public enum Kind {
		FOOTSTEPS("footsteps", 0.5f, 1.0, 120),
		DOOR("door", 0.9f, 2.0, 62),
		LIGHT("light", 0.9f, Level0Layout.CEILING_Y - 0.3, 54),
		KNOCK("knock", 0.6f, 2.5, 53),
		DRIP("drip", 1.2f, 0.7, 55),
		CREAK("creak", 1.0f, Level0Layout.CEILING_Y - 0.2, 76),
		RUMBLE("rumble", 0.8f, Level0Layout.CEILING_Y + 0.5, 156);

		public final Identifier id;
		public final SoundEvent event;
		public final float baseWeight;
		final double y;
		final int ticks;

		Kind(String name, float baseWeight, double y, int ticks) {
			this.id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.level_0." + name);
			this.event = SoundEvent.createVariableRangeEvent(id);
			this.baseWeight = baseWeight;
			this.y = y;
			this.ticks = ticks;
		}
	}

	/** Gap between sounds, in ticks: MIN_GAP plus an exponential with mean MEAN_EXTRA, both scaled by sanity. */
	static final int MIN_GAP = 25 * 20, MEAN_EXTRA = 35 * 20;
	/** How far sounds play at full sanity, and at none. */
	static final double NEAR = 16, FAR = 40, NEAR_BROKEN = 8, FAR_BROKEN = 26;
	/** Footsteps walk off at about walking pace, in blocks per tick. */
	private static final double WALK = 0.07;

	private static final RandomSource RANDOM = RandomSource.create();
	private static int countdown = -1;
	private static @Nullable SoundInstance playing;
	private static @Nullable Kind lastKind;
	private static @Nullable Vec3 lastSpot;

	private Level0Ambience() {}

	// ---------------------------------------------------------------- the scheduler

	/** Every client tick. Counts down only in Level 0, unpaused, with nothing of ours still playing. */
	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || level.dimension() != Level0.LEVEL) {
			countdown = -1;
			playing = null;
			return;
		}
		if (mc.isPaused()) return;
		if (playing != null) {
			if (mc.getSoundManager().isActive(playing)) return;
			playing = null;
		}
		float sanity = Vitals.sanity(mc.player);
		if (countdown < 0) countdown = gapTicks(RANDOM, sanity);
		if (--countdown > 0) return;
		countdown = gapTicks(RANDOM, sanity);
		Kind kind = pick(RANDOM, weights(level, mc.player.blockPosition()), sanity);
		play(mc, kind);
	}

	/** How much sanity is pushing on the sounds: 0 at half sanity and above, 1 at none. */
	static float strain(float sanity) {
		return Mth.clamp((0.5f - sanity) / 0.5f, 0f, 1f);
	}

	/** Ticks to wait after one sound ends before the next. */
	static int gapTicks(RandomSource r, float sanity) {
		double scale = 1 - 0.6 * strain(sanity);
		double extra = -Math.log(1 - r.nextDouble()) * MEAN_EXTRA;
		return (int) Math.round((MIN_GAP + Math.min(extra, MEAN_EXTRA * 5.0)) * scale);
	}

	/** The nearest and farthest a sound plays from the player, {min, max} in blocks. */
	static double[] range(float sanity) {
		float s = strain(sanity);
		return new double[] {Mth.lerp(s, NEAR, NEAR_BROKEN), Mth.lerp(s, FAR, FAR_BROKEN)};
	}

	/** A kind by weight, with footsteps and knocking likelier the lower sanity is. */
	static Kind pick(RandomSource r, Map<Kind, Float> weights, float sanity) {
		float s = strain(sanity);
		EnumMap<Kind, Float> w = new EnumMap<>(weights);
		w.computeIfPresent(Kind.FOOTSTEPS, (k, v) -> v * (1 + 2.0f * s));
		w.computeIfPresent(Kind.KNOCK, (k, v) -> v * (1 + 1.5f * s));
		float total = 0;
		for (float v : w.values()) total += Math.max(0, v);
		float roll = r.nextFloat() * total;
		for (Map.Entry<Kind, Float> e : w.entrySet()) {
			roll -= Math.max(0, e.getValue());
			if (roll < 0) return e.getKey();
		}
		return Kind.CREAK;
	}

	/**
	 * How likely each kind is around {@code at}: the hook for areas. Today it only knows wet floors (drips are up to
	 * about 3x likelier near soaked carpet and puddles, and much rarer where it is dry).
	 *
	 * <p>Regions plug in here: when Level0Layout grows {@code region(x, z)}, scale the map by the region around
	 * {@code at} (say offices bias DOOR and FOOTSTEPS, flooded parts DRIP, the dark CREAK and KNOCK). Note the client
	 * does not know the world seed that Level0Layout needs; in singleplayer it can come from the integrated server,
	 * in multiplayer it would have to be synced (or the region read from the blocks around, as wetness is here).
	 */
	public static EnumMap<Kind, Float> weights(ClientLevel level, BlockPos at) {
		EnumMap<Kind, Float> w = new EnumMap<>(Kind.class);
		for (Kind k : Kind.values()) w.put(k, k.baseWeight);
		float wet = wetSpots(level, at, (int) FAR, null) / (float) WET_SAMPLES;
		w.put(Kind.DRIP, Kind.DRIP.baseWeight * Math.min(3f, 0.35f + 10f * wet));
		return w;
	}

	// ---------------------------------------------------------------- playing one

	/**
	 * Plays one sound of this kind now at a spot around the player (tests call this directly). Returns the instance,
	 * or null when there was no open spot in range (out in the void, say).
	 */
	public static @Nullable SoundInstance play(Minecraft mc, Kind kind) {
		Vec3 spot = spotFor(mc, kind);
		if (spot == null || mc.player == null) return null;
		Vec3 eye = mc.player.getEyePosition();
		float volume = 0.75f + 0.25f * RANDOM.nextFloat();
		float pitch = 0.92f + 0.14f * RANDOM.nextFloat();
		SoundInstance sound = kind == Kind.FOOTSTEPS
				? new Walking(kind.event, volume, pitch, spot, walkDirection(eye, spot))
				: new SimpleSoundInstance(kind.event, SoundSource.AMBIENT, volume, pitch, RANDOM, spot.x, spot.y, spot.z);
		mc.getSoundManager().play(sound);
		playing = sound;
		lastKind = kind;
		lastSpot = spot;
		return sound;
	}

	/** Where a sound of this kind would play now, by the player's sanity; null when there is no open spot in range. */
	public static @Nullable Vec3 spotFor(Minecraft mc, Kind kind) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return null;
		double[] range = range(Vitals.sanity(mc.player));
		Vec3 eye = mc.player.getEyePosition();
		Vec3 spot = null;
		if (kind == Kind.DRIP) spot = wetSpot(level, mc.player.blockPosition(), eye, Math.min(6, range[0]), range[1]);
		return spot != null ? spot : spot(level, eye, RANDOM, range[0], range[1], kind.y);
	}

	/** An open floor column in [min, max] blocks of the eye; one behind a wall if any of the tries finds one. */
	static @Nullable Vec3 spot(ClientLevel level, Vec3 eye, RandomSource r, double min, double max, double y) {
		Vec3 fallback = null;
		for (int i = 0; i < 40; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double d = Math.sqrt(Mth.lerp(r.nextDouble(), min * min, max * max)); // even over the ring's area
			int x = Mth.floor(eye.x + Math.cos(a) * d), z = Mth.floor(eye.z + Math.sin(a) * d);
			if (!open(level, x, z)) continue;
			Vec3 p = new Vec3(x + 0.5, y, z + 0.5);
			if (hidden(level, eye, x, z)) return p;
			if (fallback == null) fallback = p;
		}
		return fallback;
	}

	/** No collision at heights 2 and 3 above the floor: the column is floor, not wall or a tall prop. */
	static boolean open(ClientLevel level, int x, int z) {
		BlockPos a = new BlockPos(x, Level0Layout.FLOOR_Y + 2, z);
		if (!level.isLoaded(a)) return false;
		return level.getBlockState(a).getCollisionShape(level, a).isEmpty()
				&& level.getBlockState(a.above()).getCollisionShape(level, a.above()).isEmpty();
	}

	/** Whether a wall stands between the eye and the column. */
	static boolean hidden(ClientLevel level, Vec3 eye, int x, int z) {
		Vec3 to = new Vec3(x + 0.5, Level0Layout.FLOOR_Y + 2.5, z + 0.5);
		return level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
				.getType() != HitResult.Type.MISS;
	}

	private static final int WET_STEP = 3, WET_SAMPLES = (2 * 40 / WET_STEP + 1) * (2 * 40 / WET_STEP + 1);

	/** Counts the wet floor blocks on a 3-block grid within {@code radius}; collects them into {@code out} if given. */
	private static int wetSpots(ClientLevel level, BlockPos at, int radius, @Nullable List<BlockPos> out) {
		int n = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx += WET_STEP) {
			for (int dz = -radius; dz <= radius; dz += WET_STEP) {
				p.set(at.getX() + dx, Level0Layout.FLOOR_Y, at.getZ() + dz);
				if (!level.isLoaded(p)) continue;
				BlockState s = level.getBlockState(p);
				if (s.is(BackroomsBlocks.WET_CARPET) || s.is(BackroomsBlocks.MOIST_CARPET_PUDDLE)) {
					n++;
					if (out != null) out.add(p.immutable());
				}
			}
		}
		return n;
	}

	/** Drips come from the wet floor if there is some in range (and may be a little nearer than other sounds). */
	private static @Nullable Vec3 wetSpot(ClientLevel level, BlockPos at, Vec3 eye, double min, double max) {
		List<BlockPos> wet = new ArrayList<>();
		wetSpots(level, at, (int) max, wet);
		wet.removeIf(p -> {
			double d = Math.hypot(p.getX() + 0.5 - eye.x, p.getZ() + 0.5 - eye.z);
			return d < min || d > max || !open(level, p.getX(), p.getZ());
		});
		if (wet.isEmpty()) return null;
		List<BlockPos> hidden = new ArrayList<>(wet);
		hidden.removeIf(p -> !hidden(level, eye, p.getX(), p.getZ()));
		List<BlockPos> from = hidden.isEmpty() ? wet : hidden;
		BlockPos p = from.get(RANDOM.nextInt(from.size()));
		return new Vec3(p.getX() + 0.5, Kind.DRIP.y, p.getZ() + 0.5);
	}

	/** Footsteps walk mostly away and partly across, so they drift off rather than come on. */
	private static Vec3 walkDirection(Vec3 eye, Vec3 spot) {
		Vec3 out = new Vec3(spot.x - eye.x, 0, spot.z - eye.z).normalize();
		Vec3 across = new Vec3(-out.z, 0, out.x).scale(RANDOM.nextBoolean() ? 1 : -1);
		return out.scale(0.6).add(across.scale(0.8)).normalize().scale(WALK);
	}

	/** Footsteps whose position walks along while they play. */
	private static final class Walking extends AbstractTickableSoundInstance {
		private final Vec3 step;

		Walking(SoundEvent event, float volume, float pitch, Vec3 from, Vec3 step) {
			super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.volume = volume;
			this.pitch = pitch;
			this.x = from.x;
			this.y = from.y;
			this.z = from.z;
			this.step = step;
		}

		@Override
		public void tick() {
			x += step.x;
			z += step.z;
		}
	}

	// ---------------------------------------------------------------- tests

	/** Tests: the last sound played, its kind and spot. */
	public static @Nullable Kind lastKind() {
		return lastKind;
	}

	public static @Nullable Vec3 lastSpot() {
		return lastSpot;
	}

	/** Tests: whether one of ours is still playing. */
	public static boolean busy(Minecraft mc) {
		return playing != null && mc.getSoundManager().isActive(playing);
	}

	/** Tests: makes the next sound due on the next tick the scheduler may count. */
	public static void dueNow() {
		countdown = 1;
	}

	/** Tests: the open-floor and line-of-sight checks behind spot picking. */
	public static boolean openColumn(ClientLevel level, int x, int z) {
		return open(level, x, z);
	}

	public static boolean hiddenFrom(ClientLevel level, Vec3 eye, int x, int z) {
		return hidden(level, eye, x, z);
	}

	public static double[] rangeAt(float sanity) {
		return range(sanity);
	}

	/**
	 * Tests: runs the scheduler's timing and picks over {@code ticks} without playing anything (each sound taking its
	 * longest length, as the real one waits for it to end). Returns the start tick of every sound and its kind.
	 */
	public static List<Map.Entry<Integer, Kind>> simulate(RandomSource r, int ticks, float sanity, Map<Kind, Float> weights) {
		List<Map.Entry<Integer, Kind>> out = new ArrayList<>();
		int t = gapTicks(r, sanity);
		while (t < ticks) {
			Kind k = pick(r, weights, sanity);
			out.add(Map.entry(t, k));
			t += k.ticks + gapTicks(r, sanity);
		}
		return out;
	}

	public static int lengthTicks(Kind k) {
		return k.ticks;
	}

	public static EnumMap<Kind, Float> baseWeights() {
		EnumMap<Kind, Float> w = new EnumMap<>(Kind.class);
		for (Kind k : Kind.values()) w.put(k, k.baseWeight);
		return w;
	}
}
