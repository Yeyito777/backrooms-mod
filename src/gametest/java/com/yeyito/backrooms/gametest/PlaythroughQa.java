package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.gametest.server.FirstTimer;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Levels;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * BACKROOMS_QA=playthrough: Level 1 played by a first-timer ({@link FirstTimer}, the same bot as the headless
 * PlaythroughTests) in the real client: down from Level 0, then the bot walks the player from the arrival to the
 * freight lift with the server sprinting (/tick sprint), stopping for a screenshot at each milestone (the note, the
 * first container, the lift in sight, the breaker thrown, the car, any hurt, rest or flight, and every 4 minutes).
 * Checks that it got out within 40 minutes of game time. The timeline goes to the log ("[playthrough] ..."), the
 * world's run log to build/qa/playthrough-runlog.jsonl (read it with tools/runlog/summary.py).
 */
final class PlaythroughQa {
	private PlaythroughQa() {}

	private static final int LIMIT = 40 * 1200;
	private static volatile FirstTimer bot;
	private static boolean hooked;
	private static final ConcurrentLinkedQueue<String> SHOTS = new ConcurrentLinkedQueue<>();

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "playthrough: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("difficulty normal");
		server.runCommand("gamerule spawn_mobs true");
		boolean down = server.computeOnServer(s -> Levels.descend(s.getPlayerList().getPlayers().get(0)));
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(40);
		check(down && server.computeOnServer(s -> s.getPlayerList().getPlayers().get(0).level().dimension() == Level1.LEVEL), "down in Level 1");
		if (!hooked) {
			hooked = true;
			ServerTickEvents.END_SERVER_TICK.register(s -> {
				FirstTimer b = bot;
				if (b != null && !b.done()) b.tick();
			});
		}
		SHOTS.clear();
		List<String> timeline = new ArrayList<>();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		server.runOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			bot = new FirstTimer(p, LIMIT, seed, e -> {
				System.out.println("[playthrough] " + e);
				synchronized (timeline) {
					timeline.add(e.toString());
				}
				String w = e.what();
				String name = w.startsWith("read note") ? "note-" + w.substring(10)
						: w.startsWith("opened") && timeline.size() < 6 ? "first-container"
						: w.startsWith("saw the lift") ? "lift-seen"
						: w.startsWith("lift's breaker thrown") ? "lift-powered"
						: w.startsWith("in the car") ? "in-the-car"
						: w.startsWith("hurt") ? "hurt"
						: w.startsWith("resting") ? "resting"
						: w.startsWith("lit a district") ? "lit-a-district"
						: w.startsWith("pulled fuses") ? "pulled-fuses"
						: w.startsWith("[") ? "at-" + e.tick() / 1200 + "min" : null;
				if (name != null) {
					SHOTS.add(String.format("playthrough-%02d%02d-%s", e.tick() / 1200, e.tick() / 20 % 60, name));
					s.tickRateManager().stopSprinting();
				}
			});
		});
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int shots = 0;
		boolean finished = false;
		for (int guard = 0; guard < 20000 && !finished; guard++) {
			server.runCommand("tick sprint " + (LIMIT + 1200));
			// wait for the bot to stop the sprint for a picture, or to finish
			for (int i = 0; i < 6000; i++) {
				ctx.waitTicks(1);
				if (!SHOTS.isEmpty() || bot.done()) break;
			}
			server.runCommand("tick sprint stop");
			String name = SHOTS.poll();
			if (name != null && shots < 40) {
				ctx.waitTicks(10);
				world.getConnection().waitForChunksRender();
				ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
				Qa.shot(ctx, name);
				shots++;
			}
			SHOTS.clear();
			finished = bot.done();
		}
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		FirstTimer b = bot;
		bot = null;
		System.out.println("[playthrough] " + b.summary());
		check(b.out(), "the first-timer left Level 1: " + b.summary());
		Path runlog = server.computeOnServer(s -> s.getWorldPath(LevelResource.ROOT).resolve("backrooms/runlog.jsonl"));
		try {
			Path to = Path.of("../../qa/playthrough-runlog.jsonl").toAbsolutePath().normalize();
			if (Files.exists(runlog)) Files.copy(runlog, to, StandardCopyOption.REPLACE_EXISTING);
			System.out.println("[playthrough] run log -> " + to);
		} catch (Exception e) {
			System.out.println("[playthrough] run log not copied: " + e);
		}
	}
}
