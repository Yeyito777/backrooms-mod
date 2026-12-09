package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsItems;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/** The registered general items: sprites in the grid, flashlight and backpack shift-click into their gear slots. */
final class ItemsQa {
	private ItemsQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(server -> {
			var inv = server.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = 9; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
			// the flashlight and backpack first (they go to the gear slots below), then the rest while slots last: the grid,
			// the extra rows, hotbar slots 3-8 (past 8 they would overwrite the grid); the creative tab check covers every item
			var all = new java.util.ArrayList<net.minecraft.world.item.Item>(java.util.List.of(BackroomsItems.FLASHLIGHT, BackroomsItems.BACKPACK));
			for (var item : BackroomsItems.ALL) if (!all.contains(item)) all.add(item);
			for (int i = 0; i < 27; i++) inv.setItem(9 + i, new ItemStack(all.get(i)));
			for (int i = 27; i < 39; i++) inv.setItem(PlayerStorage.EXTRA_START + i - 27, new ItemStack(all.get(i)));
			for (int i = 39; i < all.size() && 3 + i - 39 < 9; i++) inv.setItem(3 + i - 39, new ItemStack(all.get(i)));
			inv.setItem(PlayerStorage.LIGHT, ItemStack.EMPTY);
			inv.setItem(PlayerStorage.BACKPACK, ItemStack.EMPTY);
		});
		ctx.waitTicks(3);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		Qa.hoverInventorySlot(ctx, 9);
		Qa.shot(ctx, "items-1-grid");
		for (var item : new net.minecraft.world.item.Item[]{BackroomsItems.FLASHLIGHT, BackroomsItems.BACKPACK}) {
			ctx.runOnClient(mc -> {
				var menu = mc.player.inventoryMenu;
				for (var s : menu.slots) {
					if (s.getItem().is(item) && s.index < PlayerStorage.MENU_GEAR_START) {
						mc.gameMode.handleContainerInput(menu.containerId, s.index, 0, ContainerInput.QUICK_MOVE, mc.player);
						return;
					}
				}
			});
			ctx.waitTicks(3);
		}
		String gear = world.getServer().computeOnServer(server -> {
			var inv = server.getPlayerList().getPlayers().get(0).getInventory();
			if (inv.getItem(PlayerStorage.LIGHT).is(BackroomsItems.FLASHLIGHT) && inv.getItem(PlayerStorage.BACKPACK).is(BackroomsItems.BACKPACK)) return null;
			StringBuilder where = new StringBuilder();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				if (inv.getItem(i).is(BackroomsItems.FLASHLIGHT) || inv.getItem(i).is(BackroomsItems.BACKPACK)) where.append(i).append('=').append(inv.getItem(i)).append(' ');
			}
			return where + "light=" + inv.getItem(PlayerStorage.LIGHT) + " backpack=" + inv.getItem(PlayerStorage.BACKPACK)
					+ " inTag=" + new ItemStack(BackroomsItems.FLASHLIGHT).is(com.yeyito.backrooms.inventory.Gear.LIGHT);
		});
		if (gear != null) throw new AssertionError("flashlight/backpack did not go into the gear slots: " + gear);
		Qa.shot(ctx, "items-2-geared");
		ctx.setScreen(() -> null);

		// the mod's own creative tab lists every general item
		world.getServer().runCommand("gamemode creative @a");
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> {
			try {
				java.lang.reflect.Field f = net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
				f.setAccessible(true);
				f.set(null, BackroomsItems.TAB);
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		});
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(Qa.mc().player,
				Qa.mc().player.connection.enabledFeatures(), false));
		ctx.waitTicks(5);
		int shown = ctx.computeOnClient(mc -> {
			var screen = (net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) mc.gui.screen();
			return (int) screen.getMenu().items.stream().filter(st -> !st.isEmpty()).count();
		});
		if (shown != BackroomsItems.ALL.size()) throw new AssertionError("Backrooms creative tab shows " + shown + " items");
		Qa.shot(ctx, "items-3-creative-tab");
		ctx.setScreen(() -> null);
		world.getServer().runCommand("gamemode survival @a");
		ctx.waitTicks(5);
	}
}
