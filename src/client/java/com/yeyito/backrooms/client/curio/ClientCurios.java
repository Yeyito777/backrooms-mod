package com.yeyito.backrooms.client.curio;

import com.yeyito.backrooms.curio.CraftingPack;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.player.Player;

/** Client side of the curios lane (Stopped Clock, Noclip Compass, Walkie-Talkie, Backpack). */
public final class ClientCurios {
	private ClientCurios() {}

	public static void init() {
		TimeStopFx.init();
		WalkieFx.init();
	}

	/** Opening the inventory in a Crafting Backpack: ask the server for the workbench. False = open the plain inventory. */
	public static boolean openCraftingPack(Player player) {
		if (!CraftingPack.worn(player) || !ClientPlayNetworking.canSend(CraftingPack.Open.TYPE)) return false;
		ClientPlayNetworking.send(new CraftingPack.Open());
		return true;
	}
}
