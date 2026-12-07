package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CrafterSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Crafter: the 3 x 3 grid, the arrow (redstone red while powered) and the result. Clicking an empty grid slot turns
 * it off (hatched) or back on, like vanilla.
 */
final class CrafterPanel extends StationPanel {
	private final CrafterMenu crafter;

	CrafterPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.CRAFTER);
		this.crafter = (CrafterMenu) menu;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		for (Slot s : menu.slots) {
			if (s instanceof CrafterSlot && crafter.isSlotDisabled(s.index)) {
				g.fill(s.x, s.y, s.x + 16, s.y + 16, 0xFF0B0A09);
				for (int i = -16; i < 16; i += 4) {
					for (int k = 0; k < 16; k++) {
						int xx = k, yy = k + i;
						if (yy >= 0 && yy < 16) g.fill(s.x + xx, s.y + yy, s.x + xx + 1, s.y + yy + 1, 0xFF1E1C19);
					}
				}
				Draw.ring(g, s.x - 1, s.y - 1, 18, 18, 0xFF3A1812);
			}
		}
		arrow(g, p, x(98), y(35), crafter.isPowered() ? 1 : 0, REDSTONE);
		resultSlot(g, p, x(134), y(35));
	}

	@Override
	boolean drawSlot(GuiGraphicsExtractor g, Slot slot) {
		return slot instanceof CrafterSlot && crafter.isSlotDisabled(slot.index);
	}

	@Override
	void slotClicked(Slot slot, int slotId, int button, ContainerInput input) {
		if (!(slot instanceof CrafterSlot) || slot.hasItem() || mc.player.isSpectator()) return;
		if (input == ContainerInput.PICKUP) {
			if (crafter.isSlotDisabled(slotId)) set(slotId, true);
			else if (crafter.getCarried().isEmpty()) set(slotId, false);
		} else if (input == ContainerInput.SWAP) {
			ItemStack held = mc.player.getInventory().getItem(button);
			if (crafter.isSlotDisabled(slotId) && !held.isEmpty()) set(slotId, true);
		}
	}

	private void set(int slotId, boolean enabled) {
		crafter.setSlotState(slotId, enabled);
		mc.gameMode.handleSlotStateChanged(slotId, crafter.containerId, enabled);
		mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, enabled ? 1.0f : 0.75f);
	}
}
