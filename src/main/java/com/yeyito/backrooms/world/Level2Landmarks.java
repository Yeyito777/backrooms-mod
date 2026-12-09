package com.yeyito.backrooms.world;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's landmarks: one-off set pieces in the tunnels, a pure function of the seed and a column like
 * {@link Level2Layout} (no Minecraft types; tools/level2census counts them). The blocks come from
 * {@link Level2LandmarkBlocks}; design/rarity/WORLD.md has the tiers and the census.
 *
 * <p>A site takes a rectangle of whole node cells ({@link Level2Layout#GRID} square) that the layout leaves free
 * ({@link Level2Layout#freeNode}: plain, no steam line on it or its tunnels, nothing of the world's shapes over or under
 * it, not by a landing), inside one sector and never on its outer ring of nodes, with a node of clear tunnel round it
 * so no two touch, and well away from the sector's landing. Inside the rectangle the landmark owns every column from the
 * bottom of the world to the top; every tunnel that runs into the rectangle from outside gets a doorway in its wall,
 * so the tunnels stay connected (a merged room only adds ways round).
 *
 * <ul>
 * <li>PUMP_ROOM (rare, 2x2, mostly the flooded sumps): station pumps on plinths, still running; a grated floor over
 *     the sump.</li>
 * <li>FLOODED_JUNCTION (rare, 1 node where three or four tunnels meet): the floor gone, deep water, a ledge round it.</li>
 * <li>OUTFALL (rare, the flooded sumps): a dead end whose tunnel runs down into the water; swim on under the next two
 *     nodes and come up in a storm drain's culvert, bars across its mouth, one bent out, daylight past it: a way out.</li>
 * <li>LOCKER_ROOM (epic, 2x1): tile, lockers, benches, showers.</li>
 * <li>GAUGE_HALL (epic, 3x1): a long wall of dials, one live dial for each line of the sector.</li>
 * <li>CISTERN (epic, 2x2, mostly old brick): a tall brick tank of black water with a walkway round its rim.</li>
 * <li>COLLAPSED_TUNNEL (epic, 2x1 or 3x1, two ways in at least): rubble to the ceiling, a low way through.</li>
 * <li>FURNACE (epic, 2x2, the furnace works): a brick furnace with glowing doors, coal and ash.</li>
 * <li>OVERSEER_OFFICE (legendary, 2x1): an office with its lamp on; its master valve sets every line of the sector
 *     live and the boiler room opens (an exit: it skips the plumbing).</li>
 * <li>SURFACE_HATCH (mythical, once per world, {@value #HATCH_MIN}-{@value #HATCH_MAX} blocks out): a shaft in the
 *     roof with a ladder up into daylight; climb out and you get out.</li>
 * </ul>
 */
public final class Level2Landmarks {
	public enum Kind { PUMP_ROOM, FLOODED_JUNCTION, OUTFALL, LOCKER_ROOM, GAUGE_HALL, CISTERN, COLLAPSED_TUNNEL, FURNACE, OVERSEER_OFFICE, SURFACE_HATCH }

	private static final int G = Level2Layout.GRID, N = Level2Layout.N;
	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};

	/**
	 * A landmark: global node rectangle (i0, j0) .. (i0 + w - 1, j0 + h - 1), orientation {@code f} (0-3) and a free
	 * {@code variant}. For an OUTFALL, the dead end is (i0, j0) only when f points +x/+z; {@link #deadEnd} says which.
	 * Footprint columns x0..x1, z0..z1 inclusive (whole cells).
	 */
	public record Site(Kind kind, int i0, int j0, int w, int h, int f, int variant) {
		public int x0() { return i0 * G; }
		public int z0() { return j0 * G; }
		public int x1() { return (i0 + w) * G - 1; }
		public int z1() { return (j0 + h) * G - 1; }

		public boolean covers(int x, int z) {
			return x >= x0() && x <= x1() && z >= z0() && z <= z1();
		}

		/** The long axis runs along x. */
		public boolean alongX() {
			return w != h ? w > h : (f & 1) == 0;
		}

		public int length() { return (alongX() ? w : h) * G; }
		public int breadth() { return (alongX() ? h : w) * G; }

		/** Site-frame {u (along the long axis, 0..length - 1), v (across, 0..breadth - 1)}; v runs backward when f >= 2. */
		public int[] uv(int x, int z) {
			int lx = x - x0(), lz = z - z0();
			int u = alongX() ? lx : lz, v = alongX() ? lz : lx;
			if (f >= 2) v = breadth() - 1 - v;
			return new int[] {u, v};
		}

		/** World column {x, z} of site-frame (u, v). */
		public int[] xz(int u, int v) {
			if (f >= 2) v = breadth() - 1 - v;
			return alongX() ? new int[] {x0() + u, z0() + v} : new int[] {x0() + v, z0() + u};
		}

		public int centreX() { return (x0() + x1()) / 2; }
		public int centreZ() { return (z0() + z1()) / 2; }

		/** OUTFALL: the dead end's node {I, J} (where the tunnel goes down into the water). */
		public int[] deadEnd() {
			int[] s = STEP[f];
			return s[0] + s[1] > 0 ? new int[] {i0, j0} : new int[] {i0 + (w - 1), j0 + (h - 1)};
		}

		/** OUTFALL: the direction (W, N, E, S) from the dead end on toward the culvert. */
		public int ahead() { return f; }
	}

	// ---- odds (per sector; tuned by tools/level2census) ----

	/** Mean placement attempts per sector by kind; each attempt also has to pass its region's weight and fit. */
	private static final double PUMP_P = 1.6, JUNCTION_P = 2.6, OUTFALL_P = 7, LOCKER_P = 0.15, GAUGE_P = 0.14, CISTERN_P = 0.18,
			COLLAPSED_P = 0.16, FURNACE_P = 0.45, OVERSEER_P = 0.022;
	/** The surface hatch's sector lies this far from the origin. */
	static final int HATCH_MIN = 1000, HATCH_MAX = 1400;
	/** Sites keep this many nodes (Chebyshev) from their sector's landing. */
	private static final int LANDING_CLEAR = 3;

	private final Level2Layout l;
	private final ConcurrentHashMap<Long, List<Site>> sectors = new ConcurrentHashMap<>();
	private volatile int @Nullable [] hatch;
	private volatile boolean hatchDone;

	public Level2Landmarks(Level2Layout layout) {
		this.l = layout;
	}

	public Level2Layout layout() { return l; }

	private static final java.util.Map<Level2Layout, Level2Landmarks> OF = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	/** The landmarks of a layout (kept as long as the layout is). */
	public static Level2Landmarks of(Level2Layout layout) {
		return OF.computeIfAbsent(layout, Level2Landmarks::new);
	}

	// ---- lookups ----

	/** The landmark whose footprint covers column (x, z), or null. */
	public @Nullable Site at(int x, int z) {
		for (Site s : sector(Math.floorDiv(x, Level2Layout.SECTOR), Math.floorDiv(z, Level2Layout.SECTOR))) if (s.covers(x, z)) return s;
		return null;
	}

	public boolean covers(int x, int z) {
		return at(x, z) != null;
	}

	/** The landmarks of sector (sx, sz). */
	public List<Site> sector(int sx, int sz) {
		long k = ((long) sx << 32) ^ (sz & 0xFFFFFFFFL);
		List<Site> s = sectors.get(k);
		if (s != null) return s;
		if (sectors.size() > 4096) sectors.clear();
		s = build(sx, sz);
		sectors.put(k, s);
		return s;
	}

	/** The nearest landmark of a kind to column (x, z), searching rings of sectors out to {@code rings}, or null. */
	public @Nullable Site nearest(Kind kind, int x, int z, int rings) {
		int cx = Math.floorDiv(x, Level2Layout.SECTOR), cz = Math.floorDiv(z, Level2Layout.SECTOR);
		if (kind == Kind.SURFACE_HATCH) {
			int[] h = hatchSector();
			if (h == null) return null;
			for (Site s : sector(h[0], h[1])) if (s.kind == kind) return s;
			return null;
		}
		Site best = null;
		long bestD = Long.MAX_VALUE;
		for (int r = 0; r <= rings; r++) {
			long near = (long) Math.max(0, r - 1) * Level2Layout.SECTOR;
			if (best != null && near * near > bestD) break;
			for (int i = cx - r; i <= cx + r; i++)
				for (int j = cz - r; j <= cz + r; j++) {
					if (Math.max(Math.abs(i - cx), Math.abs(j - cz)) != r) continue;
					for (Site s : sector(i, j)) {
						if (s.kind != kind) continue;
						long dx = s.centreX() - x, dz = s.centreZ() - z, d = dx * dx + dz * dz;
						if (d < bestD) {
							bestD = d;
							best = s;
						}
					}
				}
		}
		return best;
	}

	// ---- doorways ----

	/**
	 * Whether the footprint's edge column (x, z) is where a tunnel from outside runs in (3 wide, at the tunnel's centre
	 * line). {side (W, N, E, S), offset across -1..1} or null. Not for an OUTFALL's two buried cells.
	 */
	public int @Nullable [] doorway(Site s, int x, int z) {
		int I = Math.floorDiv(x, G), J = Math.floorDiv(z, G), dx = x - (I * G + 4), dz = z - (J * G + 4);
		if (x == s.x0() && Math.abs(dz) <= 1 && l.eastEdge(I - 1, J)) return new int[] {Level2Layout.WEST, dz};
		if (x == s.x1() && Math.abs(dz) <= 1 && l.eastEdge(I, J)) return new int[] {Level2Layout.EAST, dz};
		if (z == s.z0() && Math.abs(dx) <= 1 && l.southEdge(I, J - 1)) return new int[] {Level2Layout.NORTH, dx};
		if (z == s.z1() && Math.abs(dx) <= 1 && l.southEdge(I, J)) return new int[] {Level2Layout.SOUTH, dx};
		return null;
	}

	/** Tunnels running into the node rectangle from outside it. */
	private int doorways(int i0, int j0, int w, int h) {
		int n = 0;
		for (int j = j0; j < j0 + h; j++) {
			if (l.eastEdge(i0 - 1, j)) n++;
			if (l.eastEdge(i0 + w - 1, j)) n++;
		}
		for (int i = i0; i < i0 + w; i++) {
			if (l.southEdge(i, j0 - 1)) n++;
			if (l.southEdge(i, j0 + h - 1)) n++;
		}
		return n;
	}

	private int degree(int I, int J) {
		return (l.eastEdge(I, J) ? 1 : 0) + (l.eastEdge(I - 1, J) ? 1 : 0) + (l.southEdge(I, J) ? 1 : 0) + (l.southEdge(I, J - 1) ? 1 : 0);
	}

	private boolean edge(int I, int J, int d) {
		return switch (d) {
			case Level2Layout.WEST -> l.eastEdge(I - 1, J);
			case Level2Layout.EAST -> l.eastEdge(I, J);
			case Level2Layout.NORTH -> l.southEdge(I, J - 1);
			default -> l.southEdge(I, J);
		};
	}

	// ---- building a sector's sites ----

	private static final Kind[] ORDER = {Kind.OVERSEER_OFFICE, Kind.CISTERN, Kind.FURNACE, Kind.LOCKER_ROOM, Kind.GAUGE_HALL, Kind.COLLAPSED_TUNNEL,
			Kind.PUMP_ROOM, Kind.OUTFALL, Kind.FLOODED_JUNCTION};

	private List<Site> build(int sx, int sz) {
		List<Site> out = new ArrayList<>();
		boolean[] taken = new boolean[N * N];
		Level2Layout.Sector sec = l.sector(sx, sz);
		int li = sec.landing % N, lj = sec.landing / N;
		for (int i = 0; i < N; i++)
			for (int j = 0; j < N; j++)
				if (Math.max(Math.abs(i - li), Math.abs(j - lj)) <= LANDING_CLEAR) taken[i + j * N] = true;
		int[] h = hatchSector();
		if (h != null && h[0] == sx && h[1] == sz) {
			Site s = hatchSite(sx, sz, taken);
			if (s != null) add(out, taken, s, sx, sz);
		}
		SplittableRandom r = new SplittableRandom(l.hash(700, sx, sz));
		for (Kind k : ORDER) {
			double mean = odds(k);
			int n = (int) mean + (r.nextDouble() < mean - (int) mean ? 1 : 0);
			for (int a = 0; a < n; a++) {
				for (int t = 0; t < (k == Kind.OUTFALL ? 96 : 24); t++) {
					Site s = attempt(k, sx, sz, r, taken);
					if (s == null) continue;
					add(out, taken, s, sx, sz);
					break;
				}
			}
		}
		return List.copyOf(out);
	}

	private static double odds(Kind k) {
		return switch (k) {
			case PUMP_ROOM -> PUMP_P;
			case FLOODED_JUNCTION -> JUNCTION_P;
			case OUTFALL -> OUTFALL_P;
			case LOCKER_ROOM -> LOCKER_P;
			case GAUGE_HALL -> GAUGE_P;
			case CISTERN -> CISTERN_P;
			case COLLAPSED_TUNNEL -> COLLAPSED_P;
			case FURNACE -> FURNACE_P;
			case OVERSEER_OFFICE -> OVERSEER_P;
			case SURFACE_HATCH -> 0;
		};
	}

	/** How much a kind likes the region at a node (0..1): the chance an attempt there is kept. */
	private static double weight(Kind k, Level2Layout.Region r) {
		return switch (k) {
			case PUMP_ROOM -> r == Level2Layout.Region.FLOODED_SUMPS ? 1.0 : r == Level2Layout.Region.MAINS || r == Level2Layout.Region.COLD_MAINS ? 0.45 : 0.2;
			case FLOODED_JUNCTION -> r == Level2Layout.Region.FLOODED_SUMPS ? 1.0 : r == Level2Layout.Region.OLD_BRICK ? 0.45 : 0.12;
			case OUTFALL -> r == Level2Layout.Region.FLOODED_SUMPS ? 1.0 : r == Level2Layout.Region.OLD_BRICK ? 0.5 : 0.15;
			case LOCKER_ROOM -> r == Level2Layout.Region.MAINS ? 1.0 : r == Level2Layout.Region.COLD_MAINS ? 0.8 : 0.45;
			case GAUGE_HALL -> r == Level2Layout.Region.MAINS || r == Level2Layout.Region.STEAM_GALLERIES ? 1.0 : 0.45;
			case CISTERN -> r == Level2Layout.Region.OLD_BRICK ? 1.0 : r == Level2Layout.Region.FLOODED_SUMPS ? 0.6 : 0.2;
			case COLLAPSED_TUNNEL -> r == Level2Layout.Region.OLD_BRICK ? 1.0 : 0.55;
			case FURNACE -> r == Level2Layout.Region.FURNACE_WORKS ? 1.0 : r == Level2Layout.Region.STEAM_GALLERIES ? 0.15 : 0.03;
			case OVERSEER_OFFICE, SURFACE_HATCH -> 1.0;
		};
	}

	/** {w, h} options by kind (long side first; turned by the attempt). */
	private static int[] size(Kind k, SplittableRandom r) {
		return switch (k) {
			case PUMP_ROOM, CISTERN, FURNACE -> new int[] {2, 2};
			case FLOODED_JUNCTION, SURFACE_HATCH -> new int[] {1, 1};
			case OUTFALL, GAUGE_HALL -> new int[] {3, 1};
			case LOCKER_ROOM, OVERSEER_OFFICE -> new int[] {2, 1};
			case COLLAPSED_TUNNEL -> new int[] {2 + r.nextInt(2), 1};
		};
	}

	private @Nullable Site attempt(Kind k, int sx, int sz, SplittableRandom r, boolean[] taken) {
		if (k == Kind.OUTFALL) return outfall(sx, sz, r, taken);
		int[] wh = size(k, r);
		int f = r.nextInt(4);
		int w = (f & 1) == 0 ? wh[0] : wh[1], h = (f & 1) == 0 ? wh[1] : wh[0];
		int li = 1 + r.nextInt(N - 1 - w), lj = 1 + r.nextInt(N - 1 - h);
		int i0 = sx * N + li, j0 = sz * N + lj;
		if (r.nextDouble() >= weight(k, l.nodeRegion(i0 + w / 2, j0 + h / 2))) return null;
		if (!fits(i0, j0, w, h, sx, sz, taken)) return null;
		Site s = new Site(k, i0, j0, w, h, f, r.nextInt(1024));
		return switch (k) {
			case OUTFALL -> {
				int[] d = s.deadEnd();
				yield degree(d[0], d[1]) == 1 && edge(d[0], d[1], f ^ 2) ? s : null;
			}
			case FLOODED_JUNCTION -> degree(i0, j0) >= 3 ? s : null;
			case COLLAPSED_TUNNEL -> doorways(i0, j0, w, h) >= 2 ? s : null;
			default -> doorways(i0, j0, w, h) >= 1 ? s : null;
		};
	}

	/** An outfall from a random dead end: the run goes on straight ahead of it, away from its one tunnel. */
	private @Nullable Site outfall(int sx, int sz, SplittableRandom r, boolean[] taken) {
		int I = sx * N + 1 + r.nextInt(N - 2), J = sz * N + 1 + r.nextInt(N - 2);
		if (degree(I, J) != 1) return null;
		int back = -1;
		for (int d = 0; d < 4; d++) if (edge(I, J, d)) back = d;
		int f = back ^ 2;
		int[] st = STEP[f];
		int i0 = Math.min(I, I + 2 * st[0]), j0 = Math.min(J, J + 2 * st[1]);
		int w = st[0] != 0 ? 3 : 1, h = st[1] != 0 ? 3 : 1;
		if (r.nextDouble() >= weight(Kind.OUTFALL, l.nodeRegion(I, J))) return null;
		if (!fits(i0, j0, w, h, sx, sz, taken)) return null;
		return new Site(Kind.OUTFALL, i0, j0, w, h, f, r.nextInt(1024));
	}

	/** Every node of the rectangle free and not taken, inside the sector's inner nodes. */
	private boolean fits(int i0, int j0, int w, int h, int sx, int sz, boolean[] taken) {
		for (int i = i0; i < i0 + w; i++)
			for (int j = j0; j < j0 + h; j++) {
				int li = i - sx * N, lj = j - sz * N;
				if (li < 1 || lj < 1 || li > N - 2 || lj > N - 2) return false;
				if (taken[li + lj * N] || !l.freeNode(i, j)) return false;
			}
		return true;
	}

	private static void add(List<Site> out, boolean[] taken, Site s, int sx, int sz) {
		out.add(s);
		for (int i = s.i0 - 1; i <= s.i0 + s.w; i++)
			for (int j = s.j0 - 1; j <= s.j0 + s.h; j++) {
				int li = i - sx * N, lj = j - sz * N;
				if (li >= 0 && lj >= 0 && li < N && lj < N) taken[li + lj * N] = true;
			}
	}

	// ---- the surface hatch ----

	/** The sector {sx, sz} holding the world's one surface hatch (null in the odd world where none fits). */
	public int @Nullable [] hatchSector() {
		if (!hatchDone) {
			synchronized (this) {
				if (!hatchDone) {
					hatch = findHatch();
					hatchDone = true;
				}
			}
		}
		return hatch;
	}

	private int @Nullable [] findHatch() {
		for (int k = 0; k < 64; k++) {
			double a = l.roll(730, k, 0) * Math.PI * 2, dist = HATCH_MIN + l.roll(731, k, 0) * (HATCH_MAX - HATCH_MIN);
			int sx = Math.floorDiv((int) Math.round(Math.cos(a) * dist), Level2Layout.SECTOR);
			int sz = Math.floorDiv((int) Math.round(Math.sin(a) * dist), Level2Layout.SECTOR);
			boolean[] taken = new boolean[N * N];
			Level2Layout.Sector sec = l.sector(sx, sz);
			int li = sec.landing % N, lj = sec.landing / N;
			for (int i = 0; i < N; i++)
				for (int j = 0; j < N; j++)
					if (Math.max(Math.abs(i - li), Math.abs(j - lj)) <= LANDING_CLEAR) taken[i + j * N] = true;
			if (hatchSite(sx, sz, taken) != null) return new int[] {sx, sz};
		}
		return null;
	}

	/** The hatch's node in its sector: the free node nearest the sector's middle ring that fits, or null. */
	private @Nullable Site hatchSite(int sx, int sz, boolean[] taken) {
		SplittableRandom r = new SplittableRandom(l.hash(732, sx, sz));
		for (int t = 0; t < 400; t++) {
			int i0 = sx * N + 1 + r.nextInt(N - 2), j0 = sz * N + 1 + r.nextInt(N - 2);
			if (fits(i0, j0, 1, 1, sx, sz, taken) && doorways(i0, j0, 1, 1) >= 1) return new Site(Kind.SURFACE_HATCH, i0, j0, 1, 1, r.nextInt(4), r.nextInt(1024));
		}
		return null;
	}
}
