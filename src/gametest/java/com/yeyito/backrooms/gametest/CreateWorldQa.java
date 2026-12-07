package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.StyledCreateWorld;
import java.nio.file.Path;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestSingleplayerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;

/** Create World in the title screen's style, driven by the real mouse and keyboard, through to a created world. */
final class CreateWorldQa {
	private CreateWorldQa() {}

	private static ColumnMenu menu(Minecraft mc) {
		return ((StyledCreateWorld) mc.gui.screen()).backrooms$createMenu();
	}

	private static WorldCreationUiState ui(Minecraft mc) {
		return ((CreateWorldScreen) mc.gui.screen()).getUiState();
	}

	private static void click(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		double[] p = ctx.computeOnClient(mc -> {
			int[] b = menu.apply(mc).itemBox(mc.font, c, i);
			double s = mc.getWindow().getGuiScale();
			return new double[]{(b[0] + b[2] / 2.0) * s, (b[1] + b[3] / 2.0) * s};
		});
		ctx.getInput().setCursorPos(p[0], p[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	static void run(ClientGameTestContext ctx) {
		Function<Minecraft, ColumnMenu> title = mc -> ((BackroomsTitleScreen) mc.gui.screen()).menu();
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
		click(ctx, title, 0, 0);
		ctx.waitFor(mc -> title.apply(mc).depth() == 2 && title.apply(mc).size(1) >= 2, 200);
		int newWorld = ctx.computeOnClient(mc -> title.apply(mc).size(1) - 2);
		click(ctx, title, 1, newWorld);
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 600);
		ctx.waitTicks(5);
		ClickQa.check(ctx.computeOnClient(mc -> menu(mc) != null), "create world: the screen is restyled (text column)");
		ctx.getInput().setCursorPos(1800, 1000);
		Qa.shot(ctx, "create-1-main");

		Function<Minecraft, ColumnMenu> m = CreateWorldQa::menu;
		// the name is being typed into from the start, all of it selected, so typing replaces it
		ctx.getInput().typeChars("Mouse Test");
		ctx.waitTicks(2);
		String name = ctx.computeOnClient(mc -> ui(mc).getName());
		ClickQa.check(name.equals("Mouse Test"), "create world: typing replaces the name (got '" + name + "')");

		click(ctx, m, 0, 1);
		ClickQa.check(ctx.computeOnClient(mc -> ui(mc).getGameMode()) == WorldCreationUiState.SelectedGameMode.HARDCORE, "create world: clicking Game Mode cycles to Hardcore");
		Difficulty d = ctx.computeOnClient(mc -> ui(mc).getDifficulty());
		click(ctx, m, 0, 2);
		ClickQa.check(ctx.computeOnClient(mc -> ui(mc).getDifficulty()) == d, "create world: Difficulty is locked while Hardcore");
		Qa.shot(ctx, "create-2-hardcore");
		click(ctx, m, 0, 1);
		ClickQa.check(ctx.computeOnClient(mc -> ui(mc).getGameMode()) == WorldCreationUiState.SelectedGameMode.CREATIVE, "create world: clicking Game Mode again cycles to Creative");
		boolean cmds = ctx.computeOnClient(mc -> ui(mc).isAllowCommands());
		click(ctx, m, 0, 3);
		ClickQa.check(ctx.computeOnClient(mc -> ui(mc).isAllowCommands()) != cmds, "create world: clicking Allow Commands toggles it");

		click(ctx, m, 0, 4);
		ClickQa.check(ctx.computeOnClient(mc -> menu(mc).depth()) == 2, "create world: clicking World opens its column");
		click(ctx, m, 1, 0);
		ctx.getInput().typeChars("12345");
		ctx.waitTicks(2);
		ClickQa.check("12345".equals(ctx.computeOnClient(mc -> ui(mc).getSeed())), "create world: clicking Seed and typing sets the seed");
		boolean bonus = ctx.computeOnClient(mc -> ui(mc).isBonusChest());
		click(ctx, m, 1, 4);
		ClickQa.check(ctx.computeOnClient(mc -> ui(mc).isBonusChest()) != bonus, "create world: clicking Bonus Chest toggles it");
		ctx.getInput().setCursorPos(1800, 1000);
		Qa.shot(ctx, "create-3-world");
		// GUI scale 4 on 1080p (480 wide): both columns, values included, still fit side by side
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
		int[] fit = ctx.computeOnClient(mc -> {
			int[] a = menu(mc).itemBox(mc.font, 0, 1), b = menu(mc).itemBox(mc.font, 1, 1);
			return new int[]{a[0] + a[2], b[0], b[0] + b[2], mc.gui.screen().width};
		});
		ClickQa.check(fit[0] < fit[1] && fit[2] <= fit[3], "create world: at GUI scale 4 the World column sits clear of the settings and on screen "
				+ java.util.Arrays.toString(fit));
		Qa.shot(ctx, "create-3b-world-guiscale4");
		Qa.mockupWindow(ctx);
		ctx.waitTicks(2);
		int back = ctx.computeOnClient(mc -> menu(mc).size(1) - 1);
		click(ctx, m, 1, back);
		ClickQa.check(ctx.computeOnClient(mc -> menu(mc).depth()) == 1, "create world: Back closes the World column");

		click(ctx, m, 0, 5);
		Qa.shot(ctx, "create-4-more");
		click(ctx, m, 1, 0);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof WorldCreationGameRulesScreen), "create world: More > Game Rules opens the game rules");
		Function<Minecraft, ColumnMenu> rules = mc -> ((com.yeyito.backrooms.client.menu.StyledMenuScreen) mc.gui.screen()).backrooms$host().menu;
		click(ctx, rules, 0, ctx.computeOnClient(mc -> rules.apply(mc).size(0) - 1));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateWorldScreen && menu(mc).depth() == 2),
				"create world: coming back from Game Rules keeps the More column open");
		// Create World (clicking it in the parent column also closes More)
		String folder = ctx.computeOnClient(mc -> ui(mc).getTargetFolder());
		Path dir = ctx.computeOnClient(mc -> mc.getLevelSource().getBaseDir().resolve(folder));
		click(ctx, m, 0, 6);
		ctx.waitFor(mc -> mc.level != null && mc.gui.screen() == null, 2400);
		GameType mode = ctx.computeOnClient(mc -> mc.gameMode.getPlayerMode());
		String levelName = ctx.computeOnClient(mc -> mc.getSingleplayerServer().getWorldData().getLevelName());
		ClickQa.check(mode == GameType.CREATIVE && levelName.equals("Mouse Test"),
				"create world: Create made the world with the chosen settings (" + mode + ", '" + levelName + "')");
		net.minecraft.server.MinecraftServer server = ctx.computeOnClient(mc -> mc.getSingleplayerServer());
		new TestSingleplayerContextImpl(ctx, new TestWorldSaveImpl(ctx, dir), server).close();
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen && mc.level == null, 600);
	}
}
