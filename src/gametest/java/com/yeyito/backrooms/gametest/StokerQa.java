package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level2.ValveWheelBlock;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Level2Spawner;
import com.yeyito.backrooms.entity.Stoker;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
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
import org.jspecify.annotations.Nullable;

/**
 * The Stoker in the running game (BACKROOMS_QA=stoker): the pictures and what only a client shows. Behaviour (walking
 * a turned line, the turn, guarding, the chain, the stash door, the blow, the drop) and natural spawning are headless
 * (StokerTests). Here: it comes down the line's tunnel behind the player's back, and turned round on it stands still,
 * the slit of its mask lit (picture); at the
 * wheel it turns it back (picture, the line goes dead, the turn animation reaches the client); a chained wheel
 * (picture, the state reaches the client); struck, the heave (picture); meeting it puts it in the Codex.
 */
final class StokerQa {
	private StokerQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "stoker: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		boolean down = server.computeOnServer(s -> player(s).level().dimension() == Level2.LEVEL || Levels.travel(player(s), 2));
		check(down, "down into Level 2");
		if (!down) return;
		poll(ctx, 200, () -> server.computeOnServer(s -> player(s).level().dimension() == Level2.LEVEL));
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(40);
		server.runCommand("difficulty normal");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode survival @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		clear(server);

		// the player's sector, a line that starts dead: as if the player had turned it live
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		Level2Layout.Sector s0 = server.computeOnServer(s -> Level2.layout(level(s)).sectorAt(here[0], here[1]));
		int line = -1;
		for (int i = 0; i < 3; i++) if (!s0.lines[i].startsLive && line < 0) line = i;
		final int L = line;
		final int[][] route = Level2Layout.route(s0, L);
		BlockPos stand = server.computeOnServer(s -> Stoker.standAt(level(s), s0, L));
		BlockPos wheel = Level2Pressure.wheel(s0, L);
		server.computeOnServer(s -> {
			Level2Pressure p = Level2Pressure.get(level(s));
			for (int i = 0; i < 3; i++) p.set(s0, i, i == L || s0.lines[i].startsLive, i == L || s0.lines[i].startsLive ? Level2Pressure.FULL : 0);
			return true;
		});

		// ---- it comes down the tunnel toward the player, rapping the pipe ----
		int[] watch = route[Math.max(0, route.length - 2)], from = route[Math.max(0, route.length - 5)];
		tp(ctx, world, watch[0] + 0.5, watch[1] + 0.5, 0, 0);
		// back turned to it while it comes (it walks only unwatched)
		lookAt(server, 2 * watch[0] - from[0] + 0.5, 3.2, 2 * watch[1] - from[1] + 0.5);
		int id = server.computeOnServer(s -> {
			ServerLevel l = level(s);
			Stoker st = BackroomsEntities.STOKER.create(l, EntitySpawnReason.COMMAND);
			st.setPos(from[0] + 0.5, Level2Spawner.floorY(l, from[0], from[1]), from[1] + 0.5);
			st.setPersistenceRequired();
			l.addFreshEntity(st);
			st.assign(s0, L);
			return st.getId();
		});
		boolean near = poll(ctx, 400, () -> server.computeOnServer(s -> {
			Stoker st = get(s, id);
			return st != null && st.distanceTo(player(s)) < 9;
		}));
		check(near, "it walks the turned line toward its wheel");
		lookAtStoker(server, id, 1.6);
		boolean still = poll(ctx, 40, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).mode() == Stoker.WAITING));
		check(still, "turned round on, it stands still");
		ctx.waitTicks(6);
		Qa.shot(ctx, "stoker-1-standing");
		int taps = server.computeOnServer(s -> get(s, id) == null ? 0 : get(s, id).taps);
		check(taps >= 2, "it raps the pipe as it comes (" + taps + ")");
		// in the dark only its slit shows: up close (a few blocks), it counts as met
		double[] stp = server.computeOnServer(s -> get(s, id) == null ? null : new double[] {get(s, id).getX(), get(s, id).getZ()});
		if (stp != null) {
			double dx = watch[0] + 0.5 - stp[0], dz = watch[1] + 0.5 - stp[1], d = Math.max(0.1, Math.hypot(dx, dz));
			tp(ctx, world, stp[0] + dx / d * 2.5, stp[1] + dz / d * 2.5, 0, 0);
			lookAtStoker(server, id, 1.4);
		}
		boolean codex = poll(ctx, 100, () -> server.computeOnServer(s -> Codex.has(player(s), "entities/stoker")));
		check(codex, "meeting it adds it to the Codex");

		// ---- at the wheel it turns it back (the player watches from the tunnel, out of the wheel's reach) ----
		int[] back = route[Math.max(0, route.length - 2)];
		tp(ctx, world, back[0] + 0.5, back[1] + 0.5, 0, 0);
		// looking at the tunnel wall, side-on to the line, while it goes past to the wheel (it walks only unwatched), then
		// turn to it once it has its hands on the key
		double ax = stand.getX() - back[0], az = stand.getZ() - back[1];
		lookAt(server, back[0] + 0.5 - az * 4, 3.0, back[1] + 0.5 + ax * 4);
		poll(ctx, 600, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).mode() == Stoker.TURNING));
		lookAtStoker(server, id, 1.6);
		boolean turning = poll(ctx, 40, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Stoker st && st.turnAnimationState.isStarted()));
		String why = server.computeOnServer(s -> {
			Stoker st = get(s, id);
			return st == null ? "gone" : "mode " + st.mode() + " line " + st.line() + " at " + st.blockPosition() + " stand " + stand + " player " + player(s).blockPosition()
					+ " guarded " + st.guardedOff + " watched " + st.watched;
		});
		check(turning, "at the wheel the turn animation reaches the client (" + why + ")");
		ctx.waitTicks(20);
		Qa.shot(ctx, "stoker-2-turning");
		boolean dead = poll(ctx, 200, () -> server.computeOnServer(s -> !Level2Pressure.get(level(s)).live(s0, L)));
		check(dead, "it turns the line back dead");

		// ---- a chained wheel ----
		clear(server);
		server.computeOnServer(s -> {
			ServerLevel l = level(s);
			l.setBlock(wheel, l.getBlockState(wheel).setValue(ValveWheelBlock.CHAINED, true), 3);
			return true;
		});
		tp(ctx, world, wheel.getX() + 0.5 + (stand.getX() - wheel.getX()) * 3.2, wheel.getZ() + 0.5 + (stand.getZ() - wheel.getZ()) * 3.2, 0, 0);
		lookAt(server, wheel.getX() + 0.5, wheel.getY() + 0.5, wheel.getZ() + 0.5);
		boolean chainSeen = poll(ctx, 40, () -> ctx.computeOnClient(mc -> mc.level.getBlockState(wheel).getOptionalValue(ValveWheelBlock.CHAINED).orElse(false)));
		check(chainSeen, "the chained wheel reaches the client");
		ctx.waitTicks(4);
		Qa.shot(ctx, "stoker-3-chained-wheel");
		server.computeOnServer(s -> {
			ServerLevel l = level(s);
			l.setBlock(wheel, l.getBlockState(wheel).setValue(ValveWheelBlock.CHAINED, false), 3);
			return true;
		});

		// ---- struck, it heaves the key up ----
		int id2 = server.computeOnServer(s -> {
			ServerLevel l = level(s);
			Stoker st = BackroomsEntities.STOKER.create(l, EntitySpawnReason.COMMAND);
			st.setPos(back[0] + 0.5, Level2Spawner.floorY(l, back[0], back[1]), back[1] + 0.5);
			st.setPersistenceRequired();
			l.addFreshEntity(st);
			return st.getId();
		});
		int[] off = {Integer.signum(back[0] - stand.getX()), Integer.signum(back[1] - stand.getZ())};
		tp(ctx, world, back[0] + 0.5 + off[0] * 2.3, back[1] + 0.5 + off[1] * 2.3, 0, 0);
		lookAtStoker(server, id2, 1.5);
		server.computeOnServer(s -> {
			Stoker st = get(s, id2);
			if (st != null) st.hurtServer(level(s), level(s).damageSources().playerAttack(player(s)), 1.0F);
			return true;
		});
		boolean heave = poll(ctx, 60, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id2) instanceof Stoker st && st.swingAnimationState.isStarted()));
		check(heave, "struck, the heave reaches the client");
		ctx.waitTicks(9);
		Qa.shot(ctx, "stoker-4-heave");
		server.runCommand("gamemode creative @a");
		clear(server);
		server.computeOnServer(s -> {
			Level2Pressure p = Level2Pressure.get(level(s));
			for (int i = 0; i < 3; i++) p.set(s0, i, s0.lines[i].startsLive, s0.lines[i].startsLive ? Level2Pressure.FULL : 0);
			return true;
		});
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	// ---- helpers ----

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		int y = world.getServer().computeOnServer(s -> Level2Spawner.floorY(level(s), (int) Math.floor(x), (int) Math.floor(z)));
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	private static void lookAt(TestServerContext server, double x, double y, double z) {
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ facing " + x + " " + y + " " + z);
	}

	private static void lookAtStoker(TestServerContext server, int id, double h) {
		double[] at = server.computeOnServer(s -> get(s, id) == null ? null : new double[] {get(s, id).getX(), get(s, id).getY() + h, get(s, id).getZ()});
		if (at != null) lookAt(server, at[0], at[1], at[2]);
	}

	private static void clear(TestServerContext server) {
		server.computeOnServer(s -> {
			for (Stoker st : level(s).getEntities(BackroomsEntities.STOKER, e -> true)) st.discard();
			return true;
		});
	}

	private static @Nullable Stoker get(MinecraftServer s, int id) {
		return level(s).getEntity(id) instanceof Stoker st ? st : null;
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level2.LEVEL);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}
}
