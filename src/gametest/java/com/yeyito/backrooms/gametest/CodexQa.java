package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.inventory.ClientCodex;
import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.Sop;
import com.yeyito.backrooms.item.BackroomsComponents;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import com.yeyito.backrooms.world.Place;
import com.yeyito.backrooms.gametest.server.Sites;
import java.nio.file.Files;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * BACKROOMS_QA=codex: the Codex fills from play (level entered, items held, creatures seen or fought, notes in story
 * order), keeps to the install across worlds (file + the join merge), and the tab shows it: categories, found grid,
 * a picked entry, a note used from the hand opening on its page. Screenshots codex-*.
 */
final class CodexQa {
	private CodexQa() {}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static boolean known(ClientGameTestContext ctx, String key) {
		return ctx.computeOnClient(mc -> ClientCodex.found().contains(key));
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("difficulty normal");
		ctx.runOnClient(mc -> {
			ClientCodex.clear();
			CodexTab.reset();
		});
		server.runOnServer(s -> Codex.clear(player(s)));
		ctx.waitTicks(25);
		ClickQa.check(known(ctx, "levels/level_0"), "codex: being in Level 0 finds it");
		Qa.shot(ctx, "codex-0-toast");

		// Items in the inventory; notes get their text in story order.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			for (var i : List.of(BackroomsItems.ALMOND_WATER, BackroomsItems.BANDAGE, BackroomsItems.CROWBAR, BackroomsItems.CANNED_FOOD,
					BackroomsItems.NOTE, BackroomsItems.NOTE)) p.getInventory().add(new ItemStack(i));
		});
		ctx.waitTicks(25);
		for (String k : List.of("items/almond_water", "items/bandage", "items/crowbar", "items/note", "notes/first_day", "notes/the_hum"))
			ClickQa.check(known(ctx, k), "codex: finds " + k);
		ClickQa.check(!known(ctx, "notes/doors"), "codex: two notes are the first two in story order");

		// Creatures in view: the lineup at the spawn. A dormant Sop is carpet until it is hit.
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		// Stand at the spawn facing down its longest open run (yaw 0 = +z), creatures along it 2.5 to 7 blocks out.
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		int y = Level0Layout.FLOOR_Y + 1;
		int[] best = server.computeOnServer(s -> {
			var level = s.getLevel(Level0.LEVEL);
			int[][] dirs = {{0, 1, 0}, {-1, 0, 90}, {0, -1, 180}, {1, 0, 270}};
			int[] out = dirs[0];
			int bestRun = -1;
			for (int[] d : dirs) {
				int n = 0;
				while (n < 12 && level.getBlockState(new net.minecraft.core.BlockPos(spawn[0] + d[0] * (n + 1), y + 1, spawn[1] + d[1] * (n + 1))).isAir()) n++;
				if (n > bestRun) {
					bestRun = n;
					out = d;
				}
			}
			return out;
		});
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, best[2], 8);
		String[] order = {"hummer", "sop", "dangler", "tenant"};
		for (int i = 0; i < order.length; i++) {
			double along = 2.5 + i * 1.5;
			CreaturesQa.summon(world, order[i], spawn[0] + 0.5 + best[0] * along, y, spawn[1] + 0.5 + best[1] * along, best[2] + 180);
		}
		ctx.waitTicks(25);
		for (String id : List.of("hummer", "dangler", "tenant")) ClickQa.check(known(ctx, "entities/" + id), "codex: seeing a " + id + " finds it");
		ClickQa.check(!known(ctx, "entities/sop"), "codex: a dormant sop isn't found by sight");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			for (Sop sop : p.level().getEntitiesOfClass(Sop.class, p.getBoundingBox().inflate(20))) sop.hurtServer(p.level(), p.damageSources().playerAttack(p), 1);
		});
		ctx.waitTicks(5);
		ClickQa.check(known(ctx, "entities/sop"), "codex: hitting a sop finds it");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");

		// Places: standing in one finds it (toast with its picture); the rest of the found grid is merged in quietly.
		int[] audience = Sites.place(new Level0Props(new Level0Layout(seed)), Place.AUDIENCE, spawn, 0);
		Level0Qa.tp(ctx, world, audience[0] + 0.5, audience[1] + 0.5, 0, 8);
		ctx.waitTicks(15);
		ClickQa.check(known(ctx, "places/audience"), "codex: standing in the Audience finds it");
		Qa.shot(ctx, "codex-places-toast");
		List<String> places = List.of("places/lamp", "places/thin_wall", "places/exit_door", "places/stairwell", "places/camp",
				"places/pillar_field", "places/hall_of_doors", "places/stairs", "places/sunken_office", "places/windowed_room");
		server.runOnServer(s -> Codex.merge(player(s), places));
		ctx.runOnClient(mc -> places.forEach(ClientCodex::add));
		ClickQa.check(ctx.computeOnClient(mc -> java.util.Arrays.stream(Place.values()).allMatch(pl ->
				net.minecraft.locale.Language.getInstance().has("codex.backrooms.place." + pl.id())
						&& net.minecraft.locale.Language.getInstance().has("codex.backrooms.place." + pl.id() + ".desc"))),
				"codex: every place has a name and a description");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, best[2], 8);

		// Carries over: saved to the install, and a world that knew nothing learns it on join (merge) without toasts.
		boolean saved = ctx.computeOnClient(mc -> {
			try {
				var f = mc.gameDirectory.toPath().resolve("backrooms/codex.txt");
				return Files.readAllLines(f).containsAll(List.of("levels/level_0", "entities/sop", "notes/the_hum"));
			} catch (Exception e) {
				return false;
			}
		});
		ClickQa.check(saved, "codex: saved in the game directory");
		int before = ctx.computeOnClient(mc -> ClientCodex.found().size());
		List<String> install = ctx.computeOnClient(mc -> List.copyOf(ClientCodex.found()));
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Codex.clear(p);
			Codex.merge(p, install);
		});
		boolean merged = server.computeOnServer(s -> Codex.found(player(s)).size()) == before;
		ClickQa.check(merged, "codex: the join merge gives the world what the install knows");
		server.runOnServer(s -> player(s).getInventory().add(new ItemStack(BackroomsItems.NOTE)));
		ctx.waitTicks(25);
		ClickQa.check(known(ctx, "notes/doors"), "codex: the next note after a merge is the third (keycards)");

		// Per level: what Level 0 lists, the grid sizes and the rarities are headless (CodexTests); the client has the lists.
		ClickQa.check(ctx.computeOnClient(mc -> com.yeyito.backrooms.codex.LevelCatalog.items("level_0")) != null, "codex: the client got the level item lists");

		// The tab.
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.CODEX));
		ctx.getInput().setCursorPos(1500, 1000);
		String[] names = {"items", "entities", "places", "levels", "notes"};
		for (int c = 0; c < names.length; c++) {
			int cc = c;
			ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(cc));
			Qa.shot(ctx, "codex-" + (c + 1) + "-" + names[c]);
		}
		ClickQa.check(ctx.computeOnClient(mc -> Codex.CREATURES.stream().allMatch(t -> net.minecraft.locale.Language.getInstance().has(Codex.sightingsKey(t)))),
				"codex: every creature has a sightings line");
		// Clicking the second found entity picks it.
		click(ctx, ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexCategoryCenter(1)));
		String first = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSelected());
		click(ctx, ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSlotCenter(1)));
		String second = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSelected());
		ClickQa.check(first != null && second != null && !first.equals(second) && second.startsWith("entities/"),
				"codex: clicking a found entry picks it (" + first + " -> " + second + ")");
		Qa.shot(ctx, "codex-5-picked");
		// A place's entry: its picture, name, sightings line and description.
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(2));
		click(ctx, ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSlotCenter(1)));
		String place = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSelected());
		ClickQa.check("places/lamp".equals(place), "codex: clicking a found place picks it (" + place + ")");
		ctx.getInput().setCursorPos(1500, 1000);
		Qa.shot(ctx, "codex-5-place-lamp");
		click(ctx, ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSlotCenter(5)));
		ctx.getInput().setCursorPos(1500, 1000);
		ClickQa.check("places/camp".equals(ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSelected())), "codex: the sixth found place is the camp");
		Qa.shot(ctx, "codex-5-place-camp");
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(1));
		for (int k = 0; k < 4; k++) {
			int kk = k;
			click(ctx, ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSlotCenter(kk)));
			Qa.shot(ctx, "codex-6-entity-" + k);
		}
		ctx.setScreen(() -> null);

		// A note used from the hand opens the Codex on its page.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack note = new ItemStack(BackroomsItems.NOTE);
			note.set(BackroomsComponents.NOTE, "the_hum");
			p.setItemInHand(InteractionHand.MAIN_HAND, note);
		});
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
		ctx.waitTicks(5);
		boolean onPage = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen d && d.tab() == PaperDollScreen.Tab.CODEX
				&& "notes/the_hum".equals(d.codexSelected()));
		ClickQa.check(onPage, "codex: using a note opens it in the Codex");
		ctx.getInput().setCursorPos(1500, 1000);
		Qa.shot(ctx, "codex-7-note");
		ctx.setScreen(() -> null);
	}

	private static void click(ClientGameTestContext ctx, int[] p) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(p[0] * s, p[1] * s);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}
}
