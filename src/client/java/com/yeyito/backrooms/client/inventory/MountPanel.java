package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.client.mixin.MountMenuAccessor;
import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Horse, donkey, mule, llama, camel, nautilus: saddle and armor slots, the animal in a dark well, its chest grid. */
final class MountPanel extends StationPanel {
	private final LivingEntity mount;

	MountPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.MOUNT);
		this.mount = ((MountMenuAccessor) menu).backrooms$mount();
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		well(g, p, x(26), y(18), 52, 52);
	}

	@Override
	void drawAbsolute(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY, float a) {
		int x0 = left + x(26), y0 = top + y(18);
		InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x0 + 52, y0 + 52, 17, 0.25f, mouseX, mouseY, mount);
	}
}
