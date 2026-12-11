package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.client.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/**
 * E opens the inventory in the frame it is pressed. Vanilla queues the press and opens the screen at the next client
 * tick, up to 50 ms (6 frames at 120 fps, 20 ms on average) later, while closing it is instant. Right after the key
 * event this runs vanilla's own inventory-key step from Minecraft.handleKeybinds, so everything it does stays the same
 * (riding asks the server for the mount's screen, creative gets its own, GuiMixin swaps in the paper doll, a worn
 * Crafting Backpack asks the server). Nothing happens here while a screen or overlay is up (search bars and other
 * screens take E themselves). A press is left to the tick when a key the tick handles before E (BEFORE) was pressed
 * since the last tick: opening a screen drops pending presses, and vanilla would have handled that one first.
 */
public final class InventoryKey {
	private InventoryKey() {
	}

	/** Builds both screens once on joining, unshown, so the first E doesn't also load their classes (25-70 ms). */
	public static void init() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> mc.execute(() -> {
			if (mc.player == null) return;
			new InventoryScreen(mc.player);
			new PaperDollScreen(mc.player);
		}));
	}

	/**
	 * Keys whose presses a client tick handles before E's: Minecraft.handleKeybinds and Gui.handleKeybinds up to the
	 * keyInventory loop, and use (CareClient sets a carried body down on it at the start of the tick). Each is consumed
	 * every tick while no screen is open, so a waiting press is a new one. Movement keys aren't: their presses are never
	 * consumed and would block this for good.
	 */
	private static java.util.List<KeyMapping> before(Minecraft mc) {
		var o = mc.options;
		var keys = new java.util.ArrayList<>(java.util.List.of(o.keyTogglePerspective, o.keySmoothCamera, o.keyToggleGui, o.keyAdvancements,
				o.keySocialInteractions, o.keyChat, o.keyCommand, o.keyToggleSpectatorShaderEffects, o.keyUse));
		keys.addAll(java.util.List.of(o.keyHotbarSlots));
		return keys;
	}

	/** After KeyboardHandler.keyPress handled a press or repeat. */
	public static void pressed() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null || mc.gui.overlay() != null || mc.player == null || mc.level == null || mc.gameMode == null) return;
		KeyMapping inventory = mc.options.keyInventory;
		if (((KeyMappingAccessor) inventory).backrooms$clickCount() == 0) return;
		for (KeyMapping k : before(mc)) {
			if (((KeyMappingAccessor) k).backrooms$clickCount() > 0) return;
		}
		// Minecraft.handleKeybinds, the keyInventory loop
		while (inventory.consumeClick()) {
			if (mc.gameMode.isServerControlledInventory()) {
				mc.player.sendOpenInventory();
			} else {
				mc.getTutorial().onOpenInventory();
				mc.gui.setScreen(new InventoryScreen(mc.player));
			}
		}
	}
}
