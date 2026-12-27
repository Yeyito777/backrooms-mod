package com.yeyito.backrooms.gametest;

import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import org.jspecify.annotations.Nullable;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/**
 * The in-game QA: named modes, each a self-contained part (title-screen parts open their own worlds; world parts get
 * a fresh world). Run with scripts/qa (docs/TESTING.md); screenshots land in build/qa/.
 *
 * <p>BACKROOMS_QA picks what runs: one mode, a comma list (custodian,codex,loop), or nothing / "all" for every mode
 * in {@link #ALL}. With BACKROOMS_QA_QUEUE set, the client takes modes one at a time from that file (shared by
 * several clients running at once, scripts/qa -j N), and "#all" in it stands for every mode, slowest first by the
 * times in BACKROOMS_QA_TIMES. A mode that throws is reported and the run goes on to the next; the run fails at the
 * end if any mode crashed or any check failed. Each mode prints "[qa-mode] END name 42s ok|FAIL n|CRASH ...".
 *
 * <p>Adding a mode: one line in {@link #MODES} (and its name in {@link #ALL} unless it is a part of another mode).
 */
public final class BackroomsQa implements FabricClientGameTest {
	// The design's example items, one per tier (design/rarity/rarity-A-loot-tint.png).
	static final String[] LADDER = {
			"paper[item_name=\"Wallpaper Scrap\",lore=[{text:\"Damp. Smells like old carpet.\",color:\"gray\",italic:false}]] 23",
			"potion[custom_name={text:\"Almond Water\",italic:false},potion_contents={custom_color:15127452},tooltip_display={hidden_components:[\"potion_contents\"]},lore=[{text:\"Restores 4 Sanity\",color:\"gray\",italic:false}],backrooms:rarity=\"uncommon\"]",
			"trial_key[item_name=\"Level 1 Keycard\",lore=[{text:\"Opens: Maintenance doors\",color:\"gray\",italic:false}],backrooms:rarity=\"rare\"]",
			"compass[item_name=\"Noclip Compass\",lore=[{text:\"Points toward the nearest\",color:\"gray\",italic:false},{text:\"weak spot in reality\",color:\"gray\",italic:false}],backrooms:rarity=\"epic\"]",
			"clock[item_name=\"Stopped Clock\",lore=[{text:\"It is always 3:33 here.\",color:\"gray\",italic:false}],backrooms:rarity=\"legendary\"]",
			"ominous_trial_key[item_name=\"Key to the Exit\",lore=[{text:\"It fits a door you\",color:\"gray\",italic:false},{text:\"have not found yet.\",color:\"gray\",italic:false}],backrooms:rarity=\"mythical\"]",
	};

	@FunctionalInterface
	interface WorldBody {
		void run(ClientGameTestContext ctx, TestSingleplayerContext world);
	}

	private static final Map<String, Consumer<ClientGameTestContext>> MODES = new LinkedHashMap<>();

	private static void title(String name, Consumer<ClientGameTestContext> body) {
		MODES.put(name, body);
	}

	/** A mode that runs in a fresh world, once its chunks have drawn. */
	private static void world(String name, WorldBody body) {
		MODES.put(name, ctx -> {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				body.run(ctx, world);
			}
		});
	}

	static {
		// Title-screen parts (each opens the worlds it needs).
		title("title", ctx -> {
			TitleQa.run(ctx);
			ClickQa.title(ctx);
			inWorld(ctx, (c, w) -> ClickQa.world(c, w));
		});
		title("options", ctx -> {
			OptionsQa.title(ctx);
			inWorld(ctx, (c, w) -> OptionsQa.world(c));
		});
		title("sounds", ctx -> {
			SoundsQa.title(ctx);
			inWorld(ctx, SoundsQa::world);
		});
		title("dialogs", ctx -> {
			DialogsQa.title(ctx);
			inWorld(ctx, DialogsQa::world);
		});
		title("world-setup", ctx -> {
			WorldSetupQa.run(ctx);
			inWorld(ctx, WorldSetupQa::inWorld);
		});
		title("worlds", WorldsServersQa::quick);
		title("cleanup", ClientCleanupQa::run);
		title("remote", RemoteQa::run); // a real dedicated server (BACKROOMS_QA_SERVER): not in ALL, run it by name
		title("remotesleep", RemoteSleepQa::run); // two clients on that server: scripts/qa -j 2 remotesleep,remotesleep
		title("create-world", CreateWorldQa::run);
		title("loading", ctx -> {
			TestWorldSave save;
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				save = world.getWorldSave();
				world.getConnection().waitForChunksRender();
			}
			LoadingQa.run(ctx, save);
		});
		title("curios", ctx -> {
			TestWorldSave save;
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				save = world.getWorldSave();
				world.getConnection().waitForChunksRender();
				CuriosQa.run(ctx, world);
			}
			try (TestSingleplayerContext world = save.open()) {
				world.getConnection().waitForChunksRender();
				CuriosQa.relog(ctx, world);
			}
		});
		title("lights", ctx -> {
			TestWorldSave save;
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				save = world.getWorldSave();
				world.getConnection().waitForChunksRender();
				LightsQa.run(ctx, world);
				LightsQa.beforeClose(ctx, world);
			}
			LightsQa.afterClose(save);
		});

		// In a world.
		world("level0", Level0Qa::run);
		world("inventory", (ctx, w) -> {
			rarity(ctx, w);
			DollQa.run(ctx, w);
			HudQa.run(ctx, w);
			MoodleQa.run(ctx, w);
			PauseQa.run(ctx);
			ContainerQa.run(ctx, w);
			ItemsQa.run(ctx, w);
			CreativeQa.run(ctx, w);
			CraftingQa.run(ctx, w);
		});
		world("screens", (ctx, w) -> {
			OverlaysQa.run(ctx, w);
			TextScreensQa.run(ctx, w);
			WorkstationsQa.run(ctx, w);
		});
		world("level", LevelQa::run);
		world("creatures", CreaturesQa::run);
		world("lineup", CreaturesQa::lineup);
		world("death", DeathQa::run);
		world("levelmap", LevelMapQa::run);
		world("landmarks", LandmarksQa::run);
		world("ambience", AmbienceQa::run);
		world("crafting", CraftingQa::run); // part of inventory
		world("crafting0", Level0CraftingQa::run);
		world("vitals", VitalsQa::run);
		world("healthview", HealthViewQa::run);
		world("afflictions", AfflictionsQa::run);
		world("sleep", SleepQa::run);
		world("codex", CodexQa::run);
		world("places", PlacesQa::run);
		world("level1", Level1Qa::run);
		world("things", ThingsQa::run);
		world("burnout", BurnoutQa::run);
		world("level2", Level2Qa::run);
		world("level2things", Level2ThingsQa::run);
		world("health", HealthQa::run);
		world("peg", PegQa::run);
		world("care", CareQa::run);
		world("provisions", ProvisionsQa::run);
		world("shapes", ShapesQa::run);
		world("fixtures", FixturesQa::run);
		world("loop", LoopQa::run);
		world("regions", RegionsQa::run);
		world("level1ambience", Level1AmbienceQa::run);
		world("level2ambience", Level2AmbienceQa::run);
		world("level1places", Level1PlacesQa::run);
		world("level2places", Level2PlacesQa::run);
		world("level1regions", Level1WorldQa::regions);
		world("level1shapes", Level1WorldQa::shapes);
		world("level2regions", Level2WorldQa::regions);
		world("level2shapes", Level2WorldQa::shapes);
		world("playthrough", PlaythroughQa::run); // long (a sprinted 5-40 min game): not in ALL, run it by name

		// Parts of the modes above, for quick runs.
		world("knocker", Level2Qa::runKnocker);
		world("creative", CreativeQa::run);
		world("items", ItemsQa::run);
		world("moodles", MoodleQa::run);
		world("overlays", OverlaysQa::run);
		world("text", TextScreensQa::run);
		world("workstations", WorkstationsQa::run);
		world("rarity", BackroomsQa::rarity);
	}

	/**
	 * Every mode a full run covers (the rest are parts of these). Creatures run one mode each (and "lineup"), so
	 * several clients share them; "creatures" alone runs them all in one world.
	 */
	static final List<String> ALL = java.util.stream.Stream.concat(java.util.stream.Stream.of("title", "options", "sounds", "dialogs", "world-setup", "worlds", "create-world",
			"loading", "cleanup", "curios", "lights", "level0", "inventory", "screens", "level", "lineup", "death",
			"levelmap", "landmarks", "ambience", "crafting0", "vitals", "healthview", "afflictions", "sleep", "codex", "places",
			"level1", "things", "burnout", "level2", "level2things", "health", "peg", "care", "provisions", "shapes", "fixtures", "loop", "regions", "level1ambience", "level1places", "level1regions", "level1shapes", "level2ambience", "level2places", "level2regions", "level2shapes"),
			CreaturesQa.ids().stream()).toList();

	private static void inWorld(ClientGameTestContext ctx, WorldBody body) {
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			body.run(ctx, world);
		}
	}

	private static @Nullable Consumer<ClientGameTestContext> mode(String name) {
		if (CreaturesQa.ids().contains(name)) return MODES.get("creatures");   // runs just that one (Qa.mode())
		return MODES.get(name);
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		for (String name : ALL) if (mode(name) == null) throw new AssertionError("ALL lists " + name + " but there is no such mode");
		String env = System.getenv("BACKROOMS_QA");
		String queue = System.getenv("BACKROOMS_QA_QUEUE");
		List<String> list = env == null || env.isBlank() || env.equals("all") ? ALL
				: Arrays.stream(env.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
		if (queue == null) for (String name : list) if (mode(name) == null) throw new AssertionError("no QA mode " + name + "; modes: " + MODES.keySet());
		Qa.lightSettings(ctx);
		List<String> problems = new ArrayList<>();
		java.util.Iterator<String> fixed = list.iterator();
		while (true) {
			String name = queue != null ? take(Path.of(queue)) : fixed.hasNext() ? fixed.next() : null;
			if (name == null) break;
			Consumer<ClientGameTestContext> m = mode(name);
			if (m == null) {
				problems.add(name + ": no such mode");
				continue;
			}
			System.out.println("[qa-mode] START " + name);
			int failedBefore = ClickQa.failures();
			long t0 = System.nanoTime();
			String result;
			try {
				Qa.mode(name.equals("all") ? null : name);
				clearSaves(ctx);
				Qa.mockupWindow(ctx);
				m.accept(ctx);
				int failed = ClickQa.failures() - failedBefore;
				result = failed == 0 ? "ok" : "FAIL " + failed;
			} catch (Throwable t) {
				result = "CRASH " + t;
				t.printStackTrace();
				ctx.setScreen(() -> null);
			}
			long secs = (System.nanoTime() - t0) / 1_000_000_000L;
			System.out.println("[qa-mode] END " + name + " " + secs + "s " + result);
			if (!result.equals("ok")) problems.add(name + ": " + result);
			time(name, secs);
		}
		Qa.mode(null);
		if (!problems.isEmpty()) throw new AssertionError("QA problems: " + problems + (ClickQa.failures() > 0 ? "; failed checks: " + ClickQa.failed() : ""));
	}

	/** Every mode starts with no saved worlds, as in a fresh game directory: earlier modes' worlds would lengthen the lists. */
	private static void clearSaves(ClientGameTestContext ctx) {
		Path saves = ctx.computeOnClient(mc -> mc.getLevelSource().getBaseDir());
		try (var walk = Files.walk(saves)) {
			for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) if (!p.equals(saves)) Files.delete(p);
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** Takes the next mode off the shared queue file ("#all" expands to every mode, slowest first); null when empty. */
	private static @Nullable String take(Path queue) {
		try (FileChannel ch = FileChannel.open(queue, StandardOpenOption.READ, StandardOpenOption.WRITE); FileLock lock = ch.lock()) {
			List<String> lines = new ArrayList<>(Arrays.asList(new String(Channels.newInputStream(ch).readAllBytes(), StandardCharsets.UTF_8).split("\n")));
			lines.removeIf(String::isBlank);
			if (!lines.isEmpty() && lines.get(0).equals("#all")) {
				lines.remove(0);
				Map<String, Long> times = times();
				List<String> all = new ArrayList<>(ALL);
				all.sort(Comparator.comparingLong(n -> -times.getOrDefault(n, Long.MAX_VALUE / 2)));
				lines.addAll(0, all);
			}
			if (lines.isEmpty()) return null;
			String next = lines.remove(0);
			ch.truncate(0);
			ch.position(0);
			ch.write(java.nio.ByteBuffer.wrap((String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8)));
			return next;
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** Last known seconds per mode (BACKROOMS_QA_TIMES: "name seconds" lines, newest last). */
	private static Map<String, Long> times() {
		Map<String, Long> out = new HashMap<>();
		String f = System.getenv("BACKROOMS_QA_TIMES");
		if (f == null) return out;
		try {
			for (String l : Files.readAllLines(Path.of(f))) {
				String[] p = l.trim().split("\\s+");
				if (p.length == 2) out.put(p[0], Long.parseLong(p[1]));
			}
		} catch (IOException | NumberFormatException e) {
			// no times yet
		}
		return out;
	}

	private static void time(String name, long secs) {
		String f = System.getenv("BACKROOMS_QA_TIMES");
		if (f == null) return;
		try (FileChannel ch = FileChannel.open(Path.of(f), StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND); FileLock lock = ch.lock()) {
			ch.write(java.nio.ByteBuffer.wrap((name + " " + secs + "\n").getBytes(StandardCharsets.UTF_8)));
		} catch (IOException e) {
			// timing is best effort
		}
	}

	private static void rarity(ClientGameTestContext ctx, TestSingleplayerContext world) {
		for (String give : LADDER) world.getServer().runCommand("give @p " + give);
		world.getServer().runCommand("give @p stick 8");
		world.getServer().runCommand("give @p bread 14");
		ctx.waitTicks(5);
		ctx.setScreen(() -> new InventoryScreen(Qa.mc().player));
		ctx.waitTicks(3);
		String[] tiers = {"common", "uncommon", "rare", "epic", "legendary", "mythical"};
		for (int i = 0; i < tiers.length; i++) {
			Qa.hoverInventorySlot(ctx, i);
			Qa.shot(ctx, "rarity-" + i + "-" + tiers[i]);
		}
		ctx.setScreen(() -> null);
	}
}
