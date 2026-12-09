package com.yeyito.backrooms.world;

import static com.yeyito.backrooms.world.Level2Layout.GRID;
import static com.yeyito.backrooms.world.Level2Layout.N;
import static com.yeyito.backrooms.world.Level2Layout.STEP;
import static com.yeyito.backrooms.world.Level2Layout.idx;

import com.yeyito.backrooms.world.Level2Layout.EdgeShape;
import com.yeyito.backrooms.world.Level2Layout.Region;
import com.yeyito.backrooms.world.Level2Layout.Sector;
import com.yeyito.backrooms.world.Level2Layout.Shape;
import java.util.HashSet;
import java.util.Set;

/**
 * Level 2's space shapes and region spaces, chosen per sector after its lines and tunnels (a pure function of the layout,
 * like the rest of it). Every shape only adds or reshapes space: no tunnel the tree or the lines use is ever closed, so
 * every landing still reaches its boiler room and every valve (Level2LayoutTests walks it).
 *
 * <ul>
 * <li>Galleries (Steam galleries): nodes become 5 x 5 halls and the runs between them 5 wide, ceilings at 7; extra
 *     cracked joints on the lines through them.</li>
 * <li>Arched brick runs (Old brick): the middle of a run is a block higher, the sides turn in with upside-down stairs.</li>
 * <li>Crawlspaces: a run between two plain junctions closes to a duct 1.5 high (crouch), never under a line.</li>
 * <li>Shafts: two plain junctions 2-3 apart in a line get a ladder shaft each, joined by a lower run (floor -6) under
 *     whatever lies between: a second level and a shortcut.</li>
 * <li>Catwalks over pump pits: a junction becomes a 7 x 7 pit (water at the bottom, a ladder out), crossed by grating
 *     catwalks with railings to each of its tunnels.</li>
 * <li>Pipe-hops: a run's floor drops into a water trench crossed by two big pipes to hop.</li>
 * <li>Alcoves: a dead-end niche off the side of a run.</li>
 * <li>Flooded sumps: the floor sinks to 0 under a block of water; drain channels and sump holes three deep.</li>
 * <li>The manifold (sub-biome, epic): 3 x 3 junctions open into one tall hall (ceiling 16) of crossing pipes, walked by a
 *     catwalk with ladders.</li>
 * </ul>
 */
final class Level2Shapes {
	/** Lower runs: floor, open LOWER_FLOOR+1 .. LOWER_CEILING-1. */
	static final int LOWER_FLOOR = -6, LOWER_CEILING = -2;
	static final int PIT_FLOOR = -4, PIT_WATER = -2;
	static final int TRENCH_FLOOR = -2, TRENCH_WATER = 0;
	static final int GALLERY_CEILING = 7, ARCH_CEILING = 6, PIT_CEILING = 7, MANIFOLD_CEILING = 16;
	/** Plain wall columns are solid up to here (above every ceiling but the boiler room's and the manifold's). */
	static final int WALL_TOP = 8;
	static final int MANIFOLD_DECK = 6;

	static final double MANIFOLD_CHANCE = 0.2, RUN_CHANCE = 0.55;

	private Level2Shapes() {}

	private static final Shape[] SHAPES = Shape.values();
	private static final EdgeShape[] EDGES = EdgeShape.values();

	// ---- building (per sector) ----

	static void build(Level2Layout l, Sector s) {
		Level2Layout.Rand r = new Level2Layout.Rand(l.hash(110, s.sx, s.sz));
		Region[] reg = new Region[N * N];
		double[] w = new double[N * N];
		for (int i = 0; i < N; i++) {
			for (int j = 0; j < N; j++) {
				int x = s.originX() + i * GRID + 4, z = s.originZ() + j * GRID + 4;
				reg[idx(i, j)] = l.region(x, z);
				w[idx(i, j)] = l.regionWeight(x, z);
			}
		}

		// the manifold: 3 x 3 free junctions
		if (r.unit() < MANIFOLD_CHANCE) {
			for (int t = 0; t < 24 && s.manifold == null; t++) {
				int i0 = 1 + r.next(N - 4), j0 = 1 + r.next(N - 4);
				boolean ok = true;
				for (int i = i0; i <= i0 + 2 && ok; i++) for (int j = j0; j <= j0 + 2 && ok; j++) ok = free(s, i, j);
				if (!ok) continue;
				s.manifold = new int[] {i0, j0, i0 + 2, j0 + 2};
				for (int i = i0; i <= i0 + 2; i++) for (int j = j0; j <= j0 + 2; j++) s.shape[idx(i, j)] = (byte) Shape.MANIFOLD.ordinal();
			}
		}

		// shafts and their lower runs
		for (int t = 0; t < 2; t++) {
			if (r.unit() > RUN_CHANCE) continue;
			for (int tries = 0; tries < 30; tries++) {
				int ai = 1 + r.next(N - 2), aj = 1 + r.next(N - 2), d = r.next(4), len = 2 + r.next(2);
				int bi = ai + STEP[d][0] * len, bj = aj + STEP[d][1] * len;
				if (bi < 1 || bj < 1 || bi > N - 2 || bj > N - 2) continue;
				if (!free(s, ai, aj) || !free(s, bi, bj) || !lonely(s, ai, aj) || !lonely(s, bi, bj)) continue;
				// the shafts stand on the far sides, where there is no tunnel out
				if (edgeTo(s, ai, aj, d ^ 2) || edgeTo(s, bi, bj, d)) continue;
				boolean ok = true;
				for (int k = 0; k <= len && ok; k++) {
					int i = ai + STEP[d][0] * k, j = aj + STEP[d][1] * k;
					int n = idx(i, j);
					ok = !Level2Layout.boilerNode(i, j) && !s.under[n] && s.kind[n] != Level2Layout.K_LANDING && s.kind[n] != Level2Layout.K_STASH
							&& s.shape[n] != Shape.MANIFOLD.ordinal();
				}
				if (!ok) continue;
				for (int k = 0; k <= len; k++) s.under[idx(ai + STEP[d][0] * k, aj + STEP[d][1] * k)] = true;
				s.shape[idx(ai, aj)] = s.shape[idx(bi, bj)] = (byte) Shape.SHAFT.ordinal();
				s.hw[idx(ai, aj)] = s.hw[idx(bi, bj)] = 2;
				int ax = s.originX() + ai * GRID + 4 - STEP[d][0] * 2, az = s.originZ() + aj * GRID + 4 - STEP[d][1] * 2;
				int bx = s.originX() + bi * GRID + 4 + STEP[d][0] * 2, bz = s.originZ() + bj * GRID + 4 + STEP[d][1] * 2;
				s.runs.add(new Level2Layout.Run(ax, az, bx, bz, STEP[d][1] == 0, d));
				break;
			}
		}

		// catwalks over pump pits
		int[] order = shuffled(r, N * N);
		for (int n : order) {
			int i = n % N, j = n / N;
			if (!free(s, i, j) || Level2Layout.degree(s, n) < 2 || !lonely(s, i, j)) continue;
			double p = switch (reg[n]) {
				case FLOODED_SUMPS -> 0.22;
				case FURNACE_WORKS -> 0.1;
				case STEAM_GALLERIES -> 0;
				default -> 0.03;
			};
			if (r.unit() >= p * Math.min(1, w[n] * 2 + 0.3)) continue;
			// no other wide room in the 3 x 3 around it (a 7 x 7 pit needs the walls)
			boolean ok = true;
			for (int a = -1; a <= 1 && ok; a++) for (int b = -1; b <= 1 && ok; b++) {
				int ni = i + a, nj = j + b;
				if ((a != 0 || b != 0) && ni >= 0 && nj >= 0 && ni < N && nj < N) ok = s.hw[idx(ni, nj)] == 1 || !s.node[idx(ni, nj)];
			}
			if (!ok) continue;
			s.shape[n] = (byte) Shape.PIT.ordinal();
			s.hw[n] = 3;
		}

		// galleries
		for (int n = 0; n < N * N; n++) {
			if (!s.node[n] || s.shape[n] != 0 || reg[n] != Region.STEAM_GALLERIES || w[n] < 0.2) continue;
			if (s.kind[n] != Level2Layout.K_PLAIN && s.kind[n] != Level2Layout.K_VALVE) continue;
			int i = n % N, j = n / N;
			if (Level2Layout.boilerNode(i, j)) continue;
			s.shape[n] = (byte) Shape.GALLERY.ordinal();
			s.hw[n] = 2;
		}
		int gallery = Shape.GALLERY.ordinal();
		for (int i = 0; i < N; i++) {
			for (int j = 0; j < N; j++) {
				int n = idx(i, j);
				if (s.shape[n] != gallery) continue;
				if (i + 1 < N && s.east[n] && s.shape[idx(i + 1, j)] == gallery) s.eShape[n] = (byte) EdgeShape.WIDE.ordinal();
				if (j + 1 < N && s.south[n] && s.shape[idx(i, j + 1)] == gallery) s.sShape[n] = (byte) EdgeShape.WIDE.ordinal();
			}
		}

		// runs between plain junctions: crawlspaces, pipe-hops, alcoves
		for (int i = 0; i < N; i++) {
			for (int j = 0; j < N; j++) {
				for (int axis = 0; axis < 2; axis++) {
					int n = idx(i, j);
					int ni = i + (axis == 0 ? 1 : 0), nj = j + (axis == 0 ? 0 : 1);
					if (ni >= N || nj >= N) continue;
					int m = idx(ni, nj);
					boolean open = axis == 0 ? s.east[n] : s.south[n];
					if (!open || !narrowPlain(s, n) || !narrowPlain(s, m)) continue;
					if ((axis == 0 ? s.eastLine[n] : s.southLine[n]) >= 0) continue;
					double u = r.unit();
					int side = r.next(2) == 0 ? 1 : -1;
					Region rg = reg[n];
					boolean wet = reg[n] == Region.FLOODED_SUMPS || reg[m] == Region.FLOODED_SUMPS;
					double crawl = wet ? 0 : switch (rg) {
						case OLD_BRICK -> 0.12;
						case COLD_MAINS -> 0.08;
						case STEAM_GALLERIES -> 0.03;
						default -> 0.05;
					};
					double hop = wet ? 0 : switch (rg) {
						case STEAM_GALLERIES, FURNACE_WORKS -> 0.08;
						case OLD_BRICK -> 0.03;
						default -> 0.05;
					};
					EdgeShape e = u < crawl ? EdgeShape.CRAWL : u < crawl + hop ? EdgeShape.HOP : u < crawl + hop + 0.12 ? EdgeShape.ALCOVE : EdgeShape.PLAIN;
					if (e == EdgeShape.PLAIN) continue;
					if (axis == 0) { s.eShape[n] = (byte) e.ordinal(); s.eSide[n] = (byte) side; }
					else { s.sShape[n] = (byte) e.ordinal(); s.sSide[n] = (byte) side; }
				}
			}
		}

		// sumps: three-deep holes in some junctions, drain channels down some runs
		for (int n = 0; n < N * N; n++) {
			if (reg[n] != Region.FLOODED_SUMPS || w[n] < 0.3 || !s.node[n] || s.shape[n] != 0 || s.kind[n] != Level2Layout.K_PLAIN) continue;
			if (r.unit() < 0.18) s.deep[n] = true;
			if (r.unit() < 0.3) s.eChannel[n] = true;
			if (r.unit() < 0.3) s.sChannel[n] = true;
		}

		// more cracked joints where lines run through galleries
		Set<Long> leaks = new HashSet<>();
		for (Level2Layout.Leak k : s.leaks) leaks.add(((long) k.x() << 32) ^ (k.z() & 0xFFFFFFFFL));
		for (int li = 0; li < 3; li++) {
			int[] p = s.lines[li].path;
			for (int k = 3; k + 2 < p.length; k++) {
				int a = p[k], b = p[k + 1];
				if (s.shape[a] != gallery || s.shape[b] != gallery || r.unit() >= 0.6) continue;
				boolean near = false;
				for (int q = k - 1; q <= k + 1; q++) near |= leaks.contains(mid(s, p[q], p[q + 1]));
				if (near) continue;
				int ai = a % N, aj = a / N, bi = b % N, bj = b / N;
				int mx = s.originX() + (ai + bi) * GRID / 2 + 4, mz = s.originZ() + (aj + bj) * GRID / 2 + 4;
				s.leaks.add(new Level2Layout.Leak(li, mx, mz, aj == bj, r.next(120)));
				leaks.add(((long) mx << 32) ^ (mz & 0xFFFFFFFFL));
			}
		}
	}

	private static long mid(Sector s, int a, int b) {
		int mx = s.originX() + (a % N + b % N) * GRID / 2 + 4, mz = s.originZ() + (a / N + b / N) * GRID / 2 + 4;
		return ((long) mx << 32) ^ (mz & 0xFFFFFFFFL);
	}

	private static int[] shuffled(Level2Layout.Rand r, int n) {
		int[] a = new int[n];
		for (int i = 0; i < n; i++) a[i] = i;
		for (int i = n - 1; i > 0; i--) {
			int k = r.next(i + 1);
			int t = a[i];
			a[i] = a[k];
			a[k] = t;
		}
		return a;
	}

	/** A plain junction 3 wide with nothing of its own, for a run's shape. */
	private static boolean narrowPlain(Sector s, int n) {
		return s.node[n] && s.kind[n] == Level2Layout.K_PLAIN && s.shape[n] == 0 && s.hw[n] == 1;
	}

	/** No shape in the 3 x 3 junctions around (i, j). */
	private static boolean lonely(Sector s, int i, int j) {
		for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
			int ni = i + a, nj = j + b;
			if (ni < 0 || nj < 0 || ni >= N || nj >= N) continue;
			if (s.shape[idx(ni, nj)] != 0 || s.hw[idx(ni, nj)] > 1 && (a != 0 || b != 0)) return false;
		}
		return true;
	}

	private static boolean edgeTo(Sector s, int i, int j, int d) {
		int ni = i + STEP[d][0], nj = j + STEP[d][1];
		if (ni < 0 || nj < 0 || ni >= N || nj >= N) return true;
		return Level2Layout.edge(s, idx(i, j), idx(ni, nj));
	}

	/**
	 * A junction free for a shape or a landmark: plain, no line on it or any run out of it, not on the boiler room's
	 * ring, not next to a landing, stash room or the boiler door's vestibule, nothing above or below it yet.
	 */
	static boolean free(Sector s, int i, int j) {
		return free(s, i, j, false);
	}

	/** {@link #free(Sector, int, int)}; a gallery junction counts when {@code gallery}. */
	static boolean free(Sector s, int i, int j, boolean gallery) {
		if (i < 1 || j < 1 || i >= N - 1 || j >= N - 1) return false;
		int n = idx(i, j);
		boolean shaped = s.shape[n] != 0 && !(gallery && s.shape[n] == Shape.GALLERY.ordinal());
		if (!s.node[n] || s.kind[n] != Level2Layout.K_PLAIN || shaped || s.under[n] || s.nodeLine[n] >= 0) return false;
		if (i >= Level2Layout.RING_LO && i <= Level2Layout.RING_HI && j >= Level2Layout.RING_LO && j <= Level2Layout.RING_HI) return false;
		if (s.eastLine[n] >= 0 || s.eastLine[idx(i - 1, j)] >= 0 || s.southLine[n] >= 0 || s.southLine[idx(i, j - 1)] >= 0) return false;
		for (int d = 0; d < 4; d++) {
			int k = s.kind[idx(i + STEP[d][0], j + STEP[d][1])];
			if (k == Level2Layout.K_LANDING || k == Level2Layout.K_STASH || k == Level2Layout.K_VESTIBULE || k == Level2Layout.K_INLET) return false;
		}
		return Math.abs(i - s.landing % N) + Math.abs(j - s.landing / N) > 2;
	}

	// ---- columns ----

	static Shape shape(Sector s, int i, int j) {
		return SHAPES[s.shape[idx(i, j)]];
	}

	static EdgeShape edge(Sector s, int i, int j, boolean alongX) {
		if (alongX ? i == N - 1 : j == N - 1) return EdgeShape.PLAIN;
		return EDGES[alongX ? s.eShape[idx(i, j)] : s.sShape[idx(i, j)]];
	}

	static int side(Sector s, int i, int j, boolean alongX) {
		return alongX ? s.eSide[idx(i, j)] : s.sSide[idx(i, j)];
	}

	static boolean channel(Sector s, int i, int j, boolean alongX) {
		if (alongX ? i == N - 1 : j == N - 1) return false;
		return alongX ? s.eChannel[idx(i, j)] : s.sChannel[idx(i, j)];
	}
}
