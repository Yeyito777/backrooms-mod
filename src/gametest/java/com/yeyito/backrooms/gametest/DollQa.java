package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.inventory.DollLayout;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsComponents;
import com.yeyito.backrooms.item.LootRarity;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.storage.TagValueOutput;

/** Paper-doll inventory: the mockup's contents in all four tabs, a large GUI scale, pickups into the extra columns, saving. */
final class DollQa {
	private DollQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(server -> fillLikeMockup(player(server)));
		ctx.waitTicks(5);
		eKey(ctx);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		Qa.hoverInventorySlot(ctx, PlayerStorage.gridSlot(1, 6));
		Qa.shot(ctx, "doll-1-inventory");
		ctx.getInput().setCursorPos(1500, 1000);
		for (PaperDollScreen.Tab tab : List.of(PaperDollScreen.Tab.HEALTH, PaperDollScreen.Tab.LEVEL, PaperDollScreen.Tab.CODEX)) {
			ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(tab));
			Qa.shot(ctx, "doll-" + (tab.ordinal() + 1) + "-" + tab.name().toLowerCase());
		}
		ctx.setScreen(() -> null);

		// Low light: in a Level 0 patch with the lights out the doll switches to the dark palette.
		Level0Qa.toDark(ctx, world, true);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		if (!ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).lowLight())) throw new AssertionError("an unlit patch did not read as low light");
		Qa.hoverInventorySlot(ctx, PlayerStorage.gridSlot(1, 6));
		Qa.shot(ctx, "doll-low-1-inventory");
		ctx.getInput().setCursorPos(1500, 1000);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.HEALTH));
		Qa.shot(ctx, "doll-low-2-health");
		ctx.setScreen(() -> null);
		Level0Qa.toDark(ctx, world, false);

		// GUI scale 4 on 1080p is 480 x 270, smaller than the layout: the screen steps down to 3 while open.
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		Qa.shot(ctx, "doll-5-guiscale4");
		ctx.setScreen(() -> null);
		int restored = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		if (restored != 4) throw new AssertionError("GUI scale not restored after closing the doll: " + restored);
		smallWindow(ctx);
		Qa.mockupWindow(ctx);

		// With vanilla's 36 slots full, pickups go to the extra columns, and they are saved.
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Inventory inv = p.getInventory();
			inv.clearContent();
			for (int i = 0; i < 36; i++) inv.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
			if (!inv.add(new ItemStack(Items.DIAMOND, 5))) throw new AssertionError("pickup refused with extra columns empty");
			if (!inv.getItem(PlayerStorage.EXTRA_START).is(Items.DIAMOND)) throw new AssertionError("diamond not in first extra slot");
			TagValueOutput out = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
			p.saveWithoutId(out);
			CompoundTag tag = out.buildResult();
			if (!tag.contains("BackroomsInventory")) throw new AssertionError("extra slots not saved: " + tag.keySet());
			inv.clearContent();
		});
	}

	/** Even at scale 1 the last inventory column and the tabs used to fall outside a small window. */
	private static void smallWindow(ClientGameTestContext ctx) {
		ctx.getInput().resizeWindow(320, 240);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(2);
		double[] slot = ctx.computeOnClient(mc -> {
			PaperDollScreen s = (PaperDollScreen) mc.gui.screen();
			int x = Qa.field(s, "leftPos") + DollLayout.GRID_X + 12 * 18 + 8;
			int y = Qa.field(s, "topPos") + DollLayout.GRID_Y + 2 * 18 + 8;
			return new double[]{320.0 * x / s.width, 240.0 * y / s.height, 320.0 * (x - 18) / s.width};
		});
		boolean visible = slot[0] < 320 && slot[1] < 240;
		ClickQa.check(visible, "doll: last slot column visible at 320x240");
		if (visible) {
			ctx.getInput().setCursorPos(slot[0], slot[1]);
			Qa.shot(ctx, "doll-6-small");
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTick();
			ClickQa.check(ctx.computeOnClient(mc -> mc.player.inventoryMenu.getCarried().is(Items.STICK)), "doll: click picks up the last column's sticks");
			ctx.getInput().setCursorPos(slot[2], slot[1]);
			ctx.waitTick();
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
			ClickQa.check(ctx.computeOnClient(mc -> mc.player.inventoryMenu.getCarried().isEmpty()
					&& mc.player.getInventory().getItem(PlayerStorage.gridSlot(2, 11)).getCount() == 5), "doll: put the sticks in the next slot");
		}
		ctx.getInput().resizeWindow(1920, 1080);
		ctx.waitTicks(2);
		ctx.setScreen(() -> null);
	}

	/**
	 * E opens the doll on the key press itself (InventoryKey), with no client tick in between, also while walking; a
	 * hotbar key pressed in the same tick makes E wait for it, and the tick takes both in vanilla's order.
	 */
	private static void eKey(ClientGameTestContext ctx) {
		ctx.setScreen(() -> null);
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.getInput().holdKey(o -> o.keyInventory);
		boolean now = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen);
		ctx.getInput().releaseKey(o -> o.keyInventory);
		ctx.getInput().releaseKey(o -> o.keyUp);
		ClickQa.check(now, "doll: E (walking) opens the inventory on the key press, before the next tick");
		ctx.setScreen(() -> null);
		int selected = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.getInput().holdKey(o -> o.keyHotbarSlots[2]);
		ctx.getInput().holdKey(o -> o.keyInventory);
		boolean waited = ctx.computeOnClient(mc -> mc.gui.screen() == null);
		ctx.getInput().releaseKey(o -> o.keyInventory);
		ctx.getInput().releaseKey(o -> o.keyHotbarSlots[2]);
		ctx.waitTick();
		boolean both = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen && mc.player.getInventory().getSelectedSlot() == 2);
		ClickQa.check(waited && both, "doll: 3 then E in one tick: slot 3 is picked, then the inventory opens (waited " + waited + ", both " + both + ")");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(selected));
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static ItemStack named(Item item, int count, String name, LootRarity rarity, String... lore) {
		ItemStack s = new ItemStack(item, count);
		s.set(DataComponents.ITEM_NAME, Component.literal(name));
		s.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lore)
				.map(l -> (Component) Component.literal(l).withStyle(ChatFormatting.GRAY)).toList()));
		if (rarity != LootRarity.COMMON) s.set(BackroomsComponents.RARITY, rarity);
		return s;
	}

	/** design/tools/pdoll.py INV13 + HOT. */
	private static void fillLikeMockup(ServerPlayer p) {
		Inventory inv = p.getInventory();
		inv.clearContent();
		ItemStack scrap = named(Items.PAPER, 23, "Wallpaper Scrap", LootRarity.COMMON, "Damp. Smells like old carpet.");
		ItemStack almond = named(Items.POTION, 2, "Almond Water", LootRarity.UNCOMMON, "Restores 4 Sanity");
		Map<Integer, ItemStack> grid = new java.util.HashMap<>();
		grid.put(0, scrap);
		grid.put(1, new ItemStack(Items.STICK, 8));
		grid.put(2, new ItemStack(Items.FLINT, 4));
		grid.put(3, new ItemStack(Items.LEATHER, 5));
		grid.put(4, new ItemStack(Items.IRON_INGOT, 7));
		grid.put(5, new ItemStack(Items.GLASS_BOTTLE, 6));
		grid.put(6, named(Items.COMPASS, 1, "Noclip Compass", LootRarity.EPIC, "Points toward the nearest", "weak spot in reality"));
		grid.put(7, new ItemStack(Items.MAP));
		grid.put(9, new ItemStack(Items.IRON_INGOT, 2));
		grid.put(10, new ItemStack(Items.BREAD, 14));
		grid.put(12, almond);
		grid.put(13, new ItemStack(Items.GLASS_BOTTLE, 2));
		grid.put(15, named(Items.CLOCK, 1, "Stopped Clock", LootRarity.LEGENDARY, "It is always 3:33 here."));
		grid.put(17, named(Items.OMINOUS_TRIAL_KEY, 1, "Key to the Exit", LootRarity.MYTHICAL, "It fits a door you", "have not found yet."));
		grid.put(19, new ItemStack(Items.STICK, 3));
		grid.put(20, scrap.copyWithCount(9));
		grid.put(22, new ItemStack(Items.LEATHER, 1));
		grid.put(24, new ItemStack(Items.MAP));
		for (var e : grid.entrySet()) inv.setItem(PlayerStorage.gridSlot(e.getKey() / 9, e.getKey() % 9), e.getValue().copy());
		inv.setItem(PlayerStorage.gridSlot(0, 10), new ItemStack(Items.BREAD, 3));
		inv.setItem(PlayerStorage.gridSlot(1, 11), new ItemStack(Items.FLINT, 2));
		inv.setItem(PlayerStorage.gridSlot(2, 9), new ItemStack(Items.GLASS_BOTTLE, 1));
		inv.setItem(PlayerStorage.gridSlot(2, 12), new ItemStack(Items.STICK, 5));
		inv.setItem(0, new ItemStack(Items.IRON_SWORD));
		inv.setItem(1, new ItemStack(Items.BREAD, 6));
		inv.setItem(2, almond.copyWithCount(3));
		inv.setItem(4, named(Items.TRIAL_KEY, 1, "Level 1 Keycard", LootRarity.RARE, "Opens: Maintenance doors"));
		inv.setItem(6, new ItemStack(Items.BRUSH));
		inv.setItem(7, new ItemStack(Items.FLINT, 1));
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		bundle.set(BackroomsComponents.RARITY, LootRarity.RARE);
		inv.setItem(PlayerStorage.BACKPACK, bundle);
	}
}
