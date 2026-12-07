package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.item.BackroomsComponents;
import com.yeyito.backrooms.item.LootRarity;
import com.yeyito.backrooms.player.Vitals;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** HUD B (design/hud/B-dark-hotbar.png): its hotbar, 7.5 hearts, hunger 12, sanity 62%, thirst 9. */
final class HudQa {
	private HudQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("time set noon");
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			Inventory inv = p.getInventory();
			inv.clearContent();
			inv.setItem(0, new ItemStack(Items.IRON_SWORD));
			inv.setItem(1, new ItemStack(Items.BREAD, 6));
			inv.setItem(2, rare(new ItemStack(Items.POTION, 3), LootRarity.UNCOMMON));
			inv.setItem(4, rare(new ItemStack(Items.TRIAL_KEY), LootRarity.RARE));
			inv.setItem(5, rare(new ItemStack(Items.COMPASS), LootRarity.EPIC));
			inv.setItem(7, new ItemStack(Items.FLINT, 4));
			inv.setItem(8, new ItemStack(Items.PAPER, 9));
			inv.setSelectedSlot(0);
			p.setHealth(15);
			com.yeyito.backrooms.health.Health.body(p).blood = 2.5f + 2.5f * 15 / 20f;   // hearts mirror blood
			p.getFoodData().setFoodLevel(12);
			Vitals.setSanity(p, 0.62f);
			Vitals.setThirst(p, 9);
		});
		ctx.waitTicks(10);
		Qa.shot(ctx, "hud-1-dark-hotbar");
	}

	private static ItemStack rare(ItemStack s, LootRarity r) {
		s.set(BackroomsComponents.RARITY, r);
		return s;
	}
}
