package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.inventory.WorkbenchPanel;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Real mouse input on every custom screen: the cursor is moved and the button pressed through the window, so a click
 * goes the same way a player's does (MouseHandler, screen dispatch, our hit tests). Each check is logged as
 * "[click-qa] PASS/FAIL ..."; any failure fails the run at the end.
 */
final class ClickQa {
	private ClickQa() {}

	private static final List<String> FAILED = new ArrayList<>();

	static void check(boolean ok, String what) {
		System.out.println("[click-qa] " + (ok ? "PASS " : "FAIL ") + what);
		if (!ok) FAILED.add(what);
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			check(false, name + " threw " + t);
		}
	}

	static int failures() {
		return FAILED.size();
	}

	static List<String> failed() {
		return List.copyOf(FAILED);
	}

	static void finish() {
		if (!FAILED.isEmpty()) throw new AssertionError("mouse checks failed: " + FAILED);
	}

	// ---------- input ----------
	private static void moveTo(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, double gx, double gy, int button) {
		moveTo(ctx, gx, gy);
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(3);
	}

	private static void click(ClientGameTestContext ctx, int[] p) {
		click(ctx, p[0], p[1], InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void drag(ClientGameTestContext ctx, double gx0, double gy, double gx1) {
		moveTo(ctx, gx0, gy);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		for (int k = 1; k <= 6; k++) {
			ctx.getInput().setCursorPos((gx0 + (gx1 - gx0) * k / 6) * s, gy * s);
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static int[] centre(int[] box) {
		return new int[]{box[0] + box[2] / 2, box[1] + box[3] / 2};
	}

	// ---------- column menus ----------
	private static int[] item(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		return ctx.computeOnClient(mc -> centre(menu.apply(mc).itemBox(mc.font, c, i)));
	}

	private static <T> T on(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, Function<ColumnMenu, T> f) {
		return ctx.computeOnClient(mc -> f.apply(menu.apply(mc)));
	}

	private static String label(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		return on(ctx, menu, m -> m.label(c, i));
	}

	private static String key(String k) {
		return Component.translatable(k).getString();
	}

	private static Function<Minecraft, ColumnMenu> titleMenu() {
		return mc -> ((BackroomsTitleScreen) mc.gui.screen()).menu();
	}

	private static Function<Minecraft, ColumnMenu> pauseMenu() {
		return mc -> ((BackroomsPauseScreen) mc.gui.screen()).menu();
	}

	/** Clicks the slider of option row i in column c at fraction t of its track; returns nothing, callers read the option. */
	private static void slider(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i, double t) {
		int[] tr = on(ctx, menu, m -> m.sliderTrack(c, i));
		click(ctx, tr[0] + (tr[1] - tr[0]) * t, tr[2], InputConstants.MOUSE_BUTTON_LEFT);
	}

	// ---------- title screen ----------
	static void title(ClientGameTestContext ctx) {
		section("title", () -> {
			Function<Minecraft, ColumnMenu> m = titleMenu();
			ctx.setScreen(BackroomsTitleScreen::new);
			ctx.waitTicks(3);

			moveTo(ctx, item(ctx, m, 0, 1)[0], item(ctx, m, 0, 1)[1]);
			check(on(ctx, m, ColumnMenu::hover) == 1, "title: hovering Multiplayer moves the highlight to it");
			moveTo(ctx, item(ctx, m, 0, 2)[0], item(ctx, m, 0, 2)[1]);
			check(on(ctx, m, ColumnMenu::hover) == 2, "title: hovering Options moves the highlight to it");

			click(ctx, item(ctx, m, 0, 0));
			check(on(ctx, m, ColumnMenu::depth) == 2 && label(ctx, m, 1, on(ctx, m, x -> x.size(1)) - 1).equals(key("gui.back")),
					"title: clicking Singleplayer opens the worlds column");
			int back = on(ctx, m, x -> x.size(1)) - 1;
			click(ctx, item(ctx, m, 1, back));
			check(on(ctx, m, ColumnMenu::depth) == 1, "title: clicking Back in the worlds column closes it");

			click(ctx, item(ctx, m, 0, 0));
			click(ctx, item(ctx, m, 0, 2));
			check(on(ctx, m, ColumnMenu::depth) == 2 && label(ctx, m, 1, 0).equals(key("menu.backrooms.video")),
					"title: clicking Options in the parent column switches to the options column");

			click(ctx, item(ctx, m, 1, 0));
			check(on(ctx, m, ColumnMenu::depth) == 3, "title: clicking Video opens the video options");

			boolean bob = ctx.computeOnClient(mc -> mc.options.bobView().get());
			click(ctx, item(ctx, m, 2, 5));
			check(ctx.computeOnClient(mc -> mc.options.bobView().get()) != bob, "title: clicking View Bobbing toggles it");
			click(ctx, item(ctx, m, 2, 5));
			check(ctx.computeOnClient(mc -> mc.options.bobView().get()) == bob, "title: clicking View Bobbing again toggles it back");

			int fov0 = ctx.computeOnClient(mc -> mc.options.fov().get());
			slider(ctx, m, 2, 3, 0.25);
			int fovA = ctx.computeOnClient(mc -> mc.options.fov().get());
			check(Math.abs(fovA - 50) <= 2, "title: clicking the FOV slider at 25% sets FOV ~50 (got " + fovA + ")");
			int[] tr = on(ctx, m, x -> x.sliderTrack(2, 3));
			drag(ctx, tr[0] + (tr[1] - tr[0]) * 0.25, tr[2], tr[0] + (tr[1] - tr[0]) * 0.75);
			int fovB = ctx.computeOnClient(mc -> mc.options.fov().get());
			check(Math.abs(fovB - 90) <= 2, "title: dragging the FOV slider to 75% sets FOV ~90 (got " + fovB + ")");
			ctx.runOnClient(mc -> mc.options.fov().set(fov0));

			int catBack = on(ctx, m, x -> x.size(1)) - 1;
			click(ctx, item(ctx, m, 1, catBack));
			check(on(ctx, m, ColumnMenu::depth) == 1, "title: clicking Back in the options column (video open) closes both");

			click(ctx, item(ctx, m, 0, 1));
			check(on(ctx, m, ColumnMenu::depth) == 2, "title: clicking Multiplayer opens the servers column");
			int add = on(ctx, m, x -> x.size(1)) - 3;
			check(label(ctx, m, 1, add).equals(key("menu.backrooms.add_server")), "title: servers column ends Add Server / Direct Connect / Back");
			click(ctx, item(ctx, m, 1, add));
			check(on(ctx, m, ColumnMenu::depth) == 3 && on(ctx, m, ColumnMenu::isEditing), "title: clicking Add Server opens its text rows");

			ctx.setScreen(BackroomsTitleScreen::new);
			ctx.waitTicks(3);
			int[] credits = ctx.computeOnClient(mc -> {
				var s = mc.gui.screen();
				int w = mc.font.width(Component.translatable("title.credits"));
				return new int[]{s.width - 8 - w / 2, s.height - 6};
			});
			click(ctx, credits);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreditsAndAttributionScreen), "title: clicking the credits line opens Credits");
			ctx.setScreen(BackroomsTitleScreen::new);
			ctx.waitTicks(2);
		});
	}

	// ---------- in a world ----------
	static void world(ClientGameTestContext ctx, TestSingleplayerContext world) {
		pause(ctx);
		doll(ctx, world);
		chest(ctx, world);
		workbench(ctx, world);
	}

	private static void pause(ClientGameTestContext ctx) {
		section("pause", () -> {
			Function<Minecraft, ColumnMenu> m = pauseMenu();
			ctx.setScreen(() -> new PauseScreen(true));
			ctx.waitTicks(5);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsPauseScreen), "pause: Escape menu is the Backrooms one");
			click(ctx, item(ctx, m, 0, 1));
			check(on(ctx, m, ColumnMenu::depth) == 2, "pause: clicking Options opens the options column");
			click(ctx, item(ctx, m, 1, 1));
			check(on(ctx, m, ColumnMenu::depth) == 3, "pause: clicking Sound opens the volume sliders");
			double vol0 = ctx.computeOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).get());
			slider(ctx, m, 2, 0, 0.5);
			double vol = ctx.computeOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).get());
			check(Math.abs(vol - 0.5) < 0.03, "pause: clicking the Master Volume slider at 50% sets it ~50% (got " + vol + ")");
			ctx.runOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(vol0));
			click(ctx, item(ctx, m, 0, 0));
			check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "pause: clicking Back to Game closes the menu");
		});
	}

	private static void doll(ClientGameTestContext ctx, TestSingleplayerContext world) {
		section("doll", () -> {
			world.getServer().runOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				p.getInventory().clearContent();
				p.getInventory().setItem(9, new ItemStack(Items.STICK, 7));
			});
			ctx.waitTicks(3);
			ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
			ctx.waitTicks(3);
			Function<Minecraft, PaperDollScreen> s = mc -> (PaperDollScreen) mc.gui.screen();
			for (PaperDollScreen.Tab t : new PaperDollScreen.Tab[]{PaperDollScreen.Tab.HEALTH, PaperDollScreen.Tab.LEVEL, PaperDollScreen.Tab.CODEX}) {
				click(ctx, ctx.computeOnClient(mc -> s.apply(mc).tabCenter(t)));
				check(ctx.computeOnClient(mc -> s.apply(mc).tab()) == t, "doll: clicking the " + t + " tab opens it");
			}
			click(ctx, ctx.computeOnClient(mc -> s.apply(mc).codexCategoryCenter(2)));
			check(ctx.computeOnClient(mc -> s.apply(mc).codexCategory()) == 2, "doll: clicking a Codex category selects it");
			click(ctx, ctx.computeOnClient(mc -> s.apply(mc).tabCenter(PaperDollScreen.Tab.INVENTORY)));
			check(ctx.computeOnClient(mc -> s.apply(mc).tab()) == PaperDollScreen.Tab.INVENTORY, "doll: clicking the Inventory tab goes back");

			Qa.hoverInventorySlot(ctx, 9);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().is(Items.STICK)), "doll: clicking a stack picks it up");
			Qa.hoverInventorySlot(ctx, 20);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
			boolean moved = world.getServer().computeOnServer(server -> {
				var inv = server.getPlayerList().getPlayers().get(0).getInventory();
				return inv.getItem(20).is(Items.STICK) && inv.getItem(20).getCount() == 7 && inv.getItem(9).isEmpty();
			});
			check(moved && ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().isEmpty()), "doll: clicking an empty slot puts the stack down there");
			Qa.hoverInventorySlot(ctx, 20);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().getCount()) == 4, "doll: right-clicking a stack of 7 picks up 4");
			Qa.hoverInventorySlot(ctx, 20);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);
		});
	}

	private static void chest(ClientGameTestContext ctx, TestSingleplayerContext world) {
		section("chest", () -> {
			world.getServer().runOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				p.getInventory().clearContent();
				BlockPos pos = p.blockPosition().relative(p.getDirection().getOpposite(), 2);
				p.level().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
				ChestBlockEntity chest = (ChestBlockEntity) p.level().getBlockEntity(pos);
				chest.setItem(0, new ItemStack(Items.CANDLE, 3));
				p.openMenu(chest);
			});
			ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen s && mc.player.containerMenu != mc.player.inventoryMenu, 100);
			ctx.waitTicks(3);
			Qa.hoverMenuSlot(ctx, 0);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().is(Items.CANDLE)), "chest: clicking a chest slot picks the stack up");
			Qa.hoverInventorySlot(ctx, 9);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
			check(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getInventory().getItem(9).is(Items.CANDLE)),
					"chest: clicking an inventory slot puts it there");
			ctx.runOnClient(mc -> mc.player.closeContainer());
			ctx.waitTicks(2);
		});
	}

	private static void workbench(ClientGameTestContext ctx, TestSingleplayerContext world) {
		section("workbench", () -> {
			WorkbenchPanel.levelOverride = 2;
			world.getServer().runOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				p.getInventory().clearContent();
				BlockPos pos = p.blockPosition().relative(p.getDirection().getCounterClockWise(), 2);
				p.level().setBlockAndUpdate(pos, Blocks.CRAFTING_TABLE.defaultBlockState());
				p.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(p.level(), pos));
			});
			ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.bench() != null, 100);
			ctx.waitTicks(3);
			Function<Minecraft, PaperDollScreen> s = mc -> (PaperDollScreen) mc.gui.screen();
			Function<Minecraft, WorkbenchPanel> b = mc -> s.apply(mc).bench();

			click(ctx, ctx.computeOnClient(mc -> s.apply(mc).toScreen(b.apply(mc).searchCenter())));
			check(ctx.computeOnClient(mc -> b.apply(mc).focused()), "workbench: clicking the search bar focuses it");
			ctx.getInput().typeChars("lan");
			ctx.waitTicks(2);
			check(ctx.computeOnClient(mc -> b.apply(mc).shown()).stream().anyMatch(n -> n.equals("Lantern")), "workbench: typing after the click searches");
			int[] search = ctx.computeOnClient(mc -> s.apply(mc).toScreen(b.apply(mc).searchCenter()));
			click(ctx, search[0], search[1], InputConstants.MOUSE_BUTTON_RIGHT);
			check(ctx.computeOnClient(mc -> b.apply(mc).shown()).contains("[General]"), "workbench: right-clicking the search bar clears it");

			click(ctx, ctx.computeOnClient(mc -> s.apply(mc).toScreen(b.apply(mc).recipeCenter("Bandage"))));
			check("Bandage".equals(ctx.computeOnClient(mc -> b.apply(mc).pinned())), "workbench: clicking a recipe pins it");
			check(!ctx.computeOnClient(mc -> b.apply(mc).focused()), "workbench: clicking the list unfocuses the search bar");
			click(ctx, ctx.computeOnClient(mc -> s.apply(mc).toScreen(b.apply(mc).recipeCenter("Bandage"))));
			check(ctx.computeOnClient(mc -> b.apply(mc).pinned()) == null, "workbench: clicking the pinned recipe again unpins it");

			world.getServer().runOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				for (int i = 1; i <= 9; i++) p.containerMenu.slots.get(i).set(i == 5 ? new ItemStack(Items.TORCH) : new ItemStack(Items.IRON_NUGGET));
				p.containerMenu.slotsChanged(p.containerMenu.slots.get(1).container);
				p.containerMenu.broadcastChanges();
			});
			ctx.waitTicks(5);
			click(ctx, ctx.computeOnClient(mc -> s.apply(mc).toScreen(b.apply(mc).craftCenter())));
			ctx.waitTicks(3);
			check(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getInventory().countItem(Items.LANTERN) == 1),
					"workbench: clicking Craft crafts the lantern");
			WorkbenchPanel.levelOverride = null;
			ctx.runOnClient(mc -> mc.player.closeContainer());
			ctx.waitTicks(2);
		});
	}

	/** Death screen, after the fade: Spectate by mouse. */
	static void spectate(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu) {
		section("death", () -> click(ctx, item(ctx, menu, 0, 0)));
	}
}
