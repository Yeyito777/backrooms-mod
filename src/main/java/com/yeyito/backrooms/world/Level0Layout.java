package com.yeyito.backrooms.world;

import java.util.ArrayDeque;

/**
 * Level 0's floor plan: a pure function of the world seed and a column (x, z), so every chunk generates on its own
 * and the same seed always gives the same maze. No Minecraft types in here (tools/level0map renders it to a PNG).
 *
 * <p>Walls stand on an irregular lattice: every 32 blocks of each axis is cut into strips by one of {@link #PARTS},
 * so rooms run from 3-wide corridors to 15-wide halls. Each lattice edge between two corners is a wall segment that
 * is absent, full, has a doorway, or is a stub; how many are present follows a slow "openness" field, which gives
 * cramped mazes in some places and big pillared halls in others. A room never ends up sealed: if all four of its
 * walls came out full, one of them gets a doorway.
 */
public final class Level0Layout {
	/** Carpet. Walls stand on {@code FLOOR_Y + 1 .. CEILING_Y - 1}; the ceiling (tiles and lights) is at CEILING_Y. */
	public static final int FLOOR_Y = 0;
	public static final int CEILING_Y = 5;
	/** The highest any ceiling goes (tall halls); the dimension is 16 high. */
	public static final int MAX_CEILING_Y = 13;

	/** STANDING: soaked carpet under a film of standing water (the wettest parts of flooded regions). */
	public enum Floor { CARPET, PUDDLE, SOAKED, STANDING }
	public enum Ceiling { TILE, LIGHT }

	/**
	 * Large areas, a few hundred blocks across, each with its own character. PLAIN is the default Level 0 (and where
	 * the spawn is); the others bias the shell and props: OFFICE (desks, cubicles), STORAGE (crates, cages), FLOODED
	 * (soaked carpet), DEAD (lights mostly out), OLD (peeling, broken tiles, thin walls).
	 */
	public enum Region { PLAIN, OFFICE, STORAGE, FLOODED, DEAD, OLD }

	/** Region cells: a jittered grid of this many blocks; each column belongs to the nearest cell centre. */
	private static final int REGION_CELL = 192;
	private static final Region[] REGION_ODDS = {
			Region.PLAIN, Region.PLAIN, Region.PLAIN, Region.OFFICE, Region.OFFICE, Region.STORAGE, Region.STORAGE,
			Region.FLOODED, Region.DEAD, Region.OLD, Region.OLD,
	};

	private static final int SPAN = 32;
	private static final int[][] PARTS = {
			{8, 8, 8, 8}, {6, 10, 6, 10}, {10, 6, 10, 6}, {5, 6, 5, 6, 5, 5}, {12, 4, 12, 4}, {4, 12, 4, 12},
			{7, 9, 7, 9}, {16, 16}, {11, 10, 11}, {6, 6, 6, 6, 8}, {8, 4, 8, 4, 8}, {9, 7, 8, 8}, {4, 8, 4, 8, 8},
			{13, 6, 13},
	};
	private static final int LIGHT_GRID = 4;

	static {
		for (int[] p : PARTS) {
			int sum = 0;
			for (int len : p) sum += len;
			if (sum != SPAN) throw new IllegalStateException("partition does not add up to " + SPAN);
		}
	}

	private final long seed;

	public Level0Layout(long seed) {
		this.seed = seed;
	}

	public long seed() { return seed; }

	// ---- columns ----

	/** True where a wall (or pillar) fills the column from floor to ceiling. */
	public boolean wall(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		int lx = x - xs.start, lz = z - zs.start;
		if (lx == 0 && lz == 0) return corner(x, z);
		if (lx == 0) return segment(0, x, zs).wallAt(lz);
		if (lz == 0) return segment(1, z, xs).wallAt(lx);
		return roomPillar(xs, zs, lx, lz);
	}

	/**
	 * The carpet at a column. Flooded regions lift the wetness field and lower the bar for soaked carpet until nearly
	 * all the floor is wet, with standing water over about half of it and puddles in what is left.
	 */
	public Floor floor(int x, int z) {
		double f = weight(Region.FLOODED, x, z);
		double wet = noise(50, x, z, 20) * (1 - 0.6 * f) + 0.6 * f;   // flooded: the field is lifted, so no dry stretches
		double soaked = 0.83 - 0.2 * f;
		if (f > 0.4 && wet > 0.82 + 0.25 * (1 - f)) return Floor.STANDING;
		if (wet > soaked) return Floor.SOAKED;
		double r = unit(hash(51, x, z));
		if (wet > soaked - 0.06) return r < 0.15 + 0.25 * f ? Floor.PUDDLE : Floor.CARPET;
		return r < 1.0 / 110 + 0.09 * f ? Floor.PUDDLE : Floor.CARPET;
	}

	/** Dead regions keep a lone light burning here and there among the dark ones. */
	public Ceiling ceiling(int x, int z) {
		if (Math.floorMod(x, LIGHT_GRID) != 1 || Math.floorMod(z, LIGHT_GRID) != 1) return Ceiling.TILE;
		if (unit(hash(41, x, z)) < 0.05 || wall(x, z)) return Ceiling.TILE;
		if (dark(x, z)) return loneLight(x, z) ? Ceiling.LIGHT : Ceiling.TILE;
		return Ceiling.LIGHT;
	}

	/** A light left working deep in a dead region, where everything around it is out. */
	public boolean loneLight(int x, int z) {
		return unit(hash(42, x, z)) < 0.035 * weight(Region.DEAD, x, z);
	}

	/** Patches where the lights are out; in dead regions, nearly everywhere. */
	public boolean dark(int x, int z) {
		return noise(40, x, z, 36) > 0.8 - 0.66 * weight(Region.DEAD, x, z);
	}

	// ---- heights ----

	/** The floor block's y at a column (carpet here; open space starts one above). */
	public int floorY(int x, int z) {
		return FLOOR_Y;
	}

	/** The ceiling block's y at a column (tiles and lights); for a wall column, the top of the wall. */
	public int ceilingY(int x, int z) {
		return CEILING_Y;
	}

	// ---- regions ----

	/**
	 * The region of a column: the nearest of a jittered grid of cell centres, with a little noise on the border so it
	 * isn't a straight line. The spawn's cell is always PLAIN and one of its neighbours is always OLD (so a thin wall,
	 * Level 0's exit, is near a newcomer).
	 */
	public Region region(int x, int z) {
		return regionAt(x, z).region;
	}

	/**
	 * How far inside its region a column is: 0 on the border, rising to 1 about {@link #REGION_BLEND} blocks in. A
	 * region's biases scale with it, so two regions meet through a stretch of ordinary Level 0 rather than at a line.
	 */
	public double regionWeight(int x, int z) {
		return regionAt(x, z).weight;
	}

	/** {@link #regionWeight} if the column is in region {@code r}, else 0. */
	public double weight(Region r, int x, int z) {
		RegionAt at = regionAt(x, z);
		return at.region == r ? at.weight : 0;
	}

	/** The region of the room holding (x, z) (lattice columns take the room on their high side), and its weight there. */
	public Region roomRegion(int x, int z, double[] weightOut) {
		int[] r = room(x, z);
		if (r == null) r = room(x + 1, z + 1);
		RegionAt at = r == null ? regionAt(x, z) : regionAt(r[0] + r[1] / 2, r[2] + r[3] / 2);
		weightOut[0] = at.weight;
		return at.region;
	}

	/** Border blend width, in blocks. */
	private static final double REGION_BLEND = 16;

	private record RegionAt(Region region, double weight) {}

	/** Last few region lookups per thread: every column asks for its region several times (floor, dark, decay...). */
	private final ThreadLocal<long[]> regionKeys = ThreadLocal.withInitial(() -> {
		long[] k = new long[64];
		java.util.Arrays.fill(k, Long.MIN_VALUE);
		return k;
	});
	private final ThreadLocal<RegionAt[]> regionVals = ThreadLocal.withInitial(() -> new RegionAt[64]);

	private RegionAt regionAt(int x, int z) {
		long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
		int slot = (int) (mix(key) & 63);
		long[] keys = regionKeys.get();
		RegionAt[] vals = regionVals.get();
		if (keys[slot] == key) return vals[slot];
		RegionAt at = computeRegion(x, z);
		keys[slot] = key;
		vals[slot] = at;
		return at;
	}

	/**
	 * The grid is shifted half a cell so the spawn sits in the middle of cell (0, 0), whose centre is held near the
	 * origin: the spawn is always well inside its plain region.
	 */
	private RegionAt computeRegion(int x, int z) {
		double wx = x + REGION_CELL / 2.0 + (noise(70, x, z, 24) - 0.5) * 40, wz = z + REGION_CELL / 2.0 + (noise(71, x, z, 24) - 0.5) * 40;
		int gx = Math.floorDiv((int) Math.floor(wx), REGION_CELL), gz = Math.floorDiv((int) Math.floor(wz), REGION_CELL);
		int bx = 0, bz = 0;
		double best = Double.MAX_VALUE, second = Double.MAX_VALUE;
		for (int i = gx - 1; i <= gx + 1; i++) {
			for (int j = gz - 1; j <= gz + 1; j++) {
				double jitter = (i == 0 && j == 0) || isOldNeighbour(i, j) ? 0.1 : 0.35;
				double cx = (i + 0.5 + jitter * (2 * unit(hash(72, i, j)) - 1)) * REGION_CELL;
				double cz = (j + 0.5 + jitter * (2 * unit(hash(73, i, j)) - 1)) * REGION_CELL;
				double d = Math.sqrt((wx - cx) * (wx - cx) + (wz - cz) * (wz - cz));
				if (d < best) { second = best; best = d; bx = i; bz = j; }
				else if (d < second) second = d;
			}
		}
		double depth = (second - best) / 2;   // about the distance to the border with the nearest other cell
		double w = clamp((depth - 2) / REGION_BLEND);
		return new RegionAt(regionOfCell(bx, bz), smooth(w));
	}

	/** The region of a room, taken at its centre so a room is all one region; for a lattice column, its own region. */
	public Region roomRegion(int x, int z) {
		int[] r = room(x, z);
		return r == null ? region(x, z) : region(r[0] + r[1] / 2, r[2] + r[3] / 2);
	}

	private Region regionOfCell(int i, int j) {
		int si = 0, sj = 0;   // the spawn's cell (the grid is shifted so the origin is its middle)
		if (i == si && j == sj) return Region.PLAIN;
		if (isOldNeighbour(i, j)) return Region.OLD;
		return REGION_ODDS[(int) (unit(hash(75, i, j)) * REGION_ODDS.length)];
	}

	/**
	 * The spawn cell's old neighbour: one of the four beside it (not a diagonal), its centre held near the middle of
	 * its cell like the spawn's, so the border between them is about 96 blocks out and the nearest thin wall a little
	 * past it.
	 */
	private boolean isOldNeighbour(int i, int j) {
		int[][] side = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
		int[] o = side[(int) (unit(hash(74, 0, 0)) * 4)];
		return i == o[0] && j == o[1];
	}

	/** The room whose interior holds (x, z): {xStart, xLength, zStart, zLength} (walls on the lattice lines at the starts and ends), or null on a lattice line. */
	public int[] room(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		if (x == xs.start || z == zs.start) return null;
		return new int[] {xs.start, xs.length, zs.start, zs.length};
	}

	/**
	 * The doorway through (x, z): {orient, first, width} where orient 0 means the wall runs along z (the doorway is
	 * crossed along x), first is the doorway's lowest coordinate along the wall and width its size; null if (x, z) is
	 * not inside a doorway cut into a wall segment with wall on both sides.
	 */
	public int[] doorway(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		int lx = x - xs.start, lz = z - zs.start;
		if ((lx == 0) == (lz == 0)) return null;
		int orient = lx == 0 ? 0 : 1;
		Span along = orient == 0 ? zs : xs;
		int line = orient == 0 ? x : z;
		Segment seg = segment(orient, line, along);
		if (seg.kind != DOOR) return null;
		int pos = orient == 0 ? lz : lx;
		if (pos < seg.a || pos > seg.b) return null;
		int first = along.start + seg.a, last = along.start + seg.b;
		boolean closedLow = orient == 0 ? wall(x, first - 1) : wall(first - 1, z);
		boolean closedHigh = orient == 0 ? wall(x, last + 1) : wall(last + 1, z);
		return closedLow && closedHigh ? new int[] {orient, first, seg.b - seg.a + 1} : null;
	}

	/**
	 * Slow field for wall decay: peeling wallpaper and broken ceiling tiles bunch up where it is high, and thin walls
	 * (Level 0's way out) only stand where it is over 0.8. Old regions lift it: their floor is 0.5, so they are worn
	 * throughout and hold most thin walls.
	 */
	public double decay(int x, int z) {
		double o = weight(Region.OLD, x, z);
		return noise(60, x, z, 44) * (1 - 0.5 * o) + 0.5 * o;
	}

	/** A per-position random number in [0, 1) for decoration rolls, independent per salt. */
	public double roll(int salt, int x, int z) {
		return unit(hash(1000 + salt, x, z));
	}

	/** A per-position random long, independent per salt (seeds for loot rolls). */
	public long random(int salt, int x, int z) {
		return hash(5000 + salt, x, z);
	}

	// ---- spawn ----

	/** An open, lit spot near the origin with plenty of maze reachable from it: {x, z}. */
	public int[] findSpawn() {
		return findSpawn((x, z) -> true);
	}

	/** Like {@link #findSpawn()}, also requiring {@code clear} on the spot and its 8 neighbours. */
	public int[] findSpawn(java.util.function.BiPredicate<Integer, Integer> clear) {
		int x = 0, z = 0, dx = 0, dz = -1;
		for (int i = 0; i < 129 * 129; i++) {
			if (goodSpawn(x, z) && clearAround(clear, x, z)) return new int[] {x, z};
			if (x == z || (x < 0 && x == -z) || (x > 0 && x == 1 - z)) {
				int t = dx;
				dx = -dz;
				dz = t;
			}
			x += dx;
			z += dz;
		}
		return new int[] {0, 0};
	}

	private static boolean clearAround(java.util.function.BiPredicate<Integer, Integer> clear, int x, int z) {
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) if (!clear.test(x + ox, z + oz)) return false;
		return true;
	}

	private boolean goodSpawn(int x, int z) {
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) if (wall(x + ox, z + oz)) return false;
		if (dark(x, z) || floor(x, z) != Floor.CARPET || region(x, z) != Region.PLAIN) return false;
		return reachable(x, z, 24) >= 600;
	}

	/** Open columns reachable from (x, z) without leaving the square of the given radius around it. */
	int reachable(int x0, int z0, int radius) {
		int size = radius * 2 + 1;
		boolean[] seen = new boolean[size * size];
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[] {x0, z0});
		seen[radius * size + radius] = true;
		int count = 0;
		int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		while (!queue.isEmpty()) {
			int[] p = queue.poll();
			count++;
			for (int[] s : steps) {
				int nx = p[0] + s[0], nz = p[1] + s[1];
				int ix = nx - x0 + radius, iz = nz - z0 + radius;
				if (ix < 0 || iz < 0 || ix >= size || iz >= size || seen[iz * size + ix]) continue;
				seen[iz * size + ix] = true;
				if (!wall(nx, nz)) queue.add(new int[] {nx, nz});
			}
		}
		return count;
	}

	// ---- lattice ----

	private record Span(int start, int length) {}

	/** The strip of the lattice that contains coordinate c on axis 0 (x) or 1 (z). */
	private Span span(int axis, int c) {
		int s = Math.floorDiv(c, SPAN);
		int off = c - s * SPAN;
		int[] parts = PARTS[(int) Long.remainderUnsigned(hash(10 + axis, s, 0), PARTS.length)];
		int start = 0;
		for (int len : parts) {
			if (off < start + len) return new Span(s * SPAN + start, len);
			start += len;
		}
		throw new IllegalStateException();
	}

	/** How open the maze is around (x, z): 0 = cramped rooms, 1 = open halls. */
	private double openness(int x, int z) {
		return clamp((noise(1, x, z, 56) - 0.38) / 0.4);
	}

	private boolean corner(int x, int z) {
		Span zBefore = span(1, z - 1), zAfter = span(1, z), xBefore = span(0, x - 1), xAfter = span(0, x);
		if (segment(0, x, zBefore).wallAt(zBefore.length - 1) || segment(0, x, zAfter).wallAt(1)
				|| segment(1, z, xBefore).wallAt(xBefore.length - 1) || segment(1, z, xAfter).wallAt(1)) return true;
		return unit(hash(31, x, z)) < 0.12 + 0.4 * openness(x, z);
	}

	private boolean roomPillar(Span xs, Span zs, int lx, int lz) {
		if (xs.length < 10 || zs.length < 10) return false;
		if (unit(hash(30, xs.start, zs.start)) >= 0.6) return false;
		return pillarAt(xs.length, lx) && pillarAt(zs.length, lz);
	}

	private static boolean pillarAt(int len, int l) {
		if (len >= 14) return l == len / 3 || l == len - len / 3;
		return l == len / 2;
	}

	// ---- wall segments ----

	private static final int ABSENT = 0, FULL = 1, DOOR = 2, STUB = 3;

	/** A lattice edge; positions 1..length-1 run between its two corners. DOOR: gap at [a, b]; STUB: wall at [a, b]. */
	private record Segment(int kind, int a, int b) {
		static final Segment NONE = new Segment(ABSENT, 0, 0);

		boolean wallAt(int pos) {
			return switch (kind) {
				case FULL -> true;
				case DOOR -> pos < a || pos > b;
				case STUB -> pos >= a && pos <= b;
				default -> false;
			};
		}
	}

	/**
	 * The segment on lattice line {@code line} of orientation {@code orient} (0: the line is x = line and runs along
	 * z; 1: z = line, along x), over the strip {@code along}.
	 */
	private Segment segment(int orient, int line, Span along) {
		Segment base = baseSegment(orient, line, along);
		if (base.kind != FULL) return base;
		int perp = orient == 0 ? 0 : 1;
		Span before = span(perp, line - 1), after = span(perp, line);
		if (opens(orient, before, along, 1) || opens(orient, after, along, 0)) {
			int w = Math.min(2, along.length - 2);
			int a = Math.max(1, (along.length - w) / 2);
			return new Segment(DOOR, a, a + w - 1);
		}
		return base;
	}

	/**
	 * Whether the room spanning {@code across} x {@code along} (across is on the segment's perpendicular axis) picks its
	 * {@code side} wall on this orientation (0 = low side, 1 = high side) to cut a doorway, because all four of its
	 * walls came out full.
	 */
	private boolean opens(int orient, Span across, Span along, int side) {
		Span xs = orient == 0 ? across : along, zs = orient == 0 ? along : across;
		Segment[] walls = {
				baseSegment(0, xs.start, zs), baseSegment(0, xs.start + xs.length, zs),
				baseSegment(1, zs.start, xs), baseSegment(1, zs.start + zs.length, xs),
		};
		for (Segment w : walls) if (w.kind != FULL) return false;
		int pick = (int) Long.remainderUnsigned(hash(32, xs.start, zs.start), 4);
		return pick == orient * 2 + side;
	}

	private Segment baseSegment(int orient, int line, Span along) {
		long h = hash(20 + orient, line, along.start);
		int mid = along.start + along.length / 2;
		double open = orient == 0 ? openness(line, mid) : openness(mid, line);
		if (unit(h) >= 0.93 - 0.7 * open) return Segment.NONE;
		int len = along.length;
		double kind = unit(mix(h + 1));
		if (kind < 0.3) return new Segment(FULL, 0, 0);
		if (kind < 0.85 || len < 4) {
			int w = 1 + (int) (unit(mix(h + 2)) * Math.min(3, len - 2));
			int a = 1 + (int) (unit(mix(h + 3)) * (len - w));
			return new Segment(DOOR, a, a + w - 1);
		}
		int k = 1 + (int) (unit(mix(h + 4)) * (len - 2));
		return unit(mix(h + 5)) < 0.5 ? new Segment(STUB, 1, k) : new Segment(STUB, len - k, len - 1);
	}

	// ---- randomness ----

	private long hash(int salt, int a, int b) {
		return mix(seed ^ mix(salt * 0x9E3779B97F4A7C15L ^ mix(((long) a << 32) ^ (b & 0xFFFFFFFFL))));
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	private static double unit(long h) {
		return (h >>> 11) * 0x1.0p-53;
	}

	/** Smooth value noise in [0, 1] on a lattice of {@code cell} blocks. */
	private double noise(int salt, int x, int z, int cell) {
		int cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
		double fx = smooth((x - cx * cell + 0.5) / cell), fz = smooth((z - cz * cell + 0.5) / cell);
		double a = unit(hash(salt, cx, cz)), b = unit(hash(salt, cx + 1, cz));
		double c = unit(hash(salt, cx, cz + 1)), d = unit(hash(salt, cx + 1, cz + 1));
		return lerp(fz, lerp(fx, a, b), lerp(fx, c, d));
	}

	private static double smooth(double t) { return t * t * (3 - 2 * t); }
	private static double lerp(double t, double a, double b) { return a + (b - a) * t; }
	private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
}
