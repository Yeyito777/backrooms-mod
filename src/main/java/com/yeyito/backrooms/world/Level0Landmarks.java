package com.yeyito.backrooms.world;

import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/**
 * Level 0's landmarks: rare one-off set pieces people remember and find their way by. Like {@link Level0Layout} this is
 * a pure function of the seed and a column, with no Minecraft types (tools/level0map marks them on its maps); the blocks
 * come from {@link Level0LandmarkBlocks}.
 *
 * <p>The plane is cut into {@value #CELL}-block cells. A cell holds at most one landmark: a roll picks whether it has
 * one and which kind, then the nearest room around a random point that suits the kind becomes its site. Nothing lands
 * within {@value #SPAWN_CLEAR} blocks of the origin (the spawn is near it). Stairwells, the one landmark that is a way
 * out, are rarer and never within {@value #STAIRWELL_MIN} blocks of the origin, but one is always placed between
 * {@value #STAIRWELL_MIN} and {@value #STAIRWELL_MAX} so a lost player can find it.
 *
 * <ul>
 * <li>CHAIRS: a room full of office chairs in rows, all facing one blank wall.</li>
 * <li>LAMP: a big hall gone dark, every light in and around it dead; in the middle a desk with a lamp on, a chair
 *     pulled out.</li>
 * <li>STAIRWELL: a concrete stair core standing in a room, an exit sign over its door; the stairs only go down, six
 *     flights into the dark below the floor, and the bottom takes you to the next level.</li>
 * <li>FLOODED: an office sunk two blocks below the floor and full of standing water, its desks drowned.</li>
 * <li>SEALED: a small room walled up on every side; a crack in one wall shows a made bed (or a chair turned to the
 *     crack) under the only light.</li>
 * </ul>
 */
public final class Level0Landmarks {
	public enum Kind { CHAIRS, LAMP, STAIRWELL, FLOODED, SEALED, CAMP, DOORS, STAIRS, RECEPTION }

	/** Horizontal steps in Level0Props.Dir order: south, west, north, east (each one clockwise of the last, seen from above). */
	public static final int[][] DIRS = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};

	/**
	 * A landmark: its kind, the room it takes ({x0, xl, z0, zl} as {@link Level0Layout#room}: walls on x0 and x0 + xl,
	 * the interior between), a direction {@code dir} (index into {@link #DIRS}), an anchor column (ax, az) and a variant.
	 * CHAIRS: dir is where the chairs look. LAMP: the anchor is the desk, dir its front (where the chair is). STAIRWELL: the anchor is the core's inner
	 * corner, dir its "down the first flight" axis (see {@link #local}). SEALED: the anchor is the crack, dir points into
	 * the room, variant 0 a bed, 1 a chair.
	 */
	public record Site(Kind kind, int x0, int xl, int z0, int zl, int dir, int ax, int az, int variant) {
		public boolean interior(int x, int z) {
			return x > x0 && x < x0 + xl && z > z0 && z < z0 + zl;
		}

		/** On the room's walls (the lattice lines around it, corners included). */
		public boolean ring(int x, int z) {
			return x >= x0 && x <= x0 + xl && z >= z0 && z <= z0 + zl && !interior(x, z);
		}

		public int centreX() { return x0 + xl / 2; }
		public int centreZ() { return z0 + zl / 2; }

		/** Stairwell: core-local {u, v} of a world column. */
		public int[] local(int x, int z) {
			int[] v = DIRS[dir], u = DIRS[(dir + 3) % 4];
			int dx = x - ax, dz = z - az;
			return new int[] {dx * u[0] + dz * u[1], dx * v[0] + dz * v[1]};
		}

		/** Stairwell: the world column {x, z} of core-local (u, v). */
		public int[] world(int u, int v) {
			int[] vd = DIRS[dir], ud = DIRS[(dir + 3) % 4];
			return new int[] {ax + u * ud[0] + v * vd[0], az + u * ud[1] + v * vd[1]};
		}

		/** Where someone stands to see it (feet column) and the direction to look (index into DIRS). */
		public int[] view() {
			return switch (kind) {
				case STAIRWELL -> {
					int[] w = world(0, -3);
					yield new int[] {w[0], w[1], dir};
				}
				case SEALED -> new int[] {ax - DIRS[dir][0], az - DIRS[dir][1], dir};
				case CHAIRS -> {
					int[] d = DIRS[dir];
					int depth = d[0] != 0 ? xl - 1 : zl - 1;
					yield new int[] {centreX() - d[0] * (depth / 2 - 1), centreZ() - d[1] * (depth / 2 - 1), dir};
				}
				default -> new int[] {centreX(), centreZ(), 0};
			};
		}
	}

	/** Cell size; a cell's site and everything it touches stay inside the cell. */
	public static final int CELL = 256;
	/** Chance a cell has a landmark at all. */
	private static final double CHANCE = 0.95;
	static final int SPAWN_CLEAR = 160, STAIRWELL_MIN = 400, STAIRWELL_MAX = 700;
	/** Lights within this many blocks of a LAMP's light are dead. */
	public static final int LAMP_DARK = 20;
	/** Stairwell core: inner {@value #CORE_U} x {@value #CORE_V}, two flights of {@value #FLIGHT} beside a one-block well. */
	public static final int CORE_U = 5, CORE_V = 7, FLIGHT = 5, FLIGHTS = 6;
	/** The stairwell's bottom landing's floor block. */
	public static final int STAIRWELL_BOTTOM = -FLIGHT * FLIGHTS;

	/**
	 * The finer grid of epic set pieces (CAMP, DOORS, STAIRS; design/rarity/WORLD.md): at most one per {@value #MINOR}-block
	 * cell, never touching a landmark of the {@value #CELL} grid or the reception.
	 */
	public static final int MINOR = 128;
	private static final double MINOR_CHANCE = 0.62;
	/** The reception (mythical): once per world, its centre {@value #RECEPTION_MIN}-{@value #RECEPTION_MAX} blocks from the origin. */
	static final int RECEPTION_MIN = 1000, RECEPTION_MAX = 1400;
	/**
	 * Reception footprint: walls on the lines x0, x0 + xl, z0, z0 + zl; the inside {@value #RECEPTION_W} - 1 across and
	 * {@value #RECEPTION_D} - 1 deep, its ceiling at {@value #RECEPTION_CEIL}. dir points at the front (the glass wall).
	 */
	public static final int RECEPTION_W = 20, RECEPTION_D = 28, RECEPTION_CEIL = 9;
	/** Hall of doors: a locked door every {@value #DOOR_STEP} blocks down both walls of a corridor at least {@value #HALL_MIN} long. */
	public static final int DOOR_STEP = 4, HALL_MIN = 24, HALL_MAX = 44;
	/** Stairs to nowhere: {@value #STAIRS_W} wide, rising {@value #STAIRS_STEPS} steps into the ceiling, then a solid block. */
	public static final int STAIRS_W = 2, STAIRS_STEPS = 4;

	private final Level0Layout l;
	private final ConcurrentHashMap<Long, Site> sites = new ConcurrentHashMap<>();
	private final ConcurrentHashMap<Long, Site> minors = new ConcurrentHashMap<>();
	private volatile @Nullable Site reception;
	private volatile int @Nullable [] receptionDoors;
	private volatile int @Nullable [] extraDoor;
	private volatile boolean receptionDone;
	private static final Site NONE = new Site(null, 0, 0, 0, 0, 0, 0, 0, 0);
	private volatile Site forced;
	private volatile long forcedCell = Long.MIN_VALUE;

	public Level0Landmarks(Level0Layout layout) {
		this.l = layout;
	}

	public Level0Layout layout() { return l; }

	// ---- lookups ----

	/**
	 * The landmark whose room (walls included) or LAMP darkness covers column (x, z), or null: the reception, a landmark
	 * of the {@value #CELL} grid, or an epic set piece of the {@value #MINOR} grid.
	 */
	public @Nullable Site at(int x, int z) {
		Site r = reception();
		if (r != null && covers(r, x, z)) return r;
		Site s = site(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
		if (s != null && covers(s, x, z)) return s;
		Site m = minor(Math.floorDiv(x, MINOR), Math.floorDiv(z, MINOR));
		return m != null && covers(m, x, z) ? m : null;
	}

	private static boolean covers(Site s, int x, int z) {
		if (s.kind == Kind.LAMP) {
			long dx = x - s.ax, dz = z - s.az;
			return dx * dx + dz * dz <= (long) LAMP_DARK * LAMP_DARK || s.ring(x, z);
		}
		return s.ring(x, z) || s.interior(x, z);
	}

	/**
	 * True where a landmark replaces the room's props (Level0Props leaves the column empty): every landmark's
	 * interior, and the walls of a SEALED room (its doorways walled up), a CAMP (boarded up) and the reception.
	 */
	public boolean claims(int x, int z) {
		Site s = at(x, z);
		return s != null && (s.interior(x, z) || (s.ring(x, z) && (s.kind == Kind.SEALED || s.kind == Kind.CAMP || s.kind == Kind.RECEPTION)));
	}

	/** The nearest landmark of a kind to (x, z), looking up to {@code cells} cells away; null if none. */
	public @Nullable Site find(Kind kind, int x, int z, int cells) {
		if (kind == Kind.RECEPTION) return reception();
		boolean minor = minor(kind);
		int size = minor ? MINOR : CELL, n = minor ? cells * (CELL / MINOR) : cells;
		int ci = Math.floorDiv(x, size), cj = Math.floorDiv(z, size);
		Site best = null;
		long bestD = Long.MAX_VALUE;
		for (int i = ci - n; i <= ci + n; i++) {
			for (int j = cj - n; j <= cj + n; j++) {
				Site s = minor ? minor(i, j) : site(i, j);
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

	/** {@link #find} for a seed, within 6 cells (about 1500 blocks). */
	public static Site find(long seed, Kind kind, int x, int z) {
		return new Level0Landmarks(new Level0Layout(seed)).find(kind, x, z, 6);
	}

	/** The landmark of cell (i, j), or null. */
	public Site site(int i, int j) {
		long key = ((long) i << 32) ^ (j & 0xFFFFFFFFL);
		Site s = sites.get(key);
		if (s == null) {
			s = compute(i, j);
			if (sites.size() > 4096) sites.clear();
			sites.put(key, s == null ? NONE : s);
		}
		return s == NONE ? null : s;
	}

	// ---- placement ----

	private Site compute(int i, int j) {
		forced();
		if (forcedCell == key(i, j)) return forced;
		double r = l.roll(600, i, j);
		if (r >= CHANCE) return null;
		int px = i * CELL + 64 + (int) (l.roll(601, i, j) * 128), pz = j * CELL + 64 + (int) (l.roll(602, i, j) * 128);
		Kind kind = pick(l.region(px, pz), l.roll(603, i, j));
		Site s = search(kind, px, pz, i, j);
		if (s == null) return null;
		double d = Math.hypot(s.centreX(), s.centreZ());
		if (d < SPAWN_CLEAR || (kind == Kind.STAIRWELL && d < STAIRWELL_MIN)) return null;
		Site rec = reception();
		return rec != null && overlaps(rec, s) ? null : s;
	}

	private static boolean minor(Kind kind) {
		return kind == Kind.CAMP || kind == Kind.DOORS || kind == Kind.STAIRS;
	}

	/** The epic set piece of {@value #MINOR}-cell (i, j), or null. */
	public @Nullable Site minor(int i, int j) {
		long key = key(i, j);
		Site s = minors.get(key);
		if (s == null) {
			s = computeMinor(i, j);
			if (minors.size() > 8192) minors.clear();
			minors.put(key, s == null ? NONE : s);
		}
		return s == NONE ? null : s;
	}

	private @Nullable Site computeMinor(int i, int j) {
		if (l.roll(700, i, j) >= MINOR_CHANCE) return null;
		int ox = i * MINOR, oz = j * MINOR;
		int px = ox + 24 + (int) (l.roll(701, i, j) * 80), pz = oz + 24 + (int) (l.roll(702, i, j) * 80);
		Kind kind = pickMinor(l.region(px, pz), l.roll(703, i, j));
		Site s = kind == Kind.DOORS ? hall(px, pz, ox, oz) : search(kind, px, pz, ox, oz, MINOR);
		if (s == null || Math.hypot(s.centreX(), s.centreZ()) < SPAWN_CLEAR) return null;
		Site big = site(Math.floorDiv(ox, CELL), Math.floorDiv(oz, CELL));
		if (big != null && overlaps(big, s)) return null;
		Site r = reception();
		return r != null && overlaps(r, s) ? null : s;
	}

	private static Kind pickMinor(Level0Layout.Region region, double r) {
		double camp = 3.5, doors = 5, stairs = 3;
		switch (region) {
			case STORAGE, OLD -> camp *= 1.5;
			case OFFICE -> doors *= 1.5;
			case DEAD -> stairs *= 1.5;
			default -> {}
		}
		r *= camp + doors + stairs;
		return r < camp ? Kind.CAMP : r < camp + doors ? Kind.DOORS : Kind.STAIRS;
	}

	/** {lo x, hi x, lo z, hi z} a site touches: its room and walls, a LAMP's dark circle too. */
	private static int[] bounds(Site s) {
		if (s.kind == Kind.LAMP) return new int[] {Math.min(s.x0, s.ax - LAMP_DARK), Math.max(s.x0 + s.xl, s.ax + LAMP_DARK),
				Math.min(s.z0, s.az - LAMP_DARK), Math.max(s.z0 + s.zl, s.az + LAMP_DARK)};
		return new int[] {s.x0, s.x0 + s.xl, s.z0, s.z0 + s.zl};
	}

	/** The two sites come within 2 blocks of each other. */
	private static boolean overlaps(Site a, Site b) {
		int[] p = bounds(a), q = bounds(b);
		return p[0] - 2 <= q[1] && q[0] - 2 <= p[1] && p[2] - 2 <= q[3] && q[2] - 2 <= p[3];
	}

	// ---- the reception ----

	/** The reception, the once-a-world way out by the front door (null in the odd world where none fits). */
	public @Nullable Site reception() {
		if (!receptionDone) {
			synchronized (this) {
				if (!receptionDone) {
					computeReception();
					receptionDone = true;
				}
			}
		}
		return reception;
	}

	/**
	 * The reception's ways in from the maze, per side (DIRS order: 0 south line z0 + zl, 1 west x0, 2 north z0, 3 east
	 * x0 + xl): the offset along the side of a two-wide doorway's first column, or -1. The front (side dir) has none.
	 */
	public int[] receptionDoors() {
		reception();
		int[] d = receptionDoors;
		return d == null ? new int[] {-1, -1, -1, -1} : d;
	}

	/** Keep the original doors. Only a lobby cut off from the maze needs another opening. */
	boolean receptionWayIn(Site s, int side, int k) {
		int[] doors = receptionDoors();
		int d = doors[side];
		if (d >= 0 && (k == d || k == d + 1)) return true;
		int[] extra = extraDoor;
		if (extra == null) extraDoor = extra = extraDoor(s, doors);
		return extra.length != 0 && side == extra[0] && (k == extra[1] || k == extra[1] + 1);
	}

	/** The glass front stands at depth 3. A side opening further forward leads only to daylight. */
	private static int depth(Site s, int side, int k) {
		if ((side & 1) == (s.dir & 1)) return RECEPTION_D;
		return s.dir == 0 || s.dir == 3 ? RECEPTION_D - k : k;
	}

	/** Can the maze outside this door be reached without going through the space the reception replaced? */
	private boolean connects(Site s, int side, int k) {
		int x = side == 1 ? s.x0 - 1 : side == 3 ? s.x0 + s.xl + 1 : s.x0 + k;
		int z = side == 2 ? s.z0 - 1 : side == 0 ? s.z0 + s.zl + 1 : s.z0 + k;
		return l.reaches(x, z, 128, 0, (a, b) -> covers(s, a, b));
	}

	private int[] extraDoor(Site s, int[] doors) {
		for (int side = 0; side < 4; side++) {
			int k = doors[side];
			if (k >= 0 && (depth(s, side, k) > 3 || depth(s, side, k + 1) > 3) && connects(s, side, k)) return new int[0];
		}
		for (int side = 0; side < 4; side++) {
			if (side == s.dir) continue;
			int k = receptionDoor(s, side, true);
			if (k >= 0) return new int[] {side, k};
		}
		return new int[0];
	}

	private void computeReception() {
		for (int k = 0; k < 24; k++) {
			double a = l.roll(720, k, 0) * Math.PI * 2, dist = RECEPTION_MIN + l.roll(721, k, 0) * (RECEPTION_MAX - RECEPTION_MIN);
			int cx = (int) Math.round(Math.cos(a) * dist), cz = (int) Math.round(Math.sin(a) * dist);
			int dir = (int) (l.roll(722, k, 0) * 4);
			boolean deepX = DIRS[dir][0] != 0;
			int xl = deepX ? RECEPTION_D : RECEPTION_W, zl = deepX ? RECEPTION_W : RECEPTION_D;
			Site s = new Site(Kind.RECEPTION, cx - xl / 2, xl, cz - zl / 2, zl, dir, cx, cz, 0);
			int[] doors = new int[4];
			int n = 0;
			for (int side = 0; side < 4; side++) {
				doors[side] = side == dir ? -1 : receptionDoor(s, side, false);
				if (doors[side] >= 0) n++;
			}
			if (n < 2) continue;
			receptionDoors = doors;
			reception = s;
			return;
		}
	}

	/** A two-wide way in on one side, as near its middle as the maze outside allows (level floor, room to walk on), or -1. */
	private int receptionDoor(Site s, int side, boolean extra) {
		boolean alongX = side == 0 || side == 2;
		int len = alongX ? s.xl : s.zl;
		int[] out = DIRS[side];
		for (int t = 0; t < len; t++) {
			int k = len / 2 - 1 + ((t & 1) == 0 ? t / 2 : -(t + 1) / 2);
			if (k < 2 || k + 1 > len - 2) continue;
			// Keep both columns of a new opening in one chunk, even when its neighbours are already saved.
			if (extra && Math.floorMod((alongX ? s.x0 : s.z0) + k, 16) == 15) continue;
			boolean ok = true;
			for (int c = k; c <= k + 1 && ok; c++) {
				int x = alongX ? s.x0 + c : side == 3 ? s.x0 + s.xl : s.x0;
				int z = alongX ? (side == 0 ? s.z0 + s.zl : s.z0) : s.z0 + c;
				if (extra) {
					// Allow a step down into the lobby. Leave the glass and the closed lift doors alone.
					int v = depth(s, side, c), ox = x + out[0], oz = z + out[1];
					ok = v > 3 && v != 16 && v != 17 && v != 21 && v != 22 && !l.wall(ox, oz) && l.floorY(ox, oz) <= 1;
					continue;
				}
				for (int step = 1; step <= 2 && ok; step++) {
					int ox = x + out[0] * step, oz = z + out[1] * step;
					ok = !l.wall(ox, oz) && !l.step(ox, oz) && l.floorY(ox, oz) == Level0Layout.FLOOR_Y && !l.pillarField(ox, oz);
				}
			}
			if (ok && (!extra || connects(s, side, k))) return k;
		}
		return -1;
	}

	// ---- the hall of doors ----

	/** A stretch of long corridor near (px, pz), level and lit the same all along, inside the cell: a hall of doors. */
	private @Nullable Site hall(int px, int pz, int ox, int oz) {
		int[] offs = {0, 16, -16, 32, -32};
		for (int t = 0; t <= 48; t++) {
			for (int sgn = -1; sgn <= 1; sgn += 2) {
				if (t == 0 && sgn > 0) continue;
				for (int off : offs) {
					Site s = hallAt(px + off, pz + sgn * t, ox, oz);
					if (s == null) s = hallAt(px + sgn * t, pz + off, ox, oz);
					if (s != null) return s;
				}
			}
		}
		return null;
	}

	private @Nullable Site hallAt(int x, int z, int ox, int oz) {
		if (!l.corridor(x, z)) return null;
		boolean alongX = l.corridor(x + 1, z) || l.corridor(x - 1, z);
		int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1;
		int a = 0, b = 0;
		while (a > -HALL_MAX && l.corridor(x + (a - 1) * dx, z + (a - 1) * dz)) a--;
		while (b < HALL_MAX && l.corridor(x + (b + 1) * dx, z + (b + 1) * dz)) b++;
		if (b - a + 1 < HALL_MIN) return null;
		if (b - a + 1 > HALL_MAX) {   // keep the middle HALL_MAX
			int mid = (a + b) / 2;
			a = mid - HALL_MAX / 2;
			b = a + HALL_MAX - 1;
		}
		int sx = x + a * dx, sz = z + a * dz, len = b - a + 1;
		int floor = l.floorY(sx, sz), ceil = l.ceilingY(sx, sz);
		for (int k = 0; k < len; k++) {
			int cx = sx + k * dx, cz = sz + k * dz;
			if (l.floorY(cx, cz) != floor || l.ceilingY(cx, cz) != ceil || l.step(cx, cz) || l.topY(cx, cz) != ceil || l.pillarField(cx, cz)) return null;
		}
		Site s = alongX ? new Site(Kind.DOORS, sx - 1, len + 1, sz - 1, 2, 3, 0, 0, 0) : new Site(Kind.DOORS, sx - 1, 2, sz - 1, len + 1, 0, 0, 0, 0);
		if (!inside(s, ox, oz, MINOR)) return null;
		// The exit: the door nearest the middle on the low side (z0 or x0 line).
		int ek = doorNear(s, len / 2);
		int ex = alongX ? s.x0 + ek : s.x0, ez = alongX ? s.z0 : s.z0 + ek;
		if (!hallDoor(s, ex, ez)) return new Site(Kind.DOORS, s.x0, s.xl, s.z0, s.zl, s.dir, 0, 0, 0);
		return new Site(Kind.DOORS, s.x0, s.xl, s.z0, s.zl, s.dir, ex, ez, 1);
	}

	/** The door offset (along the hall, from x0 or z0) nearest k. */
	private static int doorNear(Site s, int k) {
		int i = Math.max(1, Math.round((k - 2) / (float) DOOR_STEP));
		return 2 + i * DOOR_STEP;
	}

	/** Along offset of a hall wall column from the hall's start line. */
	public static int hallOffset(Site s, int x, int z) {
		return s.dir == 3 ? x - s.x0 : z - s.z0;
	}

	/**
	 * A hall of doors has a locked door in this wall column (one of its two long walls, every DOOR_STEP from 2): a
	 * straight run of plain wall (no thin wall or window), not across the corridor from the exit door. Variant 1 sites
	 * have the exit at (ax, az), an exit sign over it.
	 */
	public boolean hallDoor(Site s, int x, int z) {
		if (s.kind != Kind.DOORS || !s.ring(x, z)) return false;
		boolean alongX = s.dir == 3;
		boolean onSide = alongX ? (z == s.z0 || z == s.z0 + s.zl) : (x == s.x0 || x == s.x0 + s.xl);
		int k = hallOffset(s, x, z), len = alongX ? s.xl : s.zl;
		if (!onSide || k < 2 || k > len - 2 || (k - 2) % DOOR_STEP != 0) return false;
		if (s.variant == 1 && k == hallOffset(s, s.ax, s.az) && !(x == s.ax && z == s.az)) return false;   // across from the exit
		int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1;
		if (!l.wall(x, z) || !l.wall(x - dx, z - dz) || !l.wall(x + dx, z + dz) || l.window(x, z) != null) return false;
		return true;
	}

	/** The hall's exit door: a door with an exit sign over it, which a keycard opens. */
	public boolean hallExit(Site s, int x, int z) {
		return s.kind == Kind.DOORS && s.variant == 1 && x == s.ax && z == s.az;
	}

	private static long key(int i, int j) {
		return ((long) i << 32) ^ (j & 0xFFFFFFFFL);
	}

	/** The guaranteed stairwell: the first of a few points 450-600 blocks out in random directions that holds one. */
	private void forced() {
		if (forced != null || forcedCell == Long.MIN_VALUE + 1) return;
		synchronized (this) {
			if (forced != null || forcedCell == Long.MIN_VALUE + 1) return;
			for (int k = 0; k < 32; k++) {
				double a = l.roll(610, k, 0) * Math.PI * 2, dist = 450 + l.roll(611, k, 0) * 150;
				int x = (int) Math.round(Math.cos(a) * dist), z = (int) Math.round(Math.sin(a) * dist);
				int i = Math.floorDiv(x, CELL), j = Math.floorDiv(z, CELL);
				int px = Math.clamp(x, i * CELL + 64, i * CELL + 192), pz = Math.clamp(z, j * CELL + 64, j * CELL + 192);
				Site s = search(Kind.STAIRWELL, px, pz, i, j);
				if (s == null) continue;
				double d = Math.hypot(s.centreX(), s.centreZ());
				if (d < STAIRWELL_MIN || d > STAIRWELL_MAX) continue;
				forcedCell = key(i, j);
				forced = s;
				return;
			}
			forcedCell = Long.MIN_VALUE + 1;
		}
	}

	private static Kind pick(Level0Layout.Region region, double r) {
		double[] w = {3, 3, 1.5, 3, 3}; // CHAIRS, LAMP, STAIRWELL, FLOODED, SEALED
		switch (region) {
			case OFFICE -> w[0] *= 2;
			case DEAD -> w[1] *= 2;
			case FLOODED -> w[3] *= 3;
			case OLD -> w[4] *= 2;
			default -> {}
		}
		double sum = 0;
		for (double v : w) sum += v;
		r *= sum;
		for (int k = 0; k < w.length; k++) {
			if (r < w[k]) return Kind.values()[k];
			r -= w[k];
		}
		return Kind.SEALED;
	}

	/** The room nearest (px, pz), within 24 blocks (48 for a lamp), that suits the kind, as a site; the site must stay inside cell (i, j). */
	private @Nullable Site search(Kind kind, int px, int pz, int i, int j) {
		return search(kind, px, pz, i * CELL, j * CELL, CELL);
	}

	private @Nullable Site search(Kind kind, int px, int pz, int ox, int oz, int size) {
		int reach = kind == Kind.LAMP ? 48 : 24;   // big enough halls are few: the lamp looks further for one
		for (int rad = 0; rad <= reach; rad += 4) {
			for (int dx = -rad; dx <= rad; dx += 4) {
				for (int dz = -rad; dz <= rad; dz += 4) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != rad) continue;
					int[] room = l.room(px + dx, pz + dz);
					if (room == null) continue;
					Site s = fit(kind, room);
					if (s != null && inside(s, ox, oz, size)) return s;
				}
			}
		}
		return null;
	}

	/** The site, with a LAMP's dark circle, stays inside the cell of {@code size} at (ox, oz), a block clear of its edges. */
	private static boolean inside(Site s, int ox, int oz, int size) {
		int[] b = bounds(s);
		return b[0] - 1 >= ox && b[1] + 1 < ox + size && b[2] - 1 >= oz && b[3] + 1 < oz + size;
	}

	private Site fit(Kind kind, int[] room) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		int w = xl - 1, d = zl - 1;
		if (openings(room) == 0) return null;
		if (minor(kind) || kind == Kind.LAMP ? !level(room) : !plain(room)) return null;
		return switch (kind) {
			case CHAIRS -> w >= 6 && d >= 6 ? new Site(kind, x0, xl, z0, zl, blankestSide(room), 0, 0, 0) : null;
			case LAMP -> w >= 9 && d >= 9 ? lamp(room) : null;
			case FLOODED -> w >= 5 && d >= 5 ? new Site(kind, x0, xl, z0, zl, 0, 0, 0, 0) : null;
			case SEALED -> w >= 3 && d >= 3 && w <= 7 && d <= 7 ? sealed(room) : null;
			case STAIRWELL -> stairwell(room);
			case CAMP -> w >= 3 && d >= 3 && w <= 7 && d <= 7 ? camp(room) : null;
			case STAIRS -> w >= 7 && d >= 7 ? stairs(room) : null;
			case DOORS, RECEPTION -> null;
		};
	}

	/**
	 * True when the room and its walls keep Level 0's usual heights (floor at FLOOR_Y, ceiling at CEILING_Y, no lintel)
	 * with no window in its walls and no fake doorway: landmarks are built on that shape, so room shapes stay out of them.
	 */
	private boolean plain(int[] room) {
		for (int x = room[0]; x <= room[0] + room[1]; x++) {
			for (int z = room[2]; z <= room[2] + room[3]; z++) {
				Level0Layout.Shape s = l.shape(x, z);
				if (s.floor() != Level0Layout.FLOOR_Y || s.ceiling() != Level0Layout.CEILING_Y || s.top() != Level0Layout.CEILING_Y
						|| s.step() || l.fakeDoor(x, z) || (s.wall() && l.window(x, z) != null) || l.pillarField(x, z)) return false;
			}
		}
		return true;
	}

	/**
	 * Like {@link #plain} at whatever height the room stands (raised rooms too): one floor and ceiling over the room and
	 * its walls, no step, lintel, window or fake doorway, and not in a pillar field.
	 */
	private boolean level(int[] room) {
		int floor = l.floorY(room[0] + 1, room[2] + 1), ceil = l.ceilingY(room[0] + 1, room[2] + 1);
		if (ceil - floor != Level0Layout.CEILING_Y - Level0Layout.FLOOR_Y) return false;
		for (int x = room[0]; x <= room[0] + room[1]; x++) {
			for (int z = room[2]; z <= room[2] + room[3]; z++) {
				Level0Layout.Shape s = l.shape(x, z);
				if (s.floor() != floor || s.ceiling() != ceil || s.top() != ceil || s.step() || l.fakeDoor(x, z)
						|| (s.wall() && l.window(x, z) != null) || l.pillarField(x, z)) return false;
			}
		}
		return true;
	}

	/**
	 * A camp: one opening (picked by roll) stays the way in (anchor; dir is its side, pointing out of the room), the rest
	 * are boarded up; the stores go in the corner farthest from it (variant: corner index, bit 0 high x, bit 1 high z).
	 */
	private @Nullable Site camp(int[] room) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		int bx = 0, bz = 0, bSide = -1;
		double best = 2;
		for (int side = 0; side < 4; side++) {
			boolean alongX = side == 0 || side == 2;
			int len = alongX ? xl : zl;
			for (int k = 1; k < len; k++) {
				int x = alongX ? x0 + k : side == 3 ? x0 + xl : x0;
				int z = alongX ? (side == 0 ? z0 + zl : z0) : z0 + k;
				if (l.wall(x, z)) continue;
				double r = l.roll(680, x, z);
				if (r < best) {
					best = r;
					bx = x;
					bz = z;
					bSide = side;
				}
			}
		}
		if (bSide < 0) return null;
		int corner = (bx - x0 < xl / 2.0 ? 1 : 0) | (bz - z0 < zl / 2.0 ? 2 : 0);
		return new Site(Kind.CAMP, x0, xl, z0, zl, bSide, bx, bz, corner);
	}

	/** A camp keeps this ring column open: the way in and the rest of its doorway (or gap) beside it. */
	public static boolean campWayIn(Site s, int x, int z) {
		if (s.kind != Kind.CAMP || !s.ring(x, z)) return false;
		boolean alongX = s.dir == 0 || s.dir == 2;
		return alongX ? z == s.az && Math.abs(x - s.ax) <= 1 : x == s.ax && Math.abs(z - s.az) <= 1;
	}

	/**
	 * Stairs to nowhere: {@value #STAIRS_W} wide, rising along dir from the foot (anchor, core-local u 0, v 0) for
	 * {@value #STAIRS_STEPS} steps into the ceiling, a solid block after; standing free in the room's middle with a block
	 * of floor all round.
	 */
	private @Nullable Site stairs(int[] room) {
		int cx = room[0] + room[1] / 2, cz = room[2] + room[3] / 2;
		int start = (int) (l.roll(690, room[0], room[2]) * 4);
		for (int k = 0; k < 4; k++) {
			int dir = (start + k) % 4;
			int[] v = DIRS[dir], u = DIRS[(dir + 3) % 4];
			int ax = cx - v[0] * 2 - u[0], az = cz - v[1] * 2 - u[1];
			Site s = new Site(Kind.STAIRS, room[0], room[1], room[2], room[3], dir, ax, az, 0);
			boolean ok = true;
			for (int uu = -1; uu <= STAIRS_W && ok; uu++) {
				for (int vv = -1; vv <= STAIRS_STEPS + 1 && ok; vv++) {
					int[] w = s.world(uu, vv);
					ok = s.interior(w[0], w[1]) && !l.wall(w[0], w[1]) && l.doorway(w[0], w[1]) == null;
				}
			}
			if (ok) return s;
		}
		return null;
	}

	/** Stairs to nowhere: the steps' footprint (u 0..STAIRS_W-1, v 0..STAIRS_STEPS). */
	public static boolean stairsAt(Site s, int x, int z) {
		if (s.kind != Kind.STAIRS) return false;
		int[] lv = s.local(x, z);
		return lv[0] >= 0 && lv[0] < STAIRS_W && lv[1] >= 0 && lv[1] <= STAIRS_STEPS;
	}

	/** Open columns (doorways, missing walls) along the room's sides, corners left out. */
	private int openings(int[] room) {
		int n = 0;
		for (int s = 0; s < 4; s++) n += openings(room, s);
		return n;
	}

	/** Open columns on one side: 0 south (z0 + zl), 1 west (x0), 2 north (z0), 3 east (x0 + xl). */
	private int openings(int[] room, int side) {
		int n = 0;
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		if (side == 0 || side == 2) {
			int z = side == 0 ? z0 + zl : z0;
			for (int x = x0 + 1; x < x0 + xl; x++) if (!l.wall(x, z)) n++;
		} else {
			int x = side == 3 ? x0 + xl : x0;
			for (int z = z0 + 1; z < z0 + zl; z++) if (!l.wall(x, z)) n++;
		}
		return n;
	}

	/** The side with the fewest openings (a blank wall when there is one). Side indices match {@link #DIRS}. */
	private int blankestSide(int[] room) {
		int start = (int) (l.roll(620, room[0], room[2]) * 4), best = start, bestN = Integer.MAX_VALUE;
		for (int k = 0; k < 4; k++) {
			int s = (start + k) % 4, n = openings(room, s);
			if (n < bestN) {
				bestN = n;
				best = s;
			}
		}
		return best;
	}

	private Site lamp(int[] room) {
		int cx = room[0] + room[1] / 2, cz = room[2] + room[3] / 2;
		int dir = (int) (l.roll(650, room[0], room[2]) * 4);
		for (int r = 0; r <= 3; r++) {
			for (int x = cx - r; x <= cx + r; x++) {
				for (int z = cz - r; z <= cz + r; z++) {
					if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != r) continue;
					int[] d = DIRS[dir];
					if (!clearAround(x, z) || !clearAround(x + d[0], z + d[1])) continue;
					return new Site(Kind.LAMP, room[0], room[1], room[2], room[3], dir, x, z, 0);
				}
			}
		}
		return null;
	}

	private boolean clearAround(int x, int z) {
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) if (l.wall(x + ox, z + oz)) return false;
		return true;
	}

	/**
	 * A crack where an outside column is open (so someone can stand at it) and the room runs at least 3 deep behind
	 * it; preferring a doorway being walled up, then the deepest view, then the middle of a side.
	 */
	private Site sealed(int[] room) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		Site best = null;
		double bestScore = -1;
		for (int side = 0; side < 4; side++) {
			int[] out = DIRS[side];
			int in = (side + 2) % 4;
			boolean alongX = side == 0 || side == 2;
			int len = alongX ? xl : zl;
			int depth = alongX ? zl - 1 : xl - 1;
			for (int k = 1; k < len; k++) {
				int x = alongX ? x0 + k : side == 3 ? x0 + xl : x0;
				int z = alongX ? (side == 0 ? z0 + zl : z0) : z0 + k;
				int ox = x + out[0], oz = z + out[1];
				if (l.wall(ox, oz) || l.wall(ox + out[0], oz + out[1])) continue;
				if (l.wall(x + DIRS[in][0], z + DIRS[in][1])) continue;
				double score = (l.wall(x, z) ? 0 : 10) + depth + 1 - Math.abs(k - len / 2.0) * 0.5 + l.roll(630, x, z) * 0.1;
				if (score > bestScore) {
					bestScore = score;
					best = new Site(Kind.SEALED, x0, xl, z0, zl, in, x, z, l.roll(631, x0, z0) < 0.6 ? 0 : 1);
				}
			}
		}
		return best;
	}

	/**
	 * The stair core (outer walls at u -1..CORE_U and v -1..CORE_V) against the room's far side, centred across it,
	 * door at (0, -1) and an open row in front; the room must have a way in that the core doesn't block.
	 */
	private Site stairwell(int[] room) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		int ix0 = x0 + 1, ix1 = x0 + xl - 1, iz0 = z0 + 1, iz1 = z0 + zl - 1;
		int start = (int) (l.roll(640, x0, z0) * 4);
		for (int k = 0; k < 4; k++) {
			int dir = (start + k) % 4;
			int[] v = DIRS[dir], u = DIRS[(dir + 3) % 4];
			int ax, az;
			// v = CORE_V (the far wall) on the room's far side along v; u = 2 (the core's middle) on the room's middle.
			if (v[0] != 0) {
				ax = v[0] > 0 ? ix1 - CORE_V : ix0 + CORE_V;
				az = (iz0 + iz1) / 2 - 2 * u[1];
			} else {
				az = v[1] > 0 ? iz1 - CORE_V : iz0 + CORE_V;
				ax = (ix0 + ix1) / 2 - 2 * u[0];
			}
			Site s = new Site(Kind.STAIRWELL, x0, xl, z0, zl, dir, ax, az, 0);
			if (stairwellFits(s)) return s;
		}
		return null;
	}

	private boolean stairwellFits(Site s) {
		for (int u = -1; u <= CORE_U; u++) {
			for (int v = -3; v <= CORE_V; v++) {
				int[] w = s.world(u, v);
				if (!s.interior(w[0], w[1])) return false;
			}
		}
		int[] door = s.world(0, -2), front = s.world(0, -3);
		if (l.wall(door[0], door[1]) || l.wall(front[0], front[1])) return false;
		// Some way into the room lands next to the free part of it.
		for (int x = s.x0; x <= s.x0 + s.xl; x++) {
			for (int z = s.z0; z <= s.z0 + s.zl; z++) {
				if (!s.ring(x, z) || l.wall(x, z)) continue;
				for (int[] d : DIRS) {
					int nx = x + d[0], nz = z + d[1];
					if (s.interior(nx, nz) && !core(s, nx, nz) && !l.wall(nx, nz)) return true;
				}
			}
		}
		return false;
	}

	/** Inside the stair core's outer walls. */
	public static boolean core(Site s, int x, int z) {
		int[] lv = s.local(x, z);
		return lv[0] >= -1 && lv[0] <= CORE_U && lv[1] >= -1 && lv[1] <= CORE_V;
	}
}
