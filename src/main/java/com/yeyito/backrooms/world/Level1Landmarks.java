package com.yeyito.backrooms.world;

import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's landmarks: one-off set pieces in the dark warehouse, a pure function of the seed and a column like
 * {@link Level1Layout} (no Minecraft types; tools/level1census counts them). The blocks come from
 * {@link Level1LandmarkBlocks}. design/rarity/WORLD.md has the tiers and the census.
 *
 * <p>A district holds at most one of the district-sized set pieces, chosen by a roll per district that leans on its
 * region; a candidate gives way to any of its eight neighbours with a higher priority, so no two touch. None sits in a
 * landing district or beside one (people arrive there), or in a lift district, or in a district whose floor and
 * ceiling aren't the ordinary ones (the world's shapes: decks, high bays, the container yard).
 *
 * <ul>
 * <li>SUMP (rare, Drainage only, its own smaller layer): a grated pit in the floor that drains into the dark; a
 *     crowbar pries the grate up and the water at the bottom goes down to Level 2.</li>
 * <li>BREAK_ROOM (epic): a concrete room with its light on, windows glowing in the dark: fridge, table, chairs,
 *     a radio still playing, a note.</li>
 * <li>COLLAPSED_AISLE (epic, rack districts): three rows of racks gone over like dominoes, each leaning on the next,
 *     a low tunnel under them, goods spilled.</li>
 * <li>TRAILER_CAMP (epic): a site trailer somebody lived in: windows boarded, a lamp on, bedroll, supplies.</li>
 * <li>SORTING_LINE (epic, mostly Machine Hall): a long conveyor still running in the dark, carrying things past.</li>
 * <li>OVERFLOW (epic, mostly Loading): a whole district stacked to the ceiling with goods, a maze cut through it.</li>
 * <li>CONTROL_ROOM (legendary): a raised office on legs with the sector's master panel; with its district powered,
 *     one throw lights every district of the sector and wakes the express lift under the office (a way down).</li>
 * <li>DISPATCH_BAY (mythical, once per world, {@value #DISPATCH_MIN}-{@value #DISPATCH_MAX} blocks out): a loading
 *     dock with a truck backed in, engine idling, daylight under its door; climb in and you get out.</li>
 * </ul>
 *
 * <p>Site frames: every set piece is drawn in a district-local frame (u, v) and turned a quarter {@code f} times
 * about the district's middle (24.5, 24.5), which keeps the pillar grid where it is.
 */
public final class Level1Landmarks {
	public enum Kind { SUMP, BREAK_ROOM, COLLAPSED_AISLE, TRAILER_CAMP, SORTING_LINE, OVERFLOW, CONTROL_ROOM, DISPATCH_BAY }

	/**
	 * A landmark in district (dx, dz): turned {@code f} quarters, a free {@code variant}, and its footprint in world
	 * columns (x0..x1, z0..z1 inclusive), which it owns from the floor to the ceiling.
	 */
	public record Site(Kind kind, int dx, int dz, int f, int variant, int x0, int z0, int x1, int z1) {
		public boolean covers(int x, int z) {
			return x >= x0 && x <= x1 && z >= z0 && z <= z1;
		}

		/** Site-frame {u, v} of world column (x, z). */
		public int[] uv(int x, int z) {
			return Level1Landmarks.uv(f, x - dx * Level1Layout.DISTRICT, z - dz * Level1Layout.DISTRICT);
		}

		/** World column {x, z} of site-frame (u, v). */
		public int[] xz(int u, int v) {
			int[] l = Level1Landmarks.local(f, u, v);
			return new int[] {dx * Level1Layout.DISTRICT + l[0], dz * Level1Layout.DISTRICT + l[1]};
		}

		/** A site-frame facing (0 south +v, 1 west -u, 2 north -v, 3 east +u) turned into the world's. */
		public int facing(int siteFacing) {
			return (siteFacing + f) % 4;
		}

		public int centreX() { return (x0 + x1) / 2; }
		public int centreZ() { return (z0 + z1) / 2; }
	}

	// ---- frames ----

	/** District-local column of site-frame (u, v) turned f quarters about (24.5, 24.5). */
	public static int[] local(int f, int u, int v) {
		for (int i = 0; i < (f & 3); i++) {
			int t = u;
			u = 49 - v;
			v = t;
		}
		return new int[] {u, v};
	}

	/** Site-frame {u, v} of district-local (lx, lz) for a site turned f quarters. */
	public static int[] uv(int f, int lx, int lz) {
		for (int i = 0; i < (f & 3); i++) {
			int t = lz;
			lz = 49 - lx;
			lx = t;
		}
		return new int[] {lx, lz};
	}

	// ---- set-piece geometry (site frame) ----

	/** Sump: a 7x7 at a pillar cell's middle (cell offsets 3..9); grates over the 3x3 middle, the shaft below. */
	public static final int SUMP_R = 3;
	/** Sump depth: open air from the floor down {@value #SUMP_AIR}, then {@value #SUMP_WATER} of water, then the drain. */
	public static final int SUMP_AIR = 3, SUMP_WATER = 2;
	/** Break room: walls on cell offsets 2 and 10, the door in the middle of the side facing f. */
	public static final int ROOM_LO = 2, ROOM_HI = 10, ROOM_TOP = 4;
	/** Its pillar cell: never the last row, so the door (+v) opens into the district rather than onto its edge. */
	private static final int[][] ROOM_CELLS = {{0, 0}, {3, 0}, {0, 2}, {3, 2}, {1, 0}, {2, 0}};
	/** Clear floor kept in front of the break room's door (rows of the footprint past the ring). */
	public static final int ROOM_APRON = 2;

	/** A BREAK_ROOM site's room corner {u, v} (the ring runs to + {@code ROOM_HI - ROOM_LO}; the door mid +v side). */
	public static int[] roomOrigin(Site s) {
		int[] cell = ROOM_CELLS[s.variant() % ROOM_CELLS.length];
		return new int[] {cell[0] * 12 + ROOM_LO, cell[1] * 12 + ROOM_LO};
	}
	/** Control room: platform deck at y {@value #DECK_Y}; office ring u {@value #OFFICE_U0}..{@value #OFFICE_U1}, v {@value #OFFICE_V0}..{@value #OFFICE_V1}. */
	public static final int DECK_Y = 4, OFFICE_U0 = 28, OFFICE_U1 = 46, OFFICE_V0 = 39, OFFICE_V1 = 46;
	/** Control room stairs: two wide at v 41..42, rising from u {@value #STAIR_U0} to the door at OFFICE_U0. */
	public static final int STAIR_U0 = 24, STAIR_V0 = 41;
	/** Express lift car (inside) under the deck: u {@value #XLIFT_U0}..+2, v {@value #XLIFT_V0}..+2; doors on v XLIFT_V0 - 1. */
	public static final int XLIFT_U0 = 39, XLIFT_V0 = 42;
	/** The master panel hangs on the office's back wall at this u (v OFFICE_V1 - 1, y DECK_Y + 2: eye height), facing in. */
	public static final int PANEL_U = 36;
	/** Dispatch bay: dock face on v {@value #DOCK_V}; the solid dock mass u {@value #DOCK_U0}..{@value #DOCK_U1}, v DOCK_V..47. */
	public static final int DOCK_V = 38, DOCK_U0 = 13, DOCK_U1 = 36;
	/** Floor cleared before the dock face for the trucks to back in (rows of the footprint short of DOCK_V). */
	public static final int DOCK_APRON = 8;
	/** The truck's trailer: inside u {@value #TRUCK_U0}..+3, v DOCK_V..{@value #TRUCK_V1}; walls round it, roof at y 4. */
	public static final int TRUCK_U0 = 22, TRUCK_V1 = 46;
	/** Inside the trailer this deep (v at least this) you are gone. */
	public static final int TRUCK_GONE_V = 42;
	/** Overflow: maze nodes are 2x2 at 4k+2..4k+3; bands between them stacks unless carved. */
	public static final int MAZE = 12;
	/**
	 * Collapsed aisle: the fallen racks, per column, as {y of the leaning rack (0 none), spilled-goods roll salt}. A pair
	 * of rows at (a, a + 1) falling toward +across pivots on its feet and lies at 45 degrees over a + 2 .. a + 5 (y 1..4),
	 * its top against the next pair; the way through is under it, two high at a + 4, a + 5. Mirrored toward -across.
	 * Returns the leaning rack's y at site column (x, z), or 0.
	 */
	public int fallen(Site s, int x, int z) {
		boolean alongX = l.racksAlongX(s.dx, s.dz);
		int along = alongX ? Level1Layout.local(x) : Level1Layout.local(z), across = alongX ? Level1Layout.local(z) : Level1Layout.local(x);
		if (along < 8 || along > 40) return 0;
		int a = along % 12;
		if (a >= 5 && a <= 7) return 0; // the cross aisles: no racks there to fall
		boolean up = s.variant % 2 == 0;
		if (up) {
			if (across < 7 || across > 22) return 0;
			int d = (across - 5) % 6 - 1; // a + 2 .. a + 5 -> 1..4
			return d >= 1 && d <= 4 ? d : 0;
		}
		if (across < 25 || across > 40) return 0;
		int d = Math.floorMod(29 - across, 6) + 1; // 28..25 -> 1..4 (pairs at 29-30, 35-36, 41-42 fall toward 24)
		return d >= 1 && d <= 4 ? d : 0;
	}

	/** A collapsed aisle's column that was a rack row's feet (goods spilled there). */
	public boolean fallenFeet(Site s, int x, int z) {
		boolean alongX = l.racksAlongX(s.dx, s.dz);
		int along = alongX ? Level1Layout.local(x) : Level1Layout.local(z), across = alongX ? Level1Layout.local(z) : Level1Layout.local(x);
		if (along < 8 || along > 40 || along % 12 >= 5 && along % 12 <= 7) return false;
		int m = across % 6;
		boolean up = s.variant % 2 == 0;
		return (m == 5 || m == 0) && (up ? across >= 5 && across <= 18 : across >= 29 && across <= 42);
	}
	/** Sorting line: the belt along u {@value #LINE_U0}..{@value #LINE_U1} at v {@value #LINE_V}, a feed at its start and a sorter at its end. */
	public static final int LINE_U0 = 5, LINE_U1 = 43, LINE_V = 30;
	/** Trailer camp: the trailer's walls on u 2..11 and v 4..8 of its cell (cell offsets). */
	public static final int TRAILER_U0 = 2, TRAILER_U1 = 11, TRAILER_V0 = 4, TRAILER_V1 = 8;

	// ---- odds ----

	/** Chance per district of a candidate of each kind before neighbours give way (tuned by tools/level1census). */
	private static final double BREAK_ROOM_P = 0.14, TRAILER_P = 0.14, SORTING_P = 0.09, SORTING_HALL_P = 0.35,
			OVERFLOW_P = 0.1, OVERFLOW_LOADING_P = 0.4, COLLAPSED_RACKS_P = 0.3, CONTROL_P = 0.016;
	/** Chance a Drainage district (off the landmark districts) has a sump. */
	private static final double SUMP_P = 0.8;
	/** The dispatch bay's district middle lies this far from the origin. */
	static final int DISPATCH_MIN = 1000, DISPATCH_MAX = 1400;

	private final Level1Layout l;
	private final ConcurrentHashMap<Long, Site> sites = new ConcurrentHashMap<>();
	private final ConcurrentHashMap<Long, Object> raw = new ConcurrentHashMap<>();
	private final ConcurrentHashMap<Long, Boolean> plain = new ConcurrentHashMap<>();
	private final ConcurrentHashMap<Long, long[]> mazes = new ConcurrentHashMap<>();
	private static final Site NONE = new Site(Kind.SUMP, 0, 0, 0, 0, 1, 1, 0, 0);
	private volatile @Nullable Site dispatch;
	private volatile boolean dispatchDone;

	public Level1Landmarks(Level1Layout layout) {
		this.l = layout;
	}

	public Level1Layout layout() { return l; }

	// ---- lookups ----

	/** The landmark whose footprint covers column (x, z), or null. */
	public @Nullable Site at(int x, int z) {
		Site s = district(Level1Layout.district(x), Level1Layout.district(z));
		return s != null && s.covers(x, z) ? s : null;
	}

	/** True inside a landmark's footprint (other generators skip these columns). */
	public boolean covers(int x, int z) {
		return at(x, z) != null;
	}

	/** The landmark of district (dx, dz) (a district-sized set piece or a sump), or null. */
	public @Nullable Site district(int dx, int dz) {
		long k = Level1Layout.key(dx, dz);
		Site s = sites.get(k);
		if (s == null) {
			if (sites.size() > 200_000) sites.clear();
			s = compute(dx, dz);
			sites.put(k, s == null ? NONE : s);
			return s;
		}
		return s == NONE ? null : s;
	}

	private @Nullable Site compute(int dx, int dz) {
		Site d = dispatch();
		if (d != null && d.dx == dx && d.dz == dz) return d;
		Kind k = candidate(dx, dz);
		if (k != null) {
			double pr = priority(dx, dz);
			for (int i = -1; i <= 1 && k != null; i++)
				for (int j = -1; j <= 1; j++) {
					if ((i != 0 || j != 0) && candidate(dx + i, dz + j) != null && priority(dx + i, dz + j) > pr) {
						k = null;
						break;
					}
				}
			if (k != null) return site(k, dx, dz);
		}
		if (sumpDistrict(dx, dz)) return site(Kind.SUMP, dx, dz);
		return null;
	}

	/** The district-sized set piece this district would hold before its neighbours are asked, or null. */
	private @Nullable Kind candidate(int dx, int dz) {
		long k = Level1Layout.key(dx, dz);
		Object o = raw.get(k);
		if (o == null) {
			if (raw.size() > 400_000) raw.clear();
			Kind c = computeCandidate(dx, dz);
			raw.put(k, c == null ? Boolean.FALSE : c);
			return c;
		}
		return o instanceof Kind c ? c : null;
	}

	private @Nullable Kind computeCandidate(int dx, int dz) {
		if (!eligible(dx, dz)) return null;
		Level1Layout.Region region = l.districtRegion(dx, dz);
		boolean racks = l.kind(dx, dz) == Level1Layout.Kind.RACKS;
		double r = l.roll(300, dx, dz);
		double acc = 0;
		// legendary first: a control room only where its sector has none closer to its landing (one a sector at most)
		if (r < (acc += CONTROL_P) && controlSector(dx, dz)) return Kind.CONTROL_ROOM;
		if (racks && r < (acc += COLLAPSED_RACKS_P)) return Kind.COLLAPSED_AISLE;
		if (r < (acc += region == Level1Layout.Region.MACHINE_HALL ? SORTING_HALL_P : SORTING_P)) return Kind.SORTING_LINE;
		if (!racks && r < (acc += region == Level1Layout.Region.LOADING ? OVERFLOW_LOADING_P : OVERFLOW_P)) return Kind.OVERFLOW;
		if (r < (acc += BREAK_ROOM_P)) return Kind.BREAK_ROOM;
		if (r < (acc += TRAILER_P)) return Kind.TRAILER_CAMP;
		return null;
	}

	/** One control room a sector at most: the district of the sector with the lowest roll takes it. */
	private boolean controlSector(int dx, int dz) {
		int sx = Math.floorDiv(dx, Level1Layout.SECTOR) * Level1Layout.SECTOR, sz = Math.floorDiv(dz, Level1Layout.SECTOR) * Level1Layout.SECTOR;
		double mine = l.roll(300, dx, dz);
		for (int i = 0; i < Level1Layout.SECTOR; i++)
			for (int j = 0; j < Level1Layout.SECTOR; j++)
				if ((sx + i != dx || sz + j != dz) && l.roll(300, sx + i, sz + j) < mine && eligible(sx + i, sz + j)) return false;
		return true;
	}

	/** A district a district-sized set piece may take: plain, not a landing's, a lift's or the dispatch bay's. */
	private boolean eligible(int dx, int dz) {
		if (l.landing(dx, dz) || l.lift(dx, dz) || nearLanding(dx, dz)) return false;
		Site d = dispatch();
		if (d != null && Math.abs(d.dx - dx) <= 1 && Math.abs(d.dz - dz) <= 1) return false;
		return plain(dx, dz);
	}

	private double priority(int dx, int dz) {
		Kind k = candidate(dx, dz);
		// rarer kinds win ties of placement: a control room never gives way to an epic
		return (k == Kind.CONTROL_ROOM ? 1 : 0) + l.roll(301, dx, dz);
	}

	private boolean sumpDistrict(int dx, int dz) {
		if (l.landing(dx, dz) || l.lift(dx, dz)) return false;
		if (l.districtRegion(dx, dz) != Level1Layout.Region.DRAINAGE) return false;
		return l.roll(310, dx, dz) < SUMP_P && sumpCell(dx, dz) != null;
	}

	/**
	 * The sump's pillar cell {ci, cj} in its district: any but the four round the middle pillar, the first that's flat
	 * enough (plainCell) from a rolled start, or null.
	 */
	private int @Nullable [] sumpCell(int dx, int dz) {
		int[] cells = {0, 1, 2, 3, 4, 7, 8, 11, 12, 13, 14, 15};
		int start = (int) (l.roll(311, dx, dz) * cells.length);
		for (int i = 0; i < cells.length; i++) {
			int c = cells[(start + i) % cells.length];
			int[] cell = {c % 4, c / 4};
			if (plainCell(dx, dz, cell)) return cell;
		}
		return null;
	}

	/** A landing district or one of the four beside it. */
	private boolean nearLanding(int dx, int dz) {
		return l.landing(dx, dz) || l.landing(dx + 1, dz) || l.landing(dx - 1, dz) || l.landing(dx, dz + 1) || l.landing(dx, dz - 1);
	}

	/** The district's floor and ceiling are the ordinary ones everywhere and no space shape cuts into it. */
	public boolean plain(int dx, int dz) {
		long k = Level1Layout.key(dx, dz);
		Boolean b = plain.get(k);
		if (b == null) {
			if (plain.size() > 400_000) plain.clear();
			b = l.plainDistrict(dx, dz);
			plain.put(k, b);
		}
		return b;
	}

	/**
	 * A sump's cell: its 7x7 floor is level (any height: Drainage's floors are sunk), five clear over it, no yard, the
	 * pit fits above the lowest floor.
	 */
	private boolean plainCell(int dx, int dz, int[] cell) {
		int cx = dx * Level1Layout.DISTRICT + cell[0] * 12 + 6, cz = dz * Level1Layout.DISTRICT + cell[1] * 12 + 6;
		int floor = l.floorY(cx, cz);
		if (floor - SUMP_AIR - SUMP_WATER - 1 < Level1Layout.LOWEST_FLOOR) return false;
		for (int x = cx - SUMP_R; x <= cx + SUMP_R; x++)
			for (int z = cz - SUMP_R; z <= cz + SUMP_R; z++)
				if (l.floorY(x, z) != floor || l.ceilingY(x, z) < floor + 5 || l.containerYard(x, z)) return false;
		return true;
	}

	// ---- sites ----

	private Site site(Kind kind, int dx, int dz) {
		int f = (int) (l.roll(320, dx, dz) * 4);
		int variant = (int) (l.roll(321, dx, dz) * 1024);
		return switch (kind) {
			case SUMP -> {
				int[] c = java.util.Objects.requireNonNull(sumpCell(dx, dz));
				int cx = c[0] * 12 + 6, cz = c[1] * 12 + 6;
				yield box(kind, dx, dz, 0, c[0] + c[1] * 4, cx - SUMP_R, cz - SUMP_R, cx + SUMP_R, cz + SUMP_R);
			}
			case BREAK_ROOM -> {
				// an outer cell, so the room stands well clear of the breaker pillar; the apron before its door
				Site at = new Site(kind, dx, dz, f, variant, 0, 0, 0, 0);
				int[] o = roomOrigin(at);
				int n = ROOM_HI - ROOM_LO;
				yield boxLocal(kind, dx, dz, f, variant, o[0], o[1], o[0] + n, o[1] + n + ROOM_APRON);
			}
			case TRAILER_CAMP -> {
				int[][] cells = {{0, 0}, {3, 0}, {0, 3}, {3, 3}, {1, 3}, {2, 0}};
				int[] c = cells[variant % cells.length];
				// the trailer plus a block of ground round it (its steps, the camp outside the door)
				yield box(kind, dx, dz, f, variant, c[0] * 12 + TRAILER_U0, c[1] * 12 + 2, c[0] * 12 + TRAILER_U1, c[1] * 12 + 11);
			}
			case SORTING_LINE -> box(kind, dx, dz, f, variant, LINE_U0 - 3, LINE_V - 2, LINE_U1 + 3, LINE_V + 3);
			case OVERFLOW -> box(kind, dx, dz, 0, variant, 2, 2, 47, 47);
			case COLLAPSED_AISLE -> {
				// rack rows stand two deep at across 6k+5, 6k+6; three pairs go over toward the pair at 23-24, which
				// stands: either 5-6, 11-12, 17-18 falling toward +across, or 41-42, 35-36, 29-30 toward -across.
				// f is the world facing the fallen racks rise toward (these sites are not turned)
				boolean alongX = l.racksAlongX(dx, dz);
				boolean up = variant % 2 == 0;
				int lo = up ? 5 : 25, hi = up ? 22 : 42;
				int fw = alongX ? (up ? 0 : 2) : (up ? 3 : 1);
				yield alongX ? box(kind, dx, dz, fw, variant, 8, lo, 40, hi) : box(kind, dx, dz, fw, variant, lo, 8, hi, 40);
			}
			case CONTROL_ROOM -> boxLocal(kind, dx, dz, f, variant, STAIR_U0, OFFICE_V0 - 1, OFFICE_U1, 47);
			case DISPATCH_BAY -> boxLocal(kind, dx, dz, f, variant, DOCK_U0, DOCK_V - DOCK_APRON, DOCK_U1, 47);
		};
	}

	/** A site whose footprint is the district-local box (unturned coordinates). */
	private static Site box(Kind kind, int dx, int dz, int f, int variant, int lx0, int lz0, int lx1, int lz1) {
		int x = dx * Level1Layout.DISTRICT, z = dz * Level1Layout.DISTRICT;
		return new Site(kind, dx, dz, f, variant, x + lx0, z + lz0, x + lx1, z + lz1);
	}

	/** A site whose footprint is the site-frame box (u0..u1, v0..v1) turned f quarters. */
	private static Site boxLocal(Kind kind, int dx, int dz, int f, int variant, int u0, int v0, int u1, int v1) {
		int[] a = local(f, u0, v0), b = local(f, u1, v1);
		return box(kind, dx, dz, f, variant, Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]), Math.max(a[1], b[1]));
	}

	// ---- the dispatch bay ----

	/** The dispatch bay, the once-a-world way out (null in the odd world where no district fits). */
	public @Nullable Site dispatch() {
		if (!dispatchDone) {
			synchronized (this) {
				if (!dispatchDone) {
					dispatch = findDispatch();
					dispatchDone = true;
				}
			}
		}
		return dispatch;
	}

	private @Nullable Site findDispatch() {
		for (int k = 0; k < 64; k++) {
			double a = l.roll(330, k, 0) * Math.PI * 2, dist = DISPATCH_MIN + l.roll(331, k, 0) * (DISPATCH_MAX - DISPATCH_MIN);
			int dx = Level1Layout.district((int) Math.round(Math.cos(a) * dist)), dz = Level1Layout.district((int) Math.round(Math.sin(a) * dist));
			if (l.landing(dx, dz) || l.lift(dx, dz) || nearLanding(dx, dz) || !plain(dx, dz)) continue;
			int f = (int) (l.roll(332, k, 0) * 4);
			return boxLocal(Kind.DISPATCH_BAY, dx, dz, f, k, DOCK_U0, DOCK_V - DOCK_APRON, DOCK_U1, 47);
		}
		return null;
	}

	// ---- the overflow's maze ----

	/**
	 * True where an overflow district's goods stand (a column of stacks), false on its paths. The maze: 12 x 12 nodes
	 * (2x2 at local 4k+2..4k+3), joined by a random spanning tree; the band between two joined nodes is cut through, a
	 * few extra cuts make loops, the edge ring (local 0..1) and the plaza round the breaker pillar stay clear.
	 */
	public boolean stack(Site s, int x, int z) {
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		if (lx < 2 || lz < 2) return false;
		if (lx >= 21 && lx <= 28 && lz >= 21 && lz <= 28) return false;
		int mx = lx - 2, mz = lz - 2;
		int ix = mx / 4, iz = mz / 4, ox = mx % 4, oz = mz % 4;
		boolean nodeX = ox < 2, nodeZ = oz < 2;
		if (nodeX && nodeZ) return false;
		if (!nodeX && !nodeZ) return true;
		long[] m = maze(s);
		if (!nodeX) return ix >= MAZE - 1 || !bit(m, ix * MAZE + iz, 0); // band east of node (ix, iz)
		return iz >= MAZE - 1 || !bit(m, ix * MAZE + iz, 1); // band south of node (ix, iz)
	}

	private static boolean bit(long[] m, int node, int dir) {
		int b = node * 2 + dir;
		return (m[b >> 6] >>> (b & 63) & 1) != 0;
	}

	private long[] maze(Site s) {
		long key = Level1Layout.key(s.dx, s.dz);
		long[] m = mazes.get(key);
		if (m != null) return m;
		m = new long[(MAZE * MAZE * 2 + 63) / 64];
		java.util.SplittableRandom rnd = new java.util.SplittableRandom(l.random(340, s.dx, s.dz));
		boolean[] seen = new boolean[MAZE * MAZE];
		int[] stack = new int[MAZE * MAZE];
		int sp = 0;
		stack[sp++] = 5 * MAZE + 5;
		seen[5 * MAZE + 5] = true;
		int[] order = new int[4];
		while (sp > 0) {
			int n = stack[sp - 1], ix = n / MAZE, iz = n % MAZE;
			int c = 0;
			int[][] nb = {{ix + 1, iz}, {ix - 1, iz}, {ix, iz + 1}, {ix, iz - 1}};
			for (int i = 0; i < 4; i++) {
				int[] q = nb[i];
				if (q[0] >= 0 && q[0] < MAZE && q[1] >= 0 && q[1] < MAZE && !seen[q[0] * MAZE + q[1]]) order[c++] = i;
			}
			if (c == 0) {
				sp--;
				continue;
			}
			int i = order[rnd.nextInt(c)];
			int[] q = nb[i];
			cut(m, ix, iz, q[0], q[1]);
			seen[q[0] * MAZE + q[1]] = true;
			stack[sp++] = q[0] * MAZE + q[1];
		}
		// loops, and ways in from the edge ring on every side
		for (int i = 0; i < 18; i++) {
			int ix = rnd.nextInt(MAZE - 1), iz = rnd.nextInt(MAZE - 1);
			if (rnd.nextBoolean()) cut(m, ix, iz, ix + 1, iz);
			else cut(m, ix, iz, ix, iz + 1);
		}
		if (mazes.size() > 4096) mazes.clear();
		mazes.put(key, m);
		return m;
	}

	private static void cut(long[] m, int ax, int az, int bx, int bz) {
		int node, dir;
		if (ax != bx) {
			node = Math.min(ax, bx) * MAZE + az;
			dir = 0;
		} else {
			node = ax * MAZE + Math.min(az, bz);
			dir = 1;
		}
		int b = node * 2 + dir;
		m[b >> 6] |= 1L << (b & 63);
	}

	/** The overflow's stack height at a column: goods up to y 6..8 (never the ceiling). */
	public int stackTop(int x, int z) {
		double r = l.roll(341, x, z);
		return r < 0.25 ? 6 : r < 0.6 ? 7 : 8;
	}

	// ---- exits ----

	/** The sump's centre column {x, z} of a SUMP site. */
	public static int[] sumpCentre(Site s) {
		return new int[] {(s.x0 + s.x1) / 2, (s.z0 + s.z1) / 2};
	}

	/** The express lift's car centre {x, z} of a CONTROL_ROOM site. */
	public static int[] expressLift(Site s) {
		return s.xz(XLIFT_U0 + 1, XLIFT_V0 + 1);
	}

	/**
	 * The nearest landmark of a kind to column (x, z), searching rings of districts out to {@code rings} (the dispatch
	 * bay: the world's one, wherever it is), or null.
	 */
	public @Nullable Site nearest(Kind kind, int x, int z, int rings) {
		if (kind == Kind.DISPATCH_BAY) return dispatch();
		int cx = Level1Layout.district(x), cz = Level1Layout.district(z);
		Site best = null;
		long bestD = Long.MAX_VALUE;
		for (int r = 0; r <= rings; r++) {
			long near = (long) Math.max(0, r - 1) * Level1Layout.DISTRICT;
			if (best != null && near * near > bestD) break;
			for (int i = cx - r; i <= cx + r; i++)
				for (int j = cz - r; j <= cz + r; j++) {
					if (Math.max(Math.abs(i - cx), Math.abs(j - cz)) != r) continue;
					Site s = district(i, j);
					if (s == null || s.kind != kind) continue;
					long dx = s.centreX() - x, dz = s.centreZ() - z, d = dx * dx + dz * dz;
					if (d < bestD) {
						bestD = d;
						best = s;
					}
				}
		}
		return best;
	}

	/**
	 * Where to stand at the dispatch bay, facing its truck: {x, feet y, z, yaw} (block centre, on the hazard paint
	 * before the trailer's door), or null when the world has none.
	 */
	public double @Nullable [] dispatchStand() {
		Site s = dispatch();
		if (s == null) return null;
		int[] at = s.xz(TRUCK_U0 + 1, DOCK_V - 2), to = s.xz(TRUCK_U0 + 1, DOCK_V + 1);
		double yaw = Math.toDegrees(Math.atan2(-(to[0] - at[0]), to[1] - at[1]));
		return new double[] {at[0] + 0.5, l.floorY(at[0], at[1]) + 1, at[1] + 0.5, yaw};
	}

	/** The trailer's mouth {x, z} (inside its door) of the DISPATCH_BAY site. */
	public static int[] truck(Site s) {
		return s.xz(TRUCK_U0 + 1, DOCK_V + 1);
	}
}
