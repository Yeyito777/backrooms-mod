package com.yeyito.backrooms.client.inventory;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * The creative inventory in the paper-doll panel style (design/inventory/paper-doll/): vanilla's layout and hit boxes
 * kept, the textures replaced by the near-black panel, gold rings, dark slots and small icon-box tabs.
 */
public final class CreativeStyle {
	public static final DollPalette P = DollPalette.REGULAR;
	/** Tab box size; it sits inside vanilla's 26 x 32 tab hit box, flush against the panel. */
	public static final int TAB_W = 26, TAB_H = 23;

	private CreativeStyle() {}

	public static void backdrop(GuiGraphicsExtractor g, int width, int height) {
		g.fill(0, 0, width, height, 0x94000000);
	}

	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Draw.frame(g, P, x, y, w, h, P.panelBg());
	}

	/** Dark slot behind a 16 x 16 item at (x, y). */
	public static void slot(GuiGraphicsExtractor g, int x, int y) {
		Draw.slot(g, P, x, y);
	}

	/** The destroy-item slot: a slot with a dim cross in it. */
	public static void trash(GuiGraphicsExtractor g, int x, int y) {
		Draw.slot(g, P, x, y);
		for (int i = 0; i < 8; i++) {
			g.fill(x + 4 + i, y + 4 + i, x + 5 + i, y + 5 + i, P.tanDark());
			g.fill(x + 11 - i, y + 4 + i, x + 12 - i, y + 5 + i, P.tanDark());
		}
	}

	/** Black box with an edge ring (the player model on the inventory tab). */
	public static void well(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		g.fill(x0, y0, x1, y1, 0xFF030303);
		Draw.ring(g, x0 - 1, y0 - 1, x1 - x0 + 2, y1 - y0 + 2, P.edge());
	}

	/**
	 * A tab as a small icon box on the panel's top or bottom edge. The selected one reaches 2 px into the panel and is
	 * opened into it by {@link #openTab} after the panel is drawn.
	 */
	public static void tab(GuiGraphicsExtractor g, ItemStack icon, int x, int panelTop, int panelBottom, boolean top,
			boolean selected, boolean hovered) {
		int y0 = top ? panelTop - TAB_H + 1 : panelBottom - 1;
		int by = top ? y0 : y0 - (selected ? 2 : 0), bh = TAB_H + (selected ? 2 : 0);
		g.fill(x, by, x + TAB_W, by + bh, selected ? Draw.alpha(P.panelBg(), 250) : P.tabBg());
		Draw.ring(g, x, by, TAB_W, bh, selected ? P.goldDark() : P.edge());
		int iy = top ? y0 + 4 : y0 + 3;
		g.item(icon, x + 5, iy);
		if (!selected && !hovered) g.fill(x + 5, iy, x + 21, iy + 16, Draw.alpha(P.tabBg(), 135));
	}

	/** Cuts the panel's border under the selected tab so the two read as one shape. */
	public static void openTab(GuiGraphicsExtractor g, int x, int panelX, int panelW, int panelTop, int panelBottom, boolean top) {
		int x0 = Math.max(x + 1, panelX + 3), x1 = Math.min(x + TAB_W - 1, panelX + panelW - 3);
		if (top) g.fill(x0, panelTop, x1, panelTop + 3, P.panelBg() | 0xFF000000);
		else g.fill(x0, panelBottom - 3, x1, panelBottom, P.panelBg() | 0xFF000000);
	}

	/** Scrollbar: a dark track like a slot column, the thumb gold while it can scroll. */
	public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int thumbY, boolean enabled, boolean active) {
		g.fill(x - 1, y - 1, x + 13, y + h + 1, P.slotBg());
		Draw.ring(g, x - 1, y - 1, 14, h + 2, P.edge());
		if (enabled) {
			g.fill(x, thumbY, x + 12, thumbY + 15, active ? Draw.lerp(P.goldDark(), P.gold(), 0.3f) : P.goldDark());
			Draw.ring(g, x, thumbY, 12, 15, P.gold());
		} else {
			g.fill(x, thumbY, x + 12, thumbY + 15, P.tabBg());
			Draw.ring(g, x, thumbY, 12, 15, P.edge());
		}
	}

	/** Search field frame around vanilla's borderless edit box at (x, y, w, h). */
	public static void searchFrame(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x - 2, y - 2, x + w + 8, y + h + 1, 0xFF030303);
		Draw.ring(g, x - 2, y - 2, w + 10, h + 3, P.goldDark());
	}

	public static int textColor() {
		return P.value();
	}

	/** Fabric's tab-page arrows (10 x 12 boxes): a small chevron, gold while hovered, dim when there is no page. */
	public static void pageArrow(GuiGraphicsExtractor g, int x, int y, boolean next, boolean active, boolean hovered) {
		int col = !active ? 0xFF3A3631 : hovered ? P.gold() : P.tan();
		int cx = x + 5, cy = y + 6;
		for (int i = 0; i < 4; i++) {
			int dx = next ? cx - 2 + i : cx + 1 - i;
			g.fill(dx, cy - 3 + i, dx + 1, cy + 4 - i, col);
		}
	}
}
