package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.level.ExploredMap;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * BACKROOMS_QA=levelmap: walk a winding route through Level 0 block by block, then the inventory's Level tab
 * (design/inventory/paper-doll/3-level.png): the explored map, the dotted trail, the arrow in several headings, the map
 * again after it is saved and read back, in low light, and the tab in the Overworld.
 */
final class LevelMapQa {
	private LevelMapQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout l = new Level0Layout(seed);
		int[] spawn = Level0.spawnColumn(seed);
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		Qa.shot(ctx, "levelmap-0-start");
		List<int[]> route = route(l, spawn, 160);
		for (int i = 0; i < route.size(); i++) {
			int[] c = route.get(i);
			int[] next = route.get(Math.min(i + 1, route.size() - 1));
			float yaw = (float) Math.toDegrees(Math.atan2(-(next[0] - c[0]), next[1] - c[1]));
			step(ctx, world, c[0] + 0.5, c[1] + 0.5, yaw);
		}
		ctx.waitTicks(10);

		open(ctx);
		Qa.shot(ctx, "levelmap-1-level-tab");
		String[] heads = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
		int[] last = route.get(route.size() - 1);
		for (int d = 0; d < 8; d += 3) {
			int dd = d;
			world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + (last[0] + 0.5) + " 1 " + (last[1] + 0.5) + " " + (180 + 45 * dd) + " 0");
			ctx.waitTicks(6);
			Qa.shot(ctx, "levelmap-2-arrow-" + heads[d]);
		}
		ctx.setScreen(() -> null);

		// Saved and read back as on relog.
		Path file = ctx.computeOnClient(mc -> ExploredMap.fileForTests());
		ctx.runOnClient(mc -> ExploredMap.flushForTests());
		if (file == null || !Files.exists(file)) throw new AssertionError("explored map was not saved (" + file + ")");
		int known = ctx.computeOnClient(mc -> (int) ExploredMap.at(last[0], last[1]));
		if (known != ExploredMap.UNKNOWN) throw new AssertionError("map not cleared on close");
		ctx.waitTicks(3);
		int back = ctx.computeOnClient(mc -> (int) ExploredMap.at(spawn[0], spawn[1]));
		if (back != ExploredMap.FLOOR) throw new AssertionError("explored map did not come back from " + file + ": spawn reads " + back);
		open(ctx);
		Qa.shot(ctx, "levelmap-3-reloaded");
		ctx.setScreen(() -> null);

		Level0Qa.toDark(ctx, world, true);
		ctx.waitTicks(10);
		open(ctx);
		Qa.shot(ctx, "levelmap-4-low-light");
		ctx.setScreen(() -> null);

		world.getServer().runCommand("execute in minecraft:overworld run spreadplayers 0 0 0 1 false @a");
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(40);
		open(ctx);
		Qa.shot(ctx, "levelmap-5-overworld");
		ctx.setScreen(() -> null);
	}

	private static void open(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.getInput().setCursorPos(1500, 1000);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.LEVEL));
		ctx.waitTicks(3);
	}

	private static void step(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw) {
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + x + " " + Level0Qa.standY(world, x, z) + " " + z + " " + yaw + " 0");
		ctx.waitTicks(2);
	}

	/**
	 * A walk of about len columns from the spawn: the shortest open path to the reachable column farthest in a
	 * direction that keeps changing, so the route turns corners.
	 */
	private static List<int[]> route(Level0Layout l, int[] from, int len) {
		List<int[]> out = new ArrayList<>();
		int[] at = from;
		out.add(at);
		int[][] goals = {{-1, 0}, {0, 1}, {-1, 0}, {0, -1}};
		for (int[] g : goals) {
			List<int[]> leg = path(l, at, g, len / goals.length);
			out.addAll(leg);
			if (!leg.isEmpty()) at = leg.get(leg.size() - 1);
		}
		return out;
	}

	/** BFS up to max steps; returns the path to the visited column farthest along dir. */
	private static List<int[]> path(Level0Layout l, int[] from, int[] dir, int max) {
		Map<Long, long[]> prev = new HashMap<>();
		ArrayDeque<int[]> q = new ArrayDeque<>();
		q.add(new int[] {from[0], from[1], 0});
		prev.put(k(from[0], from[1]), null);
		int[] best = from;
		int bestScore = Integer.MIN_VALUE;
		while (!q.isEmpty()) {
			int[] c = q.poll();
			int score = c[0] * dir[0] + c[1] * dir[1];
			if (score > bestScore) {
				bestScore = score;
				best = c;
			}
			if (c[2] >= max) continue;
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = c[0] + d[0], z = c[1] + d[1];
				if (prev.containsKey(k(x, z)) || l.wall(x, z)) continue;
				prev.put(k(x, z), new long[] {c[0], c[1]});
				q.add(new int[] {x, z, c[2] + 1});
			}
		}
		List<int[]> out = new ArrayList<>();
		int[] c = {best[0], best[1]};
		while (!(c[0] == from[0] && c[1] == from[1])) {
			out.add(0, c);
			long[] p = prev.get(k(c[0], c[1]));
			c = new int[] {(int) p[0], (int) p[1]};
		}
		return out;
	}

	private static long k(int x, int z) {
		return (long) x << 32 | (z & 0xFFFFFFFFL);
	}
}
