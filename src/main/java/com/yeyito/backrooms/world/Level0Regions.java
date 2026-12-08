package com.yeyito.backrooms.world;

import com.yeyito.backrooms.world.Level0Layout.Region;
import com.yeyito.backrooms.world.Level0Props.Dir;
import com.yeyito.backrooms.world.Level0Props.Kind;
import com.yeyito.backrooms.world.Level0Props.Prop;

/**
 * What makes each of Level 0's regions ({@link Level0Layout#region}) look like itself, beyond the layout's own biases
 * (wet floors, dark ceilings, decay): a pure function of the layout like {@link Level0Props}, which asks it first for
 * every room's feature. A room follows its region's rules with odds equal to the region's weight at its centre, so
 * rooms near a border are a mix and a region's middle is unmistakable; otherwise it is furnished like plain Level 0.
 *
 * <ul>
 * <li>OFFICE: cubicle farms in the big rooms (rows of 2x2 or 3x3 cubicles back to back, a desk, chair and often a
 *     computer in each), filing cabinet rows along walls, office corners; a grey office carpet.</li>
 * <li>STORAGE: crates stacked up to three high along walls, chain-link cages along a wall with crates inside, box
 *     heaps, sawhorses, workshops (a workbench and toolbox).</li>
 * <li>FLOODED: mostly empty rooms over wet carpet and standing water; leaking ceiling tiles drip.</li>
 * <li>DEAD: mostly empty, dark rooms; the odd desk with its computer still glowing.</li>
 * <li>OLD: furnished like plain Level 0; its difference is the shell (worn wallpaper, broken tiles, thin walls).</li>
 * </ul>
 */
public final class Level0Regions {
	private final Level0Props p;
	private final Level0Layout l;

	Level0Regions(Level0Props props) {
		this.p = props;
		this.l = props.layout();
	}

	// ---- the shell ----

	/** Old regions' wallpaper is the worn kind, a whole column at a time (so it never checkers with the yellow). */
	public boolean wornWall(int x, int z, int y) {
		double o = l.weight(Region.OLD, x, z);
		return o > 0 && l.roll(95, x, z) < 1.1 * o;
	}

	/** Office rooms are carpeted grey (a whole room at a time; a lattice column goes with the room on its high side). */
	public boolean officeCarpet(int x, int z) {
		int[] room = l.room(x, z);
		if (room == null) room = l.room(x + 1, z + 1);
		if (room == null) return false;
		int cx = room[0] + room[1] / 2, cz = room[2] + room[3] / 2;
		if (l.region(cx, cz) != Region.OFFICE) return false;
		return l.roll(94, room[0], room[2]) < Math.sqrt(l.regionWeight(cx, cz));
	}

	/** A stained ceiling tile dripping water, over wet floor in a flooded region (a plain tile otherwise). */
	public boolean leaking(int x, int z) {
		double f = l.weight(Region.FLOODED, x, z);
		if (f == 0 || l.wall(x, z) || l.ceiling(x, z) != Level0Layout.Ceiling.TILE) return false;
		Level0Layout.Floor floor = l.floor(x, z);
		if (floor == Level0Layout.Floor.CARPET) return false;
		return l.roll(92, x, z) < 0.07 * f;
	}

	// ---- room features ----

	/** Places the region's feature for this room into {@code out}; false when the room is left to the plain rules. */
	boolean roomFeature(Prop[] out, int x, int z, int[] room) {
		int x0 = room[0], z0 = room[2];
		int cx = x0 + room[1] / 2, cz = z0 + room[3] / 2;
		Region region = l.region(cx, cz);
		if (region == Region.PLAIN || region == Region.OLD || l.roll(90, x0, z0) >= l.regionWeight(cx, cz)) return false;
		double r = l.roll(91, x0, z0);
		switch (region) {
			case OFFICE -> office(out, x, z, room, r);
			case STORAGE -> storage(out, x, z, room, r);
			case FLOODED -> sparse(out, x, z, room, r, 0.02, 0.04, 0.07);
			case DEAD -> sparse(out, x, z, room, r, 0.16, 0.20, 0.22);
			default -> { return false; }
		}
		if (out[1] == null && Math.min(room[1], room[3]) < 8) clutter(out, x, z, room, region);   // never in a cubicle farm's aisle
		return true;
	}

	/**
	 * Odds and ends along the walls of corridors and small rooms, so a region shows even where its rooms are bare: crate
	 * stacks and boxes in storage, filing cabinets and boxes in offices. Only against the room's low-x or low-z wall, so
	 * two never face each other across a corridor.
	 */
	private void clutter(Prop[] out, int x, int z, int[] room, Region region) {
		if (x != room[0] + 1 && z != room[2] + 1) return;
		double r = l.roll(115, x, z);
		if (region == Region.STORAGE) {
			if (r < 0.16) stack(out, x, z);
			else if (r < 0.24 && hugsWalls(x, z)) out[1] = new Prop(Kind.BOX, Dir.HORIZONTAL[(int) (l.roll(41, x, z) * 4)], l.roll(112, x, z));
		} else if (region == Region.OFFICE) {
			if (r < 0.035 && hugsWalls(x, z)) out[1] = new Prop(Kind.FILING_CABINET, awayFromWall(x, z, room), 0);
			else if (r < 0.05 && hugsWalls(x, z)) out[1] = new Prop(Kind.BOX, Dir.HORIZONTAL[(int) (l.roll(41, x, z) * 4)], l.roll(112, x, z));
		}
	}

	/** Facing out of the room from its low-x or low-z wall. */
	private static Dir awayFromWall(int x, int z, int[] room) {
		return x == room[0] + 1 ? Dir.EAST : Dir.SOUTH;
	}

	/** A corner of the room's interior and the directions away from its two walls: {cx, cz, awayX index, awayZ index}. */
	private Corner corner(int[] room, int salt) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		int c = (int) (l.roll(salt, x0, z0) * 4);
		return new Corner((c & 1) == 0 ? x0 + 1 : x0 + xl - 1, (c & 2) == 0 ? z0 + 1 : z0 + zl - 1,
				(c & 1) == 0 ? Dir.EAST : Dir.WEST, (c & 2) == 0 ? Dir.SOUTH : Dir.NORTH);
	}

	private record Corner(int x, int z, Dir awayX, Dir awayZ) {}

	private void office(Prop[] out, int x, int z, int[] room, double r) {
		int xl = room[1], zl = room[2 + 1];
		if (xl < 4 || zl < 4) return;
		if (r < 0.8 && cubicles(out, x, z, room)) return;
		r = l.roll(96, room[0], room[2]);
		Corner c = corner(room, 2);
		if (r < 0.30) p.office(out, x, z, c.x, c.z, c.awayX, c.awayZ);
		else if (r < 0.62) {
			// a row of filing cabinets on the wall across from an office corner
			filingRow(out, x, z, room, c.awayZ == Dir.SOUTH ? Dir.NORTH : Dir.SOUTH);
			if (r < 0.48) p.office(out, x, z, c.x, c.z, c.awayX, c.awayZ);
		} else if (r < 0.72) {
			filingRow(out, x, z, room, c.awayX == Dir.EAST ? Dir.WEST : Dir.EAST);
			p.breakRoom(out, x, z, c.x, c.z, c.awayX, c.awayZ);
		} else if (r < 0.80) p.pile(out, x, z, c.x, c.z, c.awayX, c.awayZ, Kind.BOX, room[0], room[2]);
		else if (r < 0.82) p.workshop(out, x, z, c.x, c.z, c.awayX, c.awayZ);
	}

	private void storage(Prop[] out, int x, int z, int[] room, double r) {
		int xl = room[1], zl = room[3];
		if (xl < 4 || zl < 4) return;
		Corner c = corner(room, 2);
		if (r < 0.24) {
			if (!cage(out, x, z, room)) crateRows(out, x, z, room);
		} else if (r < 0.48) crateRows(out, x, z, room);
		else if (r < 0.64) heap(out, x, z, c, Kind.BOX, 3, 2);
		else if (r < 0.74) heap(out, x, z, c, Kind.CRATE, 3, 3);
		else if (r < 0.82) p.sawhorses(out, x, z, room);
		else if (r < 0.88 && xl >= 5 && zl >= 5) p.fence(out, x, z, room);
		else if (r < 0.91) p.workshop(out, x, z, c.x, c.z, c.awayX, c.awayZ);
	}

	/** Mostly empty rooms: an office corner below {@code office}, a box pile below {@code boxes}, sawhorses below {@code saw}. */
	private void sparse(Prop[] out, int x, int z, int[] room, double r, double office, double boxes, double saw) {
		if (room[1] < 4 || room[3] < 4) return;
		Corner c = corner(room, 2);
		if (r < office) p.office(out, x, z, c.x, c.z, c.awayX, c.awayZ);
		else if (r < boxes) p.pile(out, x, z, c.x, c.z, c.awayX, c.awayZ, Kind.BOX, room[0], room[2]);
		else if (r < saw) p.sawhorses(out, x, z, room);
	}

	// ---- office ----

	/**
	 * A cubicle farm filling a big room, leaving a one-block aisle along the walls (so every doorway stays reachable)
	 * and two-block aisles between pods. A pod is two rows of cubicles back to back on a shared spine partition, open
	 * on their outer side; side partitions run from the spine to the opening. Each cubicle (2x2 or 3x3 inside) has a
	 * desk against the spine facing the opening, a chair at it and usually a computer; a few are cleared out. False
	 * when the room is too small for two pods' worth of cubicles.
	 */
	private boolean cubicles(Prop[] out, int x, int z, int[] room) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		boolean alongX = xl >= zl;   // spines run along the room's long axis
		int aStart = (alongX ? x0 : z0) + 2, aLen = (alongX ? xl : zl) - 3;
		int bStart = (alongX ? z0 : x0) + 2, bLen = (alongX ? zl : xl) - 3;
		int s = l.roll(97, x0, z0) < 0.5 && fits(aLen, bLen, 3) ? 3 : 2;
		if (!fits(aLen, bLen, s)) return false;
		int pitch = s + 1, depth = 2 * s + 1, period = depth + 2;
		int n = (aLen - 1) / pitch, m = (bLen + 2) / period;
		int a0 = aStart + (aLen - (n * pitch + 1)) / 2;
		int b0 = bStart + (bLen - (m * period - 2)) / 2;
		int a = alongX ? x : z, b = alongX ? z : x;
		int ia = a - a0, ib = b - b0;
		if (ia < 0 || ia > n * pitch || ib < 0) return true;
		int pod = ib / period, ob = ib % period;
		if (pod >= m || ob >= depth) return true;
		if (ob == s || ia % pitch == 0) {
			out[1] = new Prop(Kind.PARTITION, Dir.SOUTH, 0);
			return true;
		}
		// inside a cubicle: u along the spine (0..s-1), v out from the spine (0..s-1)
		boolean low = ob < s;
		int u = ia % pitch - 1, v = low ? s - 1 - ob : ob - s - 1;
		int cubA = a0 + (ia / pitch) * pitch, cubB = b0 + pod * period + (low ? 0 : s + 1);
		int ka = alongX ? cubA : cubB, kb = alongX ? cubB : cubA;   // the cubicle's key (x, z)
		double fate = l.roll(98, ka, kb);
		if (fate < 0.12) return true;   // cleared out
		Dir front = alongX ? (low ? Dir.NORTH : Dir.SOUTH) : (low ? Dir.WEST : Dir.EAST);
		int deskU = s == 3 ? 1 : (l.roll(99, ka, kb) < 0.5 ? 0 : 1);
		if (v == 0 && u == deskU) {
			out[1] = new Prop(Kind.DESK, front, 0);
			if (fate < 0.82) out[2] = new Prop(Kind.COMPUTER, front, l.roll(30, x, z));
		} else if (v == 0 && s == 3 && u == (l.roll(100, ka, kb) < 0.5 ? 0 : 2) && fate > 0.55) {
			out[1] = new Prop(Kind.DESK, front, 0);   // an L of desk along the spine
		} else if (v == 0 && fate > 0.7) {
			out[1] = new Prop(Kind.FILING_CABINET, front, 0);
		} else if (v == 1 && u == deskU && fate < 0.93) {
			double turn = l.roll(31, x, z);
			Dir seat = turn < 0.6 ? front.opposite() : turn < 0.8 ? front.opposite().clockwise() : front.clockwise();
			out[1] = new Prop(Kind.CHAIR, seat, 0);
		}
		return true;
	}

	/** Room for two cubicles along and one pod across, with cubicles s wide inside. */
	private static boolean fits(int aLen, int bLen, int s) {
		return (aLen - 1) / (s + 1) >= 2 && bLen >= 2 * s + 1;
	}

	/** Filing cabinets standing along the wall on side {@code side} of the room (the wall the cabinets' backs are to). */
	private void filingRow(Prop[] out, int x, int z, int[] room, Dir side) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		boolean alongX = side == Dir.NORTH || side == Dir.SOUTH;
		int line = switch (side) {
			case NORTH -> z0 + 1; case SOUTH -> z0 + zl - 1; case WEST -> x0 + 1; default -> x0 + xl - 1;
		};
		if ((alongX ? z : x) != line) return;
		int start = alongX ? x0 : z0, len = alongX ? xl : zl;
		int k = (alongX ? x : z) - start;
		int first = 1 + (int) (l.roll(101, x0, z0) * 2), count = 3 + (int) (l.roll(102, x0, z0) * 4);
		if (k < first || k >= Math.min(len, first + count)) return;
		if (l.roll(103, x, z) < 0.08 || !hugsWalls(x, z)) return;
		out[1] = new Prop(Kind.FILING_CABINET, side.opposite(), 0);
	}

	// ---- storage ----

	/**
	 * Crates stacked along one wall (or two facing walls), one to three high, the top of a stack sometimes a
	 * cardboard box; gaps here and there.
	 */
	private void crateRows(Prop[] out, int x, int z, int[] room) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		boolean alongX = l.roll(104, x0, z0) < 0.5;
		boolean both = l.roll(105, x0, z0) < 0.45;
		boolean onLow = alongX ? z == z0 + 1 : x == x0 + 1, onHigh = alongX ? z == z0 + zl - 1 : x == x0 + xl - 1;
		boolean lowSide = l.roll(106, x0, z0) < 0.5;
		if (!(onLow && (both || lowSide)) && !(onHigh && (both || !lowSide))) return;
		stack(out, x, z);
	}

	/** One stack of 0-3 crates where nothing next to it is a doorway. */
	private void stack(Prop[] out, int x, int z) {
		if (!hugsWalls(x, z)) return;
		double h = l.roll(107, x, z);
		int height = h < 0.14 ? 0 : h < 0.32 ? 1 : h < 0.66 ? 2 : 3;
		height = Math.min(height, p.top(x, z) - 1);
		for (int y = 1; y <= height; y++) {
			boolean box = y == height && y > 1 && l.roll(108 + y, x, z) < 0.25;
			Dir facing = Dir.HORIZONTAL[(int) (l.roll(41 + y, x, z) * 4)];
			out[y] = new Prop(box ? Kind.BOX : Kind.CRATE, facing, l.roll(112 + y, x, z));
		}
	}

	/**
	 * A chain-link cage along one wall: a fence three blocks out from it, wall to wall, with a one-block gap to walk
	 * in by; crates stacked against the wall inside. False when the room is too shallow for it (then it gets crate rows).
	 */
	private boolean cage(Prop[] out, int x, int z, int[] room) {
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		int side = (int) (l.roll(109, x0, z0) * 4);   // 0: west wall, 1: east, 2: north, 3: south
		boolean alongZ = side < 2;   // the fence runs along z (against an x wall)
		int depth = alongZ ? xl : zl, len = alongZ ? zl : xl;
		if (depth < 7 || len < 4) return false;
		int wallLine = switch (side) { case 0 -> x0; case 1 -> x0 + xl; case 2 -> z0; default -> z0 + zl; };
		int sign = side % 2 == 0 ? 1 : -1;
		int across = (alongZ ? x : z) - wallLine, along = (alongZ ? z : x) - (alongZ ? z0 : x0);
		int dist = across * sign;   // blocks out from the caged wall
		if (dist == 3) {
			int gap = 1 + (int) (l.roll(110, x0, z0) * (len - 1));
			if (along == gap || !hugsWalls(x, z)) return true;
			for (int y = 1; y <= Math.min(p.top(x, z), 4); y++) out[y] = new Prop(Kind.CHAIN_FENCE, alongZ ? Dir.EAST : Dir.SOUTH, 0);
		} else if (dist == 1) stack(out, x, z);
		return true;
	}

	/** A heap of {@code kind} in a corner, w x d, piled up to three high near the corner and lower away from it. */
	private void heap(Prop[] out, int x, int z, Corner c, Kind kind, int w, int d) {
		int i = (x - c.x) * c.awayX.dx, j = (z - c.z) * c.awayZ.dz;
		if (i < 0 || j < 0 || i >= w || j >= d) return;
		if (!hugsWalls(x, z)) return;
		double v = l.roll(40, x, z);
		if (i + j > 0 && v > 0.85 - 0.18 * (i + j)) return;
		int height = Math.min(p.top(x, z) - 1, Math.max(1, 3 - (i + j) / 2 - (l.roll(42, x, z) < 0.4 ? 1 : 0)));
		for (int y = 1; y <= height; y++) out[y] = new Prop(kind, Dir.HORIZONTAL[(int) (l.roll(43 + y, x, z) * 4)], v);
	}

	/**
	 * Safe to block: every lattice column beside it is wall, so a prop here never stands in a doorway's mouth or a gap
	 * in the room's walls.
	 */
	private boolean hugsWalls(int x, int z) {
		for (Dir d : Dir.HORIZONTAL) {
			int nx = x + d.dx, nz = z + d.dz;
			if (l.room(nx, nz) == null && !l.wall(nx, nz)) return false;
		}
		return true;
	}
}
