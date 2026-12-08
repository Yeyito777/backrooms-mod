package com.yeyito.backrooms.client.curio;

/** Client side of the curios lane (Stopped Clock, Noclip Compass, Walkie-Talkie, Backpack). */
public final class ClientCurios {
	private ClientCurios() {}

	public static void init() {
		TimeStopFx.init();
		WalkieFx.init();
	}
}
