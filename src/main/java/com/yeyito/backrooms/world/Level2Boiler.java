package com.yeyito.backrooms.world;

import static com.yeyito.backrooms.world.Level2Layout.BOILER_MAX;
import static com.yeyito.backrooms.world.Level2Layout.BOILER_MID;
import static com.yeyito.backrooms.world.Level2Layout.BOILER_MIN;

/**
 * The boiler room in the middle of every Level 2 sector, laid out in a canonical frame with its door in the west
 * wall and turned to the sector's door side. Inside: a riveted drum with a glowing firebox facing the door, the three
 * lines' trunks coming through the other walls into it, a flue up to the ceiling, red lamps along the walls, the key
 * cage in front of the firebox, and an iron door with an exit sign in the far wall. Pure like {@link Level2Layout}.
 */
public final class Level2Boiler {
	/** The key cage, canonical sector-local. */
	public static final int CAGE_X = 56, CAGE_Z = 64;
	/** The exit door against the far wall, canonical sector-local (lower half at FLOOR_Y + 1). */
	public static final int EXIT_X = BOILER_MAX - 1, EXIT_Z = BOILER_MID;

	private Level2Boiler() {}

	/** What stands at a canonical column inside the room at height y (FLOOR_Y + 1 and up). */
	public enum Part { AIR, SHELL, FIREBOX, CAGE, EXIT_DOOR_LOWER, EXIT_DOOR_UPPER, EXIT_SIGN, RED_LAMP, FLUE }

	/** Sector-local canonical (cx, cz) -> world {x, z}. */
	public static int[] toWorld(Level2Layout.Sector s, int cx, int cz) {
		int x = cx, z = cz;
		for (int k = 0; k < s.doorSide; k++) {
			int t = x;
			x = 2 * BOILER_MID - z;
			z = t;
		}
		return new int[] {s.originX() + x, s.originZ() + z};
	}

	/** World (x, z) -> sector-local canonical {cx, cz}. */
	public static int[] toCanonical(Level2Layout.Sector s, int wx, int wz) {
		int x = wx - s.originX(), z = wz - s.originZ();
		for (int k = 0; k < s.doorSide; k++) {
			int t = z;
			z = 2 * BOILER_MID - x;
			x = t;
		}
		return new int[] {x, z};
	}

	/** Turns a canonical facing (W, N, E, S) into the world's for this sector. */
	public static int facing(Level2Layout.Sector s, int canonical) {
		return (canonical + s.doorSide) % 4;
	}

	static boolean shell(int cx, int cz, int y) {
		int ax = Math.abs(cx - BOILER_MID), az = Math.abs(cz - BOILER_MID);
		int m = Math.max(ax, az), d = ax + az;
		int rel = y - Level2Layout.FLOOR_Y;
		if (rel >= 1 && rel <= 7) return m <= 4 && d <= 6;
		if (rel == 8) return m <= 3 && d <= 4;
		return false;
	}

	/** The part at canonical (cx, cz), height y, inside the room. */
	public static Part part(int cx, int cz, int y) {
		int rel = y - Level2Layout.FLOOR_Y;
		if (shell(cx, cz, y)) {
			if (cx == BOILER_MID - 4 && Math.abs(cz - BOILER_MID) <= 1 && rel <= 2) return Part.FIREBOX;
			return Part.SHELL;
		}
		if (cx == BOILER_MID && cz == BOILER_MID && rel >= 9) return Part.FLUE;
		if (cx == CAGE_X && cz == CAGE_Z && rel == 1) return Part.CAGE;
		if (cx == EXIT_X && cz == EXIT_Z) {
			if (rel == 1) return Part.EXIT_DOOR_LOWER;
			if (rel == 2) return Part.EXIT_DOOR_UPPER;
			if (rel == 3) return Part.EXIT_SIGN;
		}
		if (rel == 5 && redLamp(cx, cz) >= 0) return Part.RED_LAMP;
		return Part.AIR;
	}

	/** A red lamp on the wall at canonical (cx, cz), height FLOOR_Y + 5: its facing (into the room), or -1. */
	public static int redLamp(int cx, int cz) {
		int lo = BOILER_MIN + 1, hi = BOILER_MAX - 1;
		boolean along = (cx - lo) % 7 == 3, alongZ = (cz - lo) % 7 == 3;
		if (cx == lo && alongZ) return Level2Layout.EAST;
		if (cx == hi && alongZ) return Level2Layout.WEST;
		if (cz == lo && along) return Level2Layout.SOUTH;
		if (cz == hi && along) return Level2Layout.NORTH;
		return -1;
	}

	/** Grating on the floor in a ring around the drum and along the walls; concrete between. */
	public static boolean grate(int cx, int cz) {
		int ax = Math.abs(cx - BOILER_MID), az = Math.abs(cz - BOILER_MID);
		int m = Math.max(ax, az);
		return m >= 5 && m <= 7 || m >= 12;
	}

	/**
	 * Pipes in the room's walls and inside it, at PIPE_Y: each line's trunk goes through its wall and on, straight, to
	 * the drum. World coordinates in, {colour, 1} or null out.
	 */
	static int[] pipe(Level2Layout layout, Level2Layout.Sector s, int x, int z) {
		for (Level2Layout.Line line : s.lines) {
			int[] wall = inlet(s, line);
			int[] in = step(line.side ^ 2);
			for (int k = 0; k < 20; k++) {
				int px = wall[0] + in[0] * k, pz = wall[1] + in[1] * k;
				int[] c = toCanonical(s, px, pz);
				if (shell(c[0], c[1], Level2Layout.PIPE_Y)) break;
				if (px == x && pz == z) return new int[] {line.colour, 1};
			}
		}
		return null;
	}

	/** Where a line's trunk goes through the boiler room's wall (world {x, z}). */
	public static int[] inlet(Level2Layout.Sector s, Level2Layout.Line line) {
		int[] r = ring(s, line.side);
		int[] in = step(line.side ^ 2);
		return new int[] {r[0] + in[0] * 5, r[1] + in[1] * 5};
	}

	static int[] ring(Level2Layout.Sector s, int side) {
		int m = s.rows[side];
		int i = switch (side) { case Level2Layout.WEST -> 5; case Level2Layout.EAST -> 10; default -> m; };
		int j = switch (side) { case Level2Layout.NORTH -> 5; case Level2Layout.SOUTH -> 10; default -> m; };
		return new int[] {s.originX() + i * Level2Layout.GRID + 4, s.originZ() + j * Level2Layout.GRID + 4};
	}

	static int[] step(int dir) {
		return switch (dir) { case 0 -> new int[] {-1, 0}; case 1 -> new int[] {0, -1}; case 2 -> new int[] {1, 0}; default -> new int[] {0, 1}; };
	}
}
