package com.yeyito.backrooms.client.overlay;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Overlays in the inventory panel style (DollPalette.REGULAR): toasts' text, the chat HUD and chat input, command
 * suggestions. Tooltip, toast and boss bar backgrounds are sprites (tools/gen_overlay_sprites.py).
 */
public final class OverlayStyle {
	public static final int GOLD = 0xFFC8AA6E, GOLD_BRIGHT = 0xFFE8CC8A, GOLD_DARK = 0xFF4A402C, EDGE = 0xFF222120,
			RING_IN = 0xFF141312, VALUE = 0xFFE8E2D4, TAN = 0xFF9A8F7A, PANEL = 0xF4070708;
	/** Vanilla's grey "system message" tag colour (GuiMessageTag), drawn at the chat line's left edge. */
	public static final int VANILLA_TAG_GREY = 0xD0D0D0;

	private OverlayStyle() {}

	public static int withAlpha(int rgb, int alpha) {
		return Math.clamp(alpha, 0, 255) << 24 | (rgb & 0xFFFFFF);
	}

	static void ring(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int col) {
		g.fill(x0, y0, x1, y0 + 1, col);
		g.fill(x0, y1 - 1, x1, y1, col);
		g.fill(x0, y0 + 1, x0 + 1, y1 - 1, col);
		g.fill(x1 - 1, y0 + 1, x1, y1 - 1, col);
	}

	/** A chat message line's backing is the only black fill that starts at x = -4 (ChatComponent.extractRenderState). */
	public static boolean chatLineBacking(int x0, int color) {
		return x0 == -4 && (color & 0xFFFFFF) == 0;
	}

	/** Vanilla's grey system-message tag becomes gold. */
	public static int chatTag(int color) {
		return (color & 0xFFFFFF) == VANILLA_TAG_GREY ? withAlpha(GOLD, color >>> 24) : color;
	}

	/** One chat line's backing: the panel's near-black at vanilla's opacity, with a dark-gold rule on the left. */
	public static void chatLine(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int vanillaColor) {
		int a = vanillaColor >>> 24;
		g.fill(x0, y0, x1, y1, withAlpha(PANEL, a));
		g.fill(x0, y0, x0 + 1, y1, withAlpha(GOLD_DARK, Math.min(255, a * 2)));
	}

	/** Chat input strip (vanilla: a translucent black box from (2, h-14) to (w-2, h-2)): panel fill, black and dark-gold rings, gold studs. */
	public static void chatInput(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		g.fill(x0, y0, x1, y1, PANEL | 0xFF000000);
		ring(g, x0 - 2, y0 - 2, x1 + 2, y1 + 2, 0xFF000000);
		ring(g, x0 - 1, y0 - 1, x1 + 1, y1 + 1, GOLD_DARK);
		int[][] corners = {{x0 - 1, y0 - 1}, {x1, y0 - 1}, {x0 - 1, y1}, {x1, y1}};
		for (int[] c : corners) {
			g.fill(c[0] - 1, c[1], c[0] + 2, c[1] + 1, GOLD);
			g.fill(c[0], c[1] - 1, c[0] + 1, c[1] + 2, GOLD);
		}
	}

	/** Dark-gold ring around the command suggestion list, outside its "more above/below" dot rows. */
	public static void suggestionRing(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		ring(g, x - 1, y - 2, x + w + 1, y + h + 2, GOLD_DARK);
	}
}
