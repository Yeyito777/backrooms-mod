package com.yeyito.backrooms.inventory;

/**
 * Paper-doll screen layout in GUI pixels, relative to the screen's box (design/inventory/paper-doll/1-inventory.png,
 * box origin at mockup (81, 40)). Shared because slot positions live on the menu.
 */
public final class DollLayout {
	public static final int W = 487, H = 278;
	public static final int ARMOR_X = 1, GEAR_X = 157, GEAR_Y = 64, GEAR_STEP = 24;
	public static final int PANEL_X = 219, PANEL_Y = 22, PANEL_W = 268, PANEL_H = 256;
	public static final int TAB_X = 225, TAB_Y = 0, TAB_STEP = 28, TAB_W = 26, TAB_H = 23;
	public static final int GRID_X = 236, GRID_Y = 190, HOTBAR_X = GRID_X + 36, HOTBAR_Y = GRID_Y + 58;
	public static final int INNER_X = PANEL_X + 12, INNER_Y = PANEL_Y + 10, INNER_W = PANEL_W - 24;
	public static final int DOLL_X = 87, DOLL_FEET = 256, DOLL_H = 176;
	public static final int HIDDEN = -2000;

	private DollLayout() {}
}
