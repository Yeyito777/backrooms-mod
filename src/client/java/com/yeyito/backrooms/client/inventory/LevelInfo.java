package com.yeyito.backrooms.client.inventory;

import java.util.List;

/** What the Level tab shows. Levels don't exist yet, so everything reads as the Lobby with no known exits. */
record LevelInfo(int number, String name, List<Exit> exits) {
	record Exit(String name, String status, int color) {}

	static LevelInfo current() {
		return new LevelInfo(0, "The Lobby", List.of());
	}
}
