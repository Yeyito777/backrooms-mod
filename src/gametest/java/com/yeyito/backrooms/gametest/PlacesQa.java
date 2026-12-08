package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.gametest.server.Sites;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import com.yeyito.backrooms.world.Place;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=places: a picture of every Level 0 place for its Codex entry. Finds the nearest one around the spawn
 * (Sites.place), stands a few blocks off with a clear view of it and shoots {@code places-<id>} with the HUD hidden;
 * {@code python3 tools/codex_places.py} bakes the shots into the Codex's textures. Places that don't generate are
 * skipped (logged).
 */
final class PlacesQa {
	private PlacesQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		Level0Props props = new Level0Props(new Level0Layout(seed));
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode spectator @p");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		StringBuilder log = new StringBuilder();
		int shot = 0;
		for (Place place : Place.of(Level0.ID.getPath())) {
			String only = System.getenv("BACKROOMS_QA_PLACE");
			if (only != null && !only.isEmpty() && !only.contains(place.id())) continue;
			int[] at = Sites.place(props, place, spawn, 600);
			if (at == null) {
				log.append(place.id()).append(": none (not generating)\n");
				continue;
			}
			double[] view = server.computeOnServer(s -> view(s.getLevel(Level0.LEVEL), props, place, at));
			if (view == null) {
				log.append(place.id()).append(" at ").append(at[0]).append(' ').append(at[1]).append(": no clear view\n");
				ClickQa.check(false, "places: a clear view of " + place.id());
				continue;
			}
			server.runCommand("execute in backrooms:level_0 run tp @p " + view[0] + " " + view[1] + " " + view[2] + " " + (float) view[3] + " " + (float) view[4]);
			ctx.waitTicks(10);
			world.getConnection().waitForChunksRender();
			ctx.waitTicks(20);
			Qa.shot(ctx, "places-" + place.id());
			shot++;
			log.append(place.id()).append(" at ").append(at[0]).append(' ').append(at[1]).append(", shot from ")
					.append(Math.round(view[0])).append(' ').append(Math.round(view[2])).append('\n');
		}
		System.out.println("[places-qa]\n" + log);
		ClickQa.check(shot > 0, "places: shot at least one place");
		server.runCommand("gamemode survival @p");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	/**
	 * Where to stand to see a place: {x, feet y, z, yaw, pitch}. Open floor 3-9 blocks from its column whose line from
	 * the eye to the column (at eye height) is clear or ends on it: square on to a wall place (thin wall, door, window)
	 * 4 blocks off, a room 6 blocks off at an angle. Null if nothing sees it.
	 */
	private static double[] view(ServerLevel level, Level0Props props, Place place, int[] at) {
		Level0Layout l = props.layout();
		for (int cx = (at[0] - 12) >> 4; cx <= (at[0] + 12) >> 4; cx++)
			for (int cz = (at[1] - 12) >> 4; cz <= (at[1] + 12) >> 4; cz++) level.getChunk(cx, cz);
		double best = Double.NEGATIVE_INFINITY;
		double[] out = null;
		boolean wallPlace = l.wall(at[0], at[1]) || l.doorway(at[0], at[1]) != null;
		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				double d = Math.hypot(dx, dz);
				if (d < 3 || d > 9) continue;
				int x = at[0] + dx, z = at[1] + dz;
				if (l.wall(x, z) || l.step(x, z)) continue;
				double feet = l.floorY(x, z) + 1;
				BlockPos fp = BlockPos.containing(x + 0.5, feet, z + 0.5);
				if (!level.getBlockState(fp).getCollisionShape(level, fp).isEmpty()
						|| !level.getBlockState(fp.above()).getCollisionShape(level, fp.above()).isEmpty()) continue;
				Vec3 eye = new Vec3(x + 0.5, feet + 1.62, z + 0.5);
				double ty = wallPlace ? eye.y : l.floorY(at[0], at[1]) + 1.0;
				Vec3 target = new Vec3(at[0] + 0.5, ty, at[1] + 0.5);
				BlockHitResult hit = level.clip(new ClipContext(eye, target, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
				BlockPos b = hit.getBlockPos();
				if (hit.getType() != HitResult.Type.MISS && (b.getX() != at[0] || b.getZ() != at[1])) continue;
				// A wall place (thin wall, door, window) square on from 4 blocks; a room at an angle from 6.
				double score = wallPlace ? -Math.abs(d - 4) + (dx == 0 || dz == 0 ? 3 : 0)
						: -Math.abs(d - 6) + (dx != 0 && dz != 0 ? 1.5 : 0) + (Place.at(props, x, z) == place ? 0.5 : 0);
				for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) if (l.wall(x + ax, z + az)) score -= 0.75;   // not up against a wall
				if (score <= best) continue;
				best = score;
				Vec3 to = target.subtract(eye);
				float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
				float pitch = (float) Math.max(5, Math.toDegrees(Math.atan2(-to.y, Math.hypot(to.x, to.z))));
				out = new double[] {x + 0.5, feet, z + 0.5, yaw, pitch};
			}
		}
		return out;
	}
}
