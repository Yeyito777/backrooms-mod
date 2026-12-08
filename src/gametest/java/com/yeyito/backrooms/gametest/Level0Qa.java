package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.attribute.EnvironmentAttributes;

/** Level 0 is where a new world starts: views from the spawn, up at a light, a dark patch and a wet patch. */
final class Level0Qa {
	private Level0Qa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String dim = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).level().dimension().identifier().toString());
		if (!dim.equals(Level0.ID.toString())) throw new AssertionError("new world started in " + dim + ", not Level 0");
		Qa.shot(ctx, "level0-0-spawn");
		String hum = ctx.computeOnClient(mc -> {
			if (mc.getSoundManager().getSoundEvent(Level0.HUM_ID) == null) return "sounds.json has no " + Level0.HUM_ID;
			var loop = mc.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, mc.player.position()).loop();
			return loop.isPresent() && loop.get().value().location().equals(Level0.HUM_ID) ? null : "ambient loop here is " + loop;
		});
		if (hum != null) throw new AssertionError(hum);

		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout layout = new Level0Layout(seed);
		int[] spawn = Level0.spawnColumn(seed);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[][] dirs = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
		for (int i = 0; i < 4; i++) {
			// Step back from the spawn until the view down this direction is long, so the shot shows the maze.
			int bx = spawn[0], bz = spawn[1];
			for (int back = 0; back < 6 && run(layout, bx, bz, dirs[i]) < 10 && !layout.wall(bx - dirs[i][0], bz - dirs[i][1]); back++) {
				bx -= dirs[i][0];
				bz -= dirs[i][1];
			}
			tp(ctx, world, bx + 0.5, bz + 0.5, i * 90, 5);
			Qa.shot(ctx, "level0-1-yaw" + i * 90);
		}
		tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 30, -55);
		Qa.shot(ctx, "level0-2-ceiling");

		int[] dark = find(layout, spawn, (x, z) -> layout.dark(x, z) && !layout.dark(x - 12, z) && run(layout, x - 12, z, new int[] {1, 0}) >= 14);
		if (dark != null) {
			tp(ctx, world, dark[0] - 11.5, dark[1] + 0.5, -90, 5);
			Qa.shot(ctx, "level0-3-dark-edge");
		}
		int[] wet = find(layout, spawn, (x, z) -> layout.floor(x, z) == Level0Layout.Floor.SOAKED && run(layout, x, z - 3, new int[] {0, 1}) >= 4);
		if (wet != null) {
			tp(ctx, world, wet[0] + 0.5, wet[1] - 2.5, 0, 35);
			Qa.shot(ctx, "level0-4-wet");
		}
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		Level0PropsQa.run(ctx, world);
		tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
	}

	/** Stands the player deep inside a patch where the lights are out (low light), or back at the spawn. */
	static void toDark(ClientGameTestContext ctx, TestSingleplayerContext world, boolean dark) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout l = new Level0Layout(seed);
		int[] spawn = Level0.spawnColumn(seed);
		int[] spot = !dark ? spawn : find(l, spawn, (x, z) -> {
			if (l.wall(x, z)) return false;
			for (int ox = -10; ox <= 10; ox += 2) for (int oz = -10; oz <= 10; oz += 2) if (!l.dark(x + ox, z + oz)) return false;
			return true;
		});
		if (spot == null) throw new AssertionError("no unlit patch near the spawn");
		tp(ctx, world, spot[0] + 0.5, spot[1] + 0.5, 0, 0);
	}

	/** Open columns in a straight line from (x, z) along dir, counting (x, z) itself. */
	private static int run(Level0Layout l, int x, int z, int[] dir) {
		int n = 0;
		while (n < 40 && !l.wall(x + dir[0] * n, z + dir[1] * n)) n++;
		return n;
	}

	private interface Test { boolean at(int x, int z); }

	private static int[] find(Level0Layout l, int[] from, Test test) {
		for (int r = 4; r < 400; r += 2) {
			for (int i = -r; i <= r; i += 2) {
				int[][] candidates = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : candidates) if (test.at(c[0], c[1])) return c;
			}
		}
		return null;
	}

	/** Where feet rest in the column under (x, z): on its floor, or on a carpet step half a block up. */
	static double standY(TestSingleplayerContext world, double x, double z) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout l = new Level0Layout(seed);
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		return l.floorY(bx, bz) + 1 + (l.step(bx, bz) ? 0.5 : 0);
	}

	static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + x + " " + standY(world, x, z) + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}
}
