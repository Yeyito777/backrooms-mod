package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;

/**
 * Brewing stand: blaze powder (fuel bar under it), the ingredient over a pipe that splits to the three bottles,
 * rising bubbles left of the ingredient and the brew progress falling on its right while it works.
 */
final class BrewingPanel extends StationPanel {
	private static final int[] BUBBLES = {29, 24, 20, 16, 11, 6, 0};
	private final BrewingStandMenu brew;

	BrewingPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.BREWING);
		this.brew = (BrewingStandMenu) menu;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		// pipes: ingredient down to the middle bottle, split to the side ones
		int pipe = p.edge();
		g.fill(x(87), y(35), x(88), y(57), pipe);
		g.fill(x(64), y(44), x(111), y(45), pipe);
		g.fill(x(64), y(44), x(65), y(50), pipe);
		g.fill(x(110), y(44), x(111), y(50), pipe);
		// fuel
		int fuel = brew.getFuel(), total = brew.getTotalFuel();
		float f = total > 0 ? Mth.clamp((float) fuel / total, 0, 1) : 0;
		Draw.bar(g, p, x(17), y(37), 16, f, EMBER, 2);
		// brewing: progress falls on the right, bubbles rise on the left
		int ticks = brew.getBrewingTicks(), totalTicks = brew.getTotalBrewingTicks();
		g.fill(x(100), y(17), x(103), y(43), UNLIT);
		if (ticks > 0 && totalTicks > 0) {
			int len = (int) (26 * (1 - (float) ticks / totalTicks));
			if (len > 0) g.fill(x(100), y(17), x(103), y(17) + len, p.gold());
			int bubble = BUBBLES[ticks / 2 % 7];
			for (int k = 0; k < bubble; k += 5) {
				int by = y(43) - k, bx = x(71) + ((k / 5) % 2 == 0 ? 0 : 3);
				g.fill(bx, by - 2, bx + 2, by, Draw.alpha(p.gold(), 200 - k * 5));
			}
		}
	}
}
