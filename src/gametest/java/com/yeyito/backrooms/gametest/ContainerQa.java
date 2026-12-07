package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsComponents;
import com.yeyito.backrooms.item.LootRarity;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Containers K1 (design/containers/K1-free-space.png): a chest in the Inventory tab's free space, then shift-clicks. */
final class ContainerQa {
	private ContainerQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			BlockPos pos = p.blockPosition().relative(p.getDirection(), 2);
			p.level().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
			ChestBlockEntity chest = (ChestBlockEntity) p.level().getBlockEntity(pos);
			chest.setItem(1, new ItemStack(Items.CANDLE, 3));
			chest.setItem(2, rare(new ItemStack(Items.PAPER, 11), LootRarity.COMMON));
			ItemStack water = rare(new ItemStack(Items.POTION, 1), LootRarity.UNCOMMON);
			water.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Almond Water").withStyle(s -> s.withItalic(false)));
			water.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
					Component.literal("Restores 4 Sanity").withStyle(s -> s.withColor(net.minecraft.ChatFormatting.GRAY).withItalic(false)))));
			water.set(net.minecraft.core.component.DataComponents.TOOLTIP_DISPLAY, new net.minecraft.world.item.component.TooltipDisplay(false,
					new java.util.LinkedHashSet<>(java.util.List.of(net.minecraft.core.component.DataComponents.POTION_CONTENTS))));
			chest.setItem(5, water);
			chest.setItem(9, new ItemStack(Items.BREAD, 4));
			chest.setItem(12, new ItemStack(Items.STRING, 6));
			chest.setItem(15, new ItemStack(Items.BONE, 2));
			chest.setItem(18, new ItemStack(Items.GLASS_BOTTLE, 3));
			chest.setItem(22, rare(new ItemStack(Items.TRIAL_KEY), LootRarity.RARE));
			chest.setItem(24, new ItemStack(Items.ROTTEN_FLESH, 5));
			chest.setItem(26, new ItemStack(Items.IRON_NUGGET, 7));
			p.openMenu(chest);
		});
		ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.getMenu() != mc.player.inventoryMenu, 100);
		Qa.hoverMenuSlot(ctx, 5);
		Qa.shot(ctx, "container-1-chest");

		// shift-click the bread out of the chest, then fill the player's grid so the last column gets used
		int extraBefore = ctx.computeOnClient(mc -> count(mc.player.getInventory(), Items.BREAD));
		ctx.runOnClient(mc -> {
			AbstractContainerMenu m = ((PaperDollScreen) mc.gui.screen()).getMenu();
			mc.gameMode.handleContainerInput(m.containerId, 9, 0, ContainerInput.QUICK_MOVE, mc.player);
		});
		ctx.waitTicks(5);
		int after = ctx.computeOnClient(mc -> count(mc.player.getInventory(), Items.BREAD));
		if (after != extraBefore + 4) throw new AssertionError("shift-click from the chest moved " + (after - extraBefore) + " bread");
		boolean chestHasBread = world.getServer().computeOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			return p.containerMenu.slots.get(9).hasItem();
		});
		if (chestHasBread) throw new AssertionError("bread still in the chest after shift-click");
		world.getServer().runOnServer(server -> {
			var inv = server.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = 9; i < 36; i++) if (inv.getItem(i).isEmpty()) inv.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
		});
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			AbstractContainerMenu m = ((PaperDollScreen) mc.gui.screen()).getMenu();
			mc.gameMode.handleContainerInput(m.containerId, 12, 0, ContainerInput.QUICK_MOVE, mc.player);
		});
		ctx.waitTicks(5);
		boolean inExtra = world.getServer().computeOnServer(server -> {
			var inv = server.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = PlayerStorage.EXTRA_START; i < PlayerStorage.EXTRA_START + PlayerStorage.EXTRA_MAIN; i++)
				if (inv.getItem(i).is(Items.STRING)) return true;
			return false;
		});
		if (!inExtra) throw new AssertionError("string did not go into the extra grid columns");
		Qa.shot(ctx, "container-2-after-shift-clicks");
		world.getServer().runOnServer(server -> {
			var inv = server.getPlayerList().getPlayers().get(0).getInventory();
			for (int i = 9; i < 36; i++) if (inv.getItem(i).is(Items.COBBLESTONE)) inv.setItem(i, ItemStack.EMPTY);
		});
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(2);
	}

	private static int count(net.minecraft.world.entity.player.Inventory inv, net.minecraft.world.item.Item item) {
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
		return n;
	}

	private static ItemStack rare(ItemStack s, LootRarity r) {
		s.set(BackroomsComponents.RARITY, r);
		return s;
	}
}
