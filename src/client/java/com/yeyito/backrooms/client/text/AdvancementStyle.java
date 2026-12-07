package com.yeyito.backrooms.client.text;

import com.yeyito.backrooms.client.inventory.DollPalette;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;

/**
 * Advancements in the inventory's panel style: the window as the near-black panel with gold rings and studs, tabs as
 * icon boxes on its edges, the tree on a dark grid, frames as dark slots (gold ring once obtained; goals with cut
 * corners, challenges with gold studs), hover bars as dark strips.
 */
public final class AdvancementStyle {
	public static final DollPalette P = DollPalette.REGULAR;
	public static final int W = 252, H = 140, IN_X = 9, IN_Y = 18, IN_W = 234, IN_H = 113;
	public static final int GRID_BG = 0xFF0A0A0B, GRID_LINE = 0xFF141413;

	private AdvancementStyle() {}

	public static void ring(GuiGraphicsExtractor g, int x, int y, int w, int h, int col) {
		g.fill(x, y, x + w, y + 1, col);
		g.fill(x, y + h - 1, x + w, y + h, col);
		g.fill(x, y + 1, x + 1, y + h - 1, col);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, col);
	}

	/** The window: panel strips around the tree (drawn after it, so the inside stays open), rings, studs. */
	public static void window(GuiGraphicsExtractor g, int x, int y) {
		int bg = P.panelBg() | 0xFF000000;
		g.fill(x, y, x + W, y + IN_Y, bg);
		g.fill(x, y + IN_Y + IN_H, x + W, y + H, bg);
		g.fill(x, y + IN_Y, x + IN_X, y + IN_Y + IN_H, bg);
		g.fill(x + IN_X + IN_W, y + IN_Y, x + W, y + IN_Y + IN_H, bg);
		ring(g, x, y, W, H, 0xFF000000);
		ring(g, x + 1, y + 1, W - 2, H - 2, P.goldDark());
		ring(g, x + 2, y + 2, W - 4, H - 4, P.ringIn());
		int[][] corners = {{x + 1, y + 1}, {x + W - 2, y + 1}, {x + 1, y + H - 2}, {x + W - 2, y + H - 2}};
		for (int[] c : corners) {
			g.fill(c[0] - 1, c[1], c[0] + 2, c[1] + 1, P.gold());
			g.fill(c[0], c[1] - 1, c[0] + 1, c[1] + 2, P.gold());
		}
		ring(g, x + IN_X - 1, y + IN_Y - 1, IN_W + 2, IN_H + 2, P.edge());
	}

	/** One background tile of the tree (16 x 16): dark with a faint grid line on its top and left. */
	public static void tile(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y, x + 16, y + 16, GRID_BG);
		g.fill(x, y, x + 16, y + 1, GRID_LINE);
		g.fill(x, y + 1, x + 1, y + 16, GRID_LINE);
	}

	/**
	 * A tab box on the window's edge. Unselected tabs stop at the panel; the selected one runs 3 px into it over the
	 * border, in the panel's colour, so the two read as one shape.
	 */
	public static void tab(GuiGraphicsExtractor g, AdvancementTabType type, int tx, int ty, boolean selected, boolean hovered) {
		int w = type.getWidth(), h = type.getHeight();
		int x0 = tx, y0 = ty, x1 = tx + w, y1 = ty + h;
		// vanilla's tab rects overlap the window by 4 px on the side they sit on
		switch (type) {
			case ABOVE -> y1 = selected ? ty + h - 1 : ty + h - 4;
			case BELOW -> y0 = selected ? ty + 1 : ty + 4;
			case LEFT -> x1 = selected ? tx + w - 1 : tx + w - 4;
			case RIGHT -> x0 = selected ? tx + 1 : tx + 4;
		}
		switch (type) {
			case ABOVE -> y0 += 2;
			case BELOW -> y1 -= 2;
			case LEFT -> x0 += 2;
			case RIGHT -> x1 -= 2;
		}
		x0 += type == AdvancementTabType.ABOVE || type == AdvancementTabType.BELOW ? 1 : 0;
		x1 -= type == AdvancementTabType.ABOVE || type == AdvancementTabType.BELOW ? 1 : 0;
		g.fill(x0, y0, x1, y1, selected ? P.panelBg() | 0xFF000000 : P.tabBg() | 0xFF000000);
		int col = selected ? P.goldDark() : hovered ? P.tanDark() : P.edge();
		switch (type) {
			case ABOVE -> {
				g.fill(x0, y0, x1, y0 + 1, col);
				g.fill(x0, y0, x0 + 1, y1, col);
				g.fill(x1 - 1, y0, x1, y1, col);
			}
			case BELOW -> {
				g.fill(x0, y1 - 1, x1, y1, col);
				g.fill(x0, y0, x0 + 1, y1, col);
				g.fill(x1 - 1, y0, x1, y1, col);
			}
			case LEFT -> {
				g.fill(x0, y0, x0 + 1, y1, col);
				g.fill(x0, y0, x1, y0 + 1, col);
				g.fill(x0, y1 - 1, x1, y1, col);
			}
			case RIGHT -> {
				g.fill(x1 - 1, y0, x1, y1, col);
				g.fill(x0, y0, x1, y0 + 1, col);
				g.fill(x0, y1 - 1, x1, y1, col);
			}
		}
	}

	/** Dims an unselected tab's icon, like the creative tabs. */
	public static void dimIcon(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y, x + 16, y + 16, 0x87050506);
	}

	/** An advancement's 26 x 26 frame. kind: 0 task, 1 goal, 2 challenge. */
	public static void frame(GuiGraphicsExtractor g, int x, int y, int kind, boolean obtained) {
		int fill = obtained ? 0xFF16130D : 0xFF060606;
		int ring = obtained ? P.gold() : P.edge();
		g.fill(x + 1, y + 1, x + 25, y + 25, fill);
		ring(g, x, y, 26, 26, 0xFF000000);
		ring(g, x + 1, y + 1, 24, 24, ring);
		ring(g, x + 2, y + 2, 22, 22, obtained ? P.goldDark() : P.ringIn());
		if (kind == 1) {
			// goal: corners cut
			int[][] c = {{x, y}, {x + 24, y}, {x, y + 24}, {x + 24, y + 24}};
			for (int[] p : c) g.fill(p[0], p[1], p[0] + 2, p[1] + 2, 0xFF000000);
			g.fill(x + 2, y + 2, x + 3, y + 3, ring);
			g.fill(x + 23, y + 2, x + 24, y + 3, ring);
			g.fill(x + 2, y + 23, x + 3, y + 24, ring);
			g.fill(x + 23, y + 23, x + 24, y + 24, ring);
		} else if (kind == 2) {
			// challenge: studs on the corners
			int stud = obtained ? P.gold() : P.goldDark();
			int[][] c = {{x + 1, y + 1}, {x + 24, y + 1}, {x + 1, y + 24}, {x + 24, y + 24}};
			for (int[] p : c) {
				g.fill(p[0] - 1, p[1], p[0] + 2, p[1] + 1, stud);
				g.fill(p[0], p[1] - 1, p[0] + 1, p[1] + 2, stud);
			}
		}
	}

	/** The hover title bar (obtained part warm, the rest dark). */
	public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean obtained) {
		g.fill(x, y, x + w, y + h, obtained ? 0xFF221D12 : 0xFF0E0E0F);
		g.fill(x, y, x + w, y + 1, obtained ? P.goldDark() : P.edge());
		g.fill(x, y + h - 1, x + w, y + h, obtained ? P.goldDark() : P.edge());
	}

	/** The hover description box. */
	public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, P.panelBg() | 0xFF000000);
		ring(g, x, y, w, h, P.edge());
	}

	public static int line() {
		return P.tanDark();
	}

	public static int title() {
		return P.gold();
	}

	/** A dark 18 x 18 slot box at (x, y) (statistics' item slots and sort headers). */
	public static void slot(GuiGraphicsExtractor g, int x, int y, boolean lit) {
		g.fill(x, y, x + 18, y + 18, P.slotBg() | 0xFF000000);
		ring(g, x, y, 18, 18, lit ? P.goldDark() : P.edge());
	}
}
