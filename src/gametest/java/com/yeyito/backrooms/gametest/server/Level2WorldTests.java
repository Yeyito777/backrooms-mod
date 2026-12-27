package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.Level2WorldBlocks;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Landmarks;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Layout.Cell;
import com.yeyito.backrooms.world.Level2Layout.EdgeShape;
import com.yeyito.backrooms.world.Level2Layout.Region;
import com.yeyito.backrooms.world.Level2Layout.Shape;
import com.yeyito.backrooms.world.Level2Loot;
import java.util.ArrayDeque;
import java.util.EnumMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 2's regions and space shapes (world/Level2Layout, Level2Shapes): heights in bounds with headroom, water held in,
 * and the boiler puzzle still solvable everywhere: from every landing, on foot with every pressure door shut, every
 * valve and the boiler room's door can be reached (a pure walk over the layout); then the generated world matches.
 */
public class Level2WorldTests {
	/** Sectors on a side, centred on the origin. */
	private static final int SECTORS = 4;
	private static final int[][] STEP = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	@GameTest
	public void layout(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level2Layout l = Level2.layout(Headless.seed(helper));
		int half = SECTORS / 2 * Level2Layout.SECTOR;
		int badHeight = 0, badRoom = 0, leaks = 0, crawls = 0;
		String firstLeak = null, firstRoom = null;
		for (int x = -half; x < half; x++) {
			for (int z = -half; z < half; z++) {
				if (l.cell(x, z) != Cell.TUNNEL) continue;
				int f = bottom(l, x, z), ce = l.ceilingY(x, z);
				if (f <= Level2Layout.MIN_Y || ce >= Level2Layout.MAX_Y) badHeight++;
				boolean crawl = l.crawl(x, z);
				if (crawl) crawls++;
				if (crawl ? ce - l.floorY(x, z) != 2 : ce - l.floorY(x, z) < 4) {
					badRoom++;
					if (firstRoom == null) firstRoom = x + "," + z + " (" + l.floorY(x, z) + ".." + ce + ")";
				}
				int w = l.waterTop(x, z);
				if (w == Level2Layout.DRY) continue;
				for (int[] d : STEP) {
					int nx = x + d[0], nz = z + d[1];
					for (int y = f + 1; y <= w; y++) {
						if (holds(l, nx, y, nz)) continue;
						leaks++;
						if (firstLeak == null) firstLeak = x + "," + y + "," + z + " -> " + nx + "," + nz;
					}
				}
			}
		}
		c.check(badHeight == 0, "layout: floors and ceilings within the dimension (" + badHeight + " columns out)");
		c.check(badRoom == 0, "layout: 3 blocks of headroom everywhere, 1.5 in crawlspaces (" + badRoom + " short, first " + firstRoom + ")");
		c.check(crawls > 0, "layout: crawlspaces exist (" + crawls + " columns)");
		c.check(leaks == 0, "layout: water is held in on every side (" + leaks + " leaks, first " + firstLeak + ")");

		// every region, shape and run shape within a few sectors
		EnumMap<Region, Integer> regions = new EnumMap<>(Region.class);
		EnumMap<Shape, Integer> shapes = new EnumMap<>(Shape.class);
		EnumMap<EdgeShape, Integer> edges = new EnumMap<>(EdgeShape.class);
		int n = 8 * Level2Layout.N;
		for (int I = -n / 2; I < n / 2; I++) {
			for (int J = -n / 2; J < n / 2; J++) {
				regions.merge(l.nodeRegion(I, J), 1, Integer::sum);
				if (!l.nodeOpen(I, J)) continue;
				shapes.merge(l.shape(I, J), 1, Integer::sum);
				if (l.eastEdge(I, J)) edges.merge(l.edgeShape(I, J, true), 1, Integer::sum);
			}
		}
		c.check(regions.size() == Region.values().length, "layout: all six regions within 8 x 8 sectors " + regions);
		c.check(shapes.size() == Shape.values().length, "layout: every node shape within 8 x 8 sectors " + shapes);
		c.check(edges.size() == EdgeShape.values().length, "layout: every run shape within 8 x 8 sectors " + edges);
		c.check(l.region(l.sector(0, 0).landingSpot()[0], l.sector(0, 0).landingSpot()[1]) == Region.MAINS, "layout: a landing is in the Mains");
		c.done();
	}

	/** From every landing, every valve, stash door and the boiler door are reachable on foot with the doors shut. */
	@GameTest
	public void reach(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level2Layout l = Level2.layout(Headless.seed(helper));
		int sectors = 0, solved = 0, manifolds = 0, manifoldsReached = 0, runs = 0, runsReached = 0, pits = 0, pitsReached = 0;
		String missed = "";
		for (int sx = -SECTORS / 2; sx < SECTORS / 2; sx++) {
			for (int sz = -SECTORS / 2; sz < SECTORS / 2; sz++) {
				Level2Layout.Sector s = l.sector(sx, sz);
				sectors++;
				// the walk covers this sector and a margin (tunnels cross borders)
				int x0 = s.originX() - 32, z0 = s.originZ() - 32, size = Level2Layout.SECTOR + 64;
				boolean[] seen = walk(l, s.landingSpot()[0], s.landingSpot()[1], x0, z0, size);
				boolean ok = true;
				for (Level2Layout.Line line : s.lines) {
					if (!besideReached(seen, x0, z0, size, line.valveX, line.valveZ)) { ok = false; missed += " valve " + line.colour + "@" + line.valveX + "," + line.valveZ; }
				}
				for (Level2Layout.Door d : s.doors) {
					if (!besideReached(seen, x0, z0, size, d.x(), d.z())) { ok = false; missed += " door@" + d.x() + "," + d.z(); }
				}
				if (ok) solved++;
				else missed += " [sector " + sx + "," + sz + "]";
				int[] m = l.manifoldOf(sx, sz);
				if (m != null) {
					manifolds++;
					if (at(seen, x0, z0, size, (m[0] + m[2]) / 2, (m[1] + m[3]) / 2 - 4)) manifoldsReached++;
				}
				for (Level2Layout.Run r : s.runs) {
					runs++;
					if (besideReached(seen, x0, z0, size, r.ax(), r.az()) && besideReached(seen, x0, z0, size, r.bx(), r.bz())) runsReached++;
				}
				for (int I = s.sx * Level2Layout.N; I < (s.sx + 1) * Level2Layout.N; I++) {
					for (int J = s.sz * Level2Layout.N; J < (s.sz + 1) * Level2Layout.N; J++) {
						if (l.shape(I, J) != Shape.PIT) continue;
						pits++;
						if (at(seen, x0, z0, size, I * Level2Layout.GRID + 4, J * Level2Layout.GRID + 4)) pitsReached++;
					}
				}
			}
		}
		c.check(solved == sectors, "reach: every landing reaches its three valves, stash doors and boiler door (" + solved + "/" + sectors + ";" + missed + ")");
		c.check(manifolds == manifoldsReached, "reach: every manifold's floor is reached (" + manifoldsReached + "/" + manifolds + ")");
		c.check(runs == runsReached && runs > 0, "reach: both shafts of every lower run are reached (" + runsReached + "/" + runs + ")");
		c.check(pits == pitsReached && pits > 0, "reach: every pump pit's catwalk is reached (" + pitsReached + "/" + pits + ")");
		c.done();
	}

	/** In the generated world: a crawlspace's slab, a pit's catwalk over water, a sump's water, a shaft's ladder, the manifold's height. */
	@GameTest(maxTicks = 400)
	public void generated(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level2Layout l = Level2.layout(Headless.seed(helper));
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		int[] crawl = find(l, l::crawl);
		int[] walk = find(l, (x, z) -> l.catwalk(x, z) && l.railing(x, z) < 0);
		int[] sump = find(l, (x, z) -> l.flooded(x, z) && l.floorY(x, z) == Level2Layout.FLOOR_Y - 1 && l.storage(x, z) == null);
		int[] shaft = find(l, l::shaft);
		// A hall where the tunnel cuts one of the walls at the end of the cross walk.
		int[] hall = find(l, (x, z) -> {
			int[] m = l.manifoldRect(x, z);
			if (m == null || x != m[0] + 6 || z != m[1] + 6) return false;
			int middle = m[1] + (m[3] - m[1]) / 2;
			return l.open(m[0], middle) || l.open(m[2], middle);
		});
		int[] brick = find(l, (x, z) -> l.arch(x, z) == 4 && l.weight(Region.OLD_BRICK, x, z) > 0.9 && l.pipe(x, z) == null);
		c.check(crawl != null && walk != null && sump != null && shaft != null && hall != null && brick != null,
				"generated: a crawlspace, pit catwalk, sump, shaft, manifold and brick arch near the origin");
		if (crawl == null || walk == null || sump == null || shaft == null || hall == null || brick == null) {
			c.done();
			return;
		}
		for (int[] p : new int[][] {crawl, walk, sump, shaft, hall, brick}) Headless.loadChunks(level, p[0], p[1], 1);
		BlockState slab = level.getBlockState(new BlockPos(crawl[0], Level2Layout.FLOOR_Y + 2, crawl[1]));
		c.check(slab.getBlock() instanceof net.minecraft.world.level.block.SlabBlock && level.getBlockState(new BlockPos(crawl[0], Level2Layout.FLOOR_Y + 1, crawl[1])).isAir(),
				"generated: a crawlspace is a slab over one clear block (" + slab + ")");
		BlockState grate = level.getBlockState(new BlockPos(walk[0], Level2Layout.FLOOR_Y, walk[1]));
		BlockState pitWater = level.getBlockState(new BlockPos(walk[0], -2, walk[1]));
		c.check(grate.is(Level2Blocks.FLOOR_GRATE) && pitWater.is(Blocks.WATER), "generated: a catwalk's grating over pit water (" + grate + ", " + pitWater + ")");
		BlockState wade = level.getBlockState(new BlockPos(sump[0], Level2Layout.FLOOR_Y, sump[1]));
		c.check(wade.is(Blocks.WATER) && level.getBlockState(new BlockPos(sump[0], Level2Layout.FLOOR_Y + 1, sump[1])).isAir(),
				"generated: a sump wades one deep (" + wade + ")");
		BlockState ladder = level.getBlockState(new BlockPos(shaft[0], Level2Layout.FLOOR_Y, shaft[1]));
		BlockState lower = level.getBlockState(new BlockPos(shaft[0], Level2Layout.LOWER_FLOOR, shaft[1]));
		BlockState low = level.getBlockState(new BlockPos(shaft[0], Level2Layout.LOWER_FLOOR + 1, shaft[1]));
		c.check(ladder.is(Level2WorldBlocks.SERVICE_LADDER) && low.is(Level2WorldBlocks.SERVICE_LADDER) && lower.isSolid(),
				"generated: a shaft's ladder runs down to a lower run's floor (" + ladder + ", " + low + ", " + lower + ")");
		BlockState roof = level.getBlockState(new BlockPos(hall[0], 16, hall[1]));
		c.check(!roof.isAir() && level.getBlockState(new BlockPos(hall[0], 12, hall[1])).isAir() || level.getBlockState(new BlockPos(hall[0], 12, hall[1])).is(Level2Blocks.STEAM_PIPE),
				"generated: the manifold is open to y 16 (" + roof + ")");
		int[] m = l.manifoldRect(hall[0], hall[1]);
		for (int x : new int[] {m[0] + 1, m[2] - 1}) {
			int supported = 0;
			for (int z = m[1] + 1; z < m[3]; z++) {
				for (int y = Level2Layout.FLOOR_Y + 1; y <= 7; y++) {
					BlockPos pos = new BlockPos(x, y, z);
					BlockState state = level.getBlockState(pos);
					if (state.is(Level2WorldBlocks.SERVICE_LADDER) && state.canSurvive(level, pos)) supported++;
				}
			}
			c.check(supported == 6, "generated: the manifold ladder at x=" + x + " has backing from floor to deck (" + supported + "/6)");
		}
		BlockPos deck = new BlockPos(m[2] - 2, 7, m[3] - 2);
		c.check(stocked(level, deck, Level2Loot.STASH), "generated: stash on the manifold's deck at " + deck);
		int[] end = find(l, (x, z) -> floodedSupplies(l, x, z) != null);
		BlockPos tools = end == null ? null : floodedSupplies(l, end[0], end[1]);
		c.check(stocked(level, tools, Level2Loot.TOOLBOX), "generated: tools in a flooded dead end at " + tools);
		BlockState vault = level.getBlockState(new BlockPos(brick[0], 6, brick[1]));
		c.check(vault.is(Level2WorldBlocks.OLD_BRICK) && level.getBlockState(new BlockPos(brick[0], 5, brick[1])).isAir(),
				"generated: an Old brick arch's middle is a block higher (" + vault + ")");
		c.done();
	}

	/** A dead end's crate or cabinet, one block from its node centre and sunk with the floor in a sump. */
	private static BlockPos floodedSupplies(Level2Layout l, int x, int z) {
		if (Math.floorMod(x, Level2Layout.GRID) != 4 || Math.floorMod(z, Level2Layout.GRID) != 4) return null;
		for (int[] d : STEP) {
			int a = x + d[0], b = z + d[1];
			int[] st = l.storage(a, b);
			if (st != null && st[2] == Level2Loot.TOOLBOX && l.flooded(a, b) && !Level2Landmarks.of(l).covers(a, b))
				return new BlockPos(a, l.floorY(a, b) + 1, b);
		}
		return null;
	}

	private static boolean stocked(ServerLevel level, BlockPos pos, int kind) {
		return pos != null && level.getBlockEntity(pos) instanceof StorageBlockEntity box && box.getLootTable() != null
				&& box.getLootTable().identifier().getPath().equals(Level2Loot.table(kind));
	}

	// ---- the walk ----

	/** The lowest open y of a column: a pit's or trench's bottom under its catwalk or pipes. */
	private static int bottom(Level2Layout l, int x, int z) {
		if (l.pit(x, z)) return -4;
		if (l.hop(x, z) != 0) return -2;
		return l.floorY(x, z);
	}

	/** Whether (x, y, z) holds water in: water there, or a solid block. */
	private static boolean holds(Level2Layout l, int x, int y, int z) {
		Cell cell = l.cell(x, z);
		if (cell == Cell.WALL || cell == Cell.BOILER || cell == Cell.SHAFT) return y <= Level2Layout.CEILING_Y;
		int b = bottom(l, x, z), w = l.waterTop(x, z);
		if (y <= b) return true;
		if (w != Level2Layout.DRY && y <= w) return true;
		if (y == Level2Layout.FLOOR_Y && (l.catwalk(x, z) || l.hop(x, z) == 2)) return true;
		return y >= l.ceilingY(x, z);
	}

	/**
	 * Every column reachable on foot from (sx, sz) within the window on the tunnel level: open columns, not through
	 * pressure doors or the lift gate, around pit holes (a fall is not a way). Lower runs only add ways, so they are left
	 * out: the puzzle must not need them.
	 */
	private static boolean[] walk(Level2Layout l, int sx, int sz, int x0, int z0, int size) {
		boolean[] seen = new boolean[size * size];
		ArrayDeque<int[]> q = new ArrayDeque<>();
		seen[(sx - x0) + (sz - z0) * size] = true;
		q.add(new int[] {sx, sz});
		while (!q.isEmpty()) {
			int[] p = q.poll();
			for (int[] d : STEP) {
				int nx = p[0] + d[0], nz = p[1] + d[1];
				int i = nx - x0, j = nz - z0;
				if (i < 0 || j < 0 || i >= size || j >= size || seen[i + j * size]) continue;
				if (!walkable(l, nx, nz)) continue;
				seen[i + j * size] = true;
				q.add(new int[] {nx, nz});
			}
		}
		return seen;
	}

	private static boolean walkable(Level2Layout l, int x, int z) {
		if (l.cell(x, z) != Cell.TUNNEL) return false;
		if (l.door(x, z) != null || l.gate(x, z) != null) return false;
		if (l.valve(x, z) != null) return false;
		if (l.pit(x, z) && !l.catwalk(x, z)) return false;
		return true;
	}

	private static boolean at(boolean[] seen, int x0, int z0, int size, int x, int z) {
		int i = x - x0, j = z - z0;
		return i >= 0 && j >= 0 && i < size && j < size && seen[i + j * size];
	}

	private static boolean besideReached(boolean[] seen, int x0, int z0, int size, int x, int z) {
		for (int[] d : STEP) if (at(seen, x0, z0, size, x + d[0], z + d[1])) return true;
		return false;
	}

	private interface ColumnTest { boolean ok(int x, int z); }

	private static int[] find(Level2Layout l, ColumnTest t) {
		for (int r = 0; r < 1500; r += 2) {
			for (int x = -r; x <= r; x += 2) {
				for (int z = -r; z <= r; z += 2) {
					if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
					if (t.ok(x, z)) return new int[] {x, z};
				}
			}
		}
		return null;
	}
}
