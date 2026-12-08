package com.yeyito.backrooms.world;

/**
 * What a generated Level 2 container holds: a table per kind of place (data/backrooms/loot_table/chests/level_2/,
 * written by tools/level2loot/gen.py), unpacked the first time someone opens it. The landing's crate always holds a
 * valve key and patches, so the level's verb is in hand from the first minute.
 */
public final class Level2Loot {
	public static final int LANDING = 0, LOCKER = 1, STASH = 2, TOOLBOX = 3;
	private static final String[] NAMES = {"landing", "locker", "stash", "toolbox"};

	private Level2Loot() {}

	/** The loot table id path for a kind ("chests/level_2/NAME"). */
	public static String table(int kind) {
		return "chests/level_2/" + NAMES[kind];
	}

	public static long seed(Level2Layout l, int x, int y, int z) {
		return l.random(70 + y, x, z);
	}
}
