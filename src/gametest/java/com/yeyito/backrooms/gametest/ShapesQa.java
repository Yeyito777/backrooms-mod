package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.level0.Level0Shapes;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 0's room shapes in the game (BACKROOMS_QA=shapes): a tall hall from inside and through a doorway into it (the
 * lintel), a long one-wide corridor, a carpet step up to a raised floor, a pit, a second-tier platform, a fake
 * doorway, and a window into a sealed room. Each one is checked block by block against the layout, then shot.
 */
final class ShapesQa {
	private ShapesQa() {}

	private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout l = new Level0Layout(seed);
		Level0Props props = new Level0Props(l);
		int[] spawn = Level0.spawnColumn(seed);
		ClickQa.check(l.floorY(spawn[0], spawn[1]) == Level0Layout.FLOOR_Y && l.ceilingY(spawn[0], spawn[1]) == Level0Layout.CEILING_Y,
				"shapes: the spawn is on an ordinary 4-high floor");
		world.getServer().runCommand("gamerule spawn_mobs false");
		world.getServer().runCommand("gamemode spectator @p");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		List<String> missing = new ArrayList<>();

		// ---- tall hall: from a corner, looking across and up; pillared if one is near ----
		int[] tall = find(l, spawn, (x, z) -> {
			int[] r = l.room(x, z);
			return r != null && l.tall(x, z) && x == r[0] + r[1] / 2 && z == r[2] + r[3] / 2 && r[1] >= 10 && r[3] >= 10;
		});
		if (tall == null) tall = find(l, spawn, (x, z) -> l.tall(x, z));
		if (tall == null) missing.add("tall hall");
		else {
			int[] r = l.room(tall[0], tall[1]);
			int sx = r[0] + 1, sz = r[2] + 1;
			checkColumn(world, l, props, r[0] + r[1] / 2, r[2] + r[3] / 2, "tall hall middle");
			checkWallsCover(world, l, r);
			look(ctx, world, l, sx + 0.5, sz + 0.5, r[0] + r[1] - 1.5, l.ceilingY(tall[0], tall[1]) - 2.0, r[2] + r[3] - 1.5);
			Qa.shot(ctx, "shapes-1-tall-hall");
			look(ctx, world, l, r[0] + r[1] / 2 + 0.5, r[2] + r[3] - 1.5, r[0] + r[1] / 2 + 0.5, l.ceilingY(tall[0], tall[1]) - 3.0, r[2] + 0.5);
			Qa.shot(ctx, "shapes-2-tall-ceiling");
		}

		// ---- a doorway into a tall hall: 4 high, wallpaper over it ----
		int[] lintel = find(l, spawn, (x, z) -> l.doorway(x, z) != null && !l.wall(x, z) && l.topY(x, z) > l.ceilingY(x, z) + 2 && !l.step(x, z)
				&& l.ceilingY(x, z) - l.floorY(x, z) <= 6 && props.clear(x, z));
		if (lintel == null) missing.add("lintel doorway");
		else {
			int[] door = l.doorway(lintel[0], lintel[1]);
			int dx = door[0] == 0 ? 1 : 0, dz = door[0] == 0 ? 0 : 1;
			int side = l.tall(lintel[0] + dx, lintel[1] + dz) ? -1 : 1; // stand on the side that isn't the hall
			int top = l.topY(lintel[0], lintel[1]), ceil = l.ceilingY(lintel[0], lintel[1]);
			String lintelOk = world.getServer().computeOnServer(s -> {
				ServerLevel lvl = s.getLevel(Level0.LEVEL);
				for (int y = ceil; y < top; y++) if (!lvl.getBlockState(new BlockPos(lintel[0], y, lintel[1])).is(BackroomsBlocks.WALLPAPER)) return "y " + y + " is " + lvl.getBlockState(new BlockPos(lintel[0], y, lintel[1]));
				return lvl.getBlockState(new BlockPos(lintel[0], ceil - 1, lintel[1])).isAir() ? null : "doorway top not open";
			});
			ClickQa.check(lintelOk == null, "shapes: a doorway into a tall hall stays " + (ceil - l.floorY(lintel[0], lintel[1]) - 1) + " high with wallpaper above to y " + top + " (" + lintelOk + ")");
			double fx = lintel[0] + 0.5 + side * dx * 4, fz = lintel[1] + 0.5 + side * dz * 4;
			look(ctx, world, l, fx, fz, lintel[0] + 0.5 - side * dx * 4, ceil + 1.0, lintel[1] + 0.5 - side * dz * 4);
			Qa.shot(ctx, "shapes-3-into-tall-hall");
			// and from inside the hall, back at the doorway
			double hx = lintel[0] + 0.5 - side * dx * 5, hz = lintel[1] + 0.5 - side * dz * 5;
			look(ctx, world, l, hx, hz, lintel[0] + 0.5, ceil + 0.5, lintel[1] + 0.5);
			Qa.shot(ctx, "shapes-4-lintel-from-hall");
		}

		// ---- long corridor ----
		int[] corridor = find(l, spawn, (x, z) -> l.corridor(x, z) && (run(l, x, z, 1, 0) >= 24 || run(l, x, z, 0, 1) >= 24));
		if (corridor == null) missing.add("corridor");
		else {
			boolean alongX = run(l, corridor[0], corridor[1], 1, 0) >= 24;
			int n = run(l, corridor[0], corridor[1], alongX ? 1 : 0, alongX ? 0 : 1);
			ClickQa.check(n >= 24, "shapes: a one-wide corridor runs " + n + " blocks");
			look(ctx, world, l, corridor[0] + 0.5, corridor[1] + 0.5, corridor[0] + 0.5 + (alongX ? 20 : 0), l.floorY(corridor[0], corridor[1]) + 2.6,
					corridor[1] + 0.5 + (alongX ? 0 : 20));
			Qa.shot(ctx, "shapes-5-corridor");
		}

		// ---- a carpet step up to a raised floor ----
		int[] step = find(l, spawn, (x, z) -> stepDir(l, x, z, 0, 1) != null);
		if (step == null) missing.add("step");
		else {
			int[] d = stepDir(l, step[0], step[1], 0, 1);
			checkColumn(world, l, props, step[0], step[1], "step");
			look(ctx, world, l, step[0] + 0.5 - d[0] * 4, step[1] + 0.5 - d[1] * 4, step[0] + 0.5 + d[0] * 3, 2.0, step[1] + 0.5 + d[1] * 3);
			Qa.shot(ctx, "shapes-6-step-up");
		}

		// ---- a pit: looking down into it from the raised floor around ----
		int[] pit = find(l, spawn, (x, z) -> {
			int[] d = stepDir(l, x, z, 0, 1);
			if (d == null) return false;
			int[] r = l.room(x - d[0] * 2, z - d[1] * 2);
			return r != null && l.ceilingY(x - d[0] * 2, z - d[1] * 2) == Level0Layout.CEILING_Y + 1;
		});
		if (pit == null) missing.add("pit");
		else {
			int[] d = stepDir(l, pit[0], pit[1], 0, 1);
			look(ctx, world, l, pit[0] + 0.5 + d[0] * 3, pit[1] + 0.5 + d[1] * 3, pit[0] + 0.5 - d[0] * 4, 0.5, pit[1] + 0.5 - d[1] * 4);
			Qa.shot(ctx, "shapes-7-pit");
		}

		// ---- second-tier platform ----
		int[] high = find(l, spawn, (x, z) -> stepDir(l, x, z, 1, 2) != null);
		if (high == null) missing.add("level 2 platform");
		else {
			int[] d = stepDir(l, high[0], high[1], 1, 2);
			look(ctx, world, l, high[0] + 0.5 - d[0] * 4, high[1] + 0.5 - d[1] * 4, high[0] + 0.5 + d[0] * 3, 3.0, high[1] + 0.5 + d[1] * 3);
			Qa.shot(ctx, "shapes-8-platform");
		}

		// ---- fake doorway ----
		int[] fake = find(l, spawn, (x, z) -> l.fakeDoor(x, z) && !l.step(x, z));
		if (fake == null) missing.add("fake doorway");
		else {
			// the way through: wall straight behind, open in front (and not along the line into the gap's other column)
			int[] d = null;
			for (int[] dd : DIRS) if (l.wall(fake[0] + dd[0], fake[1] + dd[1]) && !l.wall(fake[0] - dd[0], fake[1] - dd[1])
					&& !l.fakeDoor(fake[0] - dd[0], fake[1] - dd[1])) d = dd;
			int[] dir = d;
			boolean backed = dir != null && world.getServer().computeOnServer(s -> {
				ServerLevel lvl = s.getLevel(Level0.LEVEL);
				int fy = l.floorY(fake[0], fake[1]);
				return lvl.getBlockState(new BlockPos(fake[0], fy + 2, fake[1])).isAir()
						&& !lvl.getBlockState(new BlockPos(fake[0] + dir[0], fy + 2, fake[1] + dir[1])).isAir();
			});
			ClickQa.check(backed, "shapes: a fake doorway is open with wall right behind it");
			if (dir != null) {
				look(ctx, world, l, fake[0] + 0.5 - dir[0] * 4, fake[1] + 0.5 - dir[1] * 4, fake[0] + 0.5, l.floorY(fake[0], fake[1]) + 2.0, fake[1] + 0.5);
				Qa.shot(ctx, "shapes-9-fake-door");
			}
		}

		// ---- window into a sealed room ----
		int[] window = find(l, spawn, (x, z) -> {
			int[] w = l.window(x, z);
			return w != null && w[2] >= 0;
		});
		if (window == null) missing.add("window");
		else {
			int[] w = l.window(window[0], window[1]);
			int dx = w[1] == 0 ? 1 : 0, dz = w[1] == 0 ? 0 : 1;
			int out = w[2] == 0 ? 1 : -1; // the viewer's side: away from the sealed room
			String glass = world.getServer().computeOnServer(s -> {
				ServerLevel lvl = s.getLevel(Level0.LEVEL);
				for (int y = w[0]; y <= w[0] + 1; y++) {
					BlockState st = lvl.getBlockState(new BlockPos(window[0], y, window[1]));
					if (!st.is(Level0Shapes.INTERIOR_WINDOW)) return "y " + y + " is " + st;
				}
				return null;
			});
			ClickQa.check(glass == null, "shapes: the window is two interior window blocks (" + glass + ")");
			boolean sealedRoomHasNoWay = sealedRoom(l, window[0] - out * dx * 2, window[1] - out * dz * 2);
			ClickQa.check(sealedRoomHasNoWay, "shapes: the room behind the window has no way in");
			look(ctx, world, l, window[0] + 0.5 + out * dx * 3, window[1] + 0.5 + out * dz * 3, window[0] + 0.5, w[0] + 1.0, window[1] + 0.5);
			Qa.shot(ctx, "shapes-10-window");
			look(ctx, world, l, window[0] + 0.5 + out * dx * 1.6, window[1] + 0.5 + out * dz * 1.6, window[0] + 0.5 - out * dx * 4, w[0] + 0.6, window[1] + 0.5 - out * dz * 4);
			Qa.shot(ctx, "shapes-11-through-window");
		}
		ClickQa.check(missing.isEmpty(), "shapes: every shape found near the spawn (missing: " + missing + ")");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		world.getServer().runCommand("gamemode creative @p");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
	}

	/** A step column with floor {@code lo} on one side and {@code hi} on the other along an axis: the direction to the high side. */
	private static int[] stepDir(Level0Layout l, int x, int z, int lo, int hi) {
		if (l.wall(x, z) || !l.step(x, z) || l.floorY(x, z) != lo) return null;
		for (int[] d : DIRS) {
			int ax = x + d[0], az = z + d[1], bx = x - d[0], bz = z - d[1];
			if (l.wall(ax, az) || l.wall(bx, bz) || l.room(ax, az) == null || l.room(bx, bz) == null) continue;
			if (l.floorY(ax, az) != hi || l.floorY(bx, bz) != lo) continue;
			boolean clear = true;
			for (int k = 1; k <= 4 && clear; k++) clear = !l.wall(x + d[0] * k, z + d[1] * k) && !l.wall(x - d[0] * k, z - d[1] * k);
			if (clear) return d;
		}
		return null;
	}

	/** Open columns in a straight line from (x, z), counting (x, z). */
	private static int run(Level0Layout l, int x, int z, int dx, int dz) {
		int n = 0;
		while (n < 80 && l.corridor(x + dx * n, z + dz * n)) n++;
		return n;
	}

	/** The room holding (x, z) is closed: walking from it never gets more than its own area (a flood fill stops). */
	private static boolean sealedRoom(Level0Layout l, int x, int z) {
		int[] r = l.room(x, z);
		if (r == null) return false;
		java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
		java.util.HashSet<Long> seen = new java.util.HashSet<>();
		q.add(new int[] {x, z});
		seen.add(((long) x << 32) ^ (z & 0xFFFFFFFFL));
		while (!q.isEmpty()) {
			int[] p = q.poll();
			if (p[0] <= r[0] - 1 || p[0] >= r[0] + r[1] + 1 || p[1] <= r[2] - 1 || p[1] >= r[2] + r[3] + 1) return false;
			for (int[] d : DIRS) {
				int nx = p[0] + d[0], nz = p[1] + d[1];
				if (l.wall(nx, nz) || !seen.add(((long) nx << 32) ^ (nz & 0xFFFFFFFFL))) continue;
				q.add(new int[] {nx, nz});
			}
		}
		return true;
	}

	/** Blocks in the world at an open column match the layout: floor (and step), open space, ceiling. */
	private static void checkColumn(TestSingleplayerContext world, Level0Layout l, Level0Props props, int x, int z, String what) {
		Level0Layout.Shape sh = l.shape(x, z);
		Level0Props.Prop[] col = props.column(x, z);
		String bad = world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			if (lvl.getBlockState(new BlockPos(x, sh.floor(), z)).isAir()) return "no floor at y " + sh.floor();
			for (int y = sh.floor() + 1; y < sh.ceiling(); y++) {
				BlockState st = lvl.getBlockState(new BlockPos(x, y, z));
				if (y == sh.floor() + 1 && sh.step()) {
					if (!st.is(Level0Shapes.CARPET_STEP)) return "no step at y " + y;
				} else if (!st.isAir() && (y >= col.length || col[y] == null)) return "y " + y + " is " + st;
			}
			BlockState c = lvl.getBlockState(new BlockPos(x, sh.ceiling(), z));
			if (c.isAir()) return "no ceiling at y " + sh.ceiling();
			return null;
		});
		ClickQa.check(bad == null, "shapes: the " + what + " column at " + x + " " + z + " matches the layout (floor " + sh.floor() + ", ceiling "
				+ sh.ceiling() + (sh.step() ? ", step" : "") + "; " + bad + ")");
	}

	/** Every wall column around a room rises at least as high as the room's ceiling. */
	private static void checkWallsCover(TestSingleplayerContext world, Level0Layout l, int[] r) {
		int ceil = l.ceilingY(r[0] + r[1] / 2, r[2] + r[3] / 2);
		String bad = world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			for (int x = r[0]; x <= r[0] + r[1]; x++) {
				for (int z = r[2]; z <= r[2] + r[3]; z++) {
					if (x != r[0] && x != r[0] + r[1] && z != r[2] && z != r[2] + r[3]) continue;
					int top = l.topY(x, z);
					if (top < ceil) return x + " " + z + " tops out at " + top;
					if (lvl.getBlockState(new BlockPos(x, ceil - 1, z)).isAir() && l.wall(x, z)) return x + " " + z + " has air at y " + (ceil - 1);
				}
			}
			return null;
		});
		ClickQa.check(bad == null, "shapes: the walls and lintels around a tall hall rise to its ceiling y " + ceil + " (" + bad + ")");
	}

	private interface Test { boolean at(int x, int z); }

	private static int[] find(Level0Layout l, int[] from, Test test) {
		for (int r = 4; r < 360; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) if (test.at(c[0], c[1])) return c;
			}
		}
		return null;
	}

	/** Puts the player (spectating, so nothing blocks the camera) at (x, z) on that column's floor, looking at a point. */
	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Layout l, double x, double z, double tx, double ty, double tz) {
		double feet = Level0Qa.standY(world, x, z);
		double dx = tx - x, dz = tz - z, dy = ty - (feet + 1.62);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + x + " " + feet + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}
}
