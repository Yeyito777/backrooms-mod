package com.yeyito.backrooms.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Level 2's floor plan, "Pipe Dreams": a pure function of the seed and a column, like {@link Level0Layout}, with no
 * Minecraft types (tools/level2map renders it to a PNG).
 *
 * <p>The level is cut into {@link #SECTOR}-block sectors. Each is a puzzle of its own around a boiler room in its
 * middle: tunnels 3 wide run along a grid of nodes {@link #GRID} apart, as a tree grown depth first with a bias for
 * going straight (long, narrow, linear runs) plus a few loops. Three steam lines (red, yellow, blue) are carved
 * first, each a single run from a valve deep in the sector to an inlet on one side of the boiler room; their pipe
 * runs along the ceiling over every tunnel it uses, thick for the last stretch before the boiler. A line has cracked
 * joints along it (they jet steam while the line is live) and may feed a pressure door to a stash room. The fourth
 * side of the boiler room has its door, a pressure door that lifts with all three lines live, and the sector's lift
 * landing is out at the edge on that side.
 */
public final class Level2Layout {
	/** Subfloor at 0, floor at FLOOR_Y, tunnels open on 2..4, ceiling at CEILING_Y; the boiler room is open up to BOILER_TOP - 1. */
	public static final int FLOOR_Y = 1;
	public static final int CEILING_Y = 5;
	public static final int PIPE_Y = 4;
	public static final int BOILER_TOP = 11;
	/** The dimension's span (data/backrooms/dimension_type/level_2.json): solid below the subfloor, room above for tall spaces. */
	public static final int MIN_Y = -16, MAX_Y = 31;

	public static final int SECTOR = 128;
	public static final int GRID = 8;
	public static final int N = SECTOR / GRID;
	/** The boiler room's walls (sector-local); inside is open. */
	public static final int BOILER_MIN = 49, BOILER_MAX = 79, BOILER_MID = 64;
	/** Nodes on 6..9 lie under the boiler room; the ring of tunnels around it runs on nodes 5 and 10. */
	private static final int RING_LO = 5, RING_HI = 10;

	public static final int RED = 0, YELLOW = 1, BLUE = 2, GREY = 3;
	/** Sides of the boiler room: the way out of the room. */
	public static final int WEST = 0, NORTH = 1, EAST = 2, SOUTH = 3;
	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};

	private final long seed;
	private final ConcurrentHashMap<Long, Sector> sectors = new ConcurrentHashMap<>();

	public Level2Layout(long seed) {
		this.seed = seed;
	}

	public long seed() { return seed; }

	// ---- sectors ----

	/** A cracked joint on a line's ceiling pipe at (x, PIPE_Y, z); its pipe runs along x when alongX. */
	public record Leak(int line, int x, int z, boolean alongX, int phase) {}

	/** A pressure door filling a tunnel: centre column (x, z), the tunnel runs along x when alongX; line -1 = all three (the boiler's). */
	public record Door(int line, int x, int z, boolean alongX) {}

	/** A line: its colour (RED, YELLOW, BLUE), the side of the boiler room its inlet is on, its nodes from inlet to valve. */
	public static final class Line {
		public final int colour, side;
		final int[] path;
		public int valveX, valveZ;
		/** Which way the valve wheel faces: index into STEP / the Dir order W, N, E, S. */
		public int valveFacing;
		public boolean startsLive;
		int stash = -1, stashFrom = -1;

		Line(int colour, int side, int[] path) {
			this.colour = colour;
			this.side = side;
			this.path = path;
		}
	}

	public static final class Sector {
		public final int sx, sz;
		final boolean[] node = new boolean[N * N];
		final int[] hw = new int[N * N];
		final boolean[] east = new boolean[N * N], south = new boolean[N * N];
		final int[] eastLine = new int[N * N], southLine = new int[N * N], nodeLine = new int[N * N];
		final boolean[] eastTrunk = new boolean[N * N], southTrunk = new boolean[N * N], nodeTrunk = new boolean[N * N];
		final boolean[] grey = new boolean[N * N * 2];
		final int[] kind = new int[N * N];
		public int doorSide, doorRow, landing;
		/** Row (node index along the side) of the ring node in front of each side of the boiler room. */
		int[] rows = new int[4];
		public final Line[] lines = new Line[3];
		public final List<Leak> leaks = new ArrayList<>();
		public final List<Door> doors = new ArrayList<>();
		/** Gauge panels: {x, z, facing}, at y FLOOR_Y + 2. */
		public final List<int[]> gauges = new ArrayList<>();

		Sector(int sx, int sz) {
			this.sx = sx;
			this.sz = sz;
		}

		public int originX() { return sx * SECTOR; }
		public int originZ() { return sz * SECTOR; }
		/** The key cage in the boiler room (x, z), at y FLOOR_Y + 1. */
		public int[] cage() { return Level2Boiler.toWorld(this, Level2Boiler.CAGE_X, Level2Boiler.CAGE_Z); }
		/** Centre of the boiler room, at floor level. */
		public int[] boilerCentre() { return new int[] {originX() + BOILER_MID, originZ() + BOILER_MID}; }
		/** The landing: the lift gate's middle column and where you stand on arrival {x, z, yaw}. */
		public int[] landingSpot() {
			int i = landing % N, j = landing / N;
			int cx = originX() + i * GRID + 4, cz = originZ() + j * GRID + 4;
			int[] out = STEP[doorSide];
			float yaw = switch (doorSide) { case WEST -> -90; case EAST -> 90; case NORTH -> 0; default -> 180; };
			return new int[] {cx + out[0], cz + out[1], (int) yaw};
		}
	}

	public static final int K_PLAIN = 0, K_LANDING = 1, K_VALVE = 2, K_STASH = 3, K_VESTIBULE = 4, K_INLET = 5;

	public Sector sector(int sx, int sz) {
		long key = ((long) sx << 32) ^ (sz & 0xFFFFFFFFL);
		Sector s = sectors.get(key);
		if (s != null) return s;
		if (sectors.size() > 512) sectors.clear();
		s = build(sx, sz);
		sectors.put(key, s);
		return s;
	}

	public Sector sectorAt(int x, int z) {
		return sector(Math.floorDiv(x, SECTOR), Math.floorDiv(z, SECTOR));
	}

	private static int idx(int i, int j) { return i + j * N; }

	private static boolean boilerNode(int i, int j) {
		return i > RING_LO && i < RING_HI && j > RING_LO && j < RING_HI;
	}

	/** The ring node in front of side {@code side} of the boiler room at row {@code m}. */
	private static int ringNode(int side, int m) {
		return switch (side) {
			case WEST -> idx(RING_LO, m);
			case EAST -> idx(RING_HI, m);
			case NORTH -> idx(m, RING_LO);
			default -> idx(m, RING_HI);
		};
	}

	private Sector build(int sx, int sz) {
		Sector s = new Sector(sx, sz);
		java.util.Arrays.fill(s.eastLine, -1);
		java.util.Arrays.fill(s.southLine, -1);
		java.util.Arrays.fill(s.nodeLine, -1);
		java.util.Arrays.fill(s.hw, 1);
		Rand r = new Rand(hash(100, sx, sz));
		s.doorSide = r.next(4);
		s.doorRow = 7 + r.next(2);
		int landRow = 6 + r.next(4);
		int landI = s.doorSide == WEST ? 1 : s.doorSide == EAST ? N - 2 : landRow;
		int landJ = s.doorSide == NORTH ? 1 : s.doorSide == SOUTH ? N - 2 : landRow;
		s.landing = idx(landI, landJ);
		int[] out = STEP[s.doorSide];
		int blocked = idx(landI + out[0], landJ + out[1]);

		boolean[] used = new boolean[N * N];
		for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) s.node[idx(i, j)] = !boilerNode(i, j);
		s.node[blocked] = false;
		used[s.landing] = true;
		used[blocked] = true;
		int vestibule = ringNode(s.doorSide, s.doorRow);
		used[vestibule] = true;
		s.kind[vestibule] = K_VESTIBULE;
		s.hw[vestibule] = 2;
		s.kind[s.landing] = K_LANDING;
		s.hw[s.landing] = 2;

		// colours to the three other sides, in a shuffled order
		int[] colours = {RED, YELLOW, BLUE};
		for (int i = 2; i > 0; i--) {
			int k = r.next(i + 1);
			int t = colours[i];
			colours[i] = colours[k];
			colours[k] = t;
		}
		int[] rows = s.rows;
		for (int side = 0; side < 4; side++) rows[side] = side == s.doorSide ? s.doorRow : 7 + r.next(2);
		for (int side = 0; side < 4; side++) if (side != s.doorSide) used[ringNode(side, rows[side])] = true;
		int live = 1 + r.next(6);
		int li = 0;
		for (int side = 0; side < 4; side++) {
			if (side == s.doorSide) continue;
			int start = ringNode(side, rows[side]);
			int[] path = carve(r, start, side, used);
			for (int n : path) used[n] = true;
			Line line = new Line(colours[li], side, path);
			line.startsLive = (live >> li & 1) != 0;
			s.lines[li] = line;
			s.kind[start] = K_INLET;
			s.kind[path[path.length - 1]] = K_VALVE;
			s.hw[path[path.length - 1]] = 2;
			li++;
		}

		// the tree: depth first from the landing, a carved line joining whole the first time it is reached
		int[] lineOf = new int[N * N];
		java.util.Arrays.fill(lineOf, -1);
		for (int l = 0; l < 3; l++) for (int n : s.lines[l].path) lineOf[n] = l;
		for (int l = 0; l < 3; l++) {
			int[] p = s.lines[l].path;
			for (int k = 0; k + 1 < p.length; k++) setEdge(s, p[k], p[k + 1], true);
		}
		boolean[] seen = new boolean[N * N];
		int[] came = new int[N * N];
		ArrayDeque<Integer> stack = new ArrayDeque<>();
		seen[s.landing] = true;
		came[s.landing] = s.doorSide ^ 2;
		stack.push(s.landing);
		while (!stack.isEmpty()) {
			int t = stack.peek();
			int ti = t % N, tj = t / N;
			int[] options = new int[4];
			int count = 0;
			for (int d = 0; d < 4; d++) {
				int ni = ti + STEP[d][0], nj = tj + STEP[d][1];
				if (ni < 0 || nj < 0 || ni >= N || nj >= N) continue;
				int n = idx(ni, nj);
				if (!s.node[n] || seen[n]) continue;
				options[count++] = d;
			}
			if (count == 0) {
				stack.pop();
				continue;
			}
			int d = options[r.next(count)];
			for (int k = 0; k < count; k++) if (options[k] == came[t] && r.unit() < 0.62) d = came[t];
			int n = idx(ti + STEP[d][0], tj + STEP[d][1]);
			setEdge(s, t, n, true);
			if (lineOf[n] >= 0) {
				for (int m : s.lines[lineOf[n]].path) {
					seen[m] = true;
					came[m] = r.next(4);
					stack.push(m);
				}
			} else {
				seen[n] = true;
				came[n] = d;
				stack.push(n);
			}
		}

		// line pipes, trunks, leaks, stash rooms
		for (int l = 0; l < 3; l++) {
			Line line = s.lines[l];
			int[] p = line.path;
			for (int k = 0; k < p.length; k++) {
				s.nodeLine[p[k]] = l;
				s.nodeTrunk[p[k]] = k <= 2;
				if (k + 1 < p.length) setLine(s, p[k], p[k + 1], l, k < 2);
			}
			int valve = p[p.length - 1];
			int vi = valve % N, vj = valve / N;
			line.valveX = s.originX() + vi * GRID + 4;
			line.valveZ = s.originZ() + vj * GRID + 4;
			int[] prev = p.length > 1 ? new int[] {p[p.length - 2] % N, p[p.length - 2] / N} : new int[] {vi, vj};
			line.valveFacing = facing(prev[0] - vi, prev[1] - vj);
			for (int k = 3 + r.next(2); k + 1 < p.length - 1; k += 3 + r.next(3)) {
				int a = p[k], b = p[k + 1];
				int ai = a % N, aj = a / N, bi = b % N, bj = b / N;
				int mx = s.originX() + (ai + bi) * GRID / 2 + 4, mz = s.originZ() + (aj + bj) * GRID / 2 + 4;
				s.leaks.add(new Leak(l, mx, mz, aj == bj, r.next(120)));
			}
			for (int tries = 0; tries < 24 && line.stash < 0 && p.length > 6; tries++) {
				int k = 3 + r.next(p.length - 5);
				int a = p[k], ai = a % N, aj = a / N;
				for (int d = 0; d < 4 && line.stash < 0; d++) {
					int ni = ai + STEP[d][0], nj = aj + STEP[d][1];
					if (ni < 1 || nj < 1 || ni >= N - 1 || nj >= N - 1) continue;
					int n = idx(ni, nj);
					if (!s.node[n] || lineOf[n] >= 0 || s.kind[n] != K_PLAIN || !edge(s, a, n) || degree(s, n) != 1) continue;
					line.stash = n;
					line.stashFrom = a;
					s.kind[n] = K_STASH;
					s.hw[n] = 2;
					setLine(s, a, n, l, false);
					int cx = s.originX() + ai * GRID + 4 + STEP[d][0] * 5, cz = s.originZ() + aj * GRID + 4 + STEP[d][1] * 5;
					s.doors.add(new Door(l, cx, cz, STEP[d][1] == 0));
				}
			}
		}

		// a few loops, never into a stash room or the landing's dead end
		for (int i = 0; i < N; i++) {
			for (int j = 0; j < N; j++) {
				int a = idx(i, j);
				if (!s.node[a] || s.kind[a] == K_STASH) continue;
				if (i + 1 < N && s.node[idx(i + 1, j)] && s.kind[idx(i + 1, j)] != K_STASH && !s.east[a] && r.unit() < 0.08) s.east[a] = true;
				if (j + 1 < N && s.node[idx(i, j + 1)] && s.kind[idx(i, j + 1)] != K_STASH && !s.south[a] && r.unit() < 0.08) s.south[a] = true;
			}
		}
		// no loop may open a second way into a stash room
		for (int l = 0; l < 3; l++) {
			Line line = s.lines[l];
			if (line.stash < 0) continue;
			int si = line.stash % N, sj = line.stash / N;
			for (int d = 0; d < 4; d++) {
				int ni = si + STEP[d][0], nj = sj + STEP[d][1];
				int n = idx(ni, nj);
				if (n != line.stashFrom) setEdge(s, line.stash, n, false);
			}
		}

		// the boiler room's door and the lines' inlets: short tunnels into its wall
		for (int side = 0; side < 4; side++) {
			int ring = ringNode(side, rows[side]);
			int ri = ring % N, rj = ring / N;
			int[] in = STEP[side ^ 2];
			int bx = s.originX() + ri * GRID + 4 + in[0] * 5, bz = s.originZ() + rj * GRID + 4 + in[1] * 5;
			if (side == s.doorSide) {
				s.doors.add(new Door(-1, bx, bz, in[1] == 0));
				// two gauge panels flanking the tunnel mouth, on the vestibule's wall that faces out
				int fx = bx - in[0] * 3, fz = bz - in[1] * 3;
				int f = side;
				s.gauges.add(new int[] {fx + in[1] * 2, fz + in[0] * 2, f});
				s.gauges.add(new int[] {fx - in[1] * 2, fz - in[0] * 2, f});
			}
		}

		// grey pipes on about half of the other tunnels
		for (int i = 0; i < N * N * 2; i++) s.grey[i] = r.unit() < 0.45;
		return s;
	}

	/** Direction index (W, N, E, S) of a unit step. */
	private static int facing(int dx, int dz) {
		if (dx < 0) return WEST;
		if (dx > 0) return EAST;
		if (dz < 0) return NORTH;
		return SOUTH;
	}

	private static int degree(Sector s, int n) {
		int i = n % N, j = n / N, d = 0;
		for (int[] st : STEP) {
			int ni = i + st[0], nj = j + st[1];
			if (ni < 0 || nj < 0 || ni >= N || nj >= N) continue;
			if (edge(s, n, idx(ni, nj))) d++;
		}
		return d;
	}

	private static boolean edge(Sector s, int a, int b) {
		int ai = a % N, aj = a / N, bi = b % N, bj = b / N;
		if (aj == bj) return s.east[idx(Math.min(ai, bi), aj)];
		return s.south[idx(ai, Math.min(aj, bj))];
	}

	private static void setEdge(Sector s, int a, int b, boolean v) {
		int ai = a % N, aj = a / N, bi = b % N, bj = b / N;
		if (bi < 0 || bj < 0 || bi >= N || bj >= N || Math.abs(ai - bi) + Math.abs(aj - bj) != 1) return;
		if (aj == bj) s.east[idx(Math.min(ai, bi), aj)] = v;
		else s.south[idx(ai, Math.min(aj, bj))] = v;
	}

	private static void setLine(Sector s, int a, int b, int line, boolean trunk) {
		int ai = a % N, aj = a / N, bi = b % N, bj = b / N;
		if (aj == bj) {
			s.eastLine[idx(Math.min(ai, bi), aj)] = line;
			s.eastTrunk[idx(Math.min(ai, bi), aj)] = trunk;
		} else {
			s.southLine[idx(ai, Math.min(aj, bj))] = line;
			s.southTrunk[idx(ai, Math.min(aj, bj))] = trunk;
		}
	}

	/** A self-avoiding run outward from the ring node {@code start} on side {@code side}: inlet first, valve last. */
	private static int[] carve(Rand r, int start, int side, boolean[] used) {
		int[] best = {start};
		for (int attempt = 0; attempt < 12; attempt++) {
			int target = 16 + r.next(9);
			List<Integer> path = new ArrayList<>();
			boolean[] mine = new boolean[N * N];
			path.add(start);
			mine[start] = true;
			int dir = side;
			int cur = start;
			while (path.size() < target) {
				int ci = cur % N, cj = cur / N;
				int[] options = new int[4];
				int count = 0;
				for (int d = 0; d < 4; d++) {
					int ni = ci + STEP[d][0], nj = cj + STEP[d][1];
					if (ni < 1 || nj < 1 || ni >= N - 1 || nj >= N - 1 || boilerNode(ni, nj)) continue;
					int n = idx(ni, nj);
					if (used[n] || mine[n]) continue;
					options[count++] = d;
				}
				if (count == 0) break;
				int d = options[r.next(count)];
				boolean straight = false;
				for (int k = 0; k < count; k++) if (options[k] == dir) straight = true;
				if (straight && (path.size() < 3 || r.unit() < 0.6)) d = dir;
				dir = d;
				cur = idx(ci + STEP[d][0], cj + STEP[d][1]);
				path.add(cur);
				mine[cur] = true;
			}
			if (path.size() > best.length) best = path.stream().mapToInt(Integer::intValue).toArray();
			if (path.size() >= 12) break;
		}
		return best;
	}

	// ---- columns ----

	/** What a column is. */
	public enum Cell { WALL, TUNNEL, BOILER, SHAFT }

	/** Global node index and offset from its centre: {I, J, dx, dz}. */
	private static int[] locate(int x, int z) {
		int I = Math.floorDiv(x, GRID), J = Math.floorDiv(z, GRID);
		return new int[] {I, J, x - (I * GRID + 4), z - (J * GRID + 4)};
	}

	private Sector sectorOfNode(int I, int J) {
		return sector(Math.floorDiv(I, N), Math.floorDiv(J, N));
	}

	public boolean nodeOpen(int I, int J) {
		Sector s = sectorOfNode(I, J);
		return s.node[idx(Math.floorMod(I, N), Math.floorMod(J, N))];
	}

	private int hw(int I, int J) {
		Sector s = sectorOfNode(I, J);
		return s.hw[idx(Math.floorMod(I, N), Math.floorMod(J, N))];
	}

	/** Kind of the node whose cell holds the column (x, z) (K_*). */
	public int kindAt(int x, int z) {
		int[] p = locate(x, z);
		return kind(p[0], p[1]);
	}

	/** Kind of node (K_*). */
	int kind(int I, int J) {
		Sector s = sectorOfNode(I, J);
		return s.kind[idx(Math.floorMod(I, N), Math.floorMod(J, N))];
	}

	/** The tunnel from node (I, J) to (I + 1, J). */
	public boolean eastEdge(int I, int J) {
		int i = Math.floorMod(I, N);
		if (i == N - 1) return borderPick(201, Math.floorDiv(I, N) + 1, Math.floorDiv(J, N), Math.floorMod(J, N));
		return sectorOfNode(I, J).east[idx(i, Math.floorMod(J, N))];
	}

	/** The tunnel from node (I, J) to (I, J + 1). */
	public boolean southEdge(int I, int J) {
		int j = Math.floorMod(J, N);
		if (j == N - 1) return borderPick(202, Math.floorDiv(I, N), Math.floorDiv(J, N) + 1, Math.floorMod(I, N));
		return sectorOfNode(I, J).south[idx(Math.floorMod(I, N), j)];
	}

	/** Two tunnels cross each border between sectors, at rows away from the landing rows. */
	private boolean borderPick(int salt, int a, int b, int k) {
		int[] picks = {1, 2, 3, 4, 11, 12, 13, 14};
		long h = hash(salt, a, b);
		int p = (int) Long.remainderUnsigned(h, 8), q = (int) Long.remainderUnsigned(h >>> 16, 7);
		int first = picks[p], second = picks[(p + 1 + q) % 8];
		return k == first || k == second;
	}

	public Cell cell(int x, int z) {
		Sector s = sectorAt(x, z);
		int lx = x - s.originX(), lz = z - s.originZ();
		if (lx >= BOILER_MIN && lx <= BOILER_MAX && lz >= BOILER_MIN && lz <= BOILER_MAX) {
			if (lx > BOILER_MIN && lx < BOILER_MAX && lz > BOILER_MIN && lz < BOILER_MAX) return Cell.BOILER;
			Door d = door(x, z);
			return d != null ? Cell.TUNNEL : Cell.WALL;
		}
		if (shaft(s, x, z)) return Cell.SHAFT;
		return tunnel(x, z) ? Cell.TUNNEL : Cell.WALL;
	}

	public boolean open(int x, int z) {
		return cell(x, z) != Cell.WALL;
	}

	/** The dark lift shaft behind the landing's gate (3 x 3 columns). */
	private boolean shaft(Sector s, int x, int z) {
		int[] spot = s.landingSpot();
		int[] out = STEP[s.doorSide];
		int gx = spot[0] - out[0] + out[0] * 3, gz = spot[1] - out[1] + out[1] * 3;   // landing centre + 3 out = the gate
		for (int k = 1; k <= 3; k++) {
			int cx = gx + out[0] * k, cz = gz + out[1] * k;
			if (Math.abs(x - cx) <= (out[0] == 0 ? 1 : 0) && Math.abs(z - cz) <= (out[1] == 0 ? 1 : 0)) return true;
		}
		return false;
	}

	/** The lift gate: a 3-wide plane at the landing room's outer wall. Returns {gate centre x, z, alongX ? 1 : 0} or null. */
	public int[] gate(int x, int z) {
		Sector s = sectorAt(x, z);
		int[] spot = s.landingSpot();
		int[] out = STEP[s.doorSide];
		int gx = spot[0] + out[0] * 2, gz = spot[1] + out[1] * 2;
		boolean alongX = out[0] != 0;
		if (alongX ? (x == gx && Math.abs(z - gz) <= 1) : (z == gz && Math.abs(x - gx) <= 1)) return new int[] {gx, gz, alongX ? 1 : 0};
		return null;
	}

	private boolean tunnel(int x, int z) {
		int[] p = locate(x, z);
		int I = p[0], J = p[1], dx = p[2], dz = p[3];
		if (gate(x, z) != null) return true;
		if (nodeOpen(I, J)) {
			int h = hw(I, J);
			if (Math.abs(dx) <= h && Math.abs(dz) <= h) return true;
		}
		if (Math.abs(dz) <= 1) {
			if (dx >= 0 && nodeOpen(I, J) && eastEdge(I, J)) return true;
			if (dx <= 0 && nodeOpen(I - 1, J) && eastEdge(I - 1, J)) return true;
		}
		if (Math.abs(dx) <= 1) {
			if (dz >= 0 && nodeOpen(I, J) && southEdge(I, J)) return true;
			if (dz <= 0 && nodeOpen(I, J - 1) && southEdge(I, J - 1)) return true;
		}
		return linkTunnel(x, z);
	}

	/** The short tunnels from the ring into the boiler room's wall (door and inlets), outside the room. */
	private boolean linkTunnel(int x, int z) {
		Sector s = sectorAt(x, z);
		for (int side = 0; side < 4; side++) {
			int[] l = link(s, side);
			int[] in = STEP[side ^ 2];
			for (int k = 1; k <= 4; k++) {
				int cx = l[0] + in[0] * k, cz = l[1] + in[1] * k;
				if (in[0] != 0 ? (x == cx && Math.abs(z - cz) <= 1) : (z == cz && Math.abs(x - cx) <= 1)) return true;
			}
		}
		return false;
	}

	/** The ring node centre in front of side {@code side} of the boiler room {x, z}. */
	private static int[] link(Sector s, int side) {
		int n = ringNode(side, s.rows[side]);
		return new int[] {s.originX() + (n % N) * GRID + 4, s.originZ() + (n / N) * GRID + 4};
	}

	/** A line's ceiling pipe as world {x, z} points: its node centres from the boiler inlet out to the valve. */
	public static int[][] route(Sector s, int line) {
		int[] p = s.lines[line].path;
		int[][] out = new int[p.length][];
		for (int k = 0; k < p.length; k++) out[k] = new int[] {s.originX() + (p[k] % N) * GRID + 4, s.originZ() + (p[k] / N) * GRID + 4};
		return out;
	}

	/** The pressure door with a cell at (x, z), or null. */
	public Door door(int x, int z) {
		Sector s = sectorAt(x, z);
		for (Door d : s.doors) {
			if (d.alongX ? (x == d.x && Math.abs(z - d.z) <= 1) : (z == d.z && Math.abs(x - d.x) <= 1)) return d;
		}
		return null;
	}

	public Leak leak(int x, int z) {
		Sector s = sectorAt(x, z);
		for (Leak l : s.leaks) if (l.x == x && l.z == z) return l;
		return null;
	}

	/** The line whose valve stands at (x, z), or null. */
	public Line valve(int x, int z) {
		Sector s = sectorAt(x, z);
		for (Line l : s.lines) if (l.valveX == x && l.valveZ == z) return l;
		return null;
	}

	/** Gauge panel at (x, z): its facing (W, N, E, S), or -1. */
	public int gauge(int x, int z) {
		Sector s = sectorAt(x, z);
		for (int[] g : s.gauges) if (g[0] == x && g[1] == z) return g[2];
		return -1;
	}

	/**
	 * The ceiling pipe at (x, PIPE_Y, z) in the tunnels: {colour (RED/YELLOW/BLUE/GREY), large ? 1 : 0} or null. Lines run
	 * along the tunnels' centre lines; grey pipes over about half the tunnels that carry no line. Inside the boiler
	 * room, see {@link Level2Boiler}.
	 */
	public int[] pipe(int x, int z) {
		Sector s = sectorAt(x, z);
		int lx = x - s.originX(), lz = z - s.originZ();
		if (lx >= BOILER_MIN && lx <= BOILER_MAX && lz >= BOILER_MIN && lz <= BOILER_MAX) return Level2Boiler.pipe(this, s, x, z);
		int[] stub = stubPipe(s, x, z);
		if (stub != null) return stub;
		if (!tunnel(x, z) || gate(x, z) != null) return null;
		int[] p = locate(x, z);
		int I = p[0], J = p[1], dx = p[2], dz = p[3];
		if (dx == 0 && dz == 0) {
			if (!nodeOpen(I, J)) return null;
			Sector o = sectorOfNode(I, J);
			int n = idx(Math.floorMod(I, N), Math.floorMod(J, N));
			if (o.nodeLine[n] >= 0) return new int[] {o.lines[o.nodeLine[n]].colour, o.nodeTrunk[n] ? 1 : 0};
			int greys = 0;
			if (greyEdge(I, J, true)) greys++;
			if (greyEdge(I - 1, J, true)) greys++;
			if (greyEdge(I, J, false)) greys++;
			if (greyEdge(I, J - 1, false)) greys++;
			return greys > 0 ? new int[] {GREY, 0} : null;
		}
		if (dz == 0 && dx != 0) {
			int ei = dx > 0 ? I : I - 1;
			int k = dx > 0 ? dx : dx + GRID;
			return edgePipe(ei, J, true, k);
		}
		if (dx == 0) {
			int ej = dz > 0 ? J : J - 1;
			int k = dz > 0 ? dz : dz + GRID;
			return edgePipe(I, ej, false, k);
		}
		return null;
	}

	/** The pipe on the tunnel from node (I, J) east (alongX) or south, {@code k} blocks from its start node. */
	private int[] edgePipe(int I, int J, boolean alongX, int k) {
		if (!(alongX ? eastEdge(I, J) : southEdge(I, J))) return null;
		Sector o = sectorOfNode(I, J);
		int i = Math.floorMod(I, N), j = Math.floorMod(J, N);
		int e = idx(i, j);
		boolean border = alongX ? i == N - 1 : j == N - 1;
		int line = border ? -1 : alongX ? o.eastLine[e] : o.southLine[e];
		if (line >= 0) {
			Line l = o.lines[line];
			if (l.stash >= 0) {
				int a = l.stashFrom, b = l.stash;
				boolean thisEdge = alongX ? (a / N == j && b / N == j && Math.min(a % N, b % N) == i)
						: (a % N == i && b % N == i && Math.min(a / N, b / N) == j);
				if (thisEdge) {
					int fromStart = (alongX ? a % N : a / N) == (alongX ? i : j) ? k : GRID - k;
					if (fromStart >= 5) return null;
				}
			}
			return new int[] {l.colour, (alongX ? o.eastTrunk[e] : o.southTrunk[e]) ? 1 : 0};
		}
		return greyEdge(I, J, alongX) ? new int[] {GREY, 0} : null;
	}

	private boolean greyEdge(int I, int J, boolean alongX) {
		if (!(alongX ? eastEdge(I, J) : southEdge(I, J))) return false;
		Sector o = sectorOfNode(I, J);
		int i = Math.floorMod(I, N), j = Math.floorMod(J, N);
		int e = idx(i, j);
		boolean border = alongX ? i == N - 1 : j == N - 1;
		if (!border && (alongX ? o.eastLine[e] : o.southLine[e]) >= 0) return false;
		if (kind(I, J) == K_STASH || kind(alongX ? I + 1 : I, alongX ? J : J + 1) == K_STASH) return false;
		return o.grey[e * 2 + (alongX ? 0 : 1)];
	}

	/** Inlet stubs: the line's trunk from its ring node into the boiler room's wall. */
	private int[] stubPipe(Sector s, int x, int z) {
		for (int l = 0; l < 3; l++) {
			Line line = s.lines[l];
			int[] c = link(s, line.side);
			int[] in = STEP[line.side ^ 2];
			for (int k = 1; k <= 5; k++) if (x == c[0] + in[0] * k && z == c[1] + in[1] * k) return new int[] {line.colour, 1};
		}
		return null;
	}

	// ---- regions ----

	/** Level 2's regions (design/levels/level2/PLAN.md): MAINS is today's tunnels and every landing's neighbourhood. */
	public enum Region { MAINS, STEAM_GALLERIES, OLD_BRICK, FLOODED_SUMPS, FURNACE_WORKS, COLD_MAINS }

	public static final int REGION_CELL = 256;
	/** Border blend width, in blocks: a region's look scales with its weight, 0 on the border to 1 this far in. */
	private static final double REGION_BLEND = 24;
	/** The MAINS pocket round a landing: full weight within POCKET_IN of the arrival spot, none past POCKET. */
	private static final double POCKET_IN = 12, POCKET = 40;
	private static final Region[] REGION_ODDS = {
			Region.MAINS, Region.STEAM_GALLERIES, Region.STEAM_GALLERIES, Region.OLD_BRICK, Region.OLD_BRICK,
			Region.FLOODED_SUMPS, Region.FLOODED_SUMPS, Region.FURNACE_WORKS, Region.FURNACE_WORKS, Region.COLD_MAINS,
			Region.COLD_MAINS,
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

	/** A node's region: the one at its centre (for whole-node choices: shapes, sites, spawns). */
	public Region nodeRegion(int I, int J) {
		return region(I * GRID + 4, J * GRID + 4);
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
	 * The nearest of a jittered grid of cell centres (noise on the border so it isn't a straight line), then the landing
	 * pockets: near a landing the cell's region fades out and MAINS fades in, meeting at zero weight.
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
		double w = smooth(Math.max(0, Math.min(1, (depth - 2) / REGION_BLEND)));
		double pocket = pocket(x, z);
		if (pocket <= 0) return new RegionAt(region, w);
		if (region == Region.MAINS) return new RegionAt(region, Math.max(w, pocket));
		if (pocket >= 0.5) return new RegionAt(Region.MAINS, smooth(2 * pocket - 1));
		return new RegionAt(region, w * smooth(1 - 2 * pocket));
	}

	/** 1 within POCKET_IN of a landing's arrival spot, falling to 0 at POCKET. */
	private double pocket(int x, int z) {
		int sx = Math.floorDiv(x, SECTOR), sz = Math.floorDiv(z, SECTOR);
		double best = 0;
		for (int i = sx - 1; i <= sx + 1; i++) {
			for (int j = sz - 1; j <= sz + 1; j++) {
				int[] a = sector(i, j).landingSpot();
				double d = Math.sqrt((double) (x - a[0]) * (x - a[0]) + (double) (z - a[1]) * (z - a[1]));
				best = Math.max(best, Math.min(1, (POCKET - d) / (POCKET - POCKET_IN)));
			}
		}
		return best;
	}

	// ---- heights ----

	/** The floor block's y at a column (you stand at floorY + 1). */
	public int floorY(int x, int z) {
		return FLOOR_Y;
	}

	/** The ceiling block's y at a column: CEILING_Y in tunnels, BOILER_TOP over the boiler room. */
	public int ceilingY(int x, int z) {
		return cell(x, z) == Cell.BOILER ? BOILER_TOP : CEILING_Y;
	}

	/** {@link #waterTop} of a dry column. */
	public static final int DRY = Integer.MIN_VALUE;

	/**
	 * The y of the highest water block in a column, or {@link #DRY}: the flooded sumps wade at floorY + 1 (one deep over a
	 * floor sunk to 0), with sump pits and drain channels deeper here and there.
	 */
	public int waterTop(int x, int z) {
		return DRY;
	}

	// ---- space shapes ----

	/** What a node's space is shaped as (the world lane's shapes; TUNNEL is the plain 3 x 3 run). */
	public enum Shape { TUNNEL }

	/** The shape a node takes. */
	public Shape shape(int I, int J) {
		return Shape.TUNNEL;
	}

	/** Whether a column is in the manifold (the sub-biome; Place.MANIFOLD). */
	public boolean manifold(int x, int z) {
		return false;
	}

	/**
	 * A node free for a landmark site: plain kind, no line on it or any tunnel out of it, not on the boiler room's ring
	 * or next to a landing, and not taken by a shape or the manifold.
	 */
	public boolean freeNode(int I, int J) {
		if (!nodeOpen(I, J) || kind(I, J) != K_PLAIN || shape(I, J) != Shape.TUNNEL) return false;
		int i = Math.floorMod(I, N), j = Math.floorMod(J, N);
		if (i >= RING_LO && i <= RING_HI && j >= RING_LO && j <= RING_HI) return false;
		Sector s = sectorOfNode(I, J);
		int n = idx(i, j);
		if (s.nodeLine[n] >= 0) return false;
		if (i < N - 1 && s.eastLine[n] >= 0 || i > 0 && s.eastLine[idx(i - 1, j)] >= 0) return false;
		if (j < N - 1 && s.southLine[n] >= 0 || j > 0 && s.southLine[idx(i, j - 1)] >= 0) return false;
		for (int d = 0; d < 4; d++) {
			int k = kind(I + STEP[d][0], J + STEP[d][1]);
			if (k == K_LANDING || k == K_STASH) return false;
		}
		if (Math.abs(i - s.landing % N) + Math.abs(j - s.landing / N) <= 2) return false;
		return !manifold(I * GRID + 4, J * GRID + 4);
	}

	// ---- details ----

	/** Metal grating instead of concrete underfoot: stretches of tunnel where a slow field is high, and around the boiler room. */
	public boolean grate(int x, int z) {
		return noise(70, x, z, 20) > 0.68;
	}

	/** A wall bulb at (x, PIPE_Y, z): {facing (W, N, E, S, the way it faces into the tunnel), lit ? 1 : 0}, or null. */
	public int[] bulb(int x, int z) {
		if (!tunnel(x, z)) return null;
		int[] p = locate(x, z);
		int I = p[0], J = p[1], dx = p[2], dz = p[3];
		int k, side;
		if (Math.abs(dz) == 1 && dx != 0 && Math.abs(dx) > 1) {
			int ei = dx > 0 ? I : I - 1;
			if (!eastEdge(ei, J)) return null;
			k = dx > 0 ? dx : dx + GRID;
			long h = hash(80, ei, J);
			if ((k != 3 && k != 5) || (h & 3) == 0 || (k == 3) != ((h & 4) == 0)) return null;
			side = (h & 8) == 0 ? 1 : -1;
			if (dz != side) return null;
			if (open(x, z + dz)) return null;
			return new int[] {dz > 0 ? NORTH : SOUTH, unit(hash(81, ei, J)) < 0.68 ? 1 : 0};
		}
		if (Math.abs(dx) == 1 && dz != 0 && Math.abs(dz) > 1) {
			int ej = dz > 0 ? J : J - 1;
			if (!southEdge(I, ej)) return null;
			k = dz > 0 ? dz : dz + GRID;
			long h = hash(82, I, ej);
			if ((k != 3 && k != 5) || (h & 3) == 0 || (k == 3) != ((h & 4) == 0)) return null;
			side = (h & 8) == 0 ? 1 : -1;
			if (dx != side) return null;
			if (open(x + dx, z)) return null;
			return new int[] {dx > 0 ? WEST : EAST, unit(hash(83, I, ej)) < 0.68 ? 1 : 0};
		}
		// rooms: one bulb on a wall in the middle of a side with no tunnel
		if (nodeOpen(I, J) && hw(I, J) == 2) {
			int kind = kind(I, J);
			for (int d = 0; d < 4; d++) {
				int bx = STEP[d][0] * 2, bz = STEP[d][1] * 2;
				if (dx != bx || dz != bz) continue;
				if (open(x + STEP[d][0], z + STEP[d][1])) return null;
				int pick = (int) Long.remainderUnsigned(hash(84, I, J), 4);
				for (int t = 0; t < 4; t++) {
					int dd = (pick + t) % 4;
					int cx = (I * GRID + 4) + STEP[dd][0] * 3, cz = (J * GRID + 4) + STEP[dd][1] * 3;
					if (!open(cx, cz)) {
						if (dd != d) return null;
						return new int[] {d ^ 2, kind == K_PLAIN && unit(hash(85, I, J)) < 0.3 ? 0 : 1};
					}
				}
				return null;
			}
		}
		return null;
	}

	/**
	 * Service pipes on a tunnel wall at (x, y, z), y = FLOOR_Y + 2 (mid wall) or PIPE_Y (under the ceiling): {facing
	 * (W, N, E, S, into the tunnel), kind (WallPipesBlock.Kind)} or null. Each stretch of wall between node lines picks
	 * its own pattern (mid, upper, both or bare) and finish, so runs change and end along a tunnel; nothing goes where a
	 * door, gate, joint, valve, gauge, bulb or line pipe is.
	 */
	public int[] service(int x, int y, int z) {
		if (y != FLOOR_Y + 2 && y != PIPE_Y) return null;
		if (cell(x, z) != Cell.TUNNEL || door(x, z) != null || gate(x, z) != null || leak(x, z) != null || valve(x, z) != null) return null;
		if (y == PIPE_Y && (pipe(x, z) != null || bulb(x, z) != null)) return null;
		if (y == FLOOR_Y + 2 && gauge(x, z) >= 0) return null;
		for (int d = 0; d < 4; d++) {
			if (cell(x + STEP[d][0], z + STEP[d][1]) != Cell.WALL) continue;
			boolean alongX = STEP[d][0] == 0;
			int a = alongX ? x : z, perp = alongX ? z : x;
			int seg = Math.floorDiv(a - 4, GRID);
			double r = unit(hash(90 + d, perp, seg));
			boolean upper = r < 0.36 || r >= 0.62 && r < 0.9, mid = r >= 0.36 && r < 0.9;
			if (!(y == PIPE_Y ? upper : mid)) return null;
			int kind = (int) Long.remainderUnsigned(hash(y == PIPE_Y ? 95 : 96, perp * 4 + d, seg), 4);
			return new int[] {d ^ 2, kind};
		}
		return null;
	}

	/** A storage prop at (x, FLOOR_Y + 1, z): {kind (0 crate, 1 cabinet), facing, loot (see Level2Loot)} or null. */
	public int[] storage(int x, int z) {
		int[] p = locate(x, z);
		int I = p[0], J = p[1], dx = p[2], dz = p[3];
		if (!nodeOpen(I, J)) return null;
		int kind = kind(I, J);
		int h = hw(I, J);
		if (h == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) {
			// a corner of a room: only if both walls beside it are solid
			if (open(x + Integer.signum(dx), z) || open(x, z + Integer.signum(dz))) return null;
			int corner = (dx > 0 ? 1 : 0) + (dz > 0 ? 2 : 0);
			int pick = (int) Long.remainderUnsigned(hash(90, I, J), 4);
			int face = dx > 0 ? WEST : EAST;
			return switch (kind) {
				case K_LANDING -> corner == pick ? new int[] {0, face, Level2Loot.LANDING} : null;
				case K_VALVE -> corner == pick ? new int[] {1, face, Level2Loot.LOCKER} : null;
				case K_STASH -> corner == pick || corner == (pick + 1) % 4 ? new int[] {0, face, Level2Loot.STASH} : null;
				default -> null;
			};
		}
		// dead ends: a crate against the far wall now and then
		if (h == 1 && dx == 0 && dz == 0 && kind == K_PLAIN) return null;
		if (h == 1 && kind == K_PLAIN && Math.abs(dx) + Math.abs(dz) == 1) {
			int deg = 0, back = -1;
			if (eastEdge(I, J)) { deg++; back = EAST; }
			if (eastEdge(I - 1, J)) { deg++; back = WEST; }
			if (southEdge(I, J)) { deg++; back = SOUTH; }
			if (southEdge(I, J - 1)) { deg++; back = NORTH; }
			if (deg != 1) return null;
			int[] away = STEP[back ^ 2];
			if (dx != away[0] || dz != away[1]) return null;
			if (unit(hash(91, I, J)) > 0.45) return null;
			return new int[] {unit(hash(92, I, J)) < 0.7 ? 0 : 1, back, Level2Loot.TOOLBOX};
		}
		return null;
	}

	// ---- randomness ----

	/** A per-position random number in [0, 1) for decoration rolls, independent per salt. */
	public double roll(int salt, int x, int z) {
		return unit(hash(1000 + salt, x, z));
	}

	/** A per-position random long, independent per salt (seeds for loot rolls). */
	public long random(int salt, int x, int z) {
		return hash(5000 + salt, x, z);
	}

	private static final class Rand {
		long state;

		Rand(long seed) { state = seed; }

		long nextLong() {
			state += 0x9E3779B97F4A7C15L;
			return mix(state);
		}

		int next(int bound) { return (int) Long.remainderUnsigned(nextLong(), bound); }

		double unit() { return Level2Layout.unit(nextLong()); }
	}

	long hash(int salt, int a, int b) {
		return mix(seed ^ mix(salt * 0x9E3779B97F4A7C15L ^ mix(((long) a << 32) ^ (b & 0xFFFFFFFFL))));
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	static double unit(long h) {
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
