package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Grindstone: two inputs joined by a bracket into the arrow, the result; a red X when they don't combine. */
final class GrindstonePanel extends StationPanel {
	GrindstonePanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.GRINDSTONE);
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		int bx = x(74);
		g.fill(x(67), y(27), bx + 1, y(28), p.edge());
		g.fill(x(67), y(48), bx + 1, y(49), p.edge());
		g.fill(bx, y(27), bx + 1, y(49), p.edge());
		g.fill(bx, y(42), x(84), y(43), p.edge());
		boolean in = menu.getSlot(0).hasItem() || menu.getSlot(1).hasItem(), out = menu.getSlot(2).hasItem();
		arrow(g, p, x(88), y(34), out ? 1 : 0, p.gold());
		if (in && !out) cross(g, x(99), y(42));
		resultSlot(g, p, x(129), y(34));
	}
}
