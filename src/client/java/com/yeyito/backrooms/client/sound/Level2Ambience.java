package com.yeyito.backrooms.client.sound;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's distant sounds, on top of the boiler rumble (the dimension's ambient loop): now and then, 20-48 blocks off
 * down the tunnels, someone tapping a pipe in a pattern, a clank, water hammer, a steam burst, a shovel biting into
 * coal, dripping, the pipes groaning, a drain gurgling, or steps on a grating passing by (assets/backrooms/sounds/ambient/level_2/, made by
 * tools/level2ambience/gen.py with the tunnels' echo baked in). Client-side only, Ambient category, mono, linear
 * attenuation over 64 blocks (sounds.json).
 *
 * <p>The scheduler is Level 0's and Level 1's ({@link Level0Ambience}): one at a time, 25 s plus an exponential 35 s
 * between them (about one a minute). Low sanity (below half) shortens the gaps to 0.4x, pulls the sounds in to 10-30
 * blocks and makes the tapping, the shovel and the steps (someone else down here) likelier; so does standing in the
 * dark. Steps move while they play, across and away, so they pass by rather than come on. Thirst
 * makes water likelier: the drier you are, the more you hear it.
 *
 * <p>Spots are open tunnel floor on the nearest floor to the player's level (so a shaft's other level counts),
 * preferably out of sight and unlit. Pipe sounds (taps, hammer, groans, steam) are up at the ceiling; steam prefers a
 * cracked joint in range, drips water or a puddle, gurgles a drain or a floor grate, else water. A gurgle here stays
 * put; the Undertow's is one that comes at you with bubbles breaking, so the sumps' gurgles keep you guessing. Regions bias the kinds
 * ({@link #REGION_BIAS}) and all but the Mains have a loop of their own under the rumble ({@link Loop}), faded in by
 * how deep into the region the player is.
 *
 * <p>The tapping is a man's rhythm: spaced, steady, far off, and it stops. It never comes on along the pipe overhead
 * the way the Knocker does (the Knocker is the only thing whose knocks move toward you), so the creature's tell stays
 * readable; the notes say so.
 */
public final class Level2Ambience {
	/** Each kind: its event, how likely it is anywhere, where it is heard (below 0: under the ceiling by that much), and its longest file in ticks. */
	public enum Kind {
		KNOCK("knock", 0.55f, -0.6, 96),
		CLANK("clank", 0.9f, 1.5, 83),
		HAMMER("hammer", 0.8f, -0.6, 99),
		STEAM("steam", 0.8f, -0.6, 104),
		SHOVEL("shovel", 0.3f, 1.0, 151),
		DRIP("drip", 0.8f, 0.3, 88),
		GROAN("groan", 0.7f, -0.6, 111),
		GURGLE("gurgle", 0.6f, 0.2, 103),
		STEPS("steps", 0.3f, 1.0, 110);

		public final Identifier id;
		public final SoundEvent event;
		public final float baseWeight;
		final double y;
		final int ticks;

		Kind(String name, float baseWeight, double y, int ticks) {
			this.id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.level_2." + name);
			this.event = SoundEvent.createVariableRangeEvent(id);
			this.baseWeight = baseWeight;
			this.y = y;
			this.ticks = ticks;
		}

		boolean atPipe() {
			return y < 0;
		}
	}

	/** How far sounds play at full sanity, and at none. */
	static final double NEAR = 20, FAR = 48, NEAR_BROKEN = 10, FAR_BROKEN = 30;
	/** Block light at or under this counts as dark, for spots and for where the player stands. */
	static final int DARK = 4;

	/**
	 * Per region (Level2Layout.Region's name, lower case): multipliers on the base weights, in Kind order
	 * (knock, clank, hammer, steam, shovel, drip, groan, gurgle, steps). The Mains play the base mix.
	 */
	static final Map<String, float[]> REGION_BIAS = Map.of(
			"steam_galleries", new float[] {0.8f, 0.8f, 1.6f, 2.6f, 0.5f, 0.5f, 1.4f, 0.5f, 0.7f},
			"old_brick", new float[] {1.4f, 0.8f, 0.7f, 0.4f, 0.6f, 2.0f, 0.8f, 1.8f, 1.4f},
			"flooded_sumps", new float[] {0.7f, 0.7f, 1.4f, 0.4f, 0.3f, 2.2f, 1.0f, 1.6f, 0.9f},
			"furnace_works", new float[] {1.0f, 1.6f, 0.8f, 1.0f, 4.0f, 0.4f, 0.8f, 0.4f, 1.0f},
			"cold_mains", new float[] {1.0f, 1.0f, 1.0f, 0.3f, 0.4f, 1.6f, 1.6f, 1.2f, 1.3f});

	private static final RandomSource RANDOM = RandomSource.create();
	private static int countdown = -1;
	private static @Nullable SoundInstance playing;
	private static @Nullable Kind lastKind;
	private static @Nullable Vec3 lastSpot;

	/**
	 * Where the player is, for the region bias and the loops: {region name -> weight 0..1}. Read off the layout
	 * (Level2.layout, once the server has sent the seed) twice a second; empty until then (the base mix, no loops).
	 */
	private static Map<String, Float> here = Map.of();
	/** Tests: regions set by hand, which the layout doesn't overwrite. */
	private static boolean pinned;

	private Level2Ambience() {}

	/** Tests: pins the regions the player is in (null goes back to reading the layout). */
	public static void setRegions(@Nullable Map<String, Float> regions) {
		pinned = regions != null;
		here = regions == null ? Map.of() : Map.copyOf(regions);
	}

	public static Map<String, Float> regions() {
		return here;
	}

	private static void locate(ClientLevel level, BlockPos at) {
		if (pinned || level.getGameTime() % 10 != 0) return;
		Level2Layout l = Level2.layout(level);
		if (l == null) {
			here = Map.of();
			return;
		}
		Level2Layout.Region r = l.region(at.getX(), at.getZ());
		here = Map.of(r.name().toLowerCase(Locale.ROOT), (float) l.regionWeight(at.getX(), at.getZ()));
	}

	// ---------------------------------------------------------------- the scheduler

	/** Every client tick. Counts down only in Level 2, unpaused, with nothing of ours still playing. */
	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || level.dimension() != Level2.LEVEL) {
			countdown = -1;
			playing = null;
			Loop.stopAll(mc);
			return;
		}
		locate(level, mc.player.blockPosition());
		Loop.tick(mc);
		if (mc.isPaused()) return;
		if (playing != null) {
			if (mc.getSoundManager().isActive(playing)) return;
			playing = null;
		}
		float sanity = Vitals.sanity(mc.player);
		if (countdown < 0) countdown = Level0Ambience.gapTicks(RANDOM, sanity);
		if (--countdown > 0) return;
		countdown = Level0Ambience.gapTicks(RANDOM, sanity);
		BlockPos at = mc.player.blockPosition();
		Kind kind = pick(RANDOM, weights(level, at, Vitals.thirst(mc.player)), sanity, inDark(level, at));
		play(mc, kind);
	}

	static double[] range(float sanity) {
		float s = Level0Ambience.strain(sanity);
		return new double[] {Mth.lerp(s, NEAR, NEAR_BROKEN), Mth.lerp(s, FAR, FAR_BROKEN)};
	}

	/** A kind by weight; the tapping, the shovel and the steps likelier the lower sanity is, and a little likelier in the dark. */
	static Kind pick(RandomSource r, Map<Kind, Float> weights, float sanity, boolean dark) {
		float s = Level0Ambience.strain(sanity);
		float d = dark ? 1 : 0;
		EnumMap<Kind, Float> w = new EnumMap<>(weights);
		w.computeIfPresent(Kind.KNOCK, (k, v) -> v * (1 + 2.0f * s + 0.5f * d));
		w.computeIfPresent(Kind.SHOVEL, (k, v) -> v * (1 + 2.5f * s + 0.4f * d));
		w.computeIfPresent(Kind.STEPS, (k, v) -> v * (1 + 2.5f * s + 0.5f * d));
		float total = 0;
		for (float v : w.values()) total += Math.max(0, v);
		float roll = r.nextFloat() * total;
		for (Map.Entry<Kind, Float> e : w.entrySet()) {
			roll -= Math.max(0, e.getValue());
			if (roll < 0) return e.getKey();
		}
		return Kind.CLANK;
	}

	/** Water likelier when thirsty: x1 at 10+ half drops, up to x2 at none. */
	static float thirstPull(int thirst) {
		return 1 + Mth.clamp((10 - thirst) / 10f, 0f, 1f);
	}

	/**
	 * How likely each kind is around {@code at}: the base weights scaled by the regions the player is in (blended by
	 * weight), water by the wet spots and grates in range and by thirst, steam by the cracked joints in range.
	 */
	public static EnumMap<Kind, Float> weights(ClientLevel level, BlockPos at, int thirst) {
		EnumMap<Kind, Float> w = mixFor(here);
		Survey s = survey(level, at, (int) FAR);
		float wet = (s.wet.size() + s.drains.size()) / (float) SAMPLES, drains = s.drains.size() / (float) SAMPLES;
		float joints = s.joints.size() / (float) SAMPLES, thirsty = thirstPull(thirst);
		w.put(Kind.DRIP, w.get(Kind.DRIP) * thirsty * Math.min(2.5f, 0.5f + 15f * wet));
		w.put(Kind.GURGLE, w.get(Kind.GURGLE) * thirsty * Math.min(2.5f, 0.5f + 30f * drains));
		w.put(Kind.STEAM, w.get(Kind.STEAM) * Math.min(2f, 0.6f + 40f * joints));
		return w;
	}

	/** The base weights scaled by a {region -> weight} blend; a weight short of 1 leaves that much of the base mix. */
	static EnumMap<Kind, Float> mixFor(Map<String, Float> regions) {
		EnumMap<Kind, Float> w = baseWeights();
		float total = 0;
		float[] mult = new float[Kind.values().length];
		for (Map.Entry<String, Float> e : regions.entrySet()) {
			float[] bias = REGION_BIAS.get(e.getKey());
			if (bias == null || e.getValue() <= 0) continue;
			for (int i = 0; i < mult.length; i++) mult[i] += bias[i] * e.getValue();
			total += e.getValue();
		}
		if (total > 0) for (Kind k : Kind.values()) w.put(k, w.get(k) * (mult[k.ordinal()] + Math.max(0, 1 - total)));
		return w;
	}

	// ---------------------------------------------------------------- playing one

	/** Plays one sound of this kind now at a spot around the player (tests call this directly); null when no spot. */
	public static @Nullable SoundInstance play(Minecraft mc, Kind kind) {
		Vec3 spot = spotFor(mc, kind);
		if (spot == null || mc.player == null) return null;
		float volume = 0.75f + 0.25f * RANDOM.nextFloat();
		float pitch = 0.94f + 0.12f * RANDOM.nextFloat();
		Vec3 eye = mc.player.getEyePosition();
		SoundInstance sound = kind == Kind.STEPS
				? new Moving(kind.event, volume, pitch, spot, drift(eye, spot, WALK))
				: new SimpleSoundInstance(kind.event, SoundSource.AMBIENT, volume, pitch, RANDOM, spot.x, spot.y, spot.z);
		mc.getSoundManager().play(sound);
		playing = sound;
		lastKind = kind;
		lastSpot = spot;
		return sound;
	}

	/** Where a sound of this kind would play now, by the player's sanity; null when there is no spot in range. */
	public static @Nullable Vec3 spotFor(Minecraft mc, Kind kind) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return null;
		double[] range = range(Vitals.sanity(mc.player));
		Vec3 eye = mc.player.getEyePosition();
		BlockPos at = mc.player.blockPosition();
		Vec3 spot = null;
		if (kind == Kind.STEAM || kind == Kind.DRIP || kind == Kind.GURGLE) spot = featureSpot(level, at, eye, kind, range[0], range[1]);
		return spot != null ? spot : spot(level, at, eye, RANDOM, range[0], range[1], kind);
	}

	/** An open floor column in [min, max] blocks of the eye: out of sight and dark if any try finds one, else the best. */
	static @Nullable Vec3 spot(ClientLevel level, BlockPos at, Vec3 eye, RandomSource r, double min, double max, Kind kind) {
		Vec3 best = null;
		int bestScore = -1;
		for (int i = 0; i < 64; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double d = Math.sqrt(Mth.lerp(r.nextDouble(), min * min, max * max));
			int x = Mth.floor(eye.x + Math.cos(a) * d), z = Mth.floor(eye.z + Math.sin(a) * d);
			int f = floor(level, x, at.getY(), z);
			if (f == Integer.MIN_VALUE) continue;
			int score = (hidden(level, eye, x, f, z) ? 2 : 0) + (dark(level, x, f, z) ? 1 : 0);
			if (score > bestScore) {
				bestScore = score;
				best = new Vec3(x + 0.5, height(level, kind, x, f, z), z + 0.5);
				if (score == 3) break;
			}
		}
		return best;
	}

	/**
	 * The floor block's y in column (x, z) nearest the player's feet level {@code y} (within 8 below and 6 above): a
	 * solid block with two open blocks over it, under the column's ceiling (Level2Layout.ceilingY, so a tunnel's roof,
	 * open to the void above, is not a floor; a lower level's floor, a catwalk or a pit's floor is), or with a ceiling
	 * within 16 when the layout isn't known yet. MIN_VALUE when the column is wall or not loaded.
	 */
	static int floor(ClientLevel level, int x, int y, int z) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
		if (!level.isLoaded(p)) return Integer.MIN_VALUE;
		Level2Layout l = Level2.layout(level);
		int top = l == null ? Integer.MAX_VALUE : l.ceilingY(x, z);
		for (int k = 0; k <= 8; k++) {
			for (int dy : k == 0 ? new int[] {-1} : new int[] {-1 - k, -1 + k}) {
				if (dy > 6) continue;
				int fy = y + dy;
				if (fy + 2 >= top) continue;
				if (solid(level, p.set(x, fy, z)) && !solid(level, p.set(x, fy + 1, z)) && !solid(level, p.set(x, fy + 2, z))
						&& (l != null || ceiling(level, p, x, fy, z) != Integer.MIN_VALUE)) return fy;
			}
		}
		return Integer.MIN_VALUE;
	}

	/** The first solid block over a floor at {@code f}, within 16 (the manifold's height); MIN_VALUE when there is none. */
	private static int ceiling(ClientLevel level, BlockPos.MutableBlockPos p, int x, int f, int z) {
		for (int c = f + 3; c <= f + 16; c++) if (solid(level, p.set(x, c, z))) return c;
		return Integer.MIN_VALUE;
	}

	private static boolean solid(ClientLevel level, BlockPos p) {
		return !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
	}

	/** Where a kind sits over a column whose floor block is at {@code f}: pipe sounds just under the ceiling. */
	static double height(ClientLevel level, Kind kind, int x, int f, int z) {
		if (!kind.atPipe()) return f + kind.y;
		int c = ceiling(level, new BlockPos.MutableBlockPos(), x, f, z);
		return (c == Integer.MIN_VALUE ? f + 4 : c) + kind.y;
	}

	static boolean hidden(ClientLevel level, Vec3 eye, int x, int f, int z) {
		Vec3 to = new Vec3(x + 0.5, f + 1.5, z + 0.5);
		return level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
				.getType() != HitResult.Type.MISS;
	}

	static boolean dark(ClientLevel level, int x, int f, int z) {
		return level.getBrightness(LightLayer.BLOCK, new BlockPos(x, f + 1, z)) <= DARK;
	}

	static boolean inDark(ClientLevel level, BlockPos at) {
		return level.getBrightness(LightLayer.BLOCK, at.above()) <= DARK;
	}

	private static final int STEP = 3, SAMPLES = (2 * 48 / STEP + 1) * (2 * 48 / STEP + 1);

	/** Wet spots (water, a puddle), drains (a floor grate or drain) and cracked joints found on a 3-block grid. */
	private record Survey(List<BlockPos> wet, List<BlockPos> drains, List<BlockPos> joints) {}

	/**
	 * Wet spots and cracked joints on a 3-block grid within {@code radius}, in each column between 2 below the player's
	 * feet and 5 above. Lists only the first per column.
	 */
	private static Survey survey(ClientLevel level, BlockPos at, int radius) {
		List<BlockPos> wet = new ArrayList<>(), drains = new ArrayList<>(), joints = new ArrayList<>();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx += STEP) {
			for (int dz = -radius; dz <= radius; dz += STEP) {
				int x = at.getX() + dx, z = at.getZ() + dz;
				p.set(x, at.getY(), z);
				if (!level.isLoaded(p)) continue;
				boolean w = false, j = false;
				for (int y = at.getY() - 2; y <= at.getY() + 5 && !(w && j); y++) {
					p.setY(y);
					BlockState s = level.getBlockState(p);
					if (!w) {
						String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
						if (s.is(Level2Blocks.FLOOR_GRATE) || path.contains("drain") || path.contains("grate")) {
							w = true;
							drains.add(p.immutable());
						} else if (s.getFluidState().is(FluidTags.WATER) || path.contains("puddle")) {
							w = true;
							wet.add(p.immutable());
						}
					}
					if (!j && s.is(Level2Blocks.CRACKED_JOINT)) {
						j = true;
						joints.add(p.immutable());
					}
				}
			}
		}
		return new Survey(wet, drains, joints);
	}

	/** Steam from a cracked joint, drips and gurgles from water or a grate, out of sight first; null when none is in range. */
	private static @Nullable Vec3 featureSpot(ClientLevel level, BlockPos at, Vec3 eye, Kind kind, double min, double max) {
		Survey s = survey(level, at, (int) max);
		List<BlockPos> found = new ArrayList<>(kind == Kind.STEAM ? s.joints : kind == Kind.GURGLE ? s.drains : s.wet);
		if (kind == Kind.DRIP && found.isEmpty()) found.addAll(s.drains);
		if (kind == Kind.GURGLE && found.isEmpty()) found.addAll(s.wet);
		double lo = kind == Kind.STEAM ? min : Math.min(8, min);
		found.removeIf(p -> {
			double d = Math.hypot(p.getX() + 0.5 - eye.x, p.getZ() + 0.5 - eye.z);
			return d < lo || d > max;
		});
		if (found.isEmpty()) return null;
		List<BlockPos> hiddenOnes = new ArrayList<>(found);
		hiddenOnes.removeIf(p -> !hiddenPoint(level, eye, p));
		List<BlockPos> from = hiddenOnes.isEmpty() ? found : hiddenOnes;
		BlockPos p = from.get(RANDOM.nextInt(from.size()));
		return kind == Kind.STEAM ? Vec3.atCenterOf(p) : new Vec3(p.getX() + 0.5, p.getY() + 1 + kind.y, p.getZ() + 0.5);
	}

	private static boolean hiddenPoint(ClientLevel level, Vec3 eye, BlockPos p) {
		Vec3 to = Vec3.atCenterOf(p.above());
		return level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
				.getType() != HitResult.Type.MISS;
	}

	private static final double WALK = 0.08;

	/** Steps move mostly across and away, so they pass by rather than come on. */
	private static Vec3 drift(Vec3 eye, Vec3 spot, double speed) {
		Vec3 out = new Vec3(spot.x - eye.x, 0, spot.z - eye.z).normalize();
		Vec3 across = new Vec3(-out.z, 0, out.x).scale(RANDOM.nextBoolean() ? 1 : -1);
		return out.scale(0.5).add(across.scale(0.85)).normalize().scale(speed);
	}

	private static final class Moving extends AbstractTickableSoundInstance {
		private final Vec3 step;

		Moving(SoundEvent event, float volume, float pitch, Vec3 from, Vec3 step) {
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

	// ---------------------------------------------------------------- region loops

	/**
	 * A region's own loop under the rumble: Steam Galleries' hiss, Old Brick's trickle, Flooded Sumps' lapping water
	 * and a pump, Furnace Works' fires, Cold Mains' chiller. Non-positional; its volume follows the region's weight
	 * where the player stands, easing over about two seconds, so crossing a border fades one out and the next in.
	 */
	public static final class Loop extends AbstractTickableSoundInstance {
		/** Region name -> loop event. */
		public static final Map<String, Identifier> LOOPS = Map.of(
				"steam_galleries", loopId("steam_galleries"),
				"old_brick", loopId("old_brick"),
				"flooded_sumps", loopId("flooded_sumps"),
				"furnace_works", loopId("furnace_works"),
				"cold_mains", loopId("cold_mains"));
		private static final float EASE = 1 / 40f;
		private static final Map<String, Loop> ACTIVE = new HashMap<>();

		private final String region;
		private float level;

		private static Identifier loopId(String region) {
			return Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.level_2.loop." + region);
		}

		private Loop(String region, Identifier id) {
			super(SoundEvent.createVariableRangeEvent(id), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.region = region;
			this.looping = true;
			this.delay = 0;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = 0.001f;
		}

		static void tick(Minecraft mc) {
			for (Map.Entry<String, Identifier> e : LOOPS.entrySet()) {
				float target = here.getOrDefault(e.getKey(), 0f);
				Loop loop = ACTIVE.get(e.getKey());
				if (loop != null && loop.isStopped()) {
					ACTIVE.remove(e.getKey());
					loop = null;
				}
				if (loop == null && target > 0.02f) {
					loop = new Loop(e.getKey(), e.getValue());
					ACTIVE.put(e.getKey(), loop);
					mc.getSoundManager().play(loop);
				}
			}
		}

		static void stopAll(Minecraft mc) {
			if (ACTIVE.isEmpty()) return;
			for (Loop l : ACTIVE.values()) mc.getSoundManager().stop(l);
			ACTIVE.clear();
		}

		@Override
		public void tick() {
			float target = here.getOrDefault(region, 0f);
			level += Mth.clamp(target - level, -EASE, EASE);
			volume = Math.max(0.001f, level);
			if (level <= 0 && target <= 0) {
				ACTIVE.remove(region, this);
				stop();
			}
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		/** Tests: the loops playing now and their current level. */
		public static Map<String, Float> playing() {
			Map<String, Float> out = new HashMap<>();
			ACTIVE.forEach((k, v) -> out.put(k, v.level));
			return out;
		}
	}

	// ---------------------------------------------------------------- tests

	public static @Nullable Kind lastKind() {
		return lastKind;
	}

	public static @Nullable Vec3 lastSpot() {
		return lastSpot;
	}

	public static boolean busy(Minecraft mc) {
		return playing != null && mc.getSoundManager().isActive(playing);
	}

	public static void dueNow() {
		countdown = 1;
	}

	public static int floorAt(ClientLevel level, int x, int y, int z) {
		return floor(level, x, y, z);
	}

	public static boolean hiddenFrom(ClientLevel level, Vec3 eye, int x, int f, int z) {
		return hidden(level, eye, x, f, z);
	}

	public static boolean darkColumn(ClientLevel level, int x, int f, int z) {
		return dark(level, x, f, z);
	}

	public static double[] rangeAt(float sanity) {
		return range(sanity);
	}

	/** Tests: the scheduler's timing and picks over {@code ticks} without playing anything (see Level0Ambience). */
	public static List<Map.Entry<Integer, Kind>> simulate(RandomSource r, int ticks, float sanity, boolean dark, Map<Kind, Float> weights) {
		List<Map.Entry<Integer, Kind>> out = new ArrayList<>();
		int t = Level0Ambience.gapTicks(r, sanity);
		while (t < ticks) {
			Kind k = pick(r, weights, sanity, dark);
			out.add(Map.entry(t, k));
			t += k.ticks + Level0Ambience.gapTicks(r, sanity);
		}
		return out;
	}

	public static int lengthTicks(Kind k) {
		return k.ticks;
	}

	public static float thirstMultiplier(int thirst) {
		return thirstPull(thirst);
	}

	public static EnumMap<Kind, Float> baseWeights() {
		EnumMap<Kind, Float> w = new EnumMap<>(Kind.class);
		for (Kind k : Kind.values()) w.put(k, k.baseWeight);
		return w;
	}

	/** Tests: the mix a region plays (base weights times its bias), with no local features. */
	public static EnumMap<Kind, Float> regionWeights(String region) {
		return mixFor(Map.of(region, 1f));
	}
}
