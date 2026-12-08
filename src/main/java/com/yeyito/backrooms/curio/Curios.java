package com.yeyito.backrooms.curio;

/** The curios lane: charms, the Stopped Clock, the Noclip Compass, the Walkie-Talkie and the Backpack. */
public final class Curios {
	private Curios() {}

	public static void init() {
		Charms.init();
		TimeStop.init();
		NoclipCompass.init();
		Walkie.init();
	}
}
