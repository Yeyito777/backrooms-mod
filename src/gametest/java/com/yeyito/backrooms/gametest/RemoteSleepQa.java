package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.sleep.Rest;
import com.yeyito.backrooms.sleep.Sleep;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.permissions.Permissions;

/**
 * Sleep with two players on a real dedicated server ({@code BACKROOMS_QA_SERVER=host:port scripts/qa -j 2
 * remotesleep,remotesleep}; server as for {@link RemoteQa}, difficulty peaceful). One asleep alone sleeps at the
 * normal pace; once both are asleep the server runs flat out and both wake rested, not jolted. The two clients find
 * their roles by name and pass the turn through a file in /tmp.
 */
final class RemoteSleepQa {
	private RemoteSleepQa() {}

	private static final Path FIRST_ASLEEP = Path.of("/tmp/backrooms-remotesleep-first");

	static void run(ClientGameTestContext ctx) {
		String addr = System.getenv().getOrDefault("BACKROOMS_QA_SERVER", "127.0.0.1:25599");
		long started = System.currentTimeMillis();
		ctx.runOnClient(mc -> ConnectScreen.startConnecting(mc.gui.screen(), mc, ServerAddress.parseString(addr),
				new ServerData("Remote", addr, ServerData.Type.OTHER), false, null));
		ctx.waitFor(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null, 1200);
		ctx.waitFor(mc -> mc.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER), 1200);
		boolean two = poll(ctx, 2400, mc -> mc.getConnection().getOnlinePlayers().size() >= 2);
		ClickQa.check(two, "remotesleep: both players are on the server");
		if (!two) { leave(ctx); return; }
		String me = ctx.computeOnClient(mc -> mc.player.getGameProfile().name());
		List<String> names = ctx.computeOnClient(mc -> mc.getConnection().getOnlinePlayers().stream().map(i -> i.getProfile().name()).sorted().toList());
		boolean first = names.get(0).equals(me);
		System.out.println("[remotesleep] " + me + " is the " + (first ? "first" : "second") + " sleeper of " + names);
		cmd(ctx, "gamemode survival @s");
		// the other player is a waypoint, and vanilla would swap the sanity bar for the locator bar
		boolean seen = poll(ctx, 200, mc -> mc.player.connection.getWaypointManager().hasWaypoints());
		System.out.println("[remotesleep] " + me + " has waypoints: " + seen);
		ctx.waitTicks(20);
		Qa.shot(ctx, "remotesleep-hud-" + (first ? "a" : "b"));

		// tired enough to sleep: run the server ahead until fatigue builds
		if (first) cmd(ctx, "tick sprint 7000");
		boolean tired = poll(ctx, 2400, mc -> rest(mc) != null && rest(mc).fatigue >= Sleep.TIRED_ENOUGH + 0.03f);
		ClickQa.check(tired, "remotesleep: " + me + " gets tired");
		if (!tired) { leave(ctx); return; }
		ctx.waitTicks(100);

		if (first) {
			sleep(ctx, me);
			int s0 = ctx.computeOnClient(mc -> rest(mc).slept);
			// A slow client may take much longer than 7.5 seconds to render 150 frames.
			// Measure against the server's normal 20 TPS, allowing for the 50-tick sync interval.
			long start = System.nanoTime();
			poll(ctx, 600, mc -> !rest(mc).asleep || System.nanoTime() - start >= 7_500_000_000L);
			int slept = ctx.computeOnClient(mc -> rest(mc).slept) - s0;
			double elapsed = (System.nanoTime() - start) / 1e9;
			ClickQa.check(elapsed >= 7.5 && Math.abs(slept - elapsed * 20) <= 60 && ctx.computeOnClient(mc -> rest(mc).asleep),
					"remotesleep: asleep alone, sleep passes at the normal pace (" + slept + " ticks in " + String.format("%.1f", elapsed) + " s)");
			try { Files.writeString(FIRST_ASLEEP, String.valueOf(System.currentTimeMillis())); } catch (Exception e) { throw new RuntimeException(e); }
		} else {
			boolean turn = poll(ctx, 1200, mc -> {
				try { return Files.exists(FIRST_ASLEEP) && Long.parseLong(Files.readString(FIRST_ASLEEP).trim()) >= started; } catch (Exception e) { return false; }
			});
			ClickQa.check(turn, "remotesleep: the first player fell asleep");
			sleep(ctx, me);
		}

		// both asleep: the server sprints, the sleep is over in seconds
		int goal = ctx.computeOnClient(mc -> rest(mc).goal);
		int wakes = ctx.computeOnClient(mc -> rest(mc).wakes);
		long t0 = System.nanoTime();
		boolean woke = poll(ctx, goal + 600, mc -> !rest(mc).asleep);
		double secs = (System.nanoTime() - t0) / 1e9;
		Rest r = ctx.computeOnClient(RemoteSleepQa::rest);
		ClickQa.check(woke && r.wakes > wakes, "remotesleep: " + me + " wakes up (" + String.format("%.1f", secs) + " s for a " + goal / Sleep.HOUR + " h sleep)");
		ClickQa.check(!r.jolted, "remotesleep: " + me + " is not jolted awake");
		// one of the two wakes first and the other finishes at the normal pace, so only the first must be fast
		System.out.println("[remotesleep] " + me + " slept " + r.slept + "/" + goal + " ticks in " + String.format("%.1f", secs) + " s");
		if (r.slept >= goal) ClickQa.check(secs < goal / 20.0 / 2 || !first, "remotesleep: " + me + "'s sleep ran fast (" + String.format("%.1f", secs) + " s, " + goal / 20 + " s at the normal pace)");
		ctx.waitTicks(40);
		leave(ctx);
	}

	private static void sleep(ClientGameTestContext ctx, String me) {
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new Sleep.Start(Optional.empty())));
		boolean asleep = poll(ctx, 100, mc -> rest(mc).asleep);
		ClickQa.check(asleep, "remotesleep: " + me + " falls asleep");
	}

	private static Rest rest(Minecraft mc) {
		return mc.player.getAttached(Sleep.REST);
	}

	private static void leave(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.disconnectWithProgressScreen());
		ctx.waitFor(mc -> mc.level == null, 600);
		ctx.setScreen(com.yeyito.backrooms.client.menu.BackroomsTitleScreen::new);
		ctx.waitTicks(5);
	}

	private static void cmd(ClientGameTestContext ctx, String c) {
		ctx.runOnClient(mc -> mc.player.connection.sendCommand(c));
		ctx.waitTicks(5);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, Predicate<Minecraft> cond) {
		for (int i = 0; i < ticks; i++) {
			if (ctx.computeOnClient(cond::test)) return true;
			ctx.waitTick();
		}
		return false;
	}
}
