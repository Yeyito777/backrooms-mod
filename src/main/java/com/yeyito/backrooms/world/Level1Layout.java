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
	public enum Floor { CONCRETE, PUDDLE, LINE_X, LINE_Z, FROST, BAY_X, BAY_Z }
	public enum Edge { OPEN, WALL, CORRIDOR }
	/** What fills a doorway slot in a dock wall. */
	public enum Door { NONE, UP, DOWN }

	private final long seed;

	public Level1Layout(long seed) {
		this.seed = seed;
	}

	public long seed() { return seed; }

	// ---- heights (per column; the generator, lamps, spawns and props read these, never the constants) ----

	/** A high bay's, a catwalk hall's and the container yard's ceiling. */
	public static final int HIGH_CEILING = 17;
	/** Over a mezzanine district. */
	public static final int MEZZANINE_CEILING = 13;
	/** A parking deck's or service corridor's headroom: 4 blocks of air. */
	public static final int LOW = 5;
	/** A sunk dock's well and a parking deck's lower deck. */
	public static final int WELL_Y = -3, LOWER_DECK_Y = -4, CHANNEL_Y = -4, WET_Y = -1;
	/** Catwalk decks (y) in a catwalk hall, mezzanine decks in an offices district. */
	public static final int CATWALK_Y = 8, MEZZANINE_Y = 5;

	/** The floor block's y at a column: you stand at floorY + 1 (a ramp's stair block is its floor). */
	public int floorY(int x, int z) {
		if (corridor(x, z)) return FLOOR_Y;
		District d = info(district(x), district(z));
		int lx = local(x), lz = local(z);
		switch (d.shape) {
			case SUNK_DOCK -> {
				int a = across(d, lx, lz), b = along(d, lx, lz);
				if (a >= 1 && a <= 10 && b >= 6 && b <= 41) return WELL_Y;
				if (dockRamp(a, b)) return FLOOR_Y + 1 - (b - 2);
			}
			case DECK -> {
				int a = across(d, lx, lz), b = along(d, lx, lz);
				if (a >= 28 && a <= 41 && b >= 4 && b <= 43) return LOWER_DECK_Y;
				if (deckRamp(a, b)) return FLOOR_Y + 1 - (a - 23);
			}
			case WET -> {
				if (channel(d, lx, lz)) return CHANNEL_Y;
			}
			default -> {}
		}
		return wet(x, z) ? WET_Y : FLOOR_Y;
	}

	/** The ceiling block's y at a column: open air is floorY + 1 .. ceilingY - 1. */
	public int ceilingY(int x, int z) {
		if (corridor(x, z)) return FLOOR_Y + LOW;
		District d = info(district(x), district(z));
		return switch (d.shape) {
			case HIGH_BAY, CATWALKS, YARD -> HIGH_CEILING;
			case MEZZANINE -> MEZZANINE_CEILING;
			case DECK -> floorY(x, z) + LOW;
			default -> CEILING_Y;
		};
	}

	/** Where a lamp over this column hangs (its chain runs up to the ceiling): right under a low ceiling, at y 7 in a tall hall. */
	public int lampY(int x, int z) {
		int c = ceilingY(x, z), f = floorY(x, z);
		if (c - f <= 6) return c - 1;
		if (c > CEILING_Y) return 7;
		return c - LAMP_DROP;
	}

	/**
	 * Ramp stairs: the facing (0 south, 1 west, 2 north, 3 east) a ramp's stair block climbs toward, or -1 when the
	 * column's floor is not a stair. Ramps lead down into a sunk dock's well and a parking deck's lower deck.
	 */
	public int stairs(int x, int z) {
		if (corridor(x, z)) return -1;
		District d = info(district(x), district(z));
		int lx = local(x), lz = local(z);
		int a = across(d, lx, lz), b = along(d, lx, lz);
		if (d.shape == Shape.SUNK_DOCK && dockRamp(a, b)) return dir(d, false, false);
		if (d.shape == Shape.DECK && deckRamp(a, b)) return dir(d, true, false);
		return -1;
	}

	/** The top water block's y over a column (it fills floorY + 1 .. waterY), or Integer.MIN_VALUE for a dry column. */
	public int waterY(int x, int z) {
		if (corridor(x, z)) return Integer.MIN_VALUE;
		District d = info(district(x), district(z));
		if (d.shape == Shape.WET && channel(d, local(x), local(z))) return FLOOR_Y;
		return wet(x, z) ? FLOOR_Y : Integer.MIN_VALUE;
	}

	/**
	 * Ankle water: in Drainage, a column sunk one block with water to the old floor's level, in patches that cover more
	 * of the floor deeper in. Never on district edges, walls, pillars or in districts with wells and decks.
	 */
	public boolean wet(int x, int z) {
		double w = weight(Region.DRAINAGE, x, z);
		if (w <= 0) return false;
		int lx = local(x), lz = local(z);
		if (lx < 2 || lz < 2 || lx > 45 || lz > 45) return false;
		District d = info(district(x), district(z));
		if (d.special || !(d.shape == Shape.FLAT || d.shape == Shape.WET)) return false;
		if (pillar(x, z) || corridorWall(x, z) || (Math.abs(lx - 24) <= 3 && Math.abs(lz - 24) <= 3)) return false;
		return noise(180, x, z, 12) < 0.1 + 0.5 * w;
	}

	// ---- district shapes ----

	/**
	 * How a district's space is shaped (its region picks it). FLAT is the plain floor; HIGH_BAY a 16-high hall;
	 * CATWALKS a high bay with steel catwalks overhead; MEZZANINE a steel deck along one side with site offices on it;
	 * SUNK_DOCK a well three deep along a dock wall, with a ramp down; DECK a parking deck, 4 high, with a lower deck
	 * down two ramps; WET a Drainage district with a deep channel across it; YARD the container yard; AISLES long
	 * racked aisles with one gap per row.
	 */
	public enum Shape { FLAT, HIGH_BAY, CATWALKS, MEZZANINE, SUNK_DOCK, DECK, WET, YARD, AISLES }

	/** A district's region, shape and orientation, worked out once per district. */
	private record District(Region region, double weight, Shape shape, Kind kind, int side, boolean flip, boolean special) {}

	public Shape shape(int dx, int dz) {
		return info(dx, dz).shape;
	}

	/** The side (0 west, 1 north, 2 east, 3 south) a district's shape is laid against: a sunk dock's wall, a mezzanine's back. */
	public int shapeSide(int dx, int dz) {
		return info(dx, dz).side;
	}

	private final ThreadLocal<long[]> districtKeys = ThreadLocal.withInitial(() -> {
		long[] k = new long[64];
		java.util.Arrays.fill(k, Long.MIN_VALUE);
		return k;
	});
	private final ThreadLocal<District[]> districtVals = ThreadLocal.withInitial(() -> new District[64]);

	private District info(int dx, int dz) {
		long key = key(dx, dz);
		int slot = (int) (mix(key) & 63);
		long[] keys = districtKeys.get();
		District[] vals = districtVals.get();
		if (keys[slot] == key) return vals[slot];
		District d = computeDistrict(dx, dz);
		keys[slot] = key;
		vals[slot] = d;
		return d;
	}

	private District computeDistrict(int dx, int dz) {
		int cx = dx * DISTRICT + DISTRICT / 2, cz = dz * DISTRICT + DISTRICT / 2;
		Region region = region(cx, cz);
		double w = regionWeight(cx, cz);
		boolean special = landing(dx, dz) || lift(dx, dz);
		double kr = unit(hash(100, dx, dz));
		Kind kind = kr < 0.38 ? Kind.OPEN : kr < 0.72 ? Kind.RACKS : Kind.CAGES;
		int side = (int) Long.remainderUnsigned(hash(104, dx, dz), 4);
		boolean flip = unit(hash(105, dx, dz)) < 0.5;
		if (special) return new District(region, w, Shape.FLAT, Kind.OPEN, side, flip, true);
		if (yardDistrict(dx, dz)) return new District(region, w, Shape.YARD, Kind.OPEN, side, flip, false);
		double r = unit(hash(106, dx, dz));
		Shape shape = Shape.FLAT;
		if (w >= 0.3) {
			shape = switch (region) {
				case LOADING -> r < 0.25 ? Shape.SUNK_DOCK : r < 0.42 ? Shape.HIGH_BAY : r < 0.57 ? Shape.AISLES : Shape.FLAT;
				case COLD_STORAGE -> r < 0.35 ? Shape.AISLES : r < 0.5 ? Shape.SUNK_DOCK : r < 0.6 ? Shape.HIGH_BAY : Shape.FLAT;
				case DRAINAGE -> r < 0.8 ? Shape.WET : Shape.FLAT;
				case MACHINE_HALL -> r < 0.6 ? Shape.CATWALKS : r < 0.88 ? Shape.HIGH_BAY : Shape.FLAT;
				case PARKING -> r < 0.85 ? Shape.DECK : Shape.FLAT;
				case OFFICES -> r < 0.7 ? Shape.MEZZANINE : r < 0.85 ? Shape.HIGH_BAY : Shape.FLAT;
			};
		}
		if (shape == Shape.SUNK_DOCK) {
			// against one of its walled edges; none walled: plain floor
			int found = -1;
			for (int i = 0; i < 4 && found < 0; i++) {
				int s2 = (side + i) % 4;
				if (sideEdge(dx, dz, s2) == Edge.WALL) found = s2;
			}
			if (found < 0) shape = Shape.FLAT;
			else side = found;
		}
		if (shape == Shape.AISLES) kind = Kind.RACKS;
		else if (shape == Shape.MEZZANINE || shape == Shape.DECK || shape == Shape.SUNK_DOCK) kind = Kind.OPEN;
		else if (shape == Shape.WET && kind == Kind.CAGES) kind = Kind.OPEN;
		return new District(region, w, shape, kind, side, flip, false);
	}

	/** The edge on side s (0 west, 1 north, 2 east, 3 south) of district (dx, dz). */
	public Edge sideEdge(int dx, int dz, int s) {
		return switch (s) {
			case 0 -> edge(0, dx, dz);
			case 1 -> edge(1, dx, dz);
			case 2 -> edge(0, dx + 1, dz);
			default -> edge(1, dx, dz + 1);
		};
	}

	/** Distance in from the shape's side: 0 on that side's edge line (side 0/1) or the column beside it (2/3 count from 48). */
	private static int across(District d, int lx, int lz) {
		return switch (d.side) {
			case 0 -> lx;
			case 1 -> lz;
			case 2 -> DISTRICT - lx;
			default -> DISTRICT - lz;
		};
	}

	/** Position along the shape's side, 0..47, mirrored when the district is flipped. */
	private static int along(District d, int lx, int lz) {
		int b = d.side % 2 == 0 ? lz : lx;
		return d.flip ? DISTRICT - 1 - b : b;
	}

	/**
	 * The facing a stair climbs toward: toward the side's edge (across shrinking) when {@code acrossUp}, else toward
	 * along shrinking; {@code reverse} turns it round.
	 */
	private static int dir(District d, boolean acrossUp, boolean reverse) {
		int f;
		if (acrossUp) f = switch (d.side) { case 0 -> 1; case 1 -> 2; case 2 -> 3; default -> 0; };
		else {
			boolean neg = !d.flip;   // along shrinking = toward local 0 unless flipped
			f = d.side % 2 == 0 ? (neg ? 2 : 0) : (neg ? 1 : 3);
		}
		return reverse ? (f + 2) % 4 : f;
	}

	/** A sunk dock's ramp: 4 wide, three stairs down along the well's side into its near end. */
	private static boolean dockRamp(int a, int b) {
		return a >= 4 && a <= 7 && b >= 3 && b <= 5;
	}

	/** The four columns of well floor at the foot of a dock ramp. */
	boolean dockLanding(int x, int z) {
		District d = info(district(x), district(z));
		int lx = local(x), lz = local(z);
		return d.shape == Shape.SUNK_DOCK && along(d, lx, lz) == 6 && dockRamp(across(d, lx, lz), 5);
	}

	/** A parking deck's two ramps: 4 wide, four stairs down from the upper deck to the lower one. */
	private static boolean deckRamp(int a, int b) {
		return a >= 24 && a <= 27 && ((b >= 5 && b <= 8) || (b >= 40 && b <= 43));
	}

	/** A Drainage district's channel: 2 wide, 4 deep, across the district, water to the floor's level. */
	private static boolean channel(District d, int lx, int lz) {
		int a = across(d, lx, lz), b = along(d, lx, lz);
		return (a == 30 || a == 31) && b >= 4 && b <= 43;
	}

	/** A grate bridge over a channel (every 12 blocks, 2 wide). */
	public boolean channelBridge(int x, int z) {
		District d = info(district(x), district(z));
		if (d.shape != Shape.WET || !channel(d, local(x), local(z))) return false;
		int b = along(d, local(x), local(z));
		return b % 12 == 6 || b % 12 == 7;
	}

	/** True on a sunk dock's well edge or a channel's banks where a guard rail stands (not at a ramp). */
	public boolean wellRail(int x, int z) {
		District d = info(district(x), district(z));
		int lx = local(x), lz = local(z);
		if (d.shape != Shape.SUNK_DOCK) return false;
		int a = across(d, lx, lz), b = along(d, lx, lz);
		if (a == 11 && b >= 5 && b <= 42) return !pillar(x, z);
		if ((b == 5 || b == 42) && a >= 1 && a <= 10) return !(b == 5 && a >= 4 && a <= 7) && !pillar(x, z);
		return false;
	}

	// ---- catwalks and mezzanines (things above the floor) ----

	/**
	 * What is at a catwalk column in a catwalk hall: 0 nothing, 1 deck, 2 deck with a rail on it (running along
	 * {@link #catwalkAxis}), 3 a stair up to the deck (its height over the floor from {@link #catwalkStair}).
	 */
	public int catwalk(int x, int z) {
		District d = info(district(x), district(z));
		if (d.shape != Shape.CATWALKS) return 0;
		int lx = local(x), lz = local(z);
		int a = across(d, lx, lz), b = along(d, lx, lz);
		for (int c : new int[] {5, 29}) {
			if (a >= c && a <= c + 3 && b >= 11 && b <= 43) {
				boolean rail = a == c || a == c + 3;
				if (rail && b >= 18 && b <= 19 && ((c == 5 && a == 8) || (c == 29 && a == 29))) rail = false;   // the cross walk joins
				return rail ? 2 : 1;
			}
		}
		if (b >= 17 && b <= 20 && a >= 9 && a <= 28) return b == 17 || b == 20 ? 2 : 1;
		if (b >= 3 && b <= 10 && (a == 6 || a == 7)) return 3;
		return 0;
	}

	/** The axis a catwalk column's rail runs along: 0 x, 1 z. */
	public int catwalkAxis(int x, int z) {
		District d = info(district(x), district(z));
		int a = across(d, local(x), local(z)), b = along(d, local(x), local(z));
		boolean alongRail = !(b >= 17 && b <= 20 && a >= 9 && a <= 28);   // the main walks' rails run along the side
		boolean sideX = d.side % 2 == 1;   // side 1/3: along is x
		return alongRail == sideX ? 0 : 1;
	}

	/** A catwalk stair's height over the floor (1 .. CATWALK_Y) and the facing it climbs toward; null if not a stair. */
	public int[] catwalkStair(int x, int z) {
		District d = info(district(x), district(z));
		if (catwalk(x, z) != 3) return null;
		int b = along(d, local(x), local(z));
		return new int[] {b - 2, dir(d, false, true)};
	}

	/**
	 * A mezzanine column (offices district): 0 nothing, 1 deck (walkway), 2 deck with the rail at its open edge,
	 * 3 deck under a site office's floor area, 4 a site office wall, 5 its window wall (facing the floor), 6 its door,
	 * 7 a stair up, 8 a post under the deck's edge.
	 */
	public int mezzanine(int x, int z) {
		District d = info(district(x), district(z));
		if (d.shape != Shape.MEZZANINE) return 0;
		int lx = local(x), lz = local(z);
		int a = across(d, lx, lz), b = along(d, lx, lz);
		if (b >= 22 && b <= 23 && a >= 14 && a <= 18) return 7;
		// On mirrored west and north decks the two top steps face a 2x2 pillar. Extend the
		// landing and open the rail on either side, in one chunk, without moving the stair.
		if (d.flip && d.side < 2 && (a == 13 || a == 14) && (b == 21 || b == 24)) return 1;
		if (a < 2 || a > 13 || b < 2 || b > 45) return 0;
		if (a <= 8) {
			int r = (b - 2) % 8;
			if (a == 2 || (r == 0 && b < 42) || b == 45) return 4;   // the last room runs 35..44
			if (a == 8) return r == 4 ? 6 : 5;
			return 3;
		}
		if (a == 13) return b == 22 || b == 23 ? 1 : 2;
		return 1;
	}

	/** True where a post holds the mezzanine's deck up (under its open edge and its office fronts, every 6 blocks). */
	public boolean mezzaninePost(int x, int z) {
		District d = info(district(x), district(z));
		if (d.shape != Shape.MEZZANINE) return false;
		int a = across(d, local(x), local(z)), b = along(d, local(x), local(z));
		return (a == 13 || a == 8) && b >= 2 && b <= 45 && (b - 2) % 6 == 0 && !pillar(x, z);
	}

	/** The facing an office's window/door wall looks out to (toward the floor) and the axis the deck edge runs along. */
	public int mezzanineFacing(int dx, int dz) {
		return switch (info(dx, dz).side) { case 0 -> 3; case 1 -> 0; case 2 -> 1; default -> 2; };
	}

	/** A mezzanine stair's height over the floor (1 .. MEZZANINE_Y) and the facing it climbs toward; null if not one. */
	public int[] mezzanineStair(int x, int z) {
		if (mezzanine(x, z) != 7) return null;
		District d = info(district(x), district(z));
		int a = across(d, local(x), local(z));
		return new int[] {19 - a, dir(d, true, false)};
	}

	// ---- service corridors ----

	/**
	 * True inside a service corridor: a walled edge built as two walls 5 apart with a 3-wide corridor between them
	 * (ceiling 4 high), running the edge from 3 to 44 and closed at both ends, with doorways into both districts.
	 */
	public boolean corridor(int x, int z) {
		int lx = local(x), lz = local(z);
		if ((lx <= 1 || lx == 47) && corridorEdge(0, x, z) && corridorSpan(lz)) return true;
		return (lz <= 1 || lz == 47) && corridorEdge(1, x, z) && corridorSpan(lx);
	}

	/** True on a corridor's side walls (across offset 2) or its end walls. */
	public boolean corridorWall(int x, int z) {
		return corridorWallAt(x, z) != null;
	}

	/** {orient of the corridor's line, side -1/+1 or 0 for an end wall, district x, district z of the line} at a corridor wall. */
	private int[] corridorWallAt(int x, int z) {
		int lx = local(x), lz = local(z);
		// a corridor on the x = const line of district dx (orient 0): walls at lx 2 and lx 46 of the district to its west
		if (lx == 2 || lx == 46 || lx <= 1 || lx == 47) {
			int lineDx = lx >= 46 ? district(x) + 1 : district(x);
			if (edge(0, lineDx, district(z)) == Edge.CORRIDOR) {
				if ((lx == 2 || lx == 46) && corridorSpan(lz)) return new int[] {0, lx == 2 ? 1 : -1, lineDx, district(z)};
				if (lz == 2 || lz == 45) return new int[] {0, 0, lineDx, district(z)};
			}
		}
		if (lz == 2 || lz == 46 || lz <= 1 || lz == 47) {
			int lineDz = lz >= 46 ? district(z) + 1 : district(z);
			if (edge(1, district(x), lineDz) == Edge.CORRIDOR) {
				if ((lz == 2 || lz == 46) && corridorSpan(lx)) return new int[] {1, lz == 2 ? 1 : -1, district(x), lineDz};
				if (lx == 2 || lx == 45) return new int[] {1, 0, district(x), lineDz};
			}
		}
		return null;
	}

	private static boolean corridorSpan(int along) {
		return along >= 3 && along <= 44;
	}

	private boolean corridorEdge(int orient, int x, int z) {
		if (orient == 0) {
			int lineDx = local(x) == 47 ? district(x) + 1 : district(x);
			return edge(0, lineDx, district(z)) == Edge.CORRIDOR;
		}
		int lineDz = local(z) == 47 ? district(z) + 1 : district(z);
		return edge(1, district(x), lineDz) == Edge.CORRIDOR;
	}

	// ---- districts ----

	public static int district(int c) { return Math.floorDiv(c, DISTRICT); }
	public static int local(int c) { return Math.floorMod(c, DISTRICT); }
	public static long key(int dx, int dz) { return ((long) dx << 32) ^ (dz & 0xFFFFFFFFL); }
	public static int keyX(long key) { return (int) (key >> 32); }
	public static int keyZ(long key) { return (int) key; }

	/** What fills a district's floor; a shape can force it (long aisles are racks, decks and mezzanines open floor). */
	public Kind kind(int dx, int dz) {
		return info(dx, dz).kind;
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

	/**
	 * Districts to the nearest landing, counted in rings (0 the landing, 1 its eight neighbours). A sector's own landing
	 * is at most 3 away, so only the sectors next to this one can be nearer.
	 */
	public int landingRing(int dx, int dz) {
		int sx = Math.floorDiv(dx, SECTOR), sz = Math.floorDiv(dz, SECTOR), best = Integer.MAX_VALUE;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int[] s = sector((sx + i) * SECTOR, (sz + j) * SECTOR);
				best = Math.min(best, Math.max(Math.abs(s[0] - dx), Math.abs(s[1] - dz)));
			}
		}
		return best;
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
		if (corridor(x, z)) return false;
		if (info(district(x), district(z)).shape == Shape.YARD && !(lx >= 24 && lx <= 25 && lz >= 24 && lz <= 25)) return false;
		return !inLift(x, z);
	}

	/** Lamps hang over every 6th column, offset 3, in the open (not over a pillar). */
	public boolean lamp(int x, int z) {
		int lx = local(x), lz = local(z);
		if (lx % LAMPS != 3 || lz % LAMPS != 3 || inLift(x, z)) return false;
		if (mezzanine(x, z) != 0 || container(x, z) != null) return false;
		int[] ship = containerYard(x, z) ? shipmentSlot() : null;
		return ship == null || x < ship[0] || x > ship[2] || z < ship[1] || z > ship[3];
	}

	/** True where a dock wall (or a closed roll-up door, or the wall above a doorway) fills y from 1 to the ceiling. */
	public boolean dockWall(int x, int z) {
		return onWallLine(x, z) && door(x, z) == Door.NONE;
	}

	/** {orient, edge district x, edge district z} when (x, z) lies on a district edge line that is walled. */
	private int[] edgeAt(int x, int z) {
		int lx = local(x), lz = local(z);
		int dx = district(x), dz = district(z);
		if (lx == 0 && edge(0, dx, dz) == Edge.WALL) return new int[] {0, dx, dz};
		if (lz == 0 && edge(1, dx, dz) == Edge.WALL) return new int[] {1, dx, dz};
		return null;
	}

	/** True on a district's walled edge line or a service corridor's wall (wall or doorway). */
	public boolean onWallLine(int x, int z) {
		return edgeAt(x, z) != null || corridorWallAt(x, z) != null;
	}

	/** The axis a wall column runs along: 0 x, 1 z. */
	public int wallAxis(int x, int z) {
		int[] e = edgeAt(x, z);
		if (e != null) return e[0] == 0 ? 1 : 0;
		int[] c = corridorWallAt(x, z);
		if (c == null) return 0;
		boolean side = c[1] != 0;
		return (c[0] == 0) == side ? 1 : 0;   // side walls run along the line; end walls across it
	}

	/**
	 * The edge on the west (orient 0, line x = dx * DISTRICT) or north (orient 1, z = dz * DISTRICT) side of district
	 * (dx, dz).
	 */
	public Edge edge(int orient, int dx, int dz) {
		int ox = orient == 0 ? dx - 1 : dx, oz = orient == 0 ? dz : dz - 1;   // the district on the other side
		if (yardDistrict(dx, dz) && yardDistrict(ox, oz)) return Edge.OPEN;
		if (unit(hash(120 + orient, dx, dz)) >= 0.55) return Edge.OPEN;
		if (special(dx, dz) || special(ox, oz) || yardDistrict(dx, dz) || yardDistrict(ox, oz)) return Edge.WALL;   // a corridor's walls would cut into the yard
		// Service corridors: commoner where Parking and Machine Hall meet the rest
		int mx = orient == 0 ? dx * DISTRICT : dx * DISTRICT + DISTRICT / 2, mz = orient == 0 ? dz * DISTRICT + DISTRICT / 2 : dz * DISTRICT;
		Region r = region(mx, mz);
		double odds = r == Region.PARKING || r == Region.MACHINE_HALL ? 0.45 : 0.2;
		return unit(hash(125 + orient, dx, dz)) < odds ? Edge.CORRIDOR : Edge.WALL;
	}

	/** A landing or lift district. */
	private boolean special(int dx, int dz) {
		return landing(dx, dz) || lift(dx, dz);
	}

	/** Doorway slots along a walled edge, as local start positions; each is 4 wide, between the pillars. */
	private static final int[] SLOTS = {5, 17, 29, 41};

	/** Up (open), down (closed shutter) or none, for the doorway column at (x, z) on a walled edge. */
	public Door door(int x, int z) {
		int[] e = edgeAt(x, z);
		if (e == null) {
			int[] c = corridorWallAt(x, z);
			if (c == null || c[1] == 0) return Door.NONE;
			int along = c[0] == 0 ? local(z) : local(x);
			for (int i = 0; i < SLOTS.length; i++) {
				if (along >= SLOTS[i] && along < SLOTS[i] + 4) return corridorSlot(c[0], c[1], c[2], c[3], i);
			}
			return Door.NONE;
		}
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

	/** A corridor wall's doorway slot: up 40%, down 20%, wall otherwise; one slot per wall always up. */
	public Door corridorSlot(int orient, int side, int dx, int dz, int i) {
		int salt = 180 + orient * 2 + (side > 0 ? 1 : 0);
		int forced = (int) Long.remainderUnsigned(hash(salt, dx, dz), SLOTS.length);
		if (i == forced) return Door.UP;
		double r = unit(hash(salt + 8 + i * 4, dx, dz));
		return r < 0.4 ? Door.UP : r < 0.6 ? Door.DOWN : Door.NONE;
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
		District d = info(district(x), district(z));
		if (d.shape == Shape.DECK && !corridor(x, z) && stairs(x, z) < 0) {
			// parking bays: 3-long stripes every 3 blocks, two rows back to back between driving aisles
			int a = across(d, lx, lz), b = along(d, lx, lz), am = Math.floorMod(a, 12);
			if (b % 3 == 0 && b >= 3 && b <= 44 && ((am >= 3 && am <= 5) || (am >= 7 && am <= 9))) {
				boolean aIsX = d.side % 2 == 0;
				return aIsX ? Floor.BAY_X : Floor.BAY_Z;
			}
		}
		double cold = weight(Region.COLD_STORAGE, x, z);
		if (cold > 0 && noise(153, x, z, 6) < 1.3 * cold - 0.1) return Floor.FROST;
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
		if (Math.abs(lx - 24) <= 3 && Math.abs(lz - 24) <= 3) return false; // room around the breaker pillar
		if (info(dx, dz).shape == Shape.AISLES) {
			// long aisles: racks run nearly wall to wall, each pair of rows with one 3-wide gap somewhere along it
			if (along < 4 || along > 43 || across < 4 || across > 43) return false;
			int m = across % LAMPS;
			if (m != 5 && m != 0) return false;
			int row = (across + 1) / LAMPS;
			int gap = 6 + (int) Long.remainderUnsigned(hash(107, dx * 64 + row, dz), 32);
			return along < gap || along > gap + 2;
		}
		if (along < 8 || along > 40 || across < 4 || across > 43) return false;
		int m = across % LAMPS;
		if (m != 5 && m != 0) return false;
		int a = along % PILLARS;
		return a < 5 || a > 7;
	}

	/** Shelves a rack holds: 4, or 7 under a high bay's ceiling. */
	public int rackTop(int dx, int dz) {
		return info(dx, dz).shape == Shape.HIGH_BAY ? 7 : RACK_TOP;
	}

	/** Where a rack cell's uprights stand: 0 none, 1 low end, 2 high end, 3 both (a post every 3 cells, and at each run's end). */
	public int rackPosts(int x, int z) {
		int dx = district(x), dz = district(z);
		int along = racksAlongX(dx, dz) ? local(x) : local(z);
		if (info(dx, dz).shape == Shape.AISLES) {
			int across = racksAlongX(dx, dz) ? local(z) : local(x);
			int gap = 6 + (int) Long.remainderUnsigned(hash(107, dx * 64 + (across + 1) / LAMPS, dz), 32);
			int start = along < gap ? 4 : gap + 3;
			return ((along - start) % 3 == 0 ? 1 : 0) | (along == gap - 1 || along == 43 ? 2 : 0);
		}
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

	/**
	 * The air temperature (C) at a column: 14 in the warehouse, down to -4 deep in COLD_STORAGE (sleep/Warmth reads
	 * it through its per-position hook).
	 */
	public float warmth(int x, int z) {
		return (float) (14 - 18 * weight(Region.COLD_STORAGE, x, z));
	}

	// ---- the container yard (sub-biome) ----

	/** Yard cells: one chance per this many districts square of a 2 x 2-district yard. */
	private static final int YARD_CELL = 7;
	public static final int YARD = 2 * DISTRICT;

	/** True inside the container yard, the epic sub-biome where shipping containers stack in a maze under a high roof. */
	public boolean containerYard(int x, int z) {
		return yardDistrict(district(x), district(z));
	}

	/** True for the districts of a container yard. */
	public boolean yardDistrict(int dx, int dz) {
		int[] o = yardOrigin(Math.floorDiv(dx, YARD_CELL), Math.floorDiv(dz, YARD_CELL));
		return o != null && dx >= o[0] && dx <= o[0] + 1 && dz >= o[1] && dz <= o[1] + 1;
	}

	/** {dx, dz} of the north-west district of the yard of the yard cell holding (dx, dz), or null. */
	public int[] yardOf(int dx, int dz) {
		int[] o = yardOrigin(Math.floorDiv(dx, YARD_CELL), Math.floorDiv(dz, YARD_CELL));
		return o != null && dx >= o[0] && dx <= o[0] + 1 && dz >= o[1] && dz <= o[1] + 1 ? o : null;
	}

	private final java.util.concurrent.ConcurrentHashMap<Long, int[]> yards = new java.util.concurrent.ConcurrentHashMap<>();
	private static final int[] NO_YARD = new int[0];

	/**
	 * The yard of cell (i, j): 85 in 100 cells try for one, 2 x 2 districts placed where neither is a landing or a
	 * lift and no landing is beside it.
	 */
	public int[] yardOrigin(int i, int j) {
		int[] o = yards.computeIfAbsent(key(i, j), k -> {
			if (unit(hash(190, i, j)) >= 0.85) return NO_YARD;
			for (int t = 0; t < 8; t++) {
				long h = hash(191 + t, i, j);
				int ox = i * YARD_CELL + 1 + (int) Long.remainderUnsigned(h, YARD_CELL - 3), oz = j * YARD_CELL + 1 + (int) Long.remainderUnsigned(h >>> 20, YARD_CELL - 3);
				if (yardFits(ox, oz)) return new int[] {ox, oz};
			}
			return NO_YARD;
		});
		return o.length == 0 ? null : o;
	}

	private boolean yardFits(int ox, int oz) {
		for (int a = ox - 1; a <= ox + 2; a++) {
			for (int b = oz - 1; b <= oz + 2; b++) {
				boolean inside = a >= ox && a <= ox + 1 && b >= oz && b <= oz + 1;
				if (landing(a, b) || (inside && lift(a, b))) return false;
			}
		}
		return true;
	}

	/** One shipping container: its footprint {x0, z0, x1, z1} (inclusive), tiers stacked, colour 0..3, door end. */
	public record Container(int x0, int z0, int x1, int z1, int tiers, int color, boolean alongX, boolean doorsLow, boolean open, boolean lit) {
		public int tierOf(int y) { return (y - FLOOR_Y - 1) / 3; }
	}

	/** Containers of a yard row run along x (true) or z. */
	private boolean yardAlongX(int[] o) {
		return unit(hash(195, o[0], o[1])) < 0.5;
	}

	/**
	 * The container standing on column (x, z), or null (aisle). Rows of 3-wide containers 4 apart, in 12-block slots:
	 * a gap (a cross aisle), two 6-long containers or one 12-long; stacked 1-3 high (3 blocks a tier). Ground containers
	 * are now and then open at one end and hollow, a few with a light inside. The breaker pillars keep a clear square
	 * and the Shipment's slot is left empty for it.
	 */
	public Container container(int x, int z) {
		int[] o = yardOf(district(x), district(z));
		if (o == null) return null;
		int u = x - o[0] * DISTRICT, v = z - o[1] * DISTRICT;
		boolean ax = yardAlongX(o);
		int along = ax ? u : v, across = ax ? v : u;
		if (across < 2 || across > 93 || along < 2 || along > 85) return null;
		int row = (across - 2) / 7, ra = (across - 2) % 7;
		if (ra > 2) return null;
		int slot = (along - 2) / 12, sa = (along - 2) % 12;
		long h = hash(196, o[0] * 97 + row, o[1] * 97 + slot);
		double r = unit(h);
		if (r < 0.2) return null;
		int start, len;
		if (r < 0.5) {
			int half = sa / 6;
			if (unit(mix(h + half)) < 0.15) return null;
			start = 2 + slot * 12 + half * 6;
			len = 6;
		} else {
			start = 2 + slot * 12;
			len = 12;
		}
		int rowStart = 2 + row * 7;
		if (overlapsBreaker(start, start + len - 1, rowStart, rowStart + 2)) return null;
		long c = mix(h * 31 + start);
		double t = unit(c);
		int tiers = t < 0.3 ? 1 : t < 0.75 ? 2 : 3;
		int color = (int) Long.remainderUnsigned(c >>> 8, 4);
		boolean doorsLow = unit(mix(c + 1)) < 0.5;
		boolean open = unit(mix(c + 2)) < 0.14;
		boolean lit = open && unit(mix(c + 3)) < 0.4;
		int a0 = start, a1 = start + len - 1, c0 = rowStart, c1 = rowStart + 2;
		int bx = o[0] * DISTRICT, bz = o[1] * DISTRICT;
		Container k = ax ? new Container(bx + a0, bz + c0, bx + a1, bz + c1, tiers, color, true, doorsLow, open, lit)
				: new Container(bx + c0, bz + a0, bx + c1, bz + a1, tiers, color, false, doorsLow, open, lit);
		// the Shipment's slot and the row in front of its doors (along 2..25) stay clear floor
		int[] ship = shipmentSlot();
		if (ship != null) {
			int sx0 = ship[4] == 1 ? ship[0] - 12 : ship[0], sz0 = ship[4] == 2 ? ship[1] - 12 : ship[1];
			if (k.x0 <= ship[2] && k.x1 >= sx0 && k.z0 <= ship[3] && k.z1 >= sz0) return null;
		}
		return k;
	}

	/** True when the rectangle (yard-local along a0..a1, across c0..c1) comes within 3 of a breaker pillar. */
	private static boolean overlapsBreaker(int a0, int a1, int c0, int c1) {
		for (int pa : new int[] {24, 72}) {
			for (int pc : new int[] {24, 72}) {
				if (a1 >= pa - 3 && a0 <= pa + 4 && c1 >= pc - 3 && c0 <= pc + 4) return true;
			}
		}
		return false;
	}

	private volatile int[] shipment;

	/**
	 * The Shipment's slot, once per world: {x0, z0, x1, z1, facing of its door end (0 south, 1 west, 2 north, 3 east)}:
	 * a 3 x 12 ground slot left empty in the container yard whose middle is 450-1100 blocks from the origin (the
	 * lowest-hashed such yard), for the Shipment's own container. Null if no yard qualifies (practically never).
	 */
	public int[] shipmentSlot() {
		int[] s = shipment;
		if (s != null) return s.length == 0 ? null : s;
		int[] best = null;
		long bestH = Long.MAX_VALUE;
		for (int i = -3; i <= 3; i++) {
			for (int j = -3; j <= 3; j++) {
				int[] o = yardOrigin(i, j);
				if (o == null) continue;
				double cx = (o[0] + 1) * DISTRICT, cz = (o[1] + 1) * DISTRICT;
				double d = Math.sqrt(cx * cx + cz * cz);
				if (d < 450 || d > 1100) continue;
				long h = hash(197, i, j);
				if (Long.compareUnsigned(h, bestH) < 0) { bestH = h; best = o; }
			}
		}
		if (best == null) {
			shipment = new int[0];
			return null;
		}
		// the second row's second 12-block slot (yard-local along 14..25, across 9..11), doors toward the slot's low end;
		// container() also leaves the row's first slot (along 2..13) empty, so the doors open onto clear floor
		boolean ax = yardAlongX(best);
		int bx = best[0] * DISTRICT, bz = best[1] * DISTRICT;
		int[] r = ax ? new int[] {bx + 14, bz + 9, bx + 25, bz + 11, 1} : new int[] {bx + 9, bz + 14, bx + 11, bz + 25, 2};
		shipment = r;
		return r;
	}

	/**
	 * True when every column of district (dx, dz) has the ordinary floor and ceiling (FLOOR_Y, CEILING_Y) and no space
	 * shape (mezzanine, pit, ramp, corridor, container yard, ankle water) cuts into it: landmarks go only in these.
	 */
	public boolean plainDistrict(int dx, int dz) {
		District d = info(dx, dz);
		if (d.shape != Shape.FLAT && d.shape != Shape.AISLES) return false;
		for (int s = 0; s < 4; s++) if (sideEdge(dx, dz, s) == Edge.CORRIDOR) return false;
		int x0 = dx * DISTRICT, z0 = dz * DISTRICT;
		for (int i = 0; i <= 4; i++) {
			for (int j = 0; j <= 4; j++) if (weight(Region.DRAINAGE, x0 + i * 12, z0 + j * 12) > 0) return false;
		}
		return true;
	}

	/** {@link #regionWeight} at a district's middle. */
	public double districtWeight(int dx, int dz) {
		return regionWeight(dx * DISTRICT + DISTRICT / 2, dz * DISTRICT + DISTRICT / 2);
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
