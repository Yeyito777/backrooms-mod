package com.yeyito.backrooms.world;

/**
 * What stands in Level 0's rooms besides the shell: a pure function of the layout like {@link Level0Layout}, so each
 * column decides its own props and multi-block arrangements line up across chunk borders. Rare by design: most of
 * Level 0 is empty rooms.
 *
 * <ul>
 * <li>Room features (one per room at most): an abandoned office corner (filing cabinet, desk, computer, chair, maybe a
 *     mini fridge), a pile of crates, scattered cardboard boxes, a chain-link fence across the room, sawhorse
 *     barricades, a break-room corner (fridge and a counter).</li>
 * <li>Workshops: a workbench against a wall, often a toolbox on it and a crate in the corner beside it. Rare in
 *     plain rooms, likelier in storage and office regions; one always stands {@value #STARTER_MIN}-{@value #STARTER_MAX}
 *     blocks from the spawn, out of its sight ({@link #starter}).</li>
 * <li>Doorways: boarded up, a locked door (1-wide doorways), or an exit sign hanging in them.</li>
 * <li>Walls and ceiling: outlets at skirting height, air vents, wet floor signs at the edge of soaked carpet, broken
 *     ceiling tiles with the pieces on the floor, peeling wallpaper (bunched where the decay field is high), and the
 *     rare missing tile in a dim spot (the Dangler's hole).</li>
 * </ul>
 */
public final class Level0Props {
	public enum Kind {
		CRATE, BOX, FILING_CABINET, DESK, COMPUTER, CHAIR, CHAIN_FENCE, BARRICADE, SAWHORSE, WET_SIGN, OUTLET,
		AIR_VENT, EXIT_SIGN, LOCKED_DOOR_LOWER, LOCKED_DOOR_UPPER, LINTEL, FALLEN_TILE, FRIDGE_LOWER, FRIDGE_UPPER, MINI_FRIDGE,
		/** A cubicle partition (one block, 1.5 tall), joining its neighbours like a pane. */
		PARTITION,
		/** A work table (opens the workbench screen) and the toolbox standing on it. */
		WORKBENCH, TOOLBOX
	}

	/** Horizontal directions plus up/down; dx/dz is the step. */
	public enum Dir {
		SOUTH(0, 1), WEST(-1, 0), NORTH(0, -1), EAST(1, 0), UP(0, 0), DOWN(0, 0);

		public final int dx, dz;

		Dir(int dx, int dz) {
			this.dx = dx;
			this.dz = dz;
		}

		Dir opposite() {
			return switch (this) {
				case SOUTH -> NORTH; case NORTH -> SOUTH; case EAST -> WEST; case WEST -> EAST; case UP -> DOWN; case DOWN -> UP;
			};
		}

		Dir clockwise() {
			return switch (this) {
				case SOUTH -> WEST; case WEST -> NORTH; case NORTH -> EAST; case EAST -> SOUTH; default -> this;
			};
		}

		static final Dir[] HORIZONTAL = {SOUTH, WEST, NORTH, EAST};
	}

	/**
	 * One prop. {@code facing} is where its front looks: away from the wall for wall-mounted things, DOWN for a vent
	 * on the ceiling; for doors and barricades in a doorway, one of the two directions through it. {@code variant} is
	 * a free roll in [0, 1) for blocks with a choice (a door's hinge side, a computer left on); for EXIT_SIGN it is
	 * 1 when the sign hangs from the ceiling and 0 when it is on a wall.
	 */
	public record Prop(Kind kind, Dir facing, double variant) {}

	/**
	 * The top open block of a column, counted from its floor (props are laid out floor-relative: index 1 stands on the
	 * floor, {@code top} is under the ceiling).
	 */
	int top(int x, int z) {
		return l.ceilingY(x, z) - l.floorY(x, z) - 1;
	}

	private final Level0Layout l;
	private final Level0Landmarks landmarks;
	private final Level0Regions regions;

	public Level0Props(Level0Layout layout) {
		this.l = layout;
		this.landmarks = new Level0Landmarks(layout);
		this.regions = new Level0Regions(this);
	}

	public Level0Layout layout() { return l; }

	public Level0Landmarks landmarks() { return landmarks; }
	/** The region rules: room features, worn walls, office carpet, leaking tiles. */
	public Level0Regions regions() { return regions; }

	/**
	 * Props in the open column (x, z), indexed by y (nothing at or under the floor, nor at the ceiling); null = air.
	 * Nothing stands on a carpet step.
	 */
	public Prop[] column(int x, int z) {
		Prop[] out = baseColumn(x, z);
		int[] s = starter();
		if (s != null && x == s[0] && z == s[1]) {
			int floor = l.floorY(x, z);
			out[floor + 1] = new Prop(Kind.WORKBENCH, Dir.HORIZONTAL[s[2]], 0);
			out[floor + 2] = new Prop(Kind.TOOLBOX, Dir.HORIZONTAL[s[2]], 0);
		}
		return out;
	}

	/** {@link #column} without the starter workbench (the spawn is found on these). */
	private Prop[] baseColumn(int x, int z) {
		Level0Layout.Shape shape = l.shape(x, z);
		Prop[] out = new Prop[shape.ceiling()];
		if (shape.wall() || landmarks.claims(x, z)) return out; // a landmark brings its own blocks (Level0LandmarkBlocks)
		Prop[] rel = new Prop[shape.ceiling() - shape.floor()];
		int[] door = l.doorway(x, z);
		if (door != null) {
			if (!shape.step()) doorway(rel, x, z, door);
		} else {
			int[] room = l.room(x, z);
			if (room != null) roomFeature(rel, x, z, room);
		}
		decorate(rel, x, z, shape.step());
		System.arraycopy(rel, 1, out, shape.floor() + 1, rel.length - 1);
		return out;
	}

	static final int STARTER_MIN = 40, STARTER_MAX = 75;
	private static final int[] NO_STARTER = new int[0];
	private volatile int[] starter;
	private final ThreadLocal<Boolean> findingStarter = new ThreadLocal<>();

	/**
	 * The starter workbench {x, z, facing index into Dir.HORIZONTAL}: a careful player finds one in the first few
	 * minutes. It stands against a wall in a room {@value #STARTER_MIN}-{@value #STARTER_MAX} blocks (straight line)
	 * from the spawn, reachable from it, with walls between the two, on a column with nothing else on it and no
	 * doorway beside it. Null if no column qualifies (never seen). Worked out once per layout.
	 */
	public int[] starter() {
		int[] s = starter;
		if (s == null) {
			if (findingStarter.get() != null) return null;   // finding the spawn below: columns without it
			findingStarter.set(Boolean.TRUE);
			try {
				starter = s = findStarter();
			} finally {
				findingStarter.remove();
			}
		}
		return s.length == 0 ? null : s;
	}

	private int[] findStarter() {
		int[] spawn = l.findSpawn((x, z) -> clearBase(x, z));
		int sx = spawn[0], sz = spawn[1], r = STARTER_MAX + 1, size = 2 * r + 1;
		// reachable columns around the spawn (by floor, not through walls)
		boolean[] seen = new boolean[size * size];
		java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
		queue.add(new int[] {sx, sz});
		seen[r * size + r] = true;
		while (!queue.isEmpty()) {
			int[] q = queue.poll();
			for (Dir d : Dir.HORIZONTAL) {
				int nx = q[0] + d.dx, nz = q[1] + d.dz, ix = nx - sx + r, iz = nz - sz + r;
				if (ix < 0 || iz < 0 || ix >= size || iz >= size || seen[iz * size + ix] || l.wall(nx, nz)) continue;
				seen[iz * size + ix] = true;
				queue.add(new int[] {nx, nz});
			}
		}
		// rings outward from a seeded angle, so the direction differs per world
		double a0 = l.roll(120, 0, 0) * Math.PI * 2;
		int first = STARTER_MIN + 5 + (int) (l.roll(121, 0, 0) * 16);
		for (int k = 0; k <= STARTER_MAX - STARTER_MIN; k += 4) {
			int dist = STARTER_MIN + 5 + Math.floorMod(first - STARTER_MIN - 5 + k, STARTER_MAX - STARTER_MIN - 4);
			int steps = (int) (dist * Math.PI * 2 / 2);
			for (int i = 0; i < steps; i++) {
				double a = a0 + i * Math.PI * 2 / steps;
				int x = sx + (int) Math.round(Math.cos(a) * dist), z = sz + (int) Math.round(Math.sin(a) * dist);
				if (!seen[(z - sz + r) * size + (x - sx + r)]) continue;
				int f = starterSpot(x, z);
				if (f >= 0 && !inSight(sx, sz, x, z)) return new int[] {x, z, f};
			}
		}
		return NO_STARTER;
	}

	/** A room column with its back to a wall, nothing on it or in the doorways around it: the facing index, or -1. */
	private int starterSpot(int x, int z) {
		if (l.room(x, z) == null || landmarks.at(x, z) != null || l.step(x, z) || top(x, z) < 3) return -1;
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
			if (l.doorway(x + ox, z + oz) != null || l.step(x + ox, z + oz)) return -1;
			if (!l.wall(x + ox, z + oz) && l.floorY(x + ox, z + oz) != l.floorY(x, z)) return -1;
		}
		if (!clearBase(x, z)) return -1;
		for (int i = 0; i < 4; i++) {
			Dir d = Dir.HORIZONTAL[i];
			// back to a wall, open in front (and to both sides, so it never blocks a corridor)
			if (l.wall(x - d.dx, z - d.dz) && !l.wall(x + d.dx, z + d.dz) && !l.wall(x + d.dz, z + d.dx) && !l.wall(x - d.dz, z - d.dx)
					&& !l.wall(x + 2 * d.dx, z + 2 * d.dz)) return i;
		}
		return -1;
	}

	/** A straight line between the two columns crosses no wall. */
	private boolean inSight(int x0, int z0, int x1, int z1) {
		int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)) * 2;
		for (int i = 1; i < n; i++) {
			double t = i / (double) n;
			if (l.wall((int) Math.floor(x0 + 0.5 + (x1 - x0) * t), (int) Math.floor(z0 + 0.5 + (z1 - z0) * t))) return false;
		}
		return true;
	}

	private boolean clearBase(int x, int z) {
		for (Prop p : baseColumn(x, z)) if (p != null) return false;
		return true;
	}

	/** True when nothing but air stands in the open column: for the spawn. */
	public boolean clear(int x, int z) {
		for (Prop p : column(x, z)) if (p != null) return false;
		return true;
	}

	/**
	 * Wall columns: this wallpaper block (y above the baseboard) is peeling. Strips come away from the top edge, so a
	 * peel starts in the row under the ceiling and may run on into the block below it.
	 */
	public boolean peeling(int x, int z, int y) {
		if (!l.wall(x, z) || y <= l.floorY(x, z) + 1) return false;
		if (y < l.ceilingY(x, z) - 1) return peeling(x, z, y + 1) && l.roll(8 + y, x, z) < 0.45;
		return l.roll(8 + y, x, z) < (l.decay(x, z) > 0.72 ? 0.2 + 0.15 * l.weight(Level0Layout.Region.OLD, x, z) : 0.012);
	}

	/**
	 * A note lying on the carpet in this open column, as the direction it lies, or -1 (design/LOOP.md). One always
	 * lies 2-3 blocks from the spawn, so a run starts with something to read; elsewhere about two per 100 x 100 blocks,
	 * on dry carpet in rooms. Not a Prop, so it never changes what counts as clear (or where the spawn is).
	 */
	public int looseNote(int x, int z) {
		if (l.wall(x, z) || l.floor(x, z) != Level0Layout.Floor.CARPET || l.doorway(x, z) != null || !clear(x, z)) return -1;
		int[] near = spawnNote();
		boolean here = near != null && near[0] == x && near[1] == z;
		if (!here && (l.room(x, z) == null || l.roll(23, x, z) >= 1.0 / 4000 || (long) x * x + (long) z * z < 24 * 24)) return -1;
		return (int) (l.roll(24, x, z) * 4);
	}

	private volatile int @org.jspecify.annotations.Nullable [] spawnNote;
	private volatile boolean spawnNoteDone;

	/** The column of the note by the spawn: the first good spot 2-3 blocks out, on the spawn's floor level. */
	private int @org.jspecify.annotations.Nullable [] spawnNote() {
		if (spawnNoteDone) return spawnNote;
		int[] s = l.findSpawn(this::clear);
		int fy = l.floorY(s[0], s[1]);
		int[][] offsets = {{2, 1}, {1, 2}, {-2, 1}, {1, -2}, {2, -1}, {-1, 2}, {-2, -1}, {-1, -2}, {3, 0}, {0, 3}, {-3, 0}, {0, -3}};
		int[] found = null;
		for (int[] o : offsets) {
			int x = s[0] + o[0], z = s[1] + o[1];
			if (!l.wall(x, z) && l.floor(x, z) == Level0Layout.Floor.CARPET && l.doorway(x, z) == null && clear(x, z) && l.floorY(x, z) == fy) {
				found = new int[] {x, z};
				break;
			}
		}
		spawnNote = found;
		spawnNoteDone = true;
		return found;
	}

	/**
	 * Level 0's way out (design/LOOP.md): this wall column is worn thin. A stretch of straight wall (open on both sides,
	 * wall on both ends) where the decay field is high, about one per 100 x 100 blocks, none within 48 of the spawn.
	 * Both sides have their floor level with the wall's and at least two open blocks over it, and no window.
	 */
	public boolean thin(int x, int z) {
		if (l.decay(x, z) <= THIN_DECAY || l.roll(21, x, z) >= thinOdds(x, z) || (long) x * x + (long) z * z < 48 * 48 || !l.wall(x, z)) return false;
		Level0Landmarks.Site r = landmarks.reception();
		if (r != null && (r.ring(x, z) || r.interior(x, z))) return false;   // the reception is built over the maze
		boolean alongZ = !l.wall(x - 1, z) && !l.wall(x + 1, z) && l.wall(x, z - 1) && l.wall(x, z + 1);
		boolean alongX = !l.wall(x, z - 1) && !l.wall(x, z + 1) && l.wall(x - 1, z) && l.wall(x + 1, z);
		if (!alongZ && !alongX) return false;
		int floor = l.floorY(x, z);
		return walkable(alongZ ? x - 1 : x, alongZ ? z : z - 1, floor) && walkable(alongZ ? x + 1 : x, alongZ ? z : z + 1, floor)
				&& l.window(x, z) == null;
	}

	/** An open column whose floor is at {@code floor}, with no step and two or more open blocks over it. */
	private boolean walkable(int x, int z, int floor) {
		Level0Layout.Shape s = l.shape(x, z);
		return !s.wall() && !s.step() && s.floor() == floor && s.ceiling() - s.floor() > 2;
	}

	static final double THIN_DECAY = 0.8, THIN_ODDS = 0.012;

	/** Thin walls cluster in old regions: elsewhere a high-decay wall is worn through a quarter as often. */
	private double thinOdds(int x, int z) {
		return THIN_ODDS * (0.25 + 0.75 * l.weight(Level0Layout.Region.OLD, x, z));
	}

	/** A ceiling tile (not a light) that is cracked or missing. */
	public boolean brokenTile(int x, int z) {
		if (l.ceiling(x, z) != Level0Layout.Ceiling.TILE || l.topY(x, z) != l.ceilingY(x, z)) return false;
		double p = l.dark(x, z) ? 1.0 / 12 : l.decay(x, z) > 0.7 ? 1.0 / 20 : 1.0 / 150;
		p = Math.max(p, l.weight(Level0Layout.Region.OLD, x, z) / 7);   // old regions: one tile in seven
		return l.roll(7, x, z) < p;
	}

	/**
	 * A ceiling tile gone entirely, open to the dark plenum: where a Dangler lies. Rare, and only in dim places (a
	 * patch where the lights are out, or under a dead light), over a room's open interior with nothing standing below
	 * and no wall next to it, so long arms can hang through it.
	 */
	public boolean missingTile(int x, int z) {
		double r = l.roll(14, x, z);
		if (r >= 1.0 / 40 || l.ceiling(x, z) != Level0Layout.Ceiling.TILE) return false;
		// dead regions are nearly all dark: half the usual odds there, so they are not twice as full of holes per dark block
		double dark = 1.0 / 150 * (1 - 0.5 * l.weight(Level0Layout.Region.DEAD, x, z));
		// no light fixture within 2 blocks, in dark patches too: one at a patch's edge (outside it, so lit) or a lone light
		// left working inside it would light the hole
		if (r >= (l.dark(x, z) ? dark : 1.0 / 40) || !unlit(x, z) || l.room(x, z) == null || brokenTile(x, z)) return false;
		// Only at the usual height: a Dangler's arms reach the floor from a ceiling five above it.
		if (l.ceilingY(x, z) - l.floorY(x, z) != Level0Layout.CEILING_Y - Level0Layout.FLOOR_Y) return false;
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) if (l.wall(x + ox, z + oz) || l.doorway(x + ox, z + oz) != null) return false;
		return !landmarks.claims(x, z) && clear(x, z);
	}

	/** No light in the ceiling within 2 blocks: in lit parts that only happens under a dead light. */
	private boolean unlit(int x, int z) {
		for (int ox = -2; ox <= 2; ox++) for (int oz = -2; oz <= 2; oz++) if (l.ceiling(x + ox, z + oz) == Level0Layout.Ceiling.LIGHT) return false;
		return true;
	}

	// ---- doorways ----

	private double doorRoll(int x, int z, int[] door) {
		return door[0] == 0 ? l.roll(20, x, door[1]) : l.roll(21, door[1], z);
	}

	private static Dir through(int[] door, double r) {
		return door[0] == 0 ? (r * 1000 % 1 < 0.5 ? Dir.EAST : Dir.WEST) : (r * 1000 % 1 < 0.5 ? Dir.SOUTH : Dir.NORTH);
	}

	private static boolean locked(int[] door, double r) {
		return door[2] == 1 && r < 0.05;
	}

	/** Exit sign on the wall above a locked door, on the side the door is flush with (behind its facing). */
	private boolean signOverDoor(int x, int z) {
		for (Dir d : Dir.HORIZONTAL) {
			int dx = x + d.dx, dz = z + d.dz;
			int[] door = l.doorway(dx, dz);
			if (door == null) continue;
			double r = doorRoll(dx, dz, door);
			if (locked(door, r) && through(door, r) == d && r < 0.035 && !l.step(dx, dz)) return true;
		}
		return false;
	}

	private Dir signFacing(int x, int z) {
		for (Dir d : Dir.HORIZONTAL) if (l.doorway(x + d.dx, z + d.dz) != null) return d.opposite();
		return Dir.SOUTH;
	}

	private void doorway(Prop[] out, int x, int z, int[] door) {
		int first = door[1], width = door[2];
		double r = doorRoll(x, z, door);
		Dir through = through(door, r);
		int pos = door[0] == 0 ? z : x;
		if (locked(door, r)) {
			out[1] = new Prop(Kind.LOCKED_DOOR_LOWER, through, r * 37 % 1);
			out[2] = new Prop(Kind.LOCKED_DOOR_UPPER, through, r * 37 % 1);
			for (int y = 3; y <= top(x, z); y++) out[y] = new Prop(Kind.LINTEL, through, 0); // wall above the door
		} else if (r < 0.11) {
			for (int y = 1; y <= top(x, z); y++) {
				double v = l.roll(22 + y, x, z);
				if (y == top(x, z) && v < 0.4) continue; // the top board is often missing
				out[y] = new Prop(Kind.BARRICADE, through, v);
			}
		} else if (r < 0.14 && pos == first + (width - 1) / 2) {
			out[top(x, z)] = new Prop(Kind.EXIT_SIGN, through, 1);
		}
	}

	// ---- room features ----

	private void roomFeature(Prop[] out, int x, int z, int[] room) {
		if (l.pillarField(x, z)) {
			// a pillar field is bare: now and then an office chair left standing on its own in the open
			int cx = room[0] + room[1] / 2, cz = room[2] + room[3] / 2;
			if (x == cx && z == cz && l.roll(130, room[0], room[2]) < 0.08 && !l.wall(x, z))
				out[1] = new Prop(Kind.CHAIR, Dir.HORIZONTAL[(int) (l.roll(131, x, z) * 4)], 0);
			return;
		}
		if (regions.roomFeature(out, x, z, room)) return;
		int x0 = room[0], xl = room[1], z0 = room[2], zl = room[3];
		double r = l.roll(1, x0, z0);
		if (xl < 4 || zl < 4) return;
		// A corner of the interior and the two walls that meet there.
		int corner = (int) (l.roll(2, x0, z0) * 4);
		int cx = (corner & 1) == 0 ? x0 + 1 : x0 + xl - 1, cz = (corner & 2) == 0 ? z0 + 1 : z0 + zl - 1;
		Dir awayX = (corner & 1) == 0 ? Dir.EAST : Dir.WEST, awayZ = (corner & 2) == 0 ? Dir.SOUTH : Dir.NORTH;
		if (r < 0.035) office(out, x, z, cx, cz, awayX, awayZ);
		else if (r < 0.075) pile(out, x, z, cx, cz, awayX, awayZ, Kind.CRATE, x0, z0);
		else if (r < 0.115) pile(out, x, z, cx, cz, awayX, awayZ, Kind.BOX, x0, z0);
		else if (r < 0.13 && xl >= 5 && zl >= 5) fence(out, x, z, room);
		else if (r < 0.142) sawhorses(out, x, z, room);
		else if (r < 0.157) breakRoom(out, x, z, cx, cz, awayX, awayZ);
		else if (r < 0.161) workshop(out, x, z, cx, cz, awayX, awayZ);
	}

	/**
	 * A workbench along the wall one step from the corner, its back to the wall, a toolbox on it most of the time,
	 * and a crate in the corner beside it.
	 */
	void workshop(Prop[] out, int x, int z, int cx, int cz, Dir awayX, Dir awayZ) {
		Dir front = awayZ, along = awayX;
		int dx = cx + along.dx, dz = cz + along.dz;
		if (!l.wall(cx - front.dx, cz - front.dz) || !l.wall(dx - front.dx, dz - front.dz) || l.step(dx, dz) || l.step(cx, cz)) return;
		if ((long) dx * dx + (long) dz * dz < 64 * 64) return;   // the spawn's own find is the starter
		if (x == dx && z == dz) {
			out[1] = new Prop(Kind.WORKBENCH, front, 0);
			if (l.roll(34, x, z) < 0.7) out[2] = new Prop(Kind.TOOLBOX, front, 0);
		} else if (x == cx && z == cz && l.roll(35, x, z) < 0.6) {
			out[1] = new Prop(Kind.CRATE, Dir.HORIZONTAL[(int) (l.roll(41, x, z) * 4)], l.roll(40, x, z));
		}
	}

	/** A fridge in the corner, its back to the wall, and a desk beside it as a counter (sometimes a mini fridge on it). */
	void breakRoom(Prop[] out, int x, int z, int cx, int cz, Dir awayX, Dir awayZ) {
		Dir front = awayZ, along = awayX;
		int dx = cx + along.dx, dz = cz + along.dz;
		if (!l.wall(cx - front.dx, cz - front.dz) || !l.wall(dx - front.dx, dz - front.dz)) return;
		if (x == cx && z == cz) {
			out[1] = new Prop(Kind.FRIDGE_LOWER, front, 0);
			out[2] = new Prop(Kind.FRIDGE_UPPER, front, 0);
		} else if (x == dx && z == dz) {
			out[1] = new Prop(Kind.DESK, front, 0);
			if (l.roll(32, x, z) < 0.4) out[2] = new Prop(Kind.MINI_FRIDGE, front, 0);
		}
	}

	/** Filing cabinet in the corner, desk beside it along the wall with a computer on it, chair in front of the desk. */
	void office(Prop[] out, int x, int z, int cx, int cz, Dir awayX, Dir awayZ) {
		// The desk runs along the wall behind awayZ (its back to that wall), one step from the corner.
		Dir front = awayZ, along = awayX;
		int dx = cx + along.dx, dz = cz + along.dz;
		if (!l.wall(cx - front.dx, cz - front.dz) || !l.wall(dx - front.dx, dz - front.dz)) return;
		if (x == cx && z == cz) out[1] = new Prop(Kind.FILING_CABINET, front, 0);
		else if (x == dx && z == dz) {
			out[1] = new Prop(Kind.DESK, front, 0);
			out[2] = new Prop(Kind.COMPUTER, front, l.roll(30, x, z));
		} else if (x == dx + front.dx && z == dz + front.dz) {
			Dir seat = l.roll(31, x, z) < 0.7 ? front.opposite() : front.opposite().clockwise();
			out[1] = new Prop(Kind.CHAIR, seat, 0);
		} else if (x == dx + along.dx && z == dz + along.dz && l.wall(x - front.dx, z - front.dz) && l.roll(33, cx, cz) < 0.35) {
			out[1] = new Prop(Kind.MINI_FRIDGE, front, 0);
		}
	}

	/** A 2x3 heap in the corner: some cells empty, some stacked two high. */
	void pile(Prop[] out, int x, int z, int cx, int cz, Dir awayX, Dir awayZ, Kind kind, int x0, int z0) {
		int i = (x - cx) * awayX.dx, j = (z - cz) * awayZ.dz;
		if (i < 0 || j < 0 || i > 2 || j > 1) return;
		double v = l.roll(40, x, z);
		boolean anchor = i == 0 && j == 0;
		double keep = kind == Kind.CRATE ? 0.75 - 0.2 * (i + j) : 0.6 - 0.15 * (i + j);
		if (!anchor && v >= keep) return;
		if (l.wall(x, z) || l.doorway(x + awayX.dx, z) != null || l.doorway(x, z + awayZ.dz) != null) return;
		Dir facing = Dir.HORIZONTAL[(int) (l.roll(41, x, z) * 4)];
		out[1] = new Prop(kind, facing, v);
		if (l.roll(42, x, z) < (anchor ? 0.7 : 0.3)) out[2] = new Prop(kind, Dir.HORIZONTAL[(int) (l.roll(43, x, z) * 4)], v);
	}

	/** Chain-link from wall to wall across the room's middle, sometimes with one panel missing. */
	void fence(Prop[] out, int x, int z, int[] room) {
		boolean alongX = l.roll(50, room[0], room[2]) < 0.5;
		int mid = alongX ? room[2] + room[3] / 2 : room[0] + room[1] / 2;
		if ((alongX ? z : x) != mid) return;
		int gap = alongX ? room[0] + 1 + (int) (l.roll(51, room[0], room[2]) * (room[1] - 1))
				: room[2] + 1 + (int) (l.roll(51, room[0], room[2]) * (room[3] - 1));
		if (l.roll(52, room[0], room[2]) < 0.5 && (alongX ? x : z) == gap) return;
		for (int y = 1; y <= Math.min(top(x, z), 4); y++) out[y] = new Prop(Kind.CHAIN_FENCE, alongX ? Dir.SOUTH : Dir.EAST, 0);
	}

	/** One or two sawhorse barricades standing in the room. */
	void sawhorses(Prop[] out, int x, int z, int[] room) {
		int sx = room[0] + room[1] / 2, sz = room[2] + room[3] / 2;
		boolean alongX = l.roll(55, room[0], room[2]) < 0.5;
		Dir facing = alongX ? Dir.SOUTH : Dir.EAST;
		boolean two = l.roll(56, room[0], room[2]) < 0.5;
		if ((x == sx && z == sz) || (two && x == sx + (alongX ? 2 : 0) && z == sz + (alongX ? 0 : 2))) out[1] = new Prop(Kind.SAWHORSE, facing, 0);
	}

	// ---- small things ----

	private void decorate(Prop[] out, int x, int z, boolean step) {
		if (out[top(x, z)] == null && signOverDoor(x, z)) out[top(x, z)] = new Prop(Kind.EXIT_SIGN, signFacing(x, z), 0);
		if (out[1] == null && !step) {
			Dir wall = wallBeside(x, z);
			if (wall != null && l.roll(3, x, z) < 1.0 / 40) out[1] = new Prop(Kind.OUTLET, wall.opposite(), 0);
			else if (l.floor(x, z) == Level0Layout.Floor.CARPET && soakedBeside(x, z) && l.roll(4, x, z) < 0.03 + 0.05 * l.weight(Level0Layout.Region.FLOODED, x, z))
				out[1] = new Prop(Kind.WET_SIGN, Dir.HORIZONTAL[(int) (l.roll(5, x, z) * 4)], 0);
			else if (brokenTile(x, z) && l.roll(6, x, z) < 0.6) out[1] = new Prop(Kind.FALLEN_TILE, Dir.HORIZONTAL[(int) (l.roll(9, x, z) * 4)], 0);
		}
		if (out[top(x, z)] == null) {
			Dir wall = wallBeside(x, z);
			if (wall != null && l.roll(11, x, z) < 1.0 / 220) out[top(x, z)] = new Prop(Kind.AIR_VENT, wall.opposite(), 0);
			else if (l.ceiling(x, z) == Level0Layout.Ceiling.TILE && l.topY(x, z) == l.ceilingY(x, z) && !brokenTile(x, z) && l.roll(12, x, z) < 1.0 / 90)
				out[top(x, z)] = new Prop(Kind.AIR_VENT, Dir.DOWN, 0);
		}
	}

	private Dir wallBeside(int x, int z) {
		int start = (int) (l.roll(13, x, z) * 4);
		for (int i = 0; i < 4; i++) {
			Dir d = Dir.HORIZONTAL[(start + i) % 4];
			if (l.wall(x + d.dx, z + d.dz)) return d;
		}
		return null;
	}

	private boolean soakedBeside(int x, int z) {
		for (Dir d : Dir.HORIZONTAL) {
			Level0Layout.Floor f = l.floor(x + d.dx, z + d.dz);
			if (f == Level0Layout.Floor.SOAKED || f == Level0Layout.Floor.STANDING) return true;
		}
		return false;
	}
}
