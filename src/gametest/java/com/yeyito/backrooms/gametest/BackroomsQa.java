package com.yeyito.backrooms.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Screenshot walkthrough of every Backrooms UI. Run with scripts/qa; screenshots land in build/qa/. */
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

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if ("worlds".equals(System.getenv("BACKROOMS_QA"))) {
			WorldsServersQa.quick(ctx);
			return;
		}
		Qa.mockupWindow(ctx);
		if ("levelmap".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				LevelMapQa.run(ctx, world);
			}
			return;
		}
		if ("landmarks".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				LandmarksQa.run(ctx, world);
			}
			return;
		}
		if ("options".equals(System.getenv("BACKROOMS_QA"))) {
			OptionsQa.title(ctx);
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				OptionsQa.world(ctx);
			}
			ClickQa.finish();
			return;
		}
		if ("ambience".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				AmbienceQa.run(ctx, world);
			}
			return;
		}
		if ("crafting0".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				Level0CraftingQa.run(ctx, world);
			}
			ClickQa.finish();
			return;
		}
		if ("curios".equals(System.getenv("BACKROOMS_QA"))) {
			net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave curiosSave;
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				curiosSave = world.getWorldSave();
				world.getConnection().waitForChunksRender();
				CuriosQa.run(ctx, world);
			}
			try (TestSingleplayerContext world = curiosSave.open()) {
				world.getConnection().waitForChunksRender();
				CuriosQa.relog(ctx, world);
			}
			return;
		}
		if ("vitals".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				VitalsQa.run(ctx, world);
			}
			return;
		}
		if ("healthview".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				HealthViewQa.run(ctx, world);
			}
			return;
		}
		if ("afflictions".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				AfflictionsQa.run(ctx, world);
			}
			return;
		}
		if ("sleep".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				SleepQa.run(ctx, world);
			}
			return;
		}
		if ("codex".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				CodexQa.run(ctx, world);
			}
			ClickQa.finish();
			return;
		}
		if ("level2".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				Level2Qa.run(ctx, world);
			}
			ClickQa.finish();
			return;
		}
		if ("knocker".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				Level2Qa.runKnocker(ctx, world);
			}
			ClickQa.finish();
			return;
		}
		if ("lights".equals(System.getenv("BACKROOMS_QA"))) {
			net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				save = world.getWorldSave();
				world.getConnection().waitForChunksRender();
				LightsQa.run(ctx, world);
				LightsQa.beforeClose(ctx, world);
			}
			LightsQa.afterClose(save);
			ClickQa.finish();
			return;
		}
		if ("health".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				HealthQa.run(ctx, world);
			}
			return;
		}
		if ("peg".equals(System.getenv("BACKROOMS_QA"))) {
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				PegQa.run(ctx, world);
			}
			return;
		}
		if ("dialogs".equals(System.getenv("BACKROOMS_QA"))) {
			DialogsQa.title(ctx);
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				world.getConnection().waitForChunksRender();
				DialogsQa.world(ctx, world);
			}
			ClickQa.finish();
			return;
		}
		TitleQa.run(ctx);
		ClickQa.title(ctx);
		OptionsQa.title(ctx);
		SoundsQa.title(ctx);
		DialogsQa.title(ctx);
		if ("world-setup".equals(System.getenv("BACKROOMS_QA"))) WorldSetupQa.run(ctx);
		net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			save = world.getWorldSave();
			world.getConnection().waitForChunksRender();
			if ("provisions".equals(System.getenv("BACKROOMS_QA"))) {
				ProvisionsQa.run(ctx, world);
				return;
			}
			if ("shapes".equals(System.getenv("BACKROOMS_QA"))) {
				ShapesQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("fixtures".equals(System.getenv("BACKROOMS_QA"))) {
				FixturesQa.run(ctx, world);
				return;
			}
			if ("loop".equals(System.getenv("BACKROOMS_QA"))) {
				LoopQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("regions".equals(System.getenv("BACKROOMS_QA"))) {
				RegionsQa.run(ctx, world);
				return;
			}
			if ("drops".equals(System.getenv("BACKROOMS_QA"))) {
				DropsQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if (CreaturesQa.quickMode(System.getenv("BACKROOMS_QA"))) {
				CreaturesQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("burnout".equals(System.getenv("BACKROOMS_QA"))) {
				BurnoutQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("level1".equals(System.getenv("BACKROOMS_QA"))) {
				Level1Qa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			Level0Qa.run(ctx, world);
			if ("level0".equals(System.getenv("BACKROOMS_QA"))) return;
			if ("world-setup".equals(System.getenv("BACKROOMS_QA"))) {
				WorldSetupQa.inWorld(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("creative".equals(System.getenv("BACKROOMS_QA"))) {
				CreativeQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("items".equals(System.getenv("BACKROOMS_QA"))) {
				ItemsQa.run(ctx, world);
				return;
			}
			if ("sounds".equals(System.getenv("BACKROOMS_QA"))) {
				SoundsQa.world(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("overlays".equals(System.getenv("BACKROOMS_QA"))) {
				OverlaysQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("text".equals(System.getenv("BACKROOMS_QA"))) {
				TextScreensQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("workstations".equals(System.getenv("BACKROOMS_QA"))) {
				WorkstationsQa.run(ctx, world);
				ClickQa.finish();
				return;
			}
			if ("moodles".equals(System.getenv("BACKROOMS_QA"))) {
				MoodleQa.run(ctx, world);
				return;
			}
			rarity(ctx, world);
			DollQa.run(ctx, world);
			HudQa.run(ctx, world);
			MoodleQa.run(ctx, world);
			PauseQa.run(ctx);
			ContainerQa.run(ctx, world);
			ItemsQa.run(ctx, world);
			CreativeQa.run(ctx, world);
			CraftingQa.run(ctx, world);
			OverlaysQa.run(ctx, world);
			TextScreensQa.run(ctx, world);
			WorkstationsQa.run(ctx, world);
			ClickQa.world(ctx, world);
			OptionsQa.world(ctx);
			SoundsQa.world(ctx, world);
			DialogsQa.world(ctx, world);
			WorldSetupQa.inWorld(ctx, world);
			WorldsServersQa.lan(ctx, world);
			LevelQa.run(ctx, world);
			CreaturesQa.run(ctx, world);
			DropsQa.run(ctx, world);
			DeathQa.run(ctx, world);
		}
		LoadingQa.run(ctx, save);
		CreateWorldQa.run(ctx);
		WorldSetupQa.run(ctx);
		WorldsServersQa.title(ctx);
		ClickQa.finish();
	}

	private void rarity(ClientGameTestContext ctx, TestSingleplayerContext world) {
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
