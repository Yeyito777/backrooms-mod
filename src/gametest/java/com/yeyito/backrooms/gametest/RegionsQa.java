package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Level 0's regions (BACKROOMS_QA=regions): the player stands in the middle of the nearest region of each kind and
 * looks down a long run of open floor, two ways, so each can be judged at a glance; then close-ups of what sets
 * them apart (a cubicle farm, a storage cage and crate rows, standing water, a leaking tile, worn wallpaper).
 */
final class RegionsQa {
	private RegionsQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout l = new Level0Layout(seed);
		Level0Props props = new Level0Props(l);
		int[] spawn = Level0.spawnColumn(seed);
		world.getServer().runCommand("time set midnight");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		StringBuilder log = new StringBuilder();
		for (Level0Layout.Region r : Level0Layout.Region.values()) {
			RoomTest roomTest = switch (r) {
				case OFFICE -> room -> roomHas(props, room, Level0Props.Kind.PARTITION, 1);
				case STORAGE -> room -> roomHas(props, room, Level0Props.Kind.CRATE, 2) || roomHas(props, room, Level0Props.Kind.CHAIN_FENCE, 1);
				default -> room -> true;
			};
			String name = "regions-" + r.name().toLowerCase();
			RoomTest lit = r == Level0Layout.Region.DEAD ? roomTest : room -> !l.dark(room[0] + room[1] / 2, room[2] + room[3] / 2) && roomTest.ok(room);
			int[] room = findRoom(l, spawn, r, lit);
			if (room != null && portrait(ctx, world, l, props, room, r == Level0Layout.Region.OFFICE)) {
				log.append(String.format(" %s:room %d,%d(%.0f)", r, room[0], room[2], Math.hypot(room[0] - spawn[0], room[2] - spawn[1])));
				Qa.shot(ctx, name + "-room");
			} else log.append(" ").append(r).append(":no room");
			int[] at = find(spawn, (x, z) -> l.region(x, z) == r && l.regionWeight(x, z) >= 0.97 && view(l, props, x, z) >= 0);
			if (at == null) continue;
			int dir = view(l, props, at[0], at[1]);
			Level0Qa.tp(ctx, world, at[0] + 0.5, at[1] + 0.5, dir * 90, 6);
			ctx.waitTicks(20);
			Qa.shot(ctx, name + "-run");
		}
		System.out.println("[RegionsQa] seed " + seed + " spawn " + spawn[0] + "," + spawn[1] + " regions:" + log);

		closeUp(ctx, world, l, props, spawn, "regions-cage", (x, z) -> has(props, x, z, Level0Props.Kind.CHAIN_FENCE) && l.weight(Level0Layout.Region.STORAGE, x, z) > 0.9, 4, 12);
		closeUp(ctx, world, l, props, spawn, "regions-crates", (x, z) -> props.column(x, z).length > 3 && props.column(x, z)[3] != null
				&& props.column(x, z)[3].kind() == Level0Props.Kind.CRATE, 4, 10);
		closeUp(ctx, world, l, props, spawn, "regions-standing", (x, z) -> l.floor(x, z) == Level0Layout.Floor.STANDING
				&& l.floor(x + 3, z) == Level0Layout.Floor.STANDING && !l.dark(x, z), 3, 35);
		closeUp(ctx, world, l, props, spawn, "regions-leak", (x, z) -> props.regions().leaking(x, z) && !l.dark(x, z), 2, -50);
		closeUp(ctx, world, l, props, spawn, "regions-worn", (x, z) -> l.wall(x, z) && l.weight(Level0Layout.Region.OLD, x, z) > 0.95
				&& !l.wall(x + 1, z) && l.wall(x, z + 1) && l.wall(x, z - 1), 3, 0);
		closeUp(ctx, world, l, props, spawn, "regions-dead-light", (x, z) -> l.loneLight(x + 1, z + 1) && l.ceiling(x + 1, z + 1) == Level0Layout.Ceiling.LIGHT, 5, -20);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	private interface Test { boolean at(int x, int z); }

	private interface RoomTest { boolean ok(int[] room); }

	private static boolean roomHas(Level0Props props, int[] room, Level0Props.Kind kind, int y) {
		for (int x = room[0] + 1; x < room[0] + room[1]; x++) {
			for (int z = room[2] + 1; z < room[2] + room[3]; z++) {
				if (props.layout().wall(x, z)) continue;
				Level0Props.Prop[] col = props.column(x, z);
				if (y < col.length && col[y] != null && col[y].kind() == kind) return true;
			}
		}
		return false;
	}

	/** The nearest room at least 7 x 7 inside, deep in region r (weight at its centre 0.97+), that passes the test. */
	private static int[] findRoom(Level0Layout l, int[] spawn, Level0Layout.Region r, RoomTest test) {
		java.util.Set<Long> seen = new java.util.HashSet<>();
		int[] hit = find(spawn, (x, z) -> {
			int[] room = l.room(x, z);
			if (room == null || room[1] < 8 || room[3] < 8) return false;
			int cx = room[0] + room[1] / 2, cz = room[2] + room[3] / 2;
			if (l.region(cx, cz) != r || l.regionWeight(cx, cz) < 0.97) return false;
			if (!seen.add(((long) room[0] << 32) ^ (room[2] & 0xFFFFFFFFL))) return false;
			return test.ok(room);
		});
		return hit == null ? null : l.room(hit[0], hit[1]);
	}

	/** Stands at the edge of the room looking across it: from the middle of a side, or else from a corner. */
	private static boolean portrait(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Layout l, Level0Props props, int[] room,
			boolean cornersFirst) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		int[][] sides = {{x0 + 1, z0 + zl / 2, 270}, {x0 + xl / 2, z0 + 1, 0}, {x0 + xl - 1, z0 + zl / 2, 90}, {x0 + xl / 2, z0 + zl - 1, 180}};
		int[][] corners = {{x0 + 1, z0 + 1, 315}, {x0 + xl - 1, z0 + zl - 1, 135}, {x0 + xl - 1, z0 + 1, 45}, {x0 + 1, z0 + zl - 1, 225}};
		java.util.List<int[]> spots = new java.util.ArrayList<>(java.util.List.of(cornersFirst ? corners : sides));
		spots.addAll(java.util.List.of(cornersFirst ? sides : corners));
		for (int[] s : spots) {
			if (l.wall(s[0], s[1]) || !props.clear(s[0], s[1])) continue;
			Level0Qa.tp(ctx, world, s[0] + 0.5, s[1] + 0.5, s[2], 12);
			ctx.waitTicks(20);
			return true;
		}
		return false;
	}

	private static boolean has(Level0Props props, int x, int z, Level0Props.Kind kind) {
		if (props.layout().wall(x, z)) return false;
		for (Level0Props.Prop p : props.column(x, z)) if (p != null && p.kind() == kind) return true;
		return false;
	}

	/** Stands {@code back} blocks from the nearest hit, on open clear floor, looking at it with this pitch. */
	private static void closeUp(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Layout l, Level0Props props, int[] spawn,
			String name, Test test, int back, float pitch) {
		int[] hit = find(spawn, test);
		if (hit == null) {
			System.out.println("[RegionsQa] no " + name + " near the spawn");
			return;
		}
		int[][] dirs = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
		for (int[] d : dirs) {
			int ex = hit[0] - d[0] * back, ez = hit[1] - d[1] * back;
			boolean open = true;
			for (int k = 1; k <= back && open; k++) open = !l.wall(hit[0] - d[0] * k, hit[1] - d[1] * k) && props.clear(hit[0] - d[0] * k, hit[1] - d[1] * k);
			if (!open) continue;
			float yaw = (float) Math.toDegrees(Math.atan2(-(hit[0] - ex), hit[1] - ez));
			Level0Qa.tp(ctx, world, ex + 0.5, ez + 0.5, yaw, pitch);
			ctx.waitTicks(20);
			Qa.shot(ctx, name);
			System.out.println("[RegionsQa] " + name + " at " + hit[0] + "," + hit[1] + " from " + ex + "," + ez);
			return;
		}
		System.out.println("[RegionsQa] no view of " + name + " at " + hit[0] + "," + hit[1]);
	}

	/** The direction (0..3, yaw/90) with the longest straight open, clear run from (x, z) if it is at least 12; else -1. */
	private static int view(Level0Layout l, Level0Props props, int x, int z) {
		if (l.wall(x, z) || !props.clear(x, z)) return -1;
		int[][] dirs = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
		int best = -1, bestRun = 11;
		for (int i = 0; i < 4; i++) {
			int n = 0;
			while (n < 30 && !l.wall(x + dirs[i][0] * (n + 1), z + dirs[i][1] * (n + 1))) n++;
			if (n > bestRun) { bestRun = n; best = i; }
		}
		return best;
	}

	private static int[] find(int[] from, Test test) {
		for (int r = 4; r < 700; r += 2) {
			for (int i = -r; i <= r; i += 2) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) if (test.at(c[0], c[1])) return c;
			}
		}
		return null;
	}
}
