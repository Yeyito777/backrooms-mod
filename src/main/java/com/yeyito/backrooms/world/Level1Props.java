package com.yeyito.backrooms.world;

/**
 * Everything in a Level 1 column besides floor and ceiling: a pure function of {@link Level1Layout}, so multi-block
 * things (the lift, pallet stacks, signs on pillars) line up across chunk borders.
 *
 * <ul>
 * <li>Shell: 2x2 concrete pillars (hazard-striped feet), dock walls with roll-up doors, hanging lamps on chains.</li>
 * <li>On pillars: the district's breaker box (on the middle pillar, under a red emergency light), red emergency
 *     lights, and stencilled FREIGHT arrows pointing to the sector's lift.</li>
 * <li>Open districts: pallet stacks. Rack districts: aisles of metal shelving, some stocked. Cage districts: chain-link
 *     storage cages with supply crates inside.</li>
 * <li>The freight lift: a 5x5 caged shaft, hazard-striped posts, a 3-wide gate, amber beacons on every side, the
 *     district's breaker box and the call button beside the gate.</li>
 * </ul>
 */
public final class Level1Props {
	public enum Kind {
		PILLAR, PILLAR_BASE, WALL, WALL_BASE, SHUTTER, SHUTTER_HOUSING, LAMP, CHAIN, SHELF, STOCKED_SHELF, PALLET,
		PALLET_CRATE, PALLET_GOODS, CRATE, BOX, FENCE, BREAKER, EMERGENCY_LIGHT, FREIGHT_SIGN, LIFT_CAGE, LIFT_POST,
		LIFT_GATE, LIFT_HEADER, LIFT_ROOF, LIFT_CALL, LIFT_PANEL, BEACON, NOTE,
		// regions and space shapes (Level1Regions)
		GRATING, RAILING, STEEL_STAIR, POST, CURTAIN, FREEZER, MACHINE, MACHINE_PANEL, OFFICE_WALL, OFFICE_WINDOW, OFFICE_DOOR,
		PIPE, CONTAINER, CONTAINER_DOOR, CONTAINER_LAMP,
		/** A detail or furnishing (Level1Details: the variant names which). */
		DETAIL
	}

	/** Loot themes for containers (Level1Loot picks the table). */
	public enum Stock { NONE, CAMP, CAGE, PALLET, SHELF, TOOL_CAGE, SAFETY, MEDICAL, OFFICE }

	/**
	 * One prop. {@code facing}: 0 south, 1 west, 2 north, 3 east (the way its front looks; away from the pillar or wall
	 * it hangs on). {@code variant}: free per kind (shelf goods, a sign's arrow 0 left / 1 right, a gate's part
	 * 0 left / 1 middle / 2 right, an axis 0 x / 1 z for walls, shutters and lines).
	 */
	public record Prop(Kind kind, int facing, int variant, Stock stock) {
		Prop(Kind kind, int facing, int variant) {
			this(kind, facing, variant, Stock.NONE);
		}
	}

	public static final int[] DX = {0, -1, 0, 1}, DZ = {1, 0, -1, 0};

	private final Level1Layout l;
	private final Level1Regions regions;

	public Level1Props(Level1Layout layout) {
		this.l = layout;
		this.landmarks = new Level1Landmarks(layout);
		this.regions = new Level1Regions(layout);
	}

	public Level1Layout layout() { return l; }

	private final Level1Landmarks landmarks;

	/** The level's landmarks (world/Level1Landmarks): other props skip columns they cover ({@link Level1Landmarks#covers}). */
	public Level1Landmarks landmarks() { return landmarks; }
	public Level1Regions regions() { return regions; }

	/**
	 * Props in column (x, z), indexed by height over the column's floor ({@code out[i]} is at y = floorY + i; 0 only for
	 * the lift's floor), up to just under its ceiling ({@code out.length} = ceilingY - floorY); null = air.
	 */
	public Prop[] column(int x, int z) {
		Prop[] out = new Prop[l.ceilingY(x, z) - l.floorY(x, z)];
		if (l.pillar(x, z)) {
			out[1] = new Prop(Kind.PILLAR_BASE, 0, 0);
			for (int y = 2; y <= (out.length - 1); y++) out[y] = new Prop(Kind.PILLAR, 0, 0);
			return out;
		}
		if (l.inLift(x, z)) {
			lift(out, x, z);
			return out;
		}
		if (l.onWallLine(x, z)) {
			wall(out, x, z);
			regions.doorway(out, x, z);
			return out;
		}
		boolean taken = regions.column(out, x, z);
		if (l.lamp(x, z)) {
			int lamp = l.lampY(x, z) - l.floorY(x, z);
			out[lamp] = new Prop(Kind.LAMP, 0, 0);
			for (int y = lamp + 1; y <= (out.length - 1); y++) out[y] = new Prop(Kind.CHAIN, 0, 0);
		}
		if (taken) return out;
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		if (l.rack(x, z)) rack(out, x, z, dx, dz);
		else if (l.cageFence(x, z)) for (int y = 1; y <= Level1Layout.CAGE_TOP; y++) out[y] = new Prop(Kind.FENCE, 0, 0);
		else if (l.inCage(x, z)) cageStock(out, x, z);
		else if (l.landing(dx, dz)) camp(out, x, z, dx, dz);
		else if (l.kind(dx, dz) == Level1Layout.Kind.OPEN) pallets(out, x, z);
		liftFront(out, x, z, dx, dz);
		mounts(out, x, z);
		Level1Details.column(this, out, x, z);
		return out;
	}

	/** True when nothing stands in the column from the floor up to head height (2 blocks). */
	public boolean clear(int x, int z) {
		Prop[] c = column(x, z);
		return c[1] == null && c[2] == null;
	}

	// ---- walls ----

	private void wall(Prop[] out, int x, int z) {
		int axis = l.wallAxis(x, z);
		Level1Layout.Door door = l.door(x, z);
		for (int y = 1; y <= (out.length - 1); y++) {
			if (y <= Level1Layout.DOOR_TOP && door == Level1Layout.Door.UP) continue;
			Kind k = y <= Level1Layout.DOOR_TOP && door == Level1Layout.Door.DOWN ? Kind.SHUTTER
					: y == Level1Layout.DOOR_TOP + 1 && door != Level1Layout.Door.NONE ? Kind.SHUTTER_HOUSING
					: y == 1 ? Kind.WALL_BASE : Kind.WALL;
			out[y] = new Prop(k, 0, axis);
		}
	}

	// ---- racks, cages, pallets ----

	private void rack(Prop[] out, int x, int z, int dx, int dz) {
		int axis = l.racksAlongX(dx, dz) ? 0 : 1;
		for (int y = 1; y <= l.rackTop(dx, dz) && y < out.length; y++) {
			double r = l.roll(200 + y, x, z);
			if (y <= 2 && r < 0.05) out[y] = new Prop(Kind.STOCKED_SHELF, axis, 0, Stock.SHELF);
			else {
				// goods: 0 empty, 1 boxes, 2 drums, 3 wrapped; higher shelves hold more overstock, fewer gaps
				double g = l.roll(210 + y, x, z);
				int goods = g < 0.22 ? 0 : g < 0.62 ? 1 : g < 0.8 ? 2 : 3;
				out[y] = new Prop(Kind.SHELF, axis, goods);
			}
		}
	}

	private void cageStock(Prop[] out, int x, int z) {
		int ox = Level1Layout.local(x) % 12, oz = Level1Layout.local(z) % 12;
		boolean edge = ox == 4 || ox == 8 || oz == 4 || oz == 8;
		double r = l.roll(220, x, z);
		if (!edge || r > 0.32) return;
		out[1] = new Prop(r < 0.14 ? Kind.PALLET_CRATE : Kind.PALLET_GOODS, facing(l.roll(221, x, z)), 0, Stock.CAGE);
		if (l.roll(222, x, z) < 0.4) out[2] = new Prop(Kind.CRATE, 0, 0, Stock.CAGE);
	}

	/** Pallet stacks: a 15% chance per 6x6 cell, 2x2 at cell offsets 2..3, away from lamps and pillars. */
	private void pallets(Prop[] out, int x, int z) {
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		int ox = lx % 6, oz = lz % 6;
		if (ox < 1 || ox > 2 || oz < 1 || oz > 2 || lx < 3 || lz < 3 || lx > 45 || lz > 45) return;
		int bx = x - ox, bz = z - oz;
		// none on parking decks, ramps, in water or in a machine's cell; a stack stands only where all four cells are clear
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		if (l.shape(dx, dz) == Level1Layout.Shape.DECK || regions.machineCell(x, z) != null) return;
		for (int i = 1; i <= 2; i++) for (int j = 1; j <= 2; j++) {
			int cx = bx + i, cz = bz + j;
			if (l.stairs(cx, cz) >= 0 || l.waterY(cx, cz) != Integer.MIN_VALUE || l.wellRail(cx, cz) || l.mezzanine(cx, cz) != 0
					|| l.mezzaninePost(cx, cz) || l.floorY(cx, cz) != l.floorY(bx + 1, bz + 1)) return;
		}
		if (l.roll(230, bx, bz) >= 0.15 || near(lx, lz, 24, 24, 3)) return;
		if (l.roll(231, x, z) < 0.25) return; // a gap in the stack
		double r = l.roll(232, x, z);
		Stock stock = Stock.PALLET;
		if (r < 0.18) { out[1] = new Prop(Kind.PALLET, facing(l.roll(233, x, z)), 0); return; }
		out[1] = new Prop(r < 0.55 ? Kind.PALLET_CRATE : Kind.PALLET_GOODS, facing(l.roll(233, x, z)), 0, stock);
		double up = l.roll(234, x, z);
		if (up < 0.35) out[2] = new Prop(Kind.CRATE, 0, 0, stock);
		else if (up < 0.55) out[2] = new Prop(Kind.PALLET_GOODS, facing(l.roll(235, x, z)), 0);
		else if (up < 0.65) out[2] = new Prop(Kind.BOX, 0, 0, stock);
		if (out[2] != null && out[2].kind() != Kind.BOX && l.roll(236, x, z) < 0.25) out[3] = new Prop(Kind.BOX, 0, 0, stock);
	}

	/** Where the arrival's note lies in a landing district (local {x, z}): two steps ahead of where you wake, by the camp. */
	public static final int[] ARRIVAL_NOTE = {22, 25};

	/** The landing camp: supply pallets by the middle pillar, a crate on one of them, a loose note in front of them. */
	private void camp(Prop[] out, int x, int z, int dx, int dz) {
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		if (lx == ARRIVAL_NOTE[0] && lz == ARRIVAL_NOTE[1]) out[1] = new Prop(Kind.NOTE, 1, 0);
		for (int[] c : Level1Layout.CAMP) {
			if (c[0] != lx || c[1] != lz) continue;
			out[1] = new Prop(Kind.PALLET_CRATE, 3, 0, Stock.CAMP);
			if (c == Level1Layout.CAMP[1]) out[2] = new Prop(Kind.CRATE, 0, 0, Stock.CAMP);
		}
	}

	private static boolean near(int lx, int lz, int cx, int cz, int r) {
		return Math.abs(lx - cx) <= r + 1 && Math.abs(lz - cz) <= r + 1;
	}

	private static int facing(double r) {
		return (int) (r * 4);
	}

	// ---- the lift ----

	/**
	 * Lift-relative coordinates of (x, z): {u, v} with v toward the gate (the lift's front) and u to the right of
	 * someone facing the gate from outside... u = v rotated: u axis is the front rotated a quarter clockwise.
	 */
	public static int[] liftUV(int f, int rx, int rz) {
		int fx = DX[f], fz = DZ[f];
		int v = rx * fx + rz * fz;
		int u = rx * -fz + rz * fx;
		return new int[] {u, v};
	}

	/** The column at lift-relative (u, v): {rx, rz} from the centre. */
	public static int[] liftXZ(int f, int u, int v) {
		int fx = DX[f], fz = DZ[f];
		return new int[] {v * fx - u * fz, v * fz + u * fx};
	}

	private void lift(Prop[] out, int x, int z) {
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		int[] c = Level1Layout.liftCentre(dx, dz);
		int f = l.liftFacing(dx, dz);
		int[] uv = liftUV(f, x - c[0], z - c[1]);
		int u = uv[0], v = uv[1];
		boolean ring = Math.max(Math.abs(u), Math.abs(v)) == 2;
		if (!ring) {
			out[0] = new Prop(Kind.LIFT_ROOF, 0, 0); // the car's floor plate (y 0)
			out[Level1Layout.DOOR_TOP] = new Prop(Kind.LIFT_ROOF, 0, 0);
			if (u == 0 && v == 0) for (int y = Level1Layout.DOOR_TOP + 1; y <= (out.length - 1); y++) out[y] = new Prop(Kind.CHAIN, 0, 0);
			if (u == 0 && v == -1) out[2] = new Prop(Kind.LIFT_PANEL, f, 0);
			return;
		}
		boolean front = v == 2;
		boolean corner = Math.abs(u) == 2 && Math.abs(v) == 2;
		for (int y = 1; y <= (out.length - 1); y++) {
			if (corner || (y == (out.length - 1) && u != 0 && v != 0)) out[y] = new Prop(Kind.LIFT_POST, f, 0);
			else if (front && y <= 3) out[y] = new Prop(Kind.LIFT_GATE, f, u + 1);
			else if (front && y == 4) out[y] = new Prop(Kind.LIFT_HEADER, f, 0);
			else if (y == (out.length - 1) && (u == 0 || v == 0)) out[y] = new Prop(Kind.BEACON, sideFacing(f, u, v), 0);
			else out[y] = new Prop(Kind.LIFT_CAGE, f, Math.abs(v) == 2 ? 0 : 1);
		}
	}

	/** The outward facing of the cage side at (u, v). */
	private static int sideFacing(int f, int u, int v) {
		if (v == 2) return f;
		if (v == -2) return (f + 2) % 4;
		return u > 0 ? (f + 1) % 4 : (f + 3) % 4; // u axis = front rotated a quarter (see liftUV)
	}

	/** The breaker box and the call button stand in front of the lift's front corner posts. */
	private void liftFront(Prop[] out, int x, int z, int dx, int dz) {
		if (!l.lift(dx, dz)) return;
		int[] c = Level1Layout.liftCentre(dx, dz);
		int f = l.liftFacing(dx, dz);
		int[] uv = liftUV(f, x - c[0], z - c[1]);
		if (uv[1] != 3 || Math.abs(uv[0]) != 2) return;
		out[2] = new Prop(uv[0] < 0 ? Kind.BREAKER : Kind.LIFT_CALL, f, 0);
	}

	/** Where the lift's breaker box stands: {x, y, z, facing}. */
	public int[] liftBreaker(int dx, int dz) {
		int[] c = Level1Layout.liftCentre(dx, dz);
		int f = l.liftFacing(dx, dz);
		int[] r = liftXZ(f, -2, 3);
		return new int[] {c[0] + r[0], 2, c[1] + r[1], f};
	}

	/** Where the lift's call button is: {x, y, z, facing}. */
	public int[] liftCall(int dx, int dz) {
		int[] c = Level1Layout.liftCentre(dx, dz);
		int f = l.liftFacing(dx, dz);
		int[] r = liftXZ(f, 2, 3);
		return new int[] {c[0] + r[0], 2, c[1] + r[1], f};
	}

	// ---- on pillars ----

	/** Whether a face cell can take a fixture: open floor, no rack, fence, wall or stacked goods in it. */
	private boolean free(int x, int z) {
		if (l.solid(x, z) || l.onWallLine(x, z) || l.rack(x, z) || l.cageFence(x, z) || l.inLift(x, z)) return false;
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		if (l.lift(dx, dz)) {
			int[] c = Level1Layout.liftCentre(dx, dz);
			if (Math.abs(x - c[0]) <= 3 && Math.abs(z - c[1]) <= 3) return false;
		}
		return true;
	}

	/** The breaker box of a district (not a lift's): {x, y, z, facing} on its middle pillar, on the first free face. */
	public int[] breaker(int dx, int dz) {
		if (l.lift(dx, dz)) return liftBreaker(dx, dz);
		int[] p = Level1Layout.middlePillar(dx, dz);
		// the landing's faces west, toward where people arrive; elsewhere any free face
		int start = l.landing(dx, dz) ? 1 : (int) (l.roll(240, dx, dz) * 4);
		for (int i = 0; i < 4; i++) {
			int f = (start + i) % 4;
			int[] cell = faceCell(p[0], p[1], f, 0);
			if (free(cell[0], cell[1])) return new int[] {cell[0], 2, cell[1], f};
		}
		int[] cell = faceCell(p[0], p[1], start, 0);
		return new int[] {cell[0], 2, cell[1], start};
	}

	/** Cell {@code i} (0 or 1) in front of face {@code f} of the 2x2 pillar whose low corner is (px, pz). */
	static int[] faceCell(int px, int pz, int f, int i) {
		return switch (f) {
			case 0 -> new int[] {px + i, pz + 2};
			case 1 -> new int[] {px - 1, pz + i};
			case 2 -> new int[] {px + i, pz - 1};
			default -> new int[] {px + 2, pz + i};
		};
	}

	private void mounts(Prop[] out, int x, int z) {
		for (int f = 0; f < 4; f++) {
			// the pillar is behind the fixture: one step against its facing
			int bx = x - DX[f], bz = z - DZ[f];
			if (!l.pillar(bx, bz)) continue;
			int px = bx - Math.floorMod(Level1Layout.local(bx), 12), pz = bz - Math.floorMod(Level1Layout.local(bz), 12);
			int i = f == 0 || f == 2 ? x - px : z - pz;
			pillarMount(out, px, pz, f, i);
		}
	}

	private void pillarMount(Prop[] out, int px, int pz, int f, int i) {
		int[] cell = faceCell(px, pz, f, i);
		if (!free(cell[0], cell[1])) return;
		if (!landmarks.covers(cell[0], cell[1])) Level1Details.mount(l, out, px, pz, f, i);
		int dx = Level1Layout.district(px), dz = Level1Layout.district(pz);
		int[] mid = Level1Layout.middlePillar(dx, dz);
		if (px == mid[0] && pz == mid[1] && !l.lift(dx, dz)) {
			int[] b = breaker(dx, dz);
			if (b[0] == cell[0] && b[2] == cell[1]) {
				out[2] = new Prop(Kind.BREAKER, f, 0);
				out[4] = new Prop(Kind.EMERGENCY_LIGHT, f, 0);
				return;
			}
		}
		// one emergency light per pillar on one cell of a face, most pillars
		int lightFace = (int) (l.roll(250, px, pz) * 8);
		if (lightFace == f * 2 + i && l.roll(251, px, pz) < 0.7 && out[4] == null) out[4] = new Prop(Kind.EMERGENCY_LIGHT, f, 0);
		// FREIGHT arrows toward the sector's lift, on faces side-on to it
		int[] s = l.sector(dx, dz);
		if (Math.max(Math.abs(s[2] - dx), Math.abs(s[3] - dz)) > 2) return;
		int[] c = Level1Layout.liftCentre(s[2], s[3]);
		int tx = c[0] - (px + 1), tz = c[1] - (pz + 1);
		if (Math.abs(tx) + Math.abs(tz) < 6) return;
		boolean alongX = Math.abs(tx) >= Math.abs(tz);
		boolean faceOnX = f == 1 || f == 3;
		if (alongX == faceOnX) return; // only faces side-on to the way
		if (i != (int) (l.roll(252, px, pz) * 2) || l.roll(253, px * 4 + f, pz) >= 0.6) return;
		// viewer looks against the facing; their right is (DZ[f], -DX[f])
		int rx = DZ[f], rz = -DX[f];
		int wantX = alongX ? Integer.signum(tx) : 0, wantZ = alongX ? 0 : Integer.signum(tz);
		int arrow = wantX == rx && wantZ == rz ? 1 : 0;
		if (out[3] == null) out[3] = new Prop(Kind.FREIGHT_SIGN, f, arrow);
	}
}
