package com.yeyito.backrooms.client.inventory;

/** Paper-doll colours (design/tools/pdoll.py LIGHTS). One design; the palette follows the light where the player stands. */
public record DollPalette(int gold, int goldDark, int edge, int tan, int tanDark, int value,
		int panelBg, int ringIn, int slotBg, int tabBg) {
	public static final DollPalette REGULAR = new DollPalette(0xFFC8AA6E, 0xFF4A402C, 0xFF222120, 0xFF9A8F7A, 0xFF6E6658,
			0xFFE8E2D4, argb(244, 7, 7, 8), 0xFF141312, argb(236, 4, 4, 5), argb(225, 5, 5, 6));
	public static final DollPalette LOW = new DollPalette(0xFFB09560, 0xFF362E20, 0xFF161514, 0xFF847B69, 0xFF5A5347,
			0xFFCFC9BC, argb(250, 3, 3, 3), 0xFF0C0B0A, argb(245, 2, 2, 2), argb(235, 2, 2, 2));

	public static final int GOOD = 0xFF7FC85F, WARN = 0xFFE0A03A, BAD = 0xFFE04B3B, SANITY = 0xFF8E6CE8;

	public static int argb(int a, int r, int g, int b) {
		return a << 24 | r << 16 | g << 8 | b;
	}
}
