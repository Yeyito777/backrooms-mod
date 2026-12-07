package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;

/** Furnace, blast furnace and smoker: input over the flame over the fuel, the arrow, the result in its larger box. */
final class FurnacePanel extends StationPanel {
	private final AbstractFurnaceMenu furnace;

	FurnacePanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.FURNACE);
		this.furnace = (AbstractFurnaceMenu) menu;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		flame(g, x(57), y(36), furnace.isLit() ? furnace.getLitProgress() : 0, EMBER);
		arrow(g, p, x(80), y(34), furnace.getBurnProgress(), p.gold());
		resultSlot(g, p, x(116), y(35));
	}
}
