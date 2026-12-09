package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level2.Level2WorldBlocks;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2ChunkGenerator;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Layout.EdgeShape;
import com.yeyito.backrooms.world.Level2Layout.Region;
import com.yeyito.backrooms.world.Level2Layout.Shape;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 2's regions and space shapes in the running game. {@code level2regions}: a long straight run deep in each region,
 * seen down its length from a junction. {@code level2shapes}: each shape from where it reads best (a crawlspace's
 * mouth, a pipe-hop trench, an alcove, a pump pit from its tunnel and from its catwalk, a shaft from above and its
 * lower run from inside, the manifold from its floor and from its deck). Every view is taken twice: as it is (lit as a
 * player finds it) and with night vision ("-seen"), so the shape can be judged where the level leaves it dark.
 */
final class Level2WorldQa {
	private Level2WorldQa() {}

	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "level2world: " + what);
	}

	private interface NodeTest { boolean ok(int I, int J); }

	private interface ColumnTest { boolean ok(int x, int z); }

	static void regions(ClientGameTestContext ctx, TestSingleplayerContext world) {
		Level2Layout l = setUp(world, ctx);
		for (Region r : Region.values()) {
			// a straight run of two tunnels out of a junction deep in the region
			int[] view = null;
			for (int d = 0; d < 4 && view == null; d++) {
				final int dir = d;
				int[] n = node(l, (I, J) -> l.nodeRegion(I, J) == r && l.regionWeight(I * 8 + 4, J * 8 + 4) > 0.8 && l.kindAt(I * 8 + 4, J * 8 + 4) == Level2Layout.K_PLAIN
						&& (r != Region.STEAM_GALLERIES || l.shape(I, J) == Shape.GALLERY) && (r == Region.STEAM_GALLERIES || l.shape(I, J) == Shape.TUNNEL)
						&& straight(l, I, J, dir, 2) && (r != Region.FLOODED_SUMPS || l.flooded(I * 8 + 4, J * 8 + 4))
						&& (r != Region.OLD_BRICK || litAhead(l, I, J, dir)));
				if (n != null) view = new int[] {n[0], n[1], d};
			}
			check(view != null, "a straight run deep in " + r + " near the origin");
			if (view == null) continue;
			int x = view[0] * 8 + 4 - STEP[view[2]][0] * 1, z = view[1] * 8 + 4 - STEP[view[2]][1] * 1;
			int y = l.floorY(x, z) + 1;
			if (r == Region.STEAM_GALLERIES || r == Region.COLD_MAINS) {
				look(ctx, world, x, y, z, x + STEP[view[2]][0] * 20, y + 1.2, z + STEP[view[2]][1] * 20);
				ctx.waitTicks(240); // the haze and frost build up round the player
			}
			pair(ctx, world, x, y, z, x + STEP[view[2]][0] * 20, y + 1.2, z + STEP[view[2]][1] * 20, "level2world-region-" + r.name().toLowerCase());
			if (r == Region.COLD_MAINS) { // the frost up close: the wall beside, then the ceiling ahead
				int sx = STEP[view[2]][1], sz = STEP[view[2]][0];
				pair(ctx, world, x + STEP[view[2]][0] * 3, y, z + STEP[view[2]][1] * 3, x + STEP[view[2]][0] * 5 + sx * 3, y + 2.2, z + STEP[view[2]][1] * 5 + sz * 3,
						"level2world-region-cold_mains-wall");
			}
			System.out.println("[Level2WorldQa] region " + r + " at " + x + "," + z + " floor " + l.floorY(x, z) + " ceiling " + l.ceilingY(x, z) + " shape " + l.shapeAt(x, z) + " seed " + l.seed());
		}
		done(ctx, world);
	}

	static void shapes(ClientGameTestContext ctx, TestSingleplayerContext world) {
		Level2Layout l = setUp(world, ctx);
		int F = Level2Layout.FLOOR_Y;

		// a gallery: down two wide runs
		int[] gal = node(l, (I, J) -> l.edgeShape(I, J, true) == EdgeShape.WIDE && l.edgeShape(I + 1, J, true) == EdgeShape.WIDE && l.eastEdge(I, J) && l.eastEdge(I + 1, J));
		check(gal != null, "a gallery near the origin");
		if (gal != null) {
			int gx = gal[0] * 8 + 2, gz = gal[1] * 8 + 5;
			pair(ctx, world, gx, F + 1, gz, gx + 20, F + 2.5, gz - 1, "level2world-shape-gallery");
			check(l.ceilingY(gx + 6, gz) == 7, "a gallery's ceiling is at 7 (" + l.ceilingY(gx + 6, gz) + ")");
		}
		// a crawlspace's mouth, from the junction before it
		int[] cr = run(l, EdgeShape.CRAWL, (I, J) -> l.weight(Region.OLD_BRICK, I * 8 + 4, J * 8 + 4) > 0.9 && l.weight(Region.OLD_BRICK, I * 8 + 12, J * 8 + 12) > 0.9);
		if (cr == null) cr = run(l, EdgeShape.CRAWL);
		check(cr != null, "a crawlspace near the origin");
		if (cr != null) {
			int[] a = runStart(cr);
			pair(ctx, world, a[0], F + 1, a[1], a[0] + a[2] * 6, F + 1.2, a[1] + a[3] * 6, "level2world-shape-crawlspace");
			BlockState slab = state(a[0] + a[2] * 4, F + 2, a[1] + a[3] * 4);
			check(slab.getBlock() instanceof net.minecraft.world.level.block.SlabBlock, "a crawlspace's ceiling is a slab (" + slab + ")");
		}
		// a pipe-hop trench
		int[] hop = run(l, EdgeShape.HOP);
		check(hop != null, "a pipe-hop near the origin");
		if (hop != null) {
			int[] a = runStart(hop);
			pair(ctx, world, a[0], F + 1, a[1], a[0] + a[2] * 7, F - 0.5, a[1] + a[3] * 7, "level2world-shape-pipe-hop");
		}
		// an alcove, from across the run
		int[] al = column(l, (x, z) -> l.alcove(x, z) >= 0 && l.alcove(x + 1, z) >= 0 || l.alcove(x, z) >= 0 && l.alcove(x, z + 1) >= 0);
		check(al != null, "an alcove near the origin");
		if (al != null) {
			int f = l.alcove(al[0], al[1]);
			int ox = STEP[f][0] * 3, oz = STEP[f][1] * 3;
			pair(ctx, world, al[0] + ox, l.floorY(al[0] + ox, al[1] + oz) + 1, al[1] + oz, al[0], F + 1.5, al[1], "level2world-shape-alcove");
		}
		// a pump pit: from its tunnel, then from the middle of its catwalk down into the water
		int[] pit = node(l, (I, J) -> l.shape(I, J) == Shape.PIT);
		check(pit != null, "a pump pit near the origin");
		if (pit != null) {
			int cx = pit[0] * 8 + 4, cz = pit[1] * 8 + 4;
			for (int d = 0; d < 4; d++) {
				int ex = cx + STEP[d][0] * 6, ez = cz + STEP[d][1] * 6;
				if (!l.open(ex, ez) || l.pit(ex, ez)) continue;
				pair(ctx, world, ex, l.floorY(ex, ez) + 1, ez, cx - STEP[d][0] * 3, F - 2, cz - STEP[d][1] * 3, "level2world-shape-pit");
				break;
			}
			pair(ctx, world, cx, F + 1, cz, cx + 3, -3, cz + 2, "level2world-shape-pit-catwalk");
			BlockState g = state(cx, F, cz);
			check(g.is(com.yeyito.backrooms.block.level2.Level2Blocks.FLOOR_GRATE), "a pit's catwalk is grating (" + g + ")");
		}
		// a shaft: from beside it looking down, then its lower run from inside
		Level2Layout.Run run = null;
		for (int r = 0; r < 6 && run == null; r++) {
			for (int sx = -r; sx <= r && run == null; sx++) for (int sz = -r; sz <= r && run == null; sz++) {
				if (Math.max(Math.abs(sx), Math.abs(sz)) != r) continue;
				var s = l.sector(sx, sz);
				if (!s.runs.isEmpty()) run = s.runs.get(0);
			}
		}
		check(run != null, "a shaft and lower run near the origin");
		if (run != null) {
			int[] d = STEP[run.dir()];
			int sx = run.ax() + d[0] * 3, sz = run.az() + d[1] * 3;
			pair(ctx, world, sx, F + 1, sz, run.ax(), F - 2, run.az(), "level2world-shape-shaft");
			int mx = (run.ax() + run.bx()) / 2, mz = (run.az() + run.bz()) / 2;
			pair(ctx, world, mx, Level2Layout.LOWER_FLOOR + 1, mz, run.bx(), Level2Layout.LOWER_FLOOR + 2.5, run.bz(), "level2world-shape-lower-run");
			BlockState lad = state(run.ax(), Level2Layout.LOWER_FLOOR + 2, run.az());
			check(lad.is(Level2WorldBlocks.SERVICE_LADDER), "a shaft has a ladder (" + lad + ")");
		}
		// the manifold: from its floor, then from its deck
		int[] m = null;
		for (int r = 0; r < 10 && m == null; r++) {
			for (int sx = -r; sx <= r && m == null; sx++) for (int sz = -r; sz <= r && m == null; sz++) {
				if (Math.max(Math.abs(sx), Math.abs(sz)) == r) m = l.manifoldOf(sx, sz);
			}
		}
		check(m != null, "a manifold within 10 sectors of the origin");
		if (m != null) {
			int cx = (m[0] + m[2]) / 2, cz = (m[1] + m[3]) / 2;
			pair(ctx, world, m[0] + 6, F + 1, m[1] + 8, m[2] - 4, 12, m[3] - 6, "level2world-manifold-floor");
			pair(ctx, world, m[0] + 2, Level2Layout.FLOOR_Y + 6, cz + 4, m[2] - 3, 6, m[3] - 2, "level2world-manifold-deck");
			System.out.println("[Level2WorldQa] manifold " + m[0] + "," + m[1] + " .. " + m[2] + "," + m[3] + " centre " + cx + "," + cz);
		}
		done(ctx, world);
	}

	// ---- finding ----

	/** A run of this shape in the nearest sectors: {I, J, alongX ? 1 : 0}. */
	private static int[] run(Level2Layout l, EdgeShape shape) {
		return run(l, shape, (I, J) -> true);
	}

	private static int[] run(Level2Layout l, EdgeShape shape, NodeTest also) {
		int[] n = node(l, (I, J) -> (l.eastEdge(I, J) && l.edgeShape(I, J, true) == shape || l.southEdge(I, J) && l.edgeShape(I, J, false) == shape) && also.ok(I, J));
		if (n == null) return null;
		boolean ax = l.eastEdge(n[0], n[1]) && l.edgeShape(n[0], n[1], true) == shape;
		return new int[] {n[0], n[1], ax ? 1 : 0};
	}

	/** Where a run starts (its first node's centre) and its direction {x, z, dx, dz}. */
	private static int[] runStart(int[] run) {
		return new int[] {run[0] * 8 + 4, run[1] * 8 + 4, run[2], 1 - run[2]};
	}

	/** Whether a gas lamp burns along the first two runs ahead of node (I, J) going D. */
	private static boolean litAhead(Level2Layout l, int I, int J, int d) {
		for (int k = 2; k <= 16; k++) {
			int x = I * 8 + 4 + STEP[d][0] * k, z = J * 8 + 4 + STEP[d][1] * k;
			for (int o = -2; o <= 2; o++) {
				int cx = x + STEP[d][1] * o, cz = z + STEP[d][0] * o;
				if (Level2ChunkGenerator.gasLampLit(l, cx, cz)) return true;
			}
		}
		return false;
	}

	private static boolean straight(Level2Layout l, int I, int J, int d, int n) {
		for (int k = 0; k < n; k++) {
			int a = I + STEP[d][0] * k, b = J + STEP[d][1] * k;
			boolean e = d == 0 ? l.eastEdge(a - 1, b) : d == 1 ? l.southEdge(a, b - 1) : d == 2 ? l.eastEdge(a, b) : l.southEdge(a, b);
			if (!e) return false;
		}
		return true;
	}

	/** The nearest node (spiralling out from the origin) passing the test. */
	private static int[] node(Level2Layout l, NodeTest t) {
		for (int r = 0; r <= 120; r++) {
			for (int I = -r; I <= r; I++) {
				for (int J = -r; J <= r; J++) {
					if (Math.max(Math.abs(I), Math.abs(J)) != r) continue;
					if (l.nodeOpen(I, J) && t.ok(I, J)) return new int[] {I, J};
				}
			}
		}
		return null;
	}

	private static int[] column(Level2Layout l, ColumnTest t) {
		for (int r = 0; r <= 600; r++) {
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
					if (t.ok(x, z)) return new int[] {x, z};
				}
			}
		}
		return null;
	}

	// ---- looking ----

	private static Level2Layout setUp(TestSingleplayerContext world, ClientGameTestContext ctx) {
		current = ctx;
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runCommand("gamerule spawn_mobs false");
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p 0 2 0");
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		return Level2.layout(seed);
	}

	private static void done(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("effect clear @p");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	private static ClientGameTestContext current;

	private static BlockState state(int x, int y, int z) {
		return current.computeOnClient(mc -> mc.level.getBlockState(new BlockPos(x, y, z)));
	}

	/** The view as it is, then with night vision. */
	private static void pair(ClientGameTestContext ctx, TestSingleplayerContext world, int x, double y, int z, double tx, double ty, double tz, String name) {
		world.getServer().runCommand("effect clear @p");
		look(ctx, world, x, y, z, tx, ty, tz);
		ctx.waitTicks(20);
		Qa.shot(ctx, name);
		world.getServer().runCommand("effect give @p night_vision 30 0 true");
		ctx.waitTicks(10);
		Qa.shot(ctx, name + "-seen");
		world.getServer().runCommand("effect clear @p");
	}

	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, int x, double y, int z, double tx, double ty, double tz) {
		double ex = x + 0.5, ez = z + 0.5, ey = y + 1.62;
		double ddx = tx + 0.5 - ex, ddz = tz + 0.5 - ez, ddy = ty - ey;
		float yaw = (float) Math.toDegrees(Math.atan2(-ddx, ddz));
		float pitch = (float) -Math.toDegrees(Math.atan2(ddy, Math.sqrt(ddx * ddx + ddz * ddz)));
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + ex + " " + y + " " + ez + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}
}
