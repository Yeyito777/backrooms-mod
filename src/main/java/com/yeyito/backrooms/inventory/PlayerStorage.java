package com.yeyito.backrooms.inventory;

import com.yeyito.backrooms.Backrooms;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

/**
 * The player's storage beyond vanilla's: the 13 x 3 grid needs 12 more main slots, and the doll has three gear
 * slots (light, backpack, charm). Vanilla pins equipment to inventory indices 36-42, so ours start at 43.
 */
public final class PlayerStorage {
	public static final int EXTRA_START = 43;
	public static final int EXTRA_MAIN = 12;
	public static final int LIGHT = EXTRA_START + EXTRA_MAIN;
	public static final int BACKPACK = LIGHT + 1;
	public static final int CHARM = LIGHT + 2;
	public static final int EXTRA_SIZE = EXTRA_MAIN + 3;

	/** Menu slot indices in the player's InventoryMenu (vanilla uses 0-45). */
	public static final int MENU_EXTRA_START = 46;
	public static final int MENU_GEAR_START = MENU_EXTRA_START + EXTRA_MAIN;
	public static final int MENU_END = MENU_GEAR_START + 3;

	public static final int COLUMNS = 13;
	public static final int ROWS = 3;

	/** Stacks read from an interrupted menu, held only until the player has joined and can receive them. */
	public static final AttachmentType<List<ItemStack>> RETURN_ON_JOIN = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "return_on_join"), b -> {});

	private PlayerStorage() {}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			var p = handler.getPlayer();
			var items = p.removeAttached(RETURN_ON_JOIN);
			if (items == null) return;
			for (ItemStack stack : items) p.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		});
	}

	public static boolean isExtra(int slot) {
		return slot >= EXTRA_START && slot < EXTRA_START + EXTRA_SIZE;
	}

	/** Inventory index shown at (row, col) of the 13 x 3 grid: vanilla's 9 columns, then ours. */
	public static int gridSlot(int row, int col) {
		return col < 9 ? 9 + row * 9 + col : EXTRA_START + row * 4 + (col - 9);
	}

	/** Implemented on Inventory by InventoryMixin. */
	public interface Holder {
		NonNullList<ItemStack> backrooms$extra();
	}
}
