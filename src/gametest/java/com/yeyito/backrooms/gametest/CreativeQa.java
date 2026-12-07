package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.item.BackroomsItems;
import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

/**
 * Creative inventory in the panel style: shots of a vanilla tab, a Backrooms tab, search and the survival-inventory
 * tab, and real mouse input (tab clicks, Fabric's page arrow, picking an item into the hotbar, scrolling).
 */
final class CreativeQa {
	private CreativeQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode creative @a");
		ctx.waitTicks(5);
		int hb = ctx.computeOnClient(mc -> {
			for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).isEmpty()) return i;
			return 8;
		});
		world.getServer().runCommand("item replace entity @a hotbar." + hb + " with air");
		ctx.waitTicks(3);
		ctx.setScreen(() -> null);
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitTicks(5);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreativeModeInventoryScreen), "creative: E opens the creative inventory");
		try {
			steps(ctx, world, hb);
		} catch (Throwable t) {
			ClickQa.check(false, "creative threw " + t);
		}
		ctx.setScreen(() -> null);
		world.getServer().runCommand("item replace entity @a hotbar." + hb + " with air");
		world.getServer().runCommand("gamemode survival @a");
		ctx.waitTicks(5);
	}

	private static void steps(ClientGameTestContext ctx, TestSingleplayerContext world, int hb) {
		ctx.runOnClient(mc -> screen(mc).switchToPage(0));
		ctx.waitTicks(2);

		// a vanilla tab, clicked
		CreativeModeTab building = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.BUILDING_BLOCKS);
		click(ctx, tabCentre(ctx, building));
		ClickQa.check(selected(ctx) == building, "creative: clicking the Building Blocks tab selects it");
		Qa.shot(ctx, "creative-1-vanilla-tab");
		moveTo(ctx, slotCentre(ctx, 20));
		ctx.getInput().scroll(-3);
		ctx.waitTicks(3);
		float offs = ctx.computeOnClient(mc -> floatField(screen(mc), "scrollOffs"));
		ClickQa.check(offs > 0, "creative: the wheel scrolls the item grid (scrollOffs " + offs + ")");

		// Fabric's page arrow, then the mod's tab
		int[] next = ctx.computeOnClient(mc -> {
			var s = screen(mc);
			return new int[]{Qa.field(s, "leftPos") + 181 + 5, Qa.field(s, "topPos") + 4 + 6};
		});
		click(ctx, next);
		ClickQa.check(ctx.computeOnClient(mc -> screen(mc).getCurrentPage()) == 1, "creative: the next-page arrow goes to page 2");
		click(ctx, tabCentre(ctx, BackroomsItems.TAB));
		ClickQa.check(selected(ctx) == BackroomsItems.TAB, "creative: clicking the Backrooms: General tab selects it");

		// pick an item from the grid into the hotbar
		ItemStack first = ctx.computeOnClient(mc -> screen(mc).getMenu().slots.get(0).getItem().copy());
		click(ctx, slotCentre(ctx, 0));
		ClickQa.check(ctx.computeOnClient(mc -> ItemStack.isSameItem(screen(mc).getMenu().getCarried(), first)),
				"creative: clicking a grid item picks it up (" + first + ")");
		click(ctx, slotCentre(ctx, 45 + hb));
		ClickQa.check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(hb).is(first.getItem())
				&& screen(mc).getMenu().getCarried().isEmpty()), "creative: clicking hotbar slot " + hb + " puts it there");
		ctx.waitTicks(5);
		ClickQa.check(world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).getInventory().getItem(hb).is(first.getItem())),
				"creative: the server has the picked item in hotbar slot " + hb);
		moveTo(ctx, slotCentre(ctx, 3));
		Qa.shot(ctx, "creative-2-backrooms-tab");

		// search, typed into
		CreativeModeTab search = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.SEARCH);
		click(ctx, tabCentre(ctx, search));
		ClickQa.check(selected(ctx) == search, "creative: clicking the search tab selects it");
		ctx.getInput().typeChars("lamp");
		ctx.waitTicks(5);
		int found = ctx.computeOnClient(mc -> (int) screen(mc).getMenu().items.stream().filter(s -> !s.isEmpty()).count());
		ClickQa.check(found > 0, "creative: searching \"lamp\" finds items (" + found + ")");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "creative-3-search");

		// the survival inventory tab
		CreativeModeTab inv = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.INVENTORY);
		click(ctx, tabCentre(ctx, inv));
		ClickQa.check(ctx.computeOnClient(mc -> screen(mc).isInventoryOpen()), "creative: clicking the inventory tab opens it");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "creative-4-inventory-tab");
	}

	private static CreativeModeInventoryScreen screen(Minecraft mc) {
		return (CreativeModeInventoryScreen) mc.gui.screen();
	}

	private static CreativeModeTab selected(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> screen(mc).getSelectedTab());
	}

	/** Middle of a tab's box (vanilla's tab x; the box is 23 tall, flush with the panel's top or bottom). */
	private static int[] tabCentre(ClientGameTestContext ctx, CreativeModeTab tab) {
		return ctx.computeOnClient(mc -> {
			var s = screen(mc);
			int x = 27 * tab.column();
			if (tab.isAlignedRight()) x = 195 - 27 * (7 - tab.column()) + 1;
			int left = Qa.field(s, "leftPos"), top = Qa.field(s, "topPos");
			int y = tab.row() == CreativeModeTab.Row.TOP ? top - 11 : top + 136 + 11;
			return new int[]{left + x + 13, y};
		});
	}

	private static int[] slotCentre(ClientGameTestContext ctx, int index) {
		return ctx.computeOnClient(mc -> {
			var s = screen(mc);
			var slot = s.getMenu().slots.get(index);
			return new int[]{Qa.field(s, "leftPos") + slot.x + 8, Qa.field(s, "topPos") + slot.y + 8};
		});
	}

	private static void moveTo(ClientGameTestContext ctx, int[] p) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(p[0] * s, p[1] * s);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, int[] p) {
		moveTo(ctx, p);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static float floatField(Object o, String name) {
		try {
			Field f = CreativeModeInventoryScreen.class.getDeclaredField(name);
			f.setAccessible(true);
			return f.getFloat(o);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}
}
