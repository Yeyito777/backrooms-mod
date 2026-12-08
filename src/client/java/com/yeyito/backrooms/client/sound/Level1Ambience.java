package com.yeyito.backrooms.client.sound;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's distant sounds, on top of the warehouse drone (the dimension's ambient loop): now and then, out in the
 * dark 20-48 blocks off, a roll-up shutter rattling or coming down, a forklift reversing, pallets falling, a breaker
 * clunking, chains, water dripping, something moving on the racks, or steps on concrete
 * (assets/backrooms/sounds/ambient/level_1/, made by tools/level1ambience/gen.py with the distance baked in: a long
 * concrete reverb). Client-side only, Ambient category, mono, linear attenuation over 64 blocks (sounds.json).
 *
 * <p>The scheduler is Level 0's ({@link Level0Ambience}): one at a time, 25 s plus an exponential 35 s between them
 * (about one a minute). Low sanity (below half) shortens the gaps to 0.4x, pulls the sounds in to 10-30 blocks and
 * makes the racks and the steps likelier; so does standing in the dark.
 *
 * <p>Spots are open floor columns, preferably out of sight and unlit (the sounds come from the dark); things on the
 * racks come from the top of a rack, drips from a puddle. Regions bias the kinds ({@link #REGION_BIAS}) and three of
 * them have a loop of their own under the drone ({@link Loop}), faded in by how deep into the region the player is.
 */
public final class Level1Ambience {
	/** Each kind: its event, how likely it is anywhere, the height above the floor block it is heard at, and its longest file in ticks. */
	public enum Kind {
		SHUTTER("shutter", 1.0f, 2.5, 123),
		FORKLIFT("forklift", 0.7f, 1.5, 159),
		PALLET("pallet", 0.9f, 1.0, 88),
		BREAKER("breaker", 0.8f, 2.0, 109),
		CHAINS("chains", 0.9f, -1, 139), // up by the lamps: lampY + 1
		DRIP("drip", 0.9f, 0.7, 88),
		RACKS("racks", 0.6f, Level1Layout.RACK_TOP + 0.5, 88),
		STEPS("steps", 0.35f, 1.0, 109);

		public final Identifier id;
		public final SoundEvent event;
		public final float baseWeight;
		final double y;
		final int ticks;

		Kind(String name, float baseWeight, double y, int ticks) {
			this.id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.level_1." + name);
			this.event = SoundEvent.createVariableRangeEvent(id);
			this.baseWeight = baseWeight;
			this.y = y;
			this.ticks = ticks;
		}
	}

	/** How far sounds play at full sanity, and at none. */
	static final double NEAR = 20, FAR = 48, NEAR_BROKEN = 10, FAR_BROKEN = 30;
	/** Block light at or under this counts as dark, for spots and for where the player stands. */
	static final int DARK = 4;
	private static final double WALK = 0.08;

	/**
	 * Per region (Level1Layout.Region's name, lower case): multipliers on the base weights, in Kind order
	 * (shutter, forklift, pallet, breaker, chains, drip, racks, steps). Regions not listed play the base mix.
	 */
	static final Map<String, float[]> REGION_BIAS = Map.of(
			"loading", new float[] {1.6f, 1.6f, 1.4f, 0.8f, 0.8f, 0.6f, 1.0f, 1.0f},
			"cold_storage", new float[] {1.4f, 0.5f, 0.8f, 0.8f, 2.0f, 0.3f, 1.0f, 1.0f},
			"drainage", new float[] {0.6f, 0.4f, 0.6f, 0.6f, 1.2f, 3.0f, 0.8f, 1.0f},
			"machine_hall", new float[] {0.6f, 1.0f, 0.6f, 2.2f, 1.6f, 0.8f, 0.8f, 1.0f},
			"parking", new float[] {1.4f, 1.2f, 0.6f, 0.8f, 0.6f, 1.6f, 0.4f, 1.3f},
			"offices", new float[] {1.0f, 0.6f, 1.0f, 1.0f, 0.8f, 0.8f, 1.6f, 1.4f});

	private static final RandomSource RANDOM = RandomSource.create();
	private static int countdown = -1;
	private static @Nullable SoundInstance playing;
	private static @Nullable Kind lastKind;
	private static @Nullable Vec3 lastSpot;

	/**
	 * Where the player is, for the region bias and the loops: {region name -> weight 0..1}, the region the player
	 * stands in and how deep into it (Level1Layout.regionWeight: 0 on a border, so crossing one fades the loops through
	 * silence). Read off the layout (Level1.layout, once the server has sent the seed) twice a second; empty until then,
	 * which plays the base mix and no loops.
	 */
	private static Map<String, Float> here = Map.of();
	/** Tests: regions set by hand, which the layout doesn't overwrite. */
	private static boolean pinned;

	private Level1Ambience() {}

	/** Tests: pins the regions the player is in (null goes back to reading the layout). */
	public static void setRegions(@Nullable Map<String, Float> regions) {
		pinned = regions != null;
		here = regions == null ? Map.of() : Map.copyOf(regions);
	}

	private static void locate(ClientLevel level, BlockPos at) {
		if (pinned || level.getGameTime() % 10 != 0) return;
		Level1Layout l = Level1.layout(level);
		if (l == null) {
			here = Map.of();
			return;
		}
		Level1Layout.Region r = l.region(at.getX(), at.getZ());
		here = Map.of(r.name().toLowerCase(java.util.Locale.ROOT), (float) l.regionWeight(at.getX(), at.getZ()));
	}

	/** The floor block's y at a column (flat Level 1 before the seed arrives). */
	private static int floor(ClientLevel level, int x, int z) {
		Level1Layout l = Level1.layout(level);
		return l == null ? Level1Layout.FLOOR_Y : l.floorY(x, z);
	}

	/** Where a sound of this kind sits over a column. */
	private static double height(ClientLevel level, Kind kind, int x, int z) {
		if (kind == Kind.CHAINS) {
			Level1Layout l = Level1.layout(level);
			return (l == null ? Level1Layout.LAMP_Y : l.lampY(x, z)) + 1.0;
		}
		return floor(level, x, z) + kind.y;
	}

	public static Map<String, Float> regions() {
		return here;
	}

	// ---------------------------------------------------------------- the scheduler

	/** Every client tick. Counts down only in Level 1, unpaused, with nothing of ours still playing. */
	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || level.dimension() != Level1.LEVEL) {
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
		Kind kind = pick(RANDOM, weights(level, mc.player.blockPosition()), sanity, inDark(level, mc.player.blockPosition()));
		play(mc, kind);
	}

	static float strain(float sanity) {
		return Level0Ambience.strain(sanity);
	}

	static double[] range(float sanity) {
		float s = strain(sanity);
		return new double[] {Mth.lerp(s, NEAR, NEAR_BROKEN), Mth.lerp(s, FAR, FAR_BROKEN)};
	}

	/** A kind by weight; the racks and the steps likelier the lower sanity is, and a little likelier in the dark. */
	static Kind pick(RandomSource r, Map<Kind, Float> weights, float sanity, boolean dark) {
		float s = strain(sanity);
		float d = dark ? 1 : 0;
		EnumMap<Kind, Float> w = new EnumMap<>(weights);
		w.computeIfPresent(Kind.STEPS, (k, v) -> v * (1 + 2.5f * s + 0.5f * d));
		w.computeIfPresent(Kind.RACKS, (k, v) -> v * (1 + 1.5f * s + 0.4f * d));
		float total = 0;
		for (float v : w.values()) total += Math.max(0, v);
		float roll = r.nextFloat() * total;
		for (Map.Entry<Kind, Float> e : w.entrySet()) {
			roll -= Math.max(0, e.getValue());
			if (roll < 0) return e.getKey();
		}
		return Kind.SHUTTER;
	}

	/**
	 * How likely each kind is around {@code at}: the base weights scaled by the regions the player is in (blended by
	 * weight), drips by the puddles in range and the racks by how much racking there is.
	 */
	public static EnumMap<Kind, Float> weights(ClientLevel level, BlockPos at) {
		EnumMap<Kind, Float> w = baseWeights();
		float total = 0;
		float[] mult = new float[Kind.values().length];
		for (Map.Entry<String, Float> e : here.entrySet()) {
			float[] bias = REGION_BIAS.get(e.getKey());
			if (bias == null || e.getValue() <= 0) continue;
			for (int i = 0; i < mult.length; i++) mult[i] += bias[i] * e.getValue();
			total += e.getValue();
		}
		if (total > 0) for (Kind k : Kind.values()) w.put(k, w.get(k) * (mult[k.ordinal()] + Math.max(0, 1 - total)));
		int[] counts = survey(level, at, (int) FAR, null, null);
		float wet = counts[0] / (float) SAMPLES, racked = counts[1] / (float) SAMPLES;
		w.put(Kind.DRIP, w.get(Kind.DRIP) * Math.min(2.5f, 0.5f + 12f * wet));
		w.put(Kind.RACKS, w.get(Kind.RACKS) * Math.min(2.5f, 0.3f + 6f * racked));
		return w;
	}

	// ---------------------------------------------------------------- playing one

	/** Plays one sound of this kind now at a spot around the player (tests call this directly); null when no spot. */
	public static @Nullable SoundInstance play(Minecraft mc, Kind kind) {
		Vec3 spot = spotFor(mc, kind);
		if (spot == null || mc.player == null) return null;
		Vec3 eye = mc.player.getEyePosition();
		float volume = 0.75f + 0.25f * RANDOM.nextFloat();
		float pitch = 0.94f + 0.12f * RANDOM.nextFloat();
		SoundInstance sound = kind == Kind.STEPS || kind == Kind.FORKLIFT
				? new Moving(kind.event, volume, pitch, spot, drift(eye, spot, kind == Kind.STEPS ? WALK : WALK * 1.5))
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
		Vec3 spot = null;
		if (kind == Kind.DRIP || kind == Kind.RACKS) spot = featureSpot(level, mc.player.blockPosition(), eye, kind, range[0], range[1]);
		return spot != null ? spot : spot(level, eye, RANDOM, range[0], range[1], kind);
	}

	/** An open floor column in [min, max] blocks of the eye: out of sight and dark if any try finds one, else the best. */
	static @Nullable Vec3 spot(ClientLevel level, Vec3 eye, RandomSource r, double min, double max, Kind kind) {
		Vec3 best = null;
		int bestScore = -1;
		for (int i = 0; i < 48; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double d = Math.sqrt(Mth.lerp(r.nextDouble(), min * min, max * max));
			int x = Mth.floor(eye.x + Math.cos(a) * d), z = Mth.floor(eye.z + Math.sin(a) * d);
			if (!open(level, x, z)) continue;
			int score = (hidden(level, eye, x, z) ? 2 : 0) + (dark(level, x, z) ? 1 : 0);
			if (score > bestScore) {
				bestScore = score;
				best = new Vec3(x + 0.5, height(level, kind, x, z), z + 0.5);
				if (score == 3) break;
			}
		}
		return best;
	}

	/** No collision at heights 2 and 3 above the floor: open floor, not a wall, pillar, rack or stack. */
	static boolean open(ClientLevel level, int x, int z) {
		BlockPos a = new BlockPos(x, floor(level, x, z) + 2, z);
		if (!level.isLoaded(a)) return false;
		return level.getBlockState(a).getCollisionShape(level, a).isEmpty()
				&& level.getBlockState(a.above()).getCollisionShape(level, a.above()).isEmpty();
	}

	static boolean hidden(ClientLevel level, Vec3 eye, int x, int z) {
		Vec3 to = new Vec3(x + 0.5, floor(level, x, z) + 2.5, z + 0.5);
		return level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
				.getType() != HitResult.Type.MISS;
	}

	static boolean dark(ClientLevel level, int x, int z) {
		return level.getBrightness(LightLayer.BLOCK, new BlockPos(x, floor(level, x, z) + 2, z)) <= DARK;
	}

	static boolean inDark(ClientLevel level, BlockPos at) {
		return level.getBrightness(LightLayer.BLOCK, at.above()) <= DARK;
	}

	private static final int STEP = 3, SAMPLES = (2 * 48 / STEP + 1) * (2 * 48 / STEP + 1);

	/**
	 * Counts puddles and racks on a 3-block grid within {@code radius}: {wet, racked}. Collects them if lists are
	 * given. A rack is a shelf block at the rack's top shelf.
	 */
	private static int[] survey(ClientLevel level, BlockPos at, int radius, @Nullable List<BlockPos> wet, @Nullable List<BlockPos> racks) {
		int nw = 0, nr = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx += STEP) {
			for (int dz = -radius; dz <= radius; dz += STEP) {
				int x = at.getX() + dx, z = at.getZ() + dz, f = floor(level, x, z);
				p.set(x, f, z);
				if (!level.isLoaded(p)) continue;
				if (level.getBlockState(p).is(Level1Blocks.CONCRETE_PUDDLE)) {
					nw++;
					if (wet != null) wet.add(p.immutable());
				}
				p.setY(f + Level1Layout.RACK_TOP);
				BlockState top = level.getBlockState(p);
				if (top.is(Level1Blocks.METAL_SHELF) || top.is(Level1Blocks.STOCKED_SHELF)) {
					nr++;
					if (racks != null) racks.add(p.immutable());
				}
			}
		}
		return new int[] {nw, nr};
	}

	/** Drips from a puddle, things on the racks from a rack's top, out of sight first; null when there is none in range. */
	private static @Nullable Vec3 featureSpot(ClientLevel level, BlockPos at, Vec3 eye, Kind kind, double min, double max) {
		List<BlockPos> found = new ArrayList<>();
		if (kind == Kind.DRIP) survey(level, at, (int) max, found, null);
		else survey(level, at, (int) max, null, found);
		double lo = kind == Kind.DRIP ? Math.min(8, min) : min;
		found.removeIf(p -> {
			double d = Math.hypot(p.getX() + 0.5 - eye.x, p.getZ() + 0.5 - eye.z);
			return d < lo || d > max;
		});
		if (found.isEmpty()) return null;
		List<BlockPos> hiddenOnes = new ArrayList<>(found);
		hiddenOnes.removeIf(p -> !hidden(level, eye, p.getX(), p.getZ()) || !dark(level, p.getX(), p.getZ()));
		List<BlockPos> from = hiddenOnes.isEmpty() ? found : hiddenOnes;
		BlockPos p = from.get(RANDOM.nextInt(from.size()));
		return new Vec3(p.getX() + 0.5, height(level, kind, p.getX(), p.getZ()), p.getZ() + 0.5);
	}

	/** Steps and the forklift move mostly across and away, so they pass by rather than come on. */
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
	 * A region's own loop under the drone: Cold Storage's refrigeration plant, Drainage's running water, Machine
	 * Hall's generators. Non-positional; its volume follows the region's weight where the player stands, easing over
	 * about two seconds, so crossing a border fades one out and the next in. Stops (and is dropped) once silent.
	 */
	public static final class Loop extends AbstractTickableSoundInstance {
		/** Region name -> loop event. */
		public static final Map<String, Identifier> LOOPS = Map.of(
				"cold_storage", Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.level_1.loop.cold_storage"),
				"drainage", Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.level_1.loop.drainage"),
				"machine_hall", Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.level_1.loop.machine_hall"));
		private static final float EASE = 1 / 40f;
		private static final Map<String, Loop> ACTIVE = new HashMap<>();

		private final String region;
		private float level;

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

	public static boolean openColumn(ClientLevel level, int x, int z) {
		return open(level, x, z);
	}

	public static boolean hiddenFrom(ClientLevel level, Vec3 eye, int x, int z) {
		return hidden(level, eye, x, z);
	}

	public static boolean darkColumn(ClientLevel level, int x, int z) {
		return dark(level, x, z);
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

	public static EnumMap<Kind, Float> baseWeights() {
		EnumMap<Kind, Float> w = new EnumMap<>(Kind.class);
		for (Kind k : Kind.values()) w.put(k, k.baseWeight);
		return w;
	}

	/** Tests: the mix a region plays (base weights times its bias), with no local features. */
	public static EnumMap<Kind, Float> regionWeights(String region) {
		EnumMap<Kind, Float> w = baseWeights();
		float[] bias = REGION_BIAS.get(region);
		if (bias != null) for (Kind k : Kind.values()) w.put(k, w.get(k) * bias[k.ordinal()]);
		return w;
	}
}
