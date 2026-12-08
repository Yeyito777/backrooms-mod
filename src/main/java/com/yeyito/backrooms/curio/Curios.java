package com.yeyito.backrooms.curio;

/** The curios lane: charms, the Stopped Clock, the Noclip Compass, the Walkie-Talkie, the Backpack and the Crafting Backpack. */
public final class Curios {
	private Curios() {}

	public static void init() {
		Charms.init();
		TimeStop.init();
		NoclipCompass.init();
		Walkie.init();
		CraftingPack.init();
	}
}
