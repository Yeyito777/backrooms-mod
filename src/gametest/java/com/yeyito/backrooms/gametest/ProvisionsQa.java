package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.item.ItemDescriptions;
import com.yeyito.backrooms.client.item.ProvisionTooltips;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Provisions;
import com.yeyito.backrooms.world.Level0;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Item descriptions (every mod item and block has one, under the name and rarity line), food and drink tooltips (lines asserted, shots hovered), the thermos refilled from bottles in the inventory both
 * ways round, and held tools in first person next to vanilla's (BACKROOMS_QA=provisions).
 */
final class ProvisionsQa {
	private ProvisionsQa() {}

	private static final Item[] FOOD = {BackroomsItems.BOTTLED_WATER, BackroomsItems.ALMOND_WATER, BackroomsItems.DIRTY_WATER,
			BackroomsItems.ENERGY_DRINK, BackroomsItems.CANNED_FOOD, BackroomsItems.ENERGY_BAR, BackroomsItems.MOTH_JELLY, BackroomsItems.THERMOS};

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		int[] spawn = Level0.spawnColumn(world.getServer().computeOnServer(s -> s.overworld().getSeed()));
		world.getServer().runCommand("gamemode survival @a");
		descriptions(ctx, world);
		tooltips(ctx, world);
		thermos(ctx, world);
		held(ctx, world, spawn);
	}

	private static final Item[] DESCRIBED = {BackroomsItems.BANDAGE, BackroomsItems.SEDATIVES, BackroomsItems.CROWBAR,
			BackroomsItems.ALMOND_WATER, BackroomsItems.EXIT_KEY, com.yeyito.backrooms.block.level0.Level0Storage.WOODEN_CRATE.asItem()};

	private static void descriptions(ClientGameTestContext ctx, TestSingleplayerContext world) {
		StringBuilder bad = new StringBuilder();
		java.util.List<Item> all = new java.util.ArrayList<>(BackroomsItems.ALL);
		all.addAll(com.yeyito.backrooms.block.BackroomsBlocks.ITEMS);
		for (Item item : all) {
			if (item instanceof net.minecraft.world.item.SpawnEggItem) continue;   // creative-only, like vanilla's
			var d = ItemDescriptions.description(new ItemStack(item));
			if (d == null) bad.append(item).append(' ');
		}
		for (Item item : DESCRIBED) {
			ItemStack stack = new ItemStack(item);
			var lines = ctx.computeOnClient(mc -> net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, stack).stream().map(c -> c.getString()).toList());
			System.out.println("[ProvisionsQa] tooltip " + item + ": " + lines);
			int at = com.yeyito.backrooms.item.LootRarity.of(stack) == com.yeyito.backrooms.item.LootRarity.COMMON ? 1 : 2;
			if (lines.size() <= at || !lines.get(at).equals(ItemDescriptions.description(stack).getString())) bad.append("order:").append(item).append(' ');
		}
		if (bad.length() > 0) throw new AssertionError("item descriptions missing or misplaced: " + bad);
		world.getServer().runOnServer(s -> {
			var inv = s.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = 0; i < DESCRIBED.length; i++) inv.setItem(9 + i, new ItemStack(DESCRIBED[i]));
		});
		ctx.waitTicks(3);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		for (int i = 0; i < DESCRIBED.length; i++) {
			Qa.hoverInventorySlot(ctx, 9 + i);
			Qa.shot(ctx, "provisions-desc-" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(DESCRIBED[i]).getPath());
		}
		ctx.setScreen(() -> null);
		world.getServer().runOnServer(s -> {
			var inv = s.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = 9; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
		});
		ctx.waitTicks(3);
	}

	private static void tooltips(ClientGameTestContext ctx, TestSingleplayerContext world) {
		StringBuilder bad = new StringBuilder();
		for (Item item : FOOD) {
			var lines = ProvisionTooltips.lines(new ItemStack(item));
			System.out.println("[ProvisionsQa] " + item + ": " + lines.stream().map(c -> c.getString()).toList());
			if (lines.isEmpty()) bad.append(item).append(' ');
		}
		if (!ProvisionTooltips.lines(new ItemStack(BackroomsItems.BANDAGE)).isEmpty()) bad.append("bandage has food lines ");
		if (bad.length() > 0) throw new AssertionError("tooltip lines wrong: " + bad);
		world.getServer().runOnServer(s -> {
			var inv = s.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = 0; i < FOOD.length; i++) inv.setItem(9 + i, new ItemStack(FOOD[i]));
		});
		ctx.waitTicks(3);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		for (int i : new int[] {0, 1, 2, 3, 4, 7}) {
			Qa.hoverInventorySlot(ctx, 9 + i);
			Qa.shot(ctx, "provisions-tooltip-" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(FOOD[i]).getPath());
		}
		ctx.setScreen(() -> null);
	}

	/** Water onto an empty thermos (cursor -> slot), then the thermos onto water (cursor -> slot). */
	private static void thermos(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(s -> {
			var inv = s.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = 9; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
			ItemStack empty = new ItemStack(BackroomsItems.THERMOS);
			empty.setDamageValue(empty.getMaxDamage());
			inv.setItem(9, empty);
			inv.setItem(10, new ItemStack(BackroomsItems.BOTTLED_WATER, 1));
			inv.setItem(11, new ItemStack(BackroomsItems.ALMOND_WATER, 3));
		});
		ctx.waitTicks(3);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		click(ctx, 10);   // pick up the bottled water
		click(ctx, 9);    // onto the thermos
		ctx.waitTicks(3);
		Qa.hoverInventorySlot(ctx, 9);
		Qa.shot(ctx, "provisions-thermos-1-poured");
		String first = world.getServer().computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().get(0);
			ItemStack t = p.getInventory().getItem(9);
			ItemStack cursor = p.containerMenu.getCarried();
			if (Provisions.ThermosItem.sips(t) != Provisions.SIPS_PER_BOTTLE) return "after one bottle the thermos has " + Provisions.ThermosItem.sips(t) + " sips";
			if (!cursor.is(BackroomsItems.EMPTY_BOTTLE)) return "cursor holds " + cursor + ", want the empty bottle";
			return null;
		});
		if (first != null) throw new AssertionError(first);
		click(ctx, 12);   // put the empty bottle down
		click(ctx, 9);    // pick up the thermos
		click(ctx, 11);   // onto the almond water stack
		ctx.waitTicks(3);
		String second = world.getServer().computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().get(0);
			var inv = p.getInventory();
			ItemStack t = p.containerMenu.getCarried();
			if (!t.is(BackroomsItems.THERMOS) || Provisions.ThermosItem.sips(t) != t.getMaxDamage()) return "thermos on cursor " + t + " not full";
			if (inv.getItem(11).getCount() != 2) return "almond water left " + inv.getItem(11);
			if (inv.countItem(BackroomsItems.EMPTY_BOTTLE) != 2) return "empty bottles " + inv.countItem(BackroomsItems.EMPTY_BOTTLE) + ", want 2";
			return null;
		});
		if (second != null) throw new AssertionError(second);
		click(ctx, 9);
		ctx.setScreen(() -> null);
		System.out.println("[ProvisionsQa] thermos refilled both ways");
	}

	private static void click(ClientGameTestContext ctx, int invIndex) {
		ctx.runOnClient(mc -> {
			var menu = mc.player.inventoryMenu;
			for (var slot : menu.slots) {
				if (slot.container == mc.player.getInventory() && slot.getContainerSlot() == invIndex) {
					mc.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.PICKUP, mc.player);
					return;
				}
			}
			throw new IllegalStateException("no slot " + invIndex);
		});
		ctx.waitTicks(2);
	}

	/** First-person views of the held tools, vanilla's beside them, in a lit spot (HUD on: hiding it hides the hand). */
	private static void held(ClientGameTestContext ctx, TestSingleplayerContext world, int[] spawn) {
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 20);
		Item[] items = {BackroomsItems.CROWBAR, Items.IRON_SWORD, Items.IRON_PICKAXE, BackroomsItems.BOX_CUTTER, BackroomsItems.FLASHLIGHT};
		for (Item item : items) {
			world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
			ctx.waitTicks(30);
			Qa.shot(ctx, "provisions-held-" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath());
		}
	}
}
