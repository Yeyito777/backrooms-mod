package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Levels;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Level 1 play-through (design/levels/level1/PLAYTHROUGH.md): {@link FirstTimer}s, one per arrival, come down from
 * Level 0 at columns 4000 blocks apart (so each lands in its own sector) and play to the freight lift with mobs on, at
 * most {@link #LIMIT}. The goal from the foundation: a careful first-timer leaves in 15-25 minutes, findable without a
 * wiki. Checks: most get out, the median time is in that window, and few die.
 *
 * <p>Long (a few minutes of flat-out ticks), so it runs only when asked for by name: {@code scripts/test playthrough}
 * (any seed: {@code --seed N}). Without that filter it passes at once. Each bot's timeline and numbers go to
 * build/playthrough/seed-S-bot-N.txt and a line each to build/playthrough/runs.jsonl.
 */
public class PlaythroughTests {
	static final int BOTS = 12, LIMIT = 40 * 1200;
	static final String ENV = "backrooms-gametest:playthrough";

	@GameTest(environment = ENV, maxTicks = LIMIT + 400)
	public void level1(GameTestHelper helper) {
		Checks c = new Checks(helper);
		String filter = System.getProperty("fabric-api.gametest.filter", "");
		if (!filter.contains("playthrough")) {
			c.check(true, "playthrough: skipped (run scripts/test playthrough)");
			c.done();
			return;
		}
		long seed = Headless.seed(helper);
		int[] spawn = Level0.spawnColumn(seed);
		List<FirstTimer> bots = new ArrayList<>();
		List<ServerPlayer> players = new ArrayList<>();
		Path dir = Path.of(System.getProperty("user.dir")).resolve("../../playthrough").normalize();
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		for (int i = 0; i < BOTS; i++) {
			int x = spawn[0] + (i % 3) * 4000, z = spawn[1] + (i / 3) * 4000;
			ServerPlayer p = Headless.player0(helper, x + 0.5, z + 0.5, 8);
			boolean down = Levels.descend(p);
			c.check(down && p.level().dimension() == Level1.LEVEL, "playthrough: bot " + i + " came down into Level 1");
			int n = i;
			players.add(p);
			bots.add(new FirstTimer(p, LIMIT, seed * 31 + i, e -> System.out.println("[playthrough " + n + "] " + e)));
		}
		Steps steps = new Steps(helper, c);
		steps.waitFor(LIMIT + 200, () -> {
			boolean all = true;
			for (FirstTimer b : bots) {
				b.tick();
				all &= b.done();
			}
			return all;
		}, ok -> {
			List<Integer> times = new ArrayList<>();
			int outN = 0, deadN = 0;
			StringBuilder jsonl = new StringBuilder();
			for (int i = 0; i < bots.size(); i++) {
				FirstTimer b = bots.get(i);
				System.out.println("[playthrough " + i + "] " + b.summary());
				if (b.out()) {
					outN++;
					times.add(b.ticks());
				}
				if (b.dead()) deadN++;
				StringBuilder txt = new StringBuilder(b.summary()).append("\n\n");
				b.log.forEach(e -> txt.append(e).append('\n'));
				Map<String, Object> m = b.numbers();
				StringBuilder js = new StringBuilder("{\"seed\": " + seed + ", \"bot\": " + i);
				m.forEach((k, v) -> js.append(", \"").append(k).append("\": ").append(v instanceof String s ? "\"" + s.replace("\"", "'") + "\"" : v));
				jsonl.append(js).append("}\n");
				try {
					Files.writeString(dir.resolve("seed-" + seed + "-bot-" + i + ".txt"), txt);
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			}
			try {
				Files.writeString(dir.resolve("runs.jsonl"), jsonl, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
			times.sort(null);
			// over every bot, one that never got out counting as slowest
			double median = times.size() <= bots.size() / 2 ? -1 : times.get(bots.size() / 2) / 1200.0;
			String line = String.format("%d of %d out, %d dead, median %.1f min, times %s", outN, bots.size(), deadN, median,
					times.stream().map(t -> String.format("%.1f", t / 1200.0)).toList());
			c.check(outN * 3 >= bots.size() * 2, "playthrough: most first-timers get out (" + line + ")");
			c.check(median >= 12 && median <= 28, "playthrough: the median first-timer leaves in about 15-25 min (" + line + ")");
			c.check(deadN * 6 <= bots.size(), "playthrough: few die on the way (" + line + ")");
		}).run(() -> players.forEach(p -> {
			if (!p.isRemoved()) Headless.leave(p);
		}));
	}
}
