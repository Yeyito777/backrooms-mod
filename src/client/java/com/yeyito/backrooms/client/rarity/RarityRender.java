package com.yeyito.backrooms.client.rarity;

import com.yeyito.backrooms.item.LootRarity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.Identifier;

/** Loot Tint (design/rarity/rarity-A-loot-tint.png): slot fills from below in the tier colour; tier-coloured tooltip. */
public final class RarityRender {
	private static final int[] TINT_MAX_ALPHA = {0, 70, 90, 105, 125, 140};

	private RarityRender() {}

	public static int argb(int rgb, int alpha) {
		return (Math.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
	}

	public static int scale(int rgb, float k) {
		int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * k));
		int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * k));
		int b = Math.min(255, (int) ((rgb & 0xFF) * k));
		return (r << 16) | (g << 8) | b;
	}

	/** Bottom-up tint behind a 16x16 item at (x, y). Common draws nothing. */
	public static void slotTint(GuiGraphicsExtractor g, int x, int y, LootRarity rarity) {
		int k = rarity.tier();
		if (k == 0) return;
		int max = TINT_MAX_ALPHA[k];
		for (int i = 0; i < 16; i++) {
			int a = (int) (max * Math.pow(i / 15.0, 1.6));
			if (a > 0) g.fill(x, y + i, x + 16, y + i + 1, argb(rarity.rgb(), a));
		}
		if (k >= 3) g.fill(x, y + 15, x + 16, y + 16, argb(rarity.rgb(), 170 + 20 * (k - 3)));
	}

	public static Identifier tooltipStyle(LootRarity rarity) {
		return Identifier.fromNamespaceAndPath("backrooms", "rarity_" + rarity.id());
	}

	public static LootRarity fromStyle(Identifier style) {
		if (style == null || !style.getNamespace().equals("backrooms") || !style.getPath().startsWith("rarity_")) return null;
		String id = style.getPath().substring("rarity_".length());
		for (LootRarity r : LootRarity.values()) if (r.id().equals(id)) return r;
		return null;
	}

	/** Thin rule under the "<Tier> Item" line. */
	public record Rule(int rgb) implements ClientTooltipComponent {
		@Override public int getHeight(Font font) { return 3; }
		@Override public int getWidth(Font font) { return 0; }
		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			g.fill(x, y + 1, x + w, y + 2, argb(rgb, 70));
		}
	}
}
