package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Hauler;
import com.yeyito.backrooms.entity.Level1Spawner;
import com.yeyito.backrooms.entity.Linesman;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Levels;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The Linesman in the running game (BACKROOMS_QA=linesman): the pictures and what only a client shows. Behaviour
 * (popping, the trip, the discharge, frying, leaving) and natural spawning are headless (LinesmanTests). Here: it
 * crawls the ceiling of a lit district with the dark behind it (picture), seeing it adds it to the Codex, in the dark it
 * lowers itself over the player with its bell arcing (picture, the mode reaches the client), and the breaker thrown back
 * on fries it on the lines (picture) and it falls and dies.
 */
final class LinesmanQa {
	private LinesmanQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "linesman: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		boolean down = server.computeOnServer(s -> s.getPlayerList().getPlayers().get(0).level().dimension() == Level1.LEVEL || Levels.descend(player(s)));
		check(down, "down into Level 1");
		if (!down) return;
		ctx.waitTicks(20);
		server.runCommand("difficulty normal");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode spectator @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		clear(server);

		// an open district near the player that is not a landing or a lift, its box lit
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		BlockPos box = server.computeOnServer(s -> {
			ServerLevel l = level(s);
			Level1Layout lay = Level1.layout(l);
			int hx = Level1Layout.district(here[0]), hz = Level1Layout.district(here[1]);
			for (int r = 1; r <= 3; r++)
				for (int dx = hx - r; dx <= hx + r; dx++)
					for (int dz = hz - r; dz <= hz + r; dz++)
						if (!lay.landing(dx, dz) && !lay.lift(dx, dz) && lay.kind(dx, dz) == Level1Layout.Kind.OPEN) return Hauler.boxOf(l, dx, dz);
			return null;
		});
		check(box != null, "an open district near the landing");
		if (box == null) return;
		final int dx = Level1Layout.district(box.getX()), dz = Level1Layout.district(box.getZ());
		final int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT, line = z0 + 21;
		tp(ctx, world, x0 + 24.5, z0 + 24.5, 0, 0);
		server.computeOnServer(s -> {
			ServerLevel l = level(s);
			BlockState st = l.getBlockState(box);
			l.setBlock(box, st.setValue(BreakerBoxBlock.FUSES, st.getValue(BreakerBoxBlock.NEED)), 3);
			BreakerBoxBlock.turn(l, box, l.getBlockState(box), true);
			return true;
		});
		ctx.waitTicks(100);
		// the camera in the district, off the line, looking back west along it
		server.runCommand("gamemode survival @a");
		tp(ctx, world, x0 + 30.5, z0 + 27.5, 90, 0);

		// ---- it crawls in on the ceiling; the rows pop behind it ----
		int id = server.computeOnServer(s -> {
			ServerLevel l = level(s);
			Linesman ln = BackroomsEntities.LINESMAN.create(l, EntitySpawnReason.COMMAND);
			ln.setPos(x0 - 11.5, Level1.layout(l).ceilingY(x0 - 12, line) - Linesman.HEIGHT, line + 0.5);
			ln.setPersistenceRequired();
			ln.pass(dx, dz, 0, 1, line);
			l.addFreshEntity(ln);
			return ln.getId();
		});
		poll(ctx, 300, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).getX() > x0 + 10));
		// a spot with a clear view of where it will be in a second or two (pillars, racks and lamps in the way otherwise)
		double[] cam = server.computeOnServer(s -> spot(s, get(s, id), 3, x0 + 22, x0 + 44, line - 10, line + 10, 7, 13));
		check(cam != null, "a clear view of its line");
		if (cam != null) tp(ctx, world, cam[0], cam[1], 0, 0);
		boolean popping = poll(ctx, 200, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).getX() > x0 + 16));
		check(popping && server.computeOnServer(s -> get(s, id).popped >= 16), "it pops the lamps row by row as it crosses ("
				+ server.computeOnServer(s -> get(s, id) == null ? -1 : get(s, id).popped) + " popped)");
		lookAtIt(server, id, 1.6);
		ctx.waitTicks(4);
		Qa.shot(ctx, "linesman-0-on-the-ceiling");
		boolean walks = poll(ctx, 20, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Linesman ln && ln.walkAnimation.isMoving()));
		check(walks, "the client plays its hand-over-hand crawl as it goes");
		boolean codex = poll(ctx, 60, () -> {
			lookAtIt(server, id, 1.6);
			return server.computeOnServer(s -> Codex.has(player(s), "entities/linesman"));
		});
		check(codex, "seeing it adds it to the Codex");

		// ---- the far side: the breaker trips; then it hunts the dark from above ----
		boolean hunting = poll(ctx, 500, () -> mode(server, id) == Linesman.HUNTING);
		boolean dark = server.computeOnServer(s -> !Level1Power.get(level(s)).powered(Level1.layout(level(s)), dx, dz));
		check(hunting && dark, "the breaker trips and it hunts the dark district");
		boolean lowering = poll(ctx, 600, () -> mode(server, id) == Linesman.LOWERING);
		check(lowering, "it comes over the player and lowers itself");
		// step out from under it and look back up
		double[] at = server.computeOnServer(s -> {
			Linesman ln = get(s, id);
			double[] c = spot(s, ln, 0, ln.getBlockX() - 5, ln.getBlockX() + 5, ln.getBlockZ() - 5, ln.getBlockZ() + 5, 3, 5);
			return c != null ? c : new double[] {ln.getX() + 3.5, ln.getZ() + 1.5};
		});
		tp(ctx, world, at[0], at[1], 0, 0);
		lookAtIt(server, id, 0.6);
		boolean shown = poll(ctx, 10, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Linesman ln ? (int) ln.mode() : -1) == Linesman.LOWERING);
		check(shown, "the client sees it lowering");
		Qa.shot(ctx, "linesman-1-lowering-in-the-dark");
		poll(ctx, 40, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).zaps > 0));
		check(server.computeOnServer(s -> get(s, id) != null && get(s, id).zaps > 0 && get(s, id).hits == 0), "stepping out from under it, the discharge misses");

		// ---- the breaker thrown back on: it fries on the lines, falls, dies ----
		server.computeOnServer(s -> {
			Linesman ln = get(s, id);
			if (ln != null && (Level1Layout.district(ln.getBlockX()) != dx || Level1Layout.district(ln.getBlockZ()) != dz))
				ln.teleportTo(x0 + 24.5, ln.getY(), z0 + 24.5);
			return true;
		});
		double[] at2 = server.computeOnServer(s -> {
			Linesman ln = get(s, id);
			double[] c = spot(s, ln, 0, ln.getBlockX() - 12, ln.getBlockX() + 12, ln.getBlockZ() - 12, ln.getBlockZ() + 12, 7, 10);
			return c != null ? c : new double[] {ln.getX() + 6.5, ln.getZ() + 2.5};
		});
		tp(ctx, world, at2[0], at2[1], 0, 0);
		lookAtIt(server, id, 1.2);
		server.computeOnServer(s -> {
			BreakerBoxBlock.turn(level(s), box, level(s).getBlockState(box), true);
			return true;
		});
		boolean fry = poll(ctx, 20, () -> mode(server, id) == Linesman.FRYING);
		check(fry, "the current coming back fries it");
		ctx.waitTicks(22);
		Qa.shot(ctx, "linesman-2-fried");
		boolean dead = poll(ctx, 200, () -> server.computeOnServer(s -> get(s, id) == null || !get(s, id).isAlive()));
		check(dead, "it lets go, falls and dies");

		clear(server);
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	// ---- helpers ----

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		int y = world.getServer().computeOnServer(s -> Level1Spawner.floorY(level(s), (int) Math.floor(x), (int) Math.floor(z)));
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	/**
	 * A standing spot in [xa, xb] x [za, zb], {@code min}-{@code max} blocks from the Linesman, whose eye sees it (and
	 * {@code ahead} blocks further along its way) past every block outline; the one nearest the middle distance.
	 */
	private static double @Nullable [] spot(MinecraftServer s, @Nullable Linesman ln, double ahead, int xa, int xb, int za, int zb, double min, double max) {
		if (ln == null) return null;
		ServerLevel l = level(s);
		net.minecraft.world.phys.Vec3 a = ln.getBoundingBox().getCenter();
		net.minecraft.world.phys.Vec3 dir = ln.getLookAngle().multiply(1, 0, 1);
		net.minecraft.world.phys.Vec3 b = dir.lengthSqr() < 1.0E-4 ? a : a.add(dir.normalize().scale(ahead));
		double[] best = null;
		double bestErr = Double.MAX_VALUE;
		for (int x = xa; x <= xb; x++) {
			for (int z = za; z <= zb; z++) {
				int y = Level1Spawner.floorY(l, x, z);
				BlockPos cell = new BlockPos(x, y, z);
				if (!com.yeyito.backrooms.entity.Burnout.standable(l, cell)) continue;
				net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(x + 0.5, y + 1.62, z + 0.5);
				double d = Math.hypot(eye.x - a.x, eye.z - a.z);
				if (d < min || d > max) continue;
				if (!clear(l, eye, a) || !clear(l, eye, b)) continue;
				double err = Math.abs(d - (min + max) / 2);
				if (err < bestErr) {
					bestErr = err;
					best = new double[] {x + 0.5, z + 0.5};
				}
			}
		}
		return best;
	}

	private static boolean clear(ServerLevel l, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) {
		return l.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.OUTLINE,
				net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()
				== net.minecraft.world.phys.HitResult.Type.MISS;
	}

	private static void lookAtIt(TestServerContext server, int id, double up) {
		double[] p = server.computeOnServer(s -> get(s, id) == null ? null : new double[] {get(s, id).getX(), get(s, id).getY() + up, get(s, id).getZ()});
		if (p != null) server.runCommand("execute as @p at @s run tp @s ~ ~ ~ facing " + p[0] + " " + p[1] + " " + p[2]);
	}

	private static void clear(TestServerContext server) {
		server.computeOnServer(s -> {
			for (Linesman ln : level(s).getEntities(BackroomsEntities.LINESMAN, e -> true)) ln.discard();
			return true;
		});
	}

	private static byte mode(TestServerContext server, int id) {
		return server.computeOnServer(s -> get(s, id) == null ? (byte) -1 : get(s, id).mode());
	}

	private static @Nullable Linesman get(MinecraftServer s, int id) {
		return level(s).getEntity(id) instanceof Linesman ln ? ln : null;
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 2) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(2);
		}
		return ok.getAsBoolean();
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level1.LEVEL);
	}
}
