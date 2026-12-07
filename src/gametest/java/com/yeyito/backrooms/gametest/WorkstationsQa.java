package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.inventory.StationPanel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Lane 6 "workstations": every workstation opens on the paper-doll screen with its controls in the Inventory tab's
 * free space. Items are moved with the real mouse (click, shift-click, number keys), names typed on the keyboard,
 * lists clicked and scrolled with the wheel, and each station's real result is checked on the server.
 */
final class WorkstationsQa {
	private WorkstationsQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "workstations: " + what);
	}

	private static boolean onServer(TestSingleplayerContext w, Predicate<MinecraftServer> p) {
		Boolean b = w.getServer().computeOnServer(server -> p.test(server));
		return b;
	}

	private static boolean onClient(ClientGameTestContext ctx, Predicate<Minecraft> p) {
		Boolean b = ctx.computeOnClient(mc -> p.test(mc));
		return b;
	}

	/** The integrated server can run seconds behind under load: poll a server-side condition for up to 5 s. */
	private static void checkUntil(ClientGameTestContext ctx, java.util.function.BooleanSupplier cond, String what) {
		boolean ok = false;
		for (int i = 0; i < 100 && !(ok = cond.getAsBoolean()); i++) ctx.waitTick();
		check(ok, what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		WORLD = world;
		List<ItemStack> saved = world.getServer().computeOnServer(server -> {
			Inventory inv = player(server).getInventory();
			List<ItemStack> out = new ArrayList<>();
			for (int i = 0; i < inv.getContainerSize(); i++) out.add(inv.getItem(i).copy());
			inv.clearContent();
			player(server).giveExperienceLevels(60);
			return out;
		});
		section("furnace", () -> furnace(ctx, world));
		section("blast furnace + smoker", () -> blastAndSmoker(ctx, world));
		section("brewing", () -> brewing(ctx, world));
		section("enchanting", () -> enchanting(ctx, world));
		section("anvil", () -> anvil(ctx, world));
		section("grindstone", () -> grindstone(ctx, world));
		section("smithing", () -> smithing(ctx, world));
		section("stonecutter", () -> stonecutter(ctx, world));
		section("loom", () -> loom(ctx, world));
		section("cartography", () -> cartography(ctx, world));
		section("crafter", () -> crafter(ctx, world));
		section("beacon", () -> beacon(ctx, world));
		section("merchant", () -> merchant(ctx, world));
		section("mounts", () -> mounts(ctx, world));
		section("gui scale 4", () -> guiScale4(ctx, world));
		ctx.runOnClient(mc -> {
			if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer();
		});
		ctx.setScreen(() -> null);
		world.getServer().runOnServer(server -> {
			Inventory inv = player(server).getInventory();
			inv.clearContent();
			for (int i = 0; i < saved.size(); i++) inv.setItem(i, saved.get(i));
			BlockPos pos = front(player(server));
			player(server).level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) player(server).level().setBlockAndUpdate(pos.offset(dx, -1, dz), FLOOR[(dx + 1) * 3 + dz + 1]);
		});
		ctx.waitTicks(3);
	}

	private static void section(String name, Runnable body) {
		String only = System.getenv("BACKROOMS_WS_ONLY");
		if (only != null && !only.isEmpty() && !name.equals(only)) return;
		try {
			body.run();
		} catch (Throwable t) {
			t.printStackTrace();
			check(false, name + " threw " + t);
		}
	}

	// ---------- setup ----------
	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static BlockPos front(ServerPlayer p) {
		return p.blockPosition().relative(p.getDirection(), 2);
	}

	private static final net.minecraft.world.level.block.state.BlockState[] FLOOR = new net.minecraft.world.level.block.state.BlockState[9];

	/** Places the station block two blocks ahead (floor saved for the beacon), sets up the inventory, opens it. */
	private static void open(ClientGameTestContext ctx, TestSingleplayerContext world, Block block, Item[] items, int[] counts,
			Class<? extends StationPanel> panel) {
		closeClient(ctx);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			if (p.containerMenu != p.inventoryMenu) p.closeContainer();
			Inventory inv = p.getInventory();
			inv.clearContent();
			for (int i = 0; i < items.length; i++) inv.setItem(9 + i, new ItemStack(items[i], counts[i]));
			BlockPos pos = front(p);
			if (FLOOR[0] == null) for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) FLOOR[(dx + 1) * 3 + dz + 1] = p.level().getBlockState(pos.offset(dx, -1, dz));
			p.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			p.level().setBlockAndUpdate(pos, block.defaultBlockState());
			BlockEntity be = p.level().getBlockEntity(pos);
			MenuProvider provider = be instanceof MenuProvider mp ? mp : block.defaultBlockState().getMenuProvider(p.level(), pos);
			p.openMenu(provider);
		});
		waitPanel(ctx, panel);
	}

	private static void closeClient(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer();
		});
		ctx.waitFor(mc -> mc.gui.screen() == null, 40);
		for (int i = 0; i < 200; i++) {
			if (WORLD.getServer().computeOnServer(server -> player(server).containerMenu == player(server).inventoryMenu)) break;
			ctx.waitTick();
		}
		ctx.waitTicks(2);
	}

	private static TestSingleplayerContext WORLD;

	private static void waitPanel(ClientGameTestContext ctx, Class<? extends StationPanel> panel) {
		ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen s && panel.isInstance(s.station()), 100);
		ctx.waitTicks(3);
	}

	private static void setInv(TestSingleplayerContext world, int slot, ItemStack stack) {
		world.getServer().runOnServer(server -> {
			player(server).getInventory().setItem(slot, stack);
		});
	}

	// ---------- input ----------
	private static void moveTo(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, double[] p, int button) {
		moveTo(ctx, p[0], p[1]);
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(3);
	}

	private static double[] slotPos(ClientGameTestContext ctx, int menuIndex) {
		return ctx.computeOnClient(mc -> {
			PaperDollScreen s = (PaperDollScreen) mc.gui.screen();
			Slot slot = s.getMenu().slots.get(menuIndex);
			int[] p = s.toScreen(new int[]{slot.x + 8, slot.y + 8});
			return new double[]{p[0], p[1]};
		});
	}

	private static int invSlot(ClientGameTestContext ctx, int invIndex) {
		return ctx.computeOnClient(mc -> {
			for (Slot slot : mc.player.containerMenu.slots)
				if (slot.container == mc.player.getInventory() && slot.getContainerSlot() == invIndex) return slot.index;
			throw new IllegalStateException("inventory slot " + invIndex + " not in the menu");
		});
	}

	private static void leftSlot(ClientGameTestContext ctx, int menuIndex) {
		click(ctx, slotPos(ctx, menuIndex), InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void rightSlot(ClientGameTestContext ctx, int menuIndex) {
		click(ctx, slotPos(ctx, menuIndex), InputConstants.MOUSE_BUTTON_RIGHT);
	}

	private static void shiftSlot(ClientGameTestContext ctx, int menuIndex) {
		double[] p = slotPos(ctx, menuIndex);
		moveTo(ctx, p[0], p[1]);
		// TestInput.pressMouse sends no modifier bits, so press through MouseHandler with SHIFT set (the real path)
		ctx.runOnClient(mc -> {
			long h = mc.getWindow().handle();
			mc.mouseHandler.onButton(h, new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 1), 1);
			mc.mouseHandler.onButton(h, new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 1), 0);
		});
		ctx.waitTicks(3);
	}

	/** Pick the stack in inventory slot invIndex up and put it all into menu slot target. */
	private static void move(ClientGameTestContext ctx, int invIndex, int target) {
		leftSlot(ctx, invSlot(ctx, invIndex));
		leftSlot(ctx, target);
	}

	private static void clickPanel(ClientGameTestContext ctx, Function<StationPanel, int[]> point) {
		double[] p = panelPos(ctx, point);
		click(ctx, p, InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static double[] panelPos(ClientGameTestContext ctx, Function<StationPanel, int[]> point) {
		return ctx.computeOnClient(mc -> {
			PaperDollScreen s = (PaperDollScreen) mc.gui.screen();
			int[] p = s.toScreen(point.apply(s.station()));
			return new double[]{p[0], p[1]};
		});
	}

	private static void parkCursor(ClientGameTestContext ctx) {
		ctx.getInput().setCursorPos(1880, 40);
		ctx.waitTicks(2);
	}

	// ---------- server reads ----------
	private static ItemStack serverSlot(TestSingleplayerContext world, int index) {
		return world.getServer().computeOnServer(server -> player(server).containerMenu.slots.get(index).getItem().copy());
	}

	private static int count(TestSingleplayerContext world, Predicate<ItemStack> what) {
		return world.getServer().computeOnServer(server -> {
			Inventory inv = player(server).getInventory();
			int n = 0;
			for (int i = 0; i < inv.getContainerSize(); i++) if (what.test(inv.getItem(i))) n += inv.getItem(i).getCount();
			return n;
		});
	}

	private static boolean screenOpen(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen);
	}

	private static <T extends StationPanel> T panel(Minecraft mc, Class<T> c) {
		return c.cast(((PaperDollScreen) mc.gui.screen()).station());
	}

	// ---------- stations ----------
	private static void furnace(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.FURNACE, new Item[]{Items.RAW_IRON, Items.COAL}, new int[]{2, 2}, stationClass("FurnacePanel"));
		move(ctx, 9, 0);
		move(ctx, 10, 1);
		checkUntil(ctx, () -> serverSlot(world, 0).is(Items.RAW_IRON) && serverSlot(world, 1).is(Items.COAL), "furnace: raw iron and coal placed by mouse");
		ctx.waitTicks(60);
		Qa.hoverMenuSlot(ctx, 0);
		Qa.shot(ctx, "ws-01-furnace-smelting");
		ctx.waitFor(mc -> mc.player.containerMenu.slots.get(2).hasItem(), 400);
		shiftSlot(ctx, 2);
		checkUntil(ctx, () -> count(world, s -> s.is(Items.IRON_INGOT)) >= 1, "furnace: smelted iron shift-clicked into the inventory");
		// number key: hover the input and press 1 swaps it with hotbar slot 1
		Qa.hoverMenuSlot(ctx, 0);
		ctx.getInput().pressKey(InputConstants.KEY_1);
		ctx.waitTicks(4);
		checkUntil(ctx, () -> count(world, s -> s.is(Items.RAW_IRON)) >= 1 && onServer(world, server ->
				player(server).getInventory().getItem(0).is(Items.RAW_IRON)), "furnace: number key 1 swapped the input into the hotbar");
		Qa.shot(ctx, "ws-02-furnace-done");
		ctx.getInput().pressKey(InputConstants.KEY_E);
		ctx.waitTicks(4);
		check(!screenOpen(ctx), "furnace: E closes it");
	}

	private static void blastAndSmoker(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.SMOKER, new Item[]{Items.BEEF, Items.CHARCOAL}, new int[]{4, 3}, stationClass("FurnacePanel"));
		move(ctx, 9, 0);
		move(ctx, 10, 1);
		ctx.waitTicks(40);
		parkCursor(ctx);
		Qa.shot(ctx, "ws-03-smoker");
		checkUntil(ctx, () -> serverSlot(world, 0).is(Items.BEEF), "smoker: beef cooking");
		open(ctx, world, Blocks.BLAST_FURNACE, new Item[]{Items.RAW_GOLD, Items.COAL}, new int[]{1, 1}, stationClass("FurnacePanel"));
		move(ctx, 9, 0);
		move(ctx, 10, 1);
		ctx.waitFor(mc -> mc.player.containerMenu.slots.get(2).hasItem(), 200);
		checkUntil(ctx, () -> serverSlot(world, 2).is(Items.GOLD_INGOT), "blast furnace: raw gold smelted");
		Qa.hoverMenuSlot(ctx, 2);
		Qa.shot(ctx, "ws-04-blast-furnace");
	}

	private static void brewing(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.BREWING_STAND, new Item[]{Items.NETHER_WART, Items.BLAZE_POWDER}, new int[]{1, 2}, stationClass("BrewingPanel"));
		for (int i = 0; i < 3; i++) setInv(world, 12 + i, PotionContents.createItemStack(Items.POTION, Potions.WATER));
		ctx.waitTicks(3);
		move(ctx, 10, 4);
		for (int i = 0; i < 3; i++) move(ctx, 12 + i, i);
		move(ctx, 9, 3);
		checkUntil(ctx, () -> serverSlot(world, 3).is(Items.NETHER_WART) && serverSlot(world, 4).is(Items.BLAZE_POWDER), "brewing: wart and blaze powder placed");
		ctx.waitTicks(80);
		parkCursor(ctx);
		Qa.shot(ctx, "ws-05-brewing");
		ctx.waitFor(mc -> !mc.player.containerMenu.slots.get(3).hasItem(), 500);
		ctx.waitTicks(3);
		checkUntil(ctx, () -> serverSlot(world, 0).getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.AWKWARD), "brewing: water bottles turned awkward");
		shiftSlot(ctx, 1);
		checkUntil(ctx, () -> count(world, s -> s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.AWKWARD)) == 1,
				"brewing: shift-click took a bottle");
	}

	private static void enchanting(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.ENCHANTING_TABLE, new Item[]{Items.IRON_SWORD, Items.LAPIS_LAZULI}, new int[]{1, 10}, stationClass("EnchantingPanel"));
		move(ctx, 9, 0);
		move(ctx, 10, 1);
		checkUntil(ctx, () -> onClient(ctx, mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.EnchantmentMenu m && m.costs[0] > 0),
				"enchanting: offers shown");
		ctx.waitTicks(10);
		double[] row = panelPos(ctx, p -> rowOf(p, 2));
		moveTo(ctx, row[0], row[1]);
		ctx.waitTicks(4);
		Qa.shot(ctx, "ws-06-enchanting-hover");
		clickPanel(ctx, p -> rowOf(p, 0));
		ctx.waitTicks(5);
		checkUntil(ctx, () -> serverSlot(world, 0).isEnchanted(), "enchanting: clicking the first offer enchanted the sword");
		parkCursor(ctx);
		Qa.shot(ctx, "ws-07-enchanted");
		shiftSlot(ctx, 0);
		checkUntil(ctx, () -> count(world, ItemStack::isEnchanted) == 1, "enchanting: sword shift-clicked back");
	}

	private static int[] rowOf(StationPanel p, int i) {
		return invoke(p, "rowCenter", i);
	}

	private static void anvil(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.ANVIL, new Item[]{Items.IRON_SWORD}, new int[]{1}, stationClass("AnvilPanel"));
		move(ctx, 9, 0);
		ctx.waitTicks(3);
		ctx.waitFor(mc -> !mc.player.containerMenu.slots.get(0).getItem().isEmpty(), 100);
		ctx.waitTicks(3);
		for (int i = 0; i < "Iron Sword".length(); i++) ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		ctx.getInput().typeChars("Pipe Wrench");
		ctx.waitTicks(5);
		check(screenOpen(ctx), "anvil: typing E into the name did not close it");
		checkUntil(ctx, () -> serverSlot(world, 2).getHoverName().getString().equals("Pipe Wrench"), "anvil: typed name reaches the result");
		parkCursor(ctx);
		Qa.shot(ctx, "ws-08-anvil-rename");
		leftSlot(ctx, 2);
		leftSlot(ctx, invSlot(ctx, 20));
		checkUntil(ctx, () -> count(world, s -> s.getHoverName().getString().equals("Pipe Wrench")) == 1, "anvil: renamed sword taken by mouse");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(4);
		check(!screenOpen(ctx), "anvil: Escape closes it");
	}

	private static void grindstone(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.GRINDSTONE, new Item[]{}, new int[]{}, stationClass("GrindstonePanel"));
		world.getServer().runOnServer(server -> {
			ItemStack sword = new ItemStack(Items.IRON_SWORD);
			sword.enchant(server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
			player(server).getInventory().setItem(9, sword);
			player(server).getInventory().setItem(10, new ItemStack(Items.IRON_SWORD));
			player(server).getInventory().setItem(11, new ItemStack(Items.IRON_PICKAXE));
		});
		ctx.waitTicks(3);
		move(ctx, 9, 0);
		checkUntil(ctx, () -> serverSlot(world, 2).is(Items.IRON_SWORD) && !serverSlot(world, 2).isEnchanted(), "grindstone: result is the sword without enchantments");
		Qa.hoverMenuSlot(ctx, 2);
		Qa.shot(ctx, "ws-09-grindstone");
		leftSlot(ctx, 2);
		leftSlot(ctx, invSlot(ctx, 20));
		checkUntil(ctx, () -> count(world, s -> s.is(Items.IRON_SWORD) && !s.isEnchanted()) == 2 && count(world, ItemStack::isEnchanted) == 0,
				"grindstone: clean sword taken, input used up");
		move(ctx, 10, 0);
		move(ctx, 11, 1);
		parkCursor(ctx);
		Qa.shot(ctx, "ws-10-grindstone-error");
		checkUntil(ctx, () -> serverSlot(world, 2).isEmpty(), "grindstone: sword + pickaxe make nothing (red X)");
	}

	private static void smithing(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.SMITHING_TABLE, new Item[]{Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_INGOT},
				new int[]{1, 1, 1}, stationClass("SmithingPanel"));
		move(ctx, 9, 0);
		Qa.hoverMenuSlot(ctx, 1);
		Qa.shot(ctx, "ws-11-smithing-hint");
		move(ctx, 10, 1);
		move(ctx, 11, 2);
		checkUntil(ctx, () -> serverSlot(world, 3).is(Items.NETHERITE_CHESTPLATE), "smithing: result is a netherite chestplate");
		parkCursor(ctx);
		Qa.shot(ctx, "ws-12-smithing");
		shiftSlot(ctx, 3);
		checkUntil(ctx, () -> count(world, s -> s.is(Items.NETHERITE_CHESTPLATE)) == 1, "smithing: result shift-clicked into the inventory");
	}

	private static void stonecutter(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.STONECUTTER, new Item[]{Items.STONE}, new int[]{8}, stationClass("StonecutterPanel"));
		move(ctx, 9, 0);
		ctx.waitFor(mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.StonecutterMenu m && m.getNumberOfVisibleRecipes() > 0, 200);
		ctx.waitTicks(3);
		int idx = ctx.computeOnClient(mc -> {
			var menu = (net.minecraft.world.inventory.StonecutterMenu) mc.player.containerMenu;
			var c = net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(mc.level);
			var entries = menu.getVisibleRecipes().entries();
			for (int i = 0; i < entries.size(); i++) if (entries.get(i).recipe().optionDisplay().resolveForFirstStack(c).is(Items.STONE_BRICKS)) return i;
			return -1;
		});
		check(idx >= 0, "stonecutter: stone bricks offered");
		clickPanel(ctx, p -> invoke(p, "cellCenter", idx));
		checkUntil(ctx, () -> serverSlot(world, 1).is(Items.STONE_BRICKS), "stonecutter: clicking stone bricks made the result");
		Qa.shot(ctx, "ws-13-stonecutter");
		shiftSlot(ctx, 1);
		checkUntil(ctx, () -> count(world, s -> s.is(Items.STONE_BRICKS)) == 8, "stonecutter: shift-click cut all 8");
	}

	private static void loom(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.LOOM, new Item[]{Items.BANNER.white(), Items.DYE.red()}, new int[]{1, 1}, stationClass("LoomPanel"));
		move(ctx, 9, 0);
		move(ctx, 10, 1);
		ctx.waitFor(mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.LoomMenu m && !m.getSelectablePatterns().isEmpty()
				&& !m.getDyeSlot().getItem().isEmpty(), 200);
		ctx.waitTicks(3);
		int off = ctx.computeOnClient(mc -> {
			var menu = (net.minecraft.world.inventory.LoomMenu) mc.player.containerMenu;
			return Math.max(0, (menu.getSelectablePatterns().size() + 5) / 6 - 4);
		});
		if (off > 0) {
			double[] g = panelPos(ctx, p -> invoke(p, "cellCenter", 0));
			moveTo(ctx, g[0], g[1]);
			ctx.getInput().scroll(-1);
			ctx.waitTicks(3);
			int row = ctx.computeOnClient(mc -> (int) invoke(panel(mc, StationPanel.class), "startRow"));
			check(row == 1, "loom: wheel scrolls the pattern grid (row " + row + ")");
			ctx.getInput().scroll(1);
			ctx.waitTicks(3);
		}
		clickPanel(ctx, p -> invoke(p, "cellCenter", 3));
		checkUntil(ctx, () -> serverSlot(world, 3).is(Items.BANNER.white()) && !serverSlot(world, 3).getOrDefault(DataComponents.BANNER_PATTERNS,
				net.minecraft.world.level.block.entity.BannerPatternLayers.EMPTY).layers().isEmpty(), "loom: clicking a pattern made a patterned banner");
		Qa.shot(ctx, "ws-14-loom");
		leftSlot(ctx, 3);
		leftSlot(ctx, invSlot(ctx, 20));
		checkUntil(ctx, () -> count(world, s -> s.is(Items.BANNER.white()) && s.has(DataComponents.BANNER_PATTERNS)) == 1, "loom: banner taken by mouse");
	}

	private static void cartography(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.CARTOGRAPHY_TABLE, new Item[]{}, new int[]{}, stationClass("CartographyPanel"));
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			ItemStack map = MapItem.create((ServerLevel) p.level(), p.getBlockX(), p.getBlockZ(), (byte) 0, true, false);
			var data = MapItem.getSavedData(map, p.level());
			for (int x = 0; x < 128; x++)
				for (int z = 0; z < 128; z++) {
					double d = Math.hypot(x - 64, z - 60) + 6 * Math.sin(x / 9.0) + 4 * Math.cos(z / 7.0);
					data.setColor(x, z, (byte) ((d < 30 ? 12 : d < 36 ? 2 : (x * 7 + z * 3) % 23 == 0 ? 7 : 1) * 4 + 1 + (x + z) % 2));
				}
			p.getInventory().setItem(9, map);
			p.getInventory().setItem(10, new ItemStack(Items.MAP));
		});
		ctx.waitFor(mc -> {
			ItemStack m = mc.player.getInventory().getItem(9);
			var id = m.get(DataComponents.MAP_ID);
			return id != null && mc.level.getMapData(id) != null;
		}, 200);
		move(ctx, 9, 0);
		move(ctx, 10, 1);
		checkUntil(ctx, () -> serverSlot(world, 2).is(Items.FILLED_MAP) && serverSlot(world, 2).getCount() == 2, "cartography: map + empty map duplicate");
		parkCursor(ctx);
		Qa.shot(ctx, "ws-15-cartography");
		shiftSlot(ctx, 2);
		checkUntil(ctx, () -> count(world, s -> s.is(Items.FILLED_MAP)) == 2, "cartography: two maps shift-clicked out");
	}

	private static void crafter(ClientGameTestContext ctx, TestSingleplayerContext world) {
		open(ctx, world, Blocks.CRAFTER, new Item[]{Items.OAK_PLANKS}, new int[]{4}, stationClass("CrafterPanel"));
		leftSlot(ctx, 4);
		ctx.waitTicks(3);
		checkUntil(ctx, () -> onServer(world, server -> player(server).containerMenu instanceof CrafterMenu m && m.isSlotDisabled(4)),
				"crafter: clicking an empty slot turns it off");
		leftSlot(ctx, invSlot(ctx, 9));
		rightSlot(ctx, 0);
		rightSlot(ctx, 3);
		leftSlot(ctx, invSlot(ctx, 9));
		ctx.waitTicks(3);
		checkUntil(ctx, () -> serverSlot(world, 45).is(Items.STICK), "crafter: two planks show sticks as its result");
		parkCursor(ctx);
		Qa.shot(ctx, "ws-16-crafter");
		leftSlot(ctx, 4);
		checkUntil(ctx, () -> onServer(world, server -> player(server).containerMenu instanceof CrafterMenu m && !m.isSlotDisabled(4)),
				"crafter: clicking it again turns it back on");
	}

	private static void beacon(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			BlockPos pos = front(p);
			if (FLOOR[0] == null) for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) FLOOR[(dx + 1) * 3 + dz + 1] = p.level().getBlockState(pos.offset(dx, -1, dz));
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) p.level().setBlockAndUpdate(pos.offset(dx, -1, dz), Blocks.IRON_BLOCK.defaultBlockState());
		});
		closeClient(ctx);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			BlockPos pos = front(p);
			p.level().setBlockAndUpdate(pos, Blocks.BEACON.defaultBlockState());
			BeaconBlockEntity be = (BeaconBlockEntity) p.level().getBlockEntity(pos);
			setField(be, "levels", 4); // the Backrooms has a ceiling: no beam, so pretend the pyramid is full
			p.getInventory().clearContent();
			p.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 1));
			p.openMenu(be);
		});
		waitPanel(ctx, stationClass("BeaconPanel"));
		move(ctx, 9, 0);
		clickPanel(ctx, p -> invoke(p, "powerCenter", MobEffects.SPEED, true));
		clickPanel(ctx, p -> invoke(p, "powerCenter", MobEffects.SPEED, false));
		double[] done = panelPos(ctx, p -> invoke(p, "doneCenter"));
		moveTo(ctx, done[0], done[1]);
		Qa.shot(ctx, "ws-17-beacon");
		click(ctx, done, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(5);
		check(!screenOpen(ctx), "beacon: Done closes it");
		checkUntil(ctx, () -> onServer(world, server -> MobEffects.SPEED.equals(getField(player(server).level()
				.getBlockEntity(front(player(server))), "primaryPower"))), "beacon: Speed set as the primary power");
		checkUntil(ctx, () -> count(world, s -> s.is(Items.IRON_INGOT)) == 0, "beacon: the iron ingot was paid");
	}

	private static void merchant(ClientGameTestContext ctx, TestSingleplayerContext world) {
		closeClient(ctx);
		Item[] wares = {Items.BREAD, Items.IRON_PICKAXE, Items.LANTERN, Items.SHEARS, Items.BUCKET, Items.COMPASS, Items.MAP, Items.BOOK, Items.CANDLE};
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			if (p.containerMenu != p.inventoryMenu) p.closeContainer();
			p.getInventory().clearContent();
			p.getInventory().setItem(9, new ItemStack(Items.EMERALD, 30));
			Villager v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(p.level(), EntitySpawnReason.COMMAND);
			v.setPos(p.getX(), p.getY(), p.getZ());
			v.setNoAi(true);
			p.level().addFreshEntity(v);
			MerchantOffers offers = new MerchantOffers();
			for (int i = 0; i < wares.length; i++) {
				MerchantOffer o = i == 4 ? new MerchantOffer(new ItemCost(Items.EMERALD, 3), java.util.Optional.of(new ItemCost(Items.IRON_INGOT, 1)),
						new ItemStack(wares[i]), 12, 2, 0.05f) : new MerchantOffer(new ItemCost(Items.EMERALD, 1 + i), new ItemStack(wares[i]), 12, 2, 0.05f);
				if (i == 2) o.setToOutOfStock();
				if (i == 3) o.setSpecialPriceDiff(-2);
				offers.add(o);
			}
			v.setOffers(offers);
			v.setVillagerXp(25);
			v.setVillagerData(v.getVillagerData().withLevel(2));
			v.setTradingPlayer(p);
			v.openTradingScreen(p, v.getDisplayName(), 2);
		});
		waitPanel(ctx, stationClass("MerchantPanel"));
		for (int i = 0; i < 200 && !ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu m && m.getOffers().size() == wares.length); i++) ctx.waitTick();
		ctx.waitTicks(5);
		double[] row = panelPos(ctx, p -> invoke(p, "rowCenter", 1));
		moveTo(ctx, row[0] + 30, row[1]);
		Qa.shot(ctx, "ws-18-merchant-hover");
		click(ctx, row, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(5);
		checkUntil(ctx, () -> serverSlot(world, 0).is(Items.EMERALD) && serverSlot(world, 2).is(Items.IRON_PICKAXE), "merchant: clicking a trade filled the payment and showed the pickaxe");
		leftSlot(ctx, 2);
		leftSlot(ctx, invSlot(ctx, 20));
		checkUntil(ctx, () -> count(world, s -> s.is(Items.IRON_PICKAXE)) == 1, "merchant: bought the pickaxe by mouse");
		moveTo(ctx, row[0], row[1]);
		ctx.getInput().scroll(-1);
		ctx.waitTicks(3);
		int off = ctx.computeOnClient(mc -> (int) invoke(panel(mc, StationPanel.class), "scrollOff"));
		check(off == 1, "merchant: wheel scrolls the trade list (" + off + ")");
		for (int i = 0; i < 5; i++) {
			ctx.getInput().scroll(-1);
			ctx.waitTick();
		}
		ctx.waitTicks(3);
		int end = ctx.computeOnClient(mc -> (int) invoke(panel(mc, StationPanel.class), "scrollOff"));
		check(end == wares.length - 6, "merchant: list stops at the last trade (" + end + ")");
		parkCursor(ctx);
		Qa.shot(ctx, "ws-19-merchant-scrolled");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		world.getServer().runOnServer(server -> {
			for (Entity e : ((ServerLevel) player(server).level()).getAllEntities()) if (e instanceof Villager) e.discard();
		});
		ctx.waitTicks(3);
	}

	private static void mounts(ClientGameTestContext ctx, TestSingleplayerContext world) {
		for (String kind : new String[]{"horse", "llama"}) {
			closeClient(ctx);
			world.getServer().runOnServer(server -> {
				ServerPlayer p = player(server);
				if (p.containerMenu != p.inventoryMenu) p.closeContainer();
				p.getInventory().clearContent();
				p.getInventory().setItem(9, new ItemStack(Items.SADDLE));
				p.getInventory().setItem(10, new ItemStack(kind.equals("horse") ? Items.IRON_HORSE_ARMOR : Items.CARPET.red()));
				p.getInventory().setItem(11, new ItemStack(Items.WHEAT, 12));
				BlockPos pos = front(p);
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "summon " + kind + " " + pos.getX() + " " + pos.getY() + " "
						+ pos.getZ() + " {Tame:1b,NoAI:1b,Tags:[\"ws_qa\"]" + (kind.equals("llama") ? ",ChestedHorse:1b,Strength:5" : "") + "}");
				for (Entity e : ((ServerLevel) p.level()).getAllEntities()) {
					if (e instanceof AbstractHorse h && e.entityTags().contains("ws_qa")) h.openCustomInventoryScreen(p);
				}
			});
			waitPanel(ctx, stationClass("MountPanel"));
			if (kind.equals("horse")) {
				move(ctx, 9, 0);
				move(ctx, 10, 1);
				checkUntil(ctx, () -> onServer(world, server -> {
					for (Entity e : ((ServerLevel) player(server).level()).getAllEntities())
						if (e instanceof AbstractHorse h && e.entityTags().contains("ws_qa")) return h.isSaddled() && h.getBodyArmorItem().is(Items.IRON_HORSE_ARMOR);
					return false;
				}), "horse: saddle and armor put on by mouse");
			} else {
				move(ctx, 10, 1);
				int chestSlot = 9;
				move(ctx, 11, chestSlot);
				checkUntil(ctx, () -> serverSlot(world, chestSlot).is(Items.WHEAT), "llama: wheat moved into its chest grid");
			}
			parkCursor(ctx);
			Qa.shot(ctx, "ws-2" + (kind.equals("horse") ? "0-horse" : "1-llama"));
			ctx.runOnClient(mc -> mc.player.closeContainer());
			world.getServer().runOnServer(server -> {
				for (Entity e : ((ServerLevel) player(server).level()).getAllEntities()) if (e.entityTags().contains("ws_qa")) e.discard();
			});
			ctx.waitTicks(3);
		}
	}

	private static void guiScale4(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		ctx.waitTicks(2);
		open(ctx, world, Blocks.ENCHANTING_TABLE, new Item[]{Items.DIAMOND_PICKAXE, Items.LAPIS_LAZULI}, new int[]{1, 3}, stationClass("EnchantingPanel"));
		move(ctx, 9, 0);
		move(ctx, 10, 1);
		ctx.waitTicks(10);
		parkCursor(ctx);
		Qa.shot(ctx, "ws-22-enchanting-guiscale4");
		boolean fits = ctx.computeOnClient(mc -> {
			PaperDollScreen s = (PaperDollScreen) mc.gui.screen();
			int[] o = s.toScreen(new int[]{0, 0});
			return o[0] >= 0 && o[1] >= 0 && o[0] + com.yeyito.backrooms.inventory.DollLayout.W <= s.width && o[1] + com.yeyito.backrooms.inventory.DollLayout.H <= s.height;
		});
		check(fits, "gui scale 4: the station screen fits the window");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
		});
		ctx.waitTicks(2);
	}

	// ---------- reflection (panels are package-private in client.inventory) ----------
	@SuppressWarnings("unchecked")
	private static Class<? extends StationPanel> stationClass(String simple) {
		try {
			return (Class<? extends StationPanel>) Class.forName("com.yeyito.backrooms.client.inventory." + simple);
		} catch (ClassNotFoundException e) {
			throw new RuntimeException(e);
		}
	}

	@SuppressWarnings("unchecked")
	private static <T> T invoke(Object target, String name, Object... args) {
		for (java.lang.reflect.Method m : target.getClass().getDeclaredMethods()) {
			if (m.getName().equals(name) && m.getParameterCount() == args.length) {
				try {
					m.setAccessible(true);
					return (T) m.invoke(target, args);
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException(e);
				}
			}
		}
		throw new IllegalArgumentException("no method " + name + " on " + target.getClass());
	}

	private static void setField(Object o, String name, int value) {
		try {
			Field f = o.getClass().getDeclaredField(name);
			f.setAccessible(true);
			f.setInt(o, value);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private static Object getField(Object o, String name) {
		try {
			Field f = o.getClass().getDeclaredField(name);
			f.setAccessible(true);
			return f.get(o);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}
}
