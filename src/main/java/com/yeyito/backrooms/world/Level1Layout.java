package com.yeyito.backrooms.world;

/**
 * Level 1's floor plan, "Habitable Zone": a pure function of the world seed and a column, like {@link Level0Layout}.
 * No Minecraft types in here.
 *
 * <p>The warehouse is cut into square power districts of {@link #DISTRICT} blocks. Each has its own hanging lamps (a
 * lamp every 6 blocks, hung 4 below the ceiling) and its own breaker box on its middle pillar; most districts start
 * dark. Districts are separated either by nothing but a yellow line on the floor, or by a concrete loading-dock wall
 * with roll-up doors (some up, some down; at least one up). 2x2 concrete pillars stand every 12 blocks.
 *
 * <p>Every district has a kind: open floor with pallet stacks, aisles of metal racks, or rows of chain-link storage
 * cages. Districts are grouped in sectors of {@link #SECTOR} x {@link #SECTOR}; each sector has one landing district
 * (always lit, quiet, a small camp of supplies: where people come down from Level 0) and one freight-lift district
 * (dark until powered, the way down), at least three districts apart.
 */
public final class Level1Layout {
	/** The ordinary floor (the landing's, the lift's). Columns can sit lower or higher: {@link #floorY}. */
	public static final int FLOOR_Y = 0;
	/** The ordinary ceiling deck. Open air is FLOOR_Y + 1 .. CEILING_Y - 1 (8 blocks); per column: {@link #ceilingY}. */
	public static final int CEILING_Y = 9;
	/** Lamps hang here under an ordinary ceiling, on chains up to it; per column: {@link #lampY}. */
	public static final int LAMP_Y = 5;
	/** How far under its ceiling a lamp hangs. */
	public static final int LAMP_DROP = CEILING_Y - LAMP_Y;
	/** The dimension's lowest and highest block (dimension_type/level_1.json: min_y -16, height 48). */
	public static final int MIN_Y = -16, MAX_Y = 31;
	/** No floor is lower than this, no ceiling higher: the generator fills solid below / above them. */
	public static final int LOWEST_FLOOR = -10, HIGHEST_CEILING = 24;
	/** Roll-up doorways are 4 high, with the shutter's housing over them. */
	public static final int DOOR_TOP = 4;
	/** Racks are 4 shelves high. */
	public static final int RACK_TOP = 4;
	/** Chain-link cages are 3 high. */
	public static final int CAGE_TOP = 3;

	public static final int DISTRICT = 48;
	public static final int SECTOR = 4;
	private static final int PILLARS = 12;
	private static final int LAMPS = 6;
	/** The lift's 5x5 shaft, centred on this local column of its district. */
	public static final int LIFT_CENTRE = 24;

	public enum Kind { OPEN, RACKS, CAGES }

	/**
	 * Biome-sized areas (jittered {@link #REGION_CELL}-block cells, about 5 x 5 districts). Every landing district sits
	 * in a LOADING pocket, so wherever someone comes down it starts as the plain warehouse.
	 * <ul>
	 * <li>LOADING: the baseline: docks, roll-up doors, pallets, racks, cages.</li>
	 * <li>COLD_STORAGE: frosted concrete, strip curtains, freezer rooms; cold (warmth drains, {@link #warmth}).</li>
	 * <li>DRAINAGE: ankle water over sunk concrete, dripping pipes, floor drains and sumps.</li>
	 * <li>MACHINE_HALL: generators, conveyor runs, catwalks overhead; rich in parts, the most dangerous.</li>
	 * <li>PARKING: low concrete decks, painted bays, ramps between decks.</li>
	 * <li>OFFICES: site offices up on steel mezzanines, stairs, windows over the floor.</li>
	 * </ul>
	 */
	public enum Region { LOADING, COLD_STORAGE, DRAINAGE, MACHINE_HALL, PARKING, OFFICES }
	public enum Floor { CONCRETE, PUDDLE, LINE_X, LINE_Z }
	public enum Edge { OPEN, WALL }
	/** What fills a doorway slot in a dock wall. */
	public enum Door { NONE, UP, DOWN }

	private final long seed;

	public Level1Layout(long seed) {
		this.seed = seed;
	}

	public long seed() { return seed; }

	// ---- heights (per column; the generator, lamps, spawns and props read these, never the constants) ----

	/** The floor block's y at a column: you stand at floorY + 1. */
	public int floorY(int x, int z) {
		return FLOOR_Y;
	}

	/** The ceiling block's y at a column: open air is floorY + 1 .. ceilingY - 1. */
	public int ceilingY(int x, int z) {
		return CEILING_Y;
	}

	/** Where a lamp over this column hangs (its chain runs up to the ceiling). */
	public int lampY(int x, int z) {
		return ceilingY(x, z) - LAMP_DROP;
	}

	// ---- districts ----

	public static int district(int c) { return Math.floorDiv(c, DISTRICT); }
	public static int local(int c) { return Math.floorMod(c, DISTRICT); }
	public static long key(int dx, int dz) { return ((long) dx << 32) ^ (dz & 0xFFFFFFFFL); }
	public static int keyX(long key) { return (int) (key >> 32); }
	public static int keyZ(long key) { return (int) key; }

	public Kind kind(int dx, int dz) {
		if (landing(dx, dz) || lift(dx, dz)) return Kind.OPEN;
		double r = unit(hash(100, dx, dz));
		return r < 0.38 ? Kind.OPEN : r < 0.72 ? Kind.RACKS : Kind.CAGES;
	}

	/** Racks run along x (true) or z in a RACKS district. */
	public boolean racksAlongX(int dx, int dz) {
		return unit(hash(101, dx, dz)) < 0.5;
	}

	/** Lit when the world is made: the landing, and about one district in eight; never a lift's. */
	public boolean litAtStart(int dx, int dz) {
		if (landing(dx, dz)) return true;
		if (lift(dx, dz)) return false;
		return unit(hash(102, dx, dz)) < 0.12;
	}

	/** Fuses the district's breaker box takes: 3 for a lift, 1 or 2 elsewhere. */
	public int fusesNeeded(int dx, int dz) {
		if (lift(dx, dz)) return 3;
		return unit(hash(103, dx, dz)) < 0.6 ? 1 : 2;
	}

	// ---- sectors: landing and lift ----

	/** {landing dx, dz, lift dx, dz} of the sector holding district (dx, dz). */
	public int[] sector(int dx, int dz) {
		int sx = Math.floorDiv(dx, SECTOR), sz = Math.floorDiv(dz, SECTOR);
		long h = hash(110, sx, sz);
		int landing = (int) Long.remainderUnsigned(h, SECTOR * SECTOR);
		int lx = landing % SECTOR, lz = landing / SECTOR;
		int pick = (int) Long.remainderUnsigned(mix(h + 1), 64);
		int[] lift = null;
		for (int tries = 0; lift == null; tries++) {
			int c = (pick + tries * 7) % (SECTOR * SECTOR);
			int fx = c % SECTOR, fz = c / SECTOR;
			if (Math.abs(fx - lx) + Math.abs(fz - lz) >= 3) lift = new int[] {fx, fz};
		}
		return new int[] {sx * SECTOR + lx, sz * SECTOR + lz, sx * SECTOR + lift[0], sz * SECTOR + lift[1]};
	}

	public boolean landing(int dx, int dz) {
		int[] s = sector(dx, dz);
		return s[0] == dx && s[1] == dz;
	}

	public boolean lift(int dx, int dz) {
		int[] s = sector(dx, dz);
		return s[2] == dx && s[3] == dz;
	}

	/** The direction the lift's gate faces: 0 south (+z), 1 west, 2 north, 3 east. */
	public int liftFacing(int dx, int dz) {
		return (int) Long.remainderUnsigned(hash(111, dx, dz), 4);
	}

	/** Where people coming down from above land in the landing district: {x, z, yaw}, facing the camp. */
	public int[] arrival(int dx, int dz) {
		int x0 = dx * DISTRICT, z0 = dz * DISTRICT;
		return new int[] {x0 + 20, z0 + 24, -90};
	}

	/** The camp's supply pallets in a landing district, as local {x, z}: beside the middle pillar, facing the arrival. */
	public static final int[][] CAMP = {{22, 23}, {22, 26}, {23, 27}};

	// ---- columns ----

	/** The pillar grid (2x2 every 12 blocks), except inside a lift's shaft. */
	public boolean pillar(int x, int z) {
		int lx = local(x), lz = local(z);
		if (Math.floorMod(lx, PILLARS) > 1 || Math.floorMod(lz, PILLARS) > 1) return false;
		return !inLift(x, z);
	}

	/** Lamps hang over every 6th column, offset 3, in the open (not over a pillar). */
	public boolean lamp(int x, int z) {
		int lx = local(x), lz = local(z);
		return lx % LAMPS == 3 && lz % LAMPS == 3 && !inLift(x, z);
	}

	/** True where a dock wall (or a closed roll-up door, or the wall above a doorway) fills y from 1 to the ceiling. */
	public boolean dockWall(int x, int z) {
		return edgeAt(x, z) != null && door(x, z) == Door.NONE;
	}

	/** {orient, edge district x, edge district z} when (x, z) lies on a district edge line that is walled. */
	private int[] edgeAt(int x, int z) {
		int lx = local(x), lz = local(z);
		int dx = district(x), dz = district(z);
		if (lx == 0 && edge(0, dx, dz) == Edge.WALL) return new int[] {0, dx, dz};
		if (lz == 0 && edge(1, dx, dz) == Edge.WALL) return new int[] {1, dx, dz};
		return null;
	}

	/** True on a district's walled edge line (wall or doorway). */
	public boolean onWallLine(int x, int z) {
		return edgeAt(x, z) != null;
	}

	/**
	 * The edge on the west (orient 0, line x = dx * DISTRICT) or north (orient 1, z = dz * DISTRICT) side of district
	 * (dx, dz).
	 */
	public Edge edge(int orient, int dx, int dz) {
		return unit(hash(120 + orient, dx, dz)) < 0.55 ? Edge.WALL : Edge.OPEN;
	}

	/** Doorway slots along a walled edge, as local start positions; each is 4 wide, between the pillars. */
	private static final int[] SLOTS = {5, 17, 29, 41};

	/** Up (open), down (closed shutter) or none, for the doorway column at (x, z) on a walled edge. */
	public Door door(int x, int z) {
		int[] e = edgeAt(x, z);
		if (e == null) return Door.NONE;
		int along = e[0] == 0 ? local(z) : local(x);
		for (int i = 0; i < SLOTS.length; i++) {
			if (along >= SLOTS[i] && along < SLOTS[i] + 4) return slot(e[0], e[1], e[2], i);
		}
		return Door.NONE;
	}

	/** Slot {@code i} of an edge: up 35%, down 30%, plain wall otherwise; one slot is always up. */
	public Door slot(int orient, int dx, int dz, int i) {
		int forced = (int) Long.remainderUnsigned(hash(130 + orient, dx, dz), SLOTS.length);
		if (i == forced) return Door.UP;
		double r = unit(hash(140 + orient * 8 + i, dx, dz));
		return r < 0.35 ? Door.UP : r < 0.65 ? Door.DOWN : Door.NONE;
	}

	/** Columns nobody can walk through from floor to door height: pillars and walls (not doorways that are up). */
	public boolean solid(int x, int z) {
		if (pillar(x, z)) return true;
		if (onWallLine(x, z)) return door(x, z) != Door.UP;
		return false;
	}

	public Floor floor(int x, int z) {
		int lx = local(x), lz = local(z);
		if (!onWallLine(x, z) && (lx == 0 || lz == 0)) return lx == 0 ? Floor.LINE_Z : Floor.LINE_X;
		if (noise(150, x, z, 18) > 0.8 && unit(hash(151, x, z)) < 0.35) return Floor.PUDDLE;
		if (unit(hash(152, x, z)) < 1.0 / 160) return Floor.PUDDLE;
		return Floor.CONCRETE;
	}

	// ---- the lift ----

	/** Inside the 5x5 shaft (cage walls included) of a lift district. */
	public boolean inLift(int x, int z) {
		int dx = district(x), dz = district(z);
		if (!lift(dx, dz)) return false;
		int lx = local(x), lz = local(z);
		return Math.abs(lx - LIFT_CENTRE) <= 2 && Math.abs(lz - LIFT_CENTRE) <= 2;
	}

	/** The lift's centre column of district (dx, dz): {x, z}. */
	public static int[] liftCentre(int dx, int dz) {
		return new int[] {dx * DISTRICT + LIFT_CENTRE, dz * DISTRICT + LIFT_CENTRE};
	}

	/** The middle pillar's 2x2 block, where breaker boxes go: {x0, z0}. */
	public static int[] middlePillar(int dx, int dz) {
		return new int[] {dx * DISTRICT + 24, dz * DISTRICT + 24};
	}

	// ---- racks and cages ----

	/** A rack column: two-deep rows 6 apart with cross aisles every 12, and a lane left free along the walls. */
	public boolean rack(int x, int z) {
		int dx = district(x), dz = district(z);
		if (kind(dx, dz) != Kind.RACKS) return false;
		int lx = local(x), lz = local(z);
		int along = racksAlongX(dx, dz) ? lx : lz, across = racksAlongX(dx, dz) ? lz : lx;
		if (along < 8 || along > 40 || across < 4 || across > 43) return false;
		if (Math.abs(lx - 24) <= 3 && Math.abs(lz - 24) <= 3) return false; // room around the breaker pillar
		int m = across % LAMPS;
		if (m != 5 && m != 0) return false;
		int a = along % PILLARS;
		return a < 5 || a > 7;
	}

	/** Where a rack cell's uprights stand: 0 none, 1 low end, 2 high end, 3 both (a post every 3 cells, and at each run's end). */
	public int rackPosts(int x, int z) {
		int dx = district(x), dz = district(z);
		int along = racksAlongX(dx, dz) ? local(x) : local(z);
		int i = (along - 8) % PILLARS;
		return (i % 3 == 0 ? 1 : 0) | (i == 8 ? 2 : 0);
	}

	/** Cage cells (12x12 between pillar lines) that hold a cage, and its fence ring: 7x7 at cell offsets 3..9. */
	public boolean cage(int dx, int dz, int ci, int cj) {
		if (kind(dx, dz) != Kind.CAGES) return false;
		if (ci == 2 && cj == 2) return false; // the middle cell stays clear around the breaker pillar
		return unit(hash(160, dx * 4 + ci, dz * 4 + cj)) < 0.7;
	}

	/** Chain-link at (x, z) (y 1 .. CAGE_TOP), a cage's fence ring minus its 1-wide gate. */
	public boolean cageFence(int x, int z) {
		int dx = district(x), dz = district(z);
		int lx = local(x), lz = local(z);
		int ci = lx / PILLARS, cj = lz / PILLARS, ox = lx % PILLARS, oz = lz % PILLARS;
		if (!cage(dx, dz, ci, cj)) return false;
		if (ox < 3 || ox > 9 || oz < 3 || oz > 9) return false;
		if (ox != 3 && ox != 9 && oz != 3 && oz != 9) return false;
		int side = (int) Long.remainderUnsigned(hash(161, dx * 4 + ci, dz * 4 + cj), 4);
		int[] gate = switch (side) { case 0 -> new int[] {6, 9}; case 1 -> new int[] {3, 6}; case 2 -> new int[] {6, 3}; default -> new int[] {9, 6}; };
		return !(ox == gate[0] && oz == gate[1]);
	}

	/** Inside a cage, the 5x5 floor at cell offsets 4..8. */
	public boolean inCage(int x, int z) {
		int dx = district(x), dz = district(z);
		int lx = local(x), lz = local(z);
		int ci = lx / PILLARS, cj = lz / PILLARS, ox = lx % PILLARS, oz = lz % PILLARS;
		return cage(dx, dz, ci, cj) && ox >= 4 && ox <= 8 && oz >= 4 && oz <= 8;
	}

	// ---- regions ----

	public static final int REGION_CELL = 240;
	/** Border blend width, in blocks: a region's look scales with its weight, 0 on the border to 1 this far in. */
	private static final double REGION_BLEND = 24;
	/** The LOADING pocket round a landing district reaches this far past its edges (full weight inside the district). */
	private static final double POCKET = 32;
	private static final Region[] REGION_ODDS = {
			Region.LOADING, Region.LOADING, Region.COLD_STORAGE, Region.COLD_STORAGE, Region.DRAINAGE, Region.DRAINAGE,
			Region.MACHINE_HALL, Region.MACHINE_HALL, Region.PARKING, Region.PARKING, Region.OFFICES, Region.OFFICES,
	};

	/** The region of a column. */
	public Region region(int x, int z) {
		return regionAt(x, z).region;
	}

	/** How far inside its region a column is: 0 on a border, rising to 1 about {@link #REGION_BLEND} blocks in. */
	public double regionWeight(int x, int z) {
		return regionAt(x, z).weight;
	}

	/** {@link #regionWeight} if the column is in region {@code r}, else 0. */
	public double weight(Region r, int x, int z) {
		RegionAt at = regionAt(x, z);
		return at.region == r ? at.weight : 0;
	}

	/** A district's region: the one at its middle (for whole-district choices: kinds, loot, spawns). */
	public Region districtRegion(int dx, int dz) {
		return region(dx * DISTRICT + DISTRICT / 2, dz * DISTRICT + DISTRICT / 2);
	}

	/** {@link #regionWeight} at a district's middle. */
	public double districtWeight(int dx, int dz) {
		return regionWeight(dx * DISTRICT + DISTRICT / 2, dz * DISTRICT + DISTRICT / 2);
	}

	/**
	 * The air temperature (C) at a column: 14 in the warehouse, down to -4 deep in COLD_STORAGE (sleep/Warmth reads
	 * it through its per-position hook).
	 */
	public float warmth(int x, int z) {
		return (float) (14 - 18 * weight(Region.COLD_STORAGE, x, z));
	}

	// ---- the container yard (sub-biome) ----

	/** True inside the container yard, the epic sub-biome where containers stack in a maze. (Not placed yet.) */
	public boolean containerYard(int x, int z) {
		return false;
	}

	/**
	 * True when every column of district (dx, dz) has the ordinary floor and ceiling (FLOOR_Y, CEILING_Y) and no space
	 * shape (mezzanine, pit, ramp, container yard) cuts into it: landmarks go only in these.
	 */
	public boolean plainDistrict(int dx, int dz) {
		return true;
	}

	private record RegionAt(Region region, double weight) {}

	/** Last few region lookups per thread: every column asks for its region several times. */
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
	 * The nearest of a jittered grid of cell centres (with noise on the border so it isn't a straight line), then the
	 * landing pockets: within {@link #POCKET} of a landing district the cell's region fades out to nothing and LOADING
	 * fades in, so the two meet through plain warehouse at zero weight.
	 */
	private RegionAt computeRegion(int x, int z) {
		double wx = x + (noise(170, x, z, 32) - 0.5) * 48, wz = z + (noise(171, x, z, 32) - 0.5) * 48;
		int gx = Math.floorDiv((int) Math.floor(wx), REGION_CELL), gz = Math.floorDiv((int) Math.floor(wz), REGION_CELL);
		int bx = 0, bz = 0;
		double best = Double.MAX_VALUE, second = Double.MAX_VALUE;
		for (int i = gx - 1; i <= gx + 1; i++) {
			for (int j = gz - 1; j <= gz + 1; j++) {
				double cx = (i + 0.5 + 0.35 * (2 * unit(hash(172, i, j)) - 1)) * REGION_CELL;
				double cz = (j + 0.5 + 0.35 * (2 * unit(hash(173, i, j)) - 1)) * REGION_CELL;
				double d = Math.sqrt((wx - cx) * (wx - cx) + (wz - cz) * (wz - cz));
				if (d < best) { second = best; best = d; bx = i; bz = j; }
				else if (d < second) second = d;
			}
		}
		double depth = (second - best) / 2;
		Region region = REGION_ODDS[(int) (unit(hash(174, bx, bz)) * REGION_ODDS.length)];
		double w = smooth(clamp((depth - 2) / REGION_BLEND));
		double pocket = pocket(x, z);
		if (pocket <= 0) return new RegionAt(region, w);
		if (region == Region.LOADING) return new RegionAt(region, Math.max(w, pocket));
		if (pocket >= 0.5) return new RegionAt(Region.LOADING, smooth(2 * pocket - 1));
		return new RegionAt(region, w * smooth(1 - 2 * pocket));
	}

	/** 1 inside a landing district, falling to 0 {@link #POCKET} blocks out from it. */
	private double pocket(int x, int z) {
		int sx = Math.floorDiv(district(x), SECTOR), sz = Math.floorDiv(district(z), SECTOR);
		double best = 0;
		for (int i = sx - 1; i <= sx + 1; i++) {
			for (int j = sz - 1; j <= sz + 1; j++) {
				int[] s = sector(i * SECTOR, j * SECTOR);
				int x0 = s[0] * DISTRICT, z0 = s[1] * DISTRICT;
				int ox = Math.max(0, Math.max(x0 - x, x - (x0 + DISTRICT - 1)));
				int oz = Math.max(0, Math.max(z0 - z, z - (z0 + DISTRICT - 1)));
				double d = Math.sqrt((double) ox * ox + (double) oz * oz);
				best = Math.max(best, 1 - d / POCKET);
			}
		}
		return best;
	}

	private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

	// ---- randomness ----

	/** A per-position random number in [0, 1) for decoration rolls, independent per salt. */
	public double roll(int salt, int x, int z) {
		return unit(hash(1000 + salt, x, z));
	}

	/** A per-position random long, independent per salt (seeds for loot rolls). */
	public long random(int salt, int x, int z) {
		return hash(5000 + salt, x, z);
	}

	private long hash(int salt, int a, int b) {
		return mix(seed ^ mix(salt * 0x9E3779B97F4A7C15L ^ mix(((long) a << 32) ^ (b & 0xFFFFFFFFL))) ^ 0x1E7E11L);
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	private static double unit(long h) {
		return (h >>> 11) * 0x1.0p-53;
	}

	private double noise(int salt, int x, int z, int cell) {
		int cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
		double fx = smooth((x - cx * cell + 0.5) / cell), fz = smooth((z - cz * cell + 0.5) / cell);
		double a = unit(hash(salt, cx, cz)), b = unit(hash(salt, cx + 1, cz));
		double c = unit(hash(salt, cx, cz + 1)), d = unit(hash(salt, cx + 1, cz + 1));
		return lerp(fz, lerp(fx, a, b), lerp(fx, c, d));
	}

	private static double smooth(double t) { return t * t * (3 - 2 * t); }
	private static double lerp(double t, double a, double b) { return a + (b - a) * t; }
}
