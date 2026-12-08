package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.level.KnownExits;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Landmarks;
import com.yeyito.backrooms.world.Level0Landmarks.Kind;
import com.yeyito.backrooms.world.Level0Landmarks.Site;
import com.yeyito.backrooms.world.Levels;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=landmarks: finds each kind of Level 0 landmark near the spawn with Level0Landmarks.find, stands where
 * it shows and takes pictures; then walks the last flight of the stairwell and checks that its bottom took the player
 * down a level (to a stand-in Level 1 when the build has none), and that the stairwell made the Level tab's exits.
 */
final class LandmarksQa {
	private LandmarksQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		Level0Landmarks marks = new Level0Landmarks(new com.yeyito.backrooms.world.Level0Layout(seed));
		world.getServer().runCommand("gamemode survival @p");
		world.getServer().runCommand("effect give @p minecraft:resistance infinite 255 true");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		StringBuilder log = new StringBuilder();
		for (Kind kind : Kind.values()) {
			Site s = marks.find(kind, spawn[0], spawn[1], 6);
			if (s == null) throw new AssertionError("no " + kind + " within 6 cells of the spawn");
			log.append(kind).append(" at ").append(s.centreX()).append(' ').append(s.centreZ())
					.append(" (").append(Math.round(Math.hypot(s.centreX() - spawn[0], s.centreZ() - spawn[1]))).append(" from the spawn)\n");
			String name = "landmarks-" + kind.name().toLowerCase();
			switch (kind) {
				case CHAIRS -> {
					int[] v = s.view();
					tp(ctx, world, v[0] + 0.5, 1, v[1] + 0.5, v[2] * 90, 8);
					Qa.shot(ctx, name + "-0");
					int[] d = Level0Landmarks.DIRS[v[2]];
					tp(ctx, world, v[0] + 0.5 + d[1] * 2.5, 1, v[1] + 0.5 + d[0] * 2.5, v[2] * 90 + 35, 20);
					Qa.shot(ctx, name + "-1");
				}
				case LAMP -> {
					double[] far = lookFrom(marks, s, 9);
					double ly = marks.layout().floorY(s.ax(), s.az()) + 1;   // a lamp's hall may be raised
					tp(ctx, world, far[0], ly, far[1], (float) far[2], 8);
					Qa.shot(ctx, name + "-0");
					double[] near = lookFrom(marks, s, 4);
					tp(ctx, world, near[0], ly, near[1], (float) near[2], 22);
					Qa.shot(ctx, name + "-1");
				}
				case FLOODED -> {
					double[] at = doorway(marks, s);
					tp(ctx, world, at[0], 1, at[1], (float) at[2], 28);
					Qa.shot(ctx, name + "-0");
					tp(ctx, world, s.centreX() + 0.5, 0.2, s.centreZ() + 0.5, (float) at[2], 30);
					ctx.waitTicks(10);
					Qa.shot(ctx, name + "-1-in-the-water");
				}
				case SEALED -> {
					int[] d = Level0Landmarks.DIRS[s.dir()];
					tp(ctx, world, s.ax() + 0.5 - d[0] * 3, 1, s.az() + 0.5 - d[1] * 3, s.dir() * 90, 4);
					Qa.shot(ctx, name + "-0");
					// Face pressed to the crack.
					tp(ctx, world, s.ax() + 0.5 - d[0] * 0.81, 1, s.az() + 0.5 - d[1] * 0.81, s.dir() * 90, 6);
					Qa.shot(ctx, name + "-1-through-the-crack");
				}
				case STAIRWELL -> stairwell(ctx, world, s, name, log);
				case CAMP -> {
					int[] d = Level0Landmarks.DIRS[s.dir()];
					double fy = marks.layout().floorY(s.ax() + d[0] * 2, s.az() + d[1] * 2) + 1;
					tp(ctx, world, s.ax() + 0.5 + d[0] * 2.5, fy, s.az() + 0.5 + d[1] * 2.5, yaw(-d[0], -d[1]), 12);
					Qa.shot(ctx, name + "-0-way-in");
					tp(ctx, world, s.ax() + 0.5 - d[0] * 1.2, marks.layout().floorY(s.centreX(), s.centreZ()) + 1, s.az() + 0.5 - d[1] * 1.2,
							yawTo(s.ax() - d[0], s.az() - d[1], s.centreX(), s.centreZ()), 25);
					Qa.shot(ctx, name + "-1-inside");
				}
				case DOORS -> {
					boolean alongX = s.dir() == 3;
					int sx = alongX ? s.x0() + 1 : s.x0() + 1, sz = alongX ? s.z0() + 1 : s.z0() + 1;
					double fy = marks.layout().floorY(sx, sz) + 1;
					tp(ctx, world, sx + 0.5, fy, sz + 0.5, alongX ? -90 : 0, 5);
					Qa.shot(ctx, name + "-0-down-the-hall");
					if (s.variant() == 1) {
						int cx = alongX ? s.ax() : s.x0() + 1, cz = alongX ? s.z0() + 1 : s.az();
						tp(ctx, world, cx + 0.5 + (alongX ? -1.5 : 0), fy, cz + 0.5 + (alongX ? 0 : -1.5), yawTo(cx + (alongX ? -1 : 0), cz + (alongX ? 0 : -1), s.ax(), s.az()), 5);
						Qa.shot(ctx, name + "-1-exit");
					}
				}
				case STAIRS -> {
					int[] side = s.world(-3, 1);
					int[] mid = s.world(1, 2);
					tp(ctx, world, side[0] + 0.5, marks.layout().floorY(side[0], side[1]) + 1, side[1] + 0.5, yawTo(side[0], side[1], mid[0], mid[1]), 0);
					Qa.shot(ctx, name + "-0-side");
					int[] foot = s.world(0, -3);
					tp(ctx, world, foot[0] + 0.5, marks.layout().floorY(foot[0], foot[1]) + 1, foot[1] + 0.5, s.dir() * 90, -25);
					Qa.shot(ctx, name + "-1-up");
				}
				case RECEPTION -> reception(ctx, world, s, name);
			}
		}
		int[] field = marks.layout().nearestField(spawn[0], spawn[1], 3);
		if (field == null) throw new AssertionError("no pillar field within 3 field cells of the spawn");
		log.append("PILLAR_FIELD at ").append(field[0]).append(' ').append(field[1]).append('\n');
		tp(ctx, world, field[0] + 0.5, 1, field[1] + 0.5, 30, 2);
		Qa.shot(ctx, "landmarks-pillar_field-0");
		tp(ctx, world, field[0] + 0.5, 1, field[1] + 0.5, 210, 2);
		Qa.shot(ctx, "landmarks-pillar_field-1");
		System.out.println("[landmarks-qa]\n" + log);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	private static void stairwell(ClientGameTestContext ctx, TestSingleplayerContext world, Site s, String name, StringBuilder log) {
		int yaw = s.dir() * 90;
		int[] front = s.world(0, -3);
		tp(ctx, world, front[0] + 0.5, 1, front[1] + 0.5, yaw, 0);
		Qa.shot(ctx, name + "-0-door");
		int[] top = s.world(0, 0);
		tp(ctx, world, top[0] + 0.5, 1, top[1] + 0.5, yaw, 38);
		Qa.shot(ctx, name + "-1-top");
		double[] rail = at(s, 1.5, 0.45);
		tp(ctx, world, rail[0], 1, rail[1], yaw + 35, 62);
		Qa.shot(ctx, name + "-2-down-the-well");
		boolean found = false;
		for (int t = 0; t < 400 && !found; t += 20) {
			ctx.waitTicks(20);
			found = ctx.computeOnClient(mc -> KnownExits.rows(mc.level.dimension().identifier()).stream().anyMatch(e -> e.name().equals("Stairwell")));
		}
		if (!found) throw new AssertionError("standing on the stairwell's top landing didn't put it on the Level tab");
		LevelMapQa.open(ctx);
		Qa.shot(ctx, name + "-3-level-tab");
		ctx.setScreen(() -> null);
		// Halfway down, in the dark.
		int[] mid = s.world(0, 0);
		tp(ctx, world, mid[0] + 0.5, -9, mid[1] + 0.5, yaw, 30);
		Qa.shot(ctx, name + "-4-halfway");

		// Walk the last flight to the bottom.
		boolean stand = world.getServer().computeOnServer(srv -> {
			if (Levels.get(1) != null) return false;
			Levels.register(1, Level.OVERWORLD, (level, sd, from) -> new Levels.Landing(new Vec3(0.5, 120, 0.5), 0));
			return true;
		});
		int[] last = s.world(3, Level0Landmarks.CORE_V - 1);
		int floor = Level0Landmarks.STAIRWELL_BOTTOM + Level0Landmarks.FLIGHT;
		tp(ctx, world, last[0] + 0.5, floor + 1, last[1] + 0.5, (s.dir() + 2) * 90, 25);
		Qa.shot(ctx, name + "-5-last-flight");
		ctx.getInput().holdKey(o -> o.keyUp);
		String dim = null;
		for (int t = 0; t < 120; t += 5) {
			ctx.waitTicks(5);
			dim = world.getServer().computeOnServer(srv -> srv.getPlayerList().getPlayers().get(0).level().dimension().identifier().toString());
			if (!dim.equals(Level0.ID.toString())) break;
		}
		ctx.getInput().releaseKey(o -> o.keyUp);
		String expect = Levels.get(1).key().identifier().toString();
		if (!expect.equals(dim)) throw new AssertionError("walking down the stairwell left the player in " + dim + ", not " + expect);
		log.append("stairwell: walked down, now in ").append(dim).append(stand ? " (stand-in level 1)" : "").append('\n');
		ctx.waitTicks(40);
		Qa.shot(ctx, name + "-6-after");
		if (stand) world.getServer().runOnServer(srv -> unregister());
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + (s.centreX() + 0.5) + " 1 " + (s.centreZ() + 0.5));
		ctx.waitTicks(40);
	}

	/** The reception: from the back looking to the glass front, at the desk, and at the doors. */
	private static void reception(ClientGameTestContext ctx, TestSingleplayerContext world, Site s, String name) {
		int[] f = Level0Landmarks.DIRS[s.dir()];
		double cx = s.centreX() + 0.5, cz = s.centreZ() + 0.5;
		int depth = Level0Landmarks.RECEPTION_D;
		// local v runs from the front line inward: the back is about depth - 2 in, the desk 12, the doors 3
		double bx = cx - f[0] * (depth / 2.0 - 2.5), bz = cz - f[1] * (depth / 2.0 - 2.5);
		tp(ctx, world, bx, 1, bz, yaw(f[0], f[1]), 2);
		Qa.shot(ctx, name + "-0-from-the-back");
		double dx = cx + f[0] * (depth / 2.0 - 16), dz = cz + f[1] * (depth / 2.0 - 16);
		tp(ctx, world, dx, 1, dz, yaw(-f[0], -f[1]) + 20, 18);
		Qa.shot(ctx, name + "-1-desk");
		double gx = cx + f[0] * (depth / 2.0 - 7), gz = cz + f[1] * (depth / 2.0 - 7);
		tp(ctx, world, gx, 1, gz, yaw(f[0], f[1]), -5);
		Qa.shot(ctx, name + "-2-front-doors");
	}

	/** Minecraft yaw looking along (dx, dz). */
	private static float yaw(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	private static float yawTo(double x0, double z0, double x1, double z1) {
		return yaw(x1 - x0, z1 - z0);
	}

	/** World {x, z} of a point in a stairwell's core-local block coordinates (u, v; block centres are at .5). */
	private static double[] at(Site s, double u, double v) {
		int[] vd = Level0Landmarks.DIRS[s.dir()], ud = Level0Landmarks.DIRS[(s.dir() + 3) % 4];
		double ox = s.ax() + 0.5, oz = s.az() + 0.5;
		return new double[] {ox + (u - 0.5) * ud[0] + (v - 0.5) * vd[0], oz + (u - 0.5) * ud[1] + (v - 0.5) * vd[1]};
	}

	@SuppressWarnings("unchecked")
	private static void unregister() {
		try {
			var f = Levels.class.getDeclaredField("LEVELS");
			f.setAccessible(true);
			((java.util.Map<Integer, ?>) f.get(null)).remove(1);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	/** A spot {x, z, yaw} about {@code dist} blocks from a LAMP's desk, in its room, with nothing in between, looking at it. */
	private static double[] lookFrom(Level0Landmarks marks, Site s, int dist) {
		var l = marks.layout();
		double tx = s.ax() + 0.5, tz = s.az() + 0.5;
		for (int r = dist; r >= 3; r--) {
			for (int a = 0; a < 360; a += 10) {
				double x = tx + Math.cos(Math.toRadians(a)) * r, z = tz + Math.sin(Math.toRadians(a)) * r;
				if (!s.interior((int) Math.floor(x), (int) Math.floor(z))) continue;
				boolean clear = true;
				for (int k = 0; k <= 40 && clear; k++) {
					double px = x + (tx - x) * k / 40, pz = z + (tz - z) * k / 40;
					for (double ox = -0.35; ox <= 0.35; ox += 0.7) for (double oz = -0.35; oz <= 0.35; oz += 0.7)
						if (l.wall((int) Math.floor(px + ox), (int) Math.floor(pz + oz))) clear = false;
				}
				if (clear) return new double[] {x, z, Math.toDegrees(Math.atan2(-(tx - x), tz - z))};
			}
		}
		throw new AssertionError("no clear view of the lamp landmark at " + s.ax() + " " + s.az());
	}

	/** Standing in an open column of a room's wall {x, z, yaw}, looking in. */
	private static double[] doorway(Level0Landmarks marks, Site s) {
		var l = marks.layout();
		for (int x = s.x0(); x <= s.x0() + s.xl(); x++) {
			for (int z = s.z0(); z <= s.z0() + s.zl(); z++) {
				if (!s.ring(x, z) || l.wall(x, z)) continue;
				for (int i = 0; i < 4; i++) {
					int[] d = Level0Landmarks.DIRS[i];
					if (s.interior(x + d[0], z + d[1])) return new double[] {x + 0.5 - d[0] * 0.2, z + 0.5 - d[1] * 0.2, i * 90};
				}
			}
		}
		throw new AssertionError("flooded office has no way in");
	}

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double y, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(15);
	}
}
