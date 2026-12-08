package com.yeyito.backrooms.world;

import com.yeyito.backrooms.world.Level1Layout.Region;
import com.yeyito.backrooms.world.Level1Props.Kind;
import com.yeyito.backrooms.world.Level1Props.Prop;

/**
 * What makes Level 1's regions and space shapes ({@link Level1Layout#region}, {@link Level1Layout#shape}) stand in a
 * column, beyond the layout's heights: a pure function of the layout like {@link Level1Props}, which asks it first.
 * Region looks follow the region's weight, so they thin out toward borders.
 *
 * <ul>
 * <li>Cold Storage: strip curtains in its open doorways, cages built as freezer rooms (insulated panels, a curtain for
 *     a door, a roof); its floor frosts (Level1Layout.floor).</li>
 * <li>Drainage: drain pipes under the ceiling; ankle water, channels and their grate bridges (the layout's heights).</li>
 * <li>Machine Hall: machines (casings three high with a lit control panel) in open districts; catwalks overhead.</li>
 * <li>Parking: low decks with bay lines (the layout's floor), ramps to a lower deck.</li>
 * <li>Offices: a steel mezzanine along one side, with site offices on it (panel walls, windows over the floor, a door
 *     each), a rail at its edge, posts under it and stairs up.</li>
 * <li>Loading: sunk docks with guard rails round the well. The container yard: containers stacked in rows.</li>
 * </ul>
 */
public final class Level1Regions {
	private final Level1Layout l;

	Level1Regions(Level1Layout layout) {
		this.l = layout;
	}

	/**
	 * Places a shape's or region's structure into {@code out} (heights over the column's floor). Returns true when the
	 * column is taken (nothing else goes in it but a lamp).
	 */
	boolean column(Prop[] out, int x, int z) {
		int f = l.floorY(x, z);
		Level1Layout.Container k = l.container(x, z);
		if (k != null) {
			container(out, x, z, f, k);
			return true;
		}
		int[] cs = l.catwalkStair(x, z);
		if (cs != null) {
			out[cs[0] - f] = new Prop(Kind.STEEL_STAIR, cs[1], 0);
			return true;
		}
		int cw = l.catwalk(x, z);
		if (cw != 0) {
			out[Level1Layout.CATWALK_Y - f] = new Prop(Kind.GRATING, 0, 0);
			if (cw == 2) out[Level1Layout.CATWALK_Y + 1 - f] = new Prop(Kind.RAILING, 0, l.catwalkAxis(x, z));
			return false;
		}
		int m = l.mezzanine(x, z);
		if (m != 0) {
			mezzanine(out, x, z, f, m);
			return true;
		}
		if (l.mezzaninePost(x, z)) {
			for (int y = 1; y < Level1Layout.MEZZANINE_Y - f; y++) out[y] = new Prop(Kind.POST, 0, 0);
			return true;
		}
		if (l.wellRail(x, z)) {
			out[1] = new Prop(Kind.RAILING, 0, railAxis(x, z));
			return true;
		}
		if (l.channelBridge(x, z)) {
			out[Level1Layout.FLOOR_Y - f] = new Prop(Kind.GRATING, 0, 0);
			return true;
		}
		if (freezer(out, x, z)) return true;
		if (machine(out, x, z)) return true;
		pipe(out, x, z);
		return false;
	}

	/** Open doorways in Cold Storage hang strip curtains (called for wall columns). */
	void doorway(Prop[] out, int x, int z) {
		if (l.door(x, z) != Level1Layout.Door.UP || l.weight(Region.COLD_STORAGE, x, z) < 0.35) return;
		for (int y = 1; y <= Level1Layout.DOOR_TOP && y < out.length; y++) out[y] = new Prop(Kind.CURTAIN, 0, l.wallAxis(x, z));
	}

	// ---- the container yard ----

	private void container(Prop[] out, int x, int z, int f, Level1Layout.Container k) {
		boolean ax = k.alongX();
		int a = ax ? x : z, a0 = ax ? k.x0() : k.z0(), a1 = ax ? k.x1() : k.z1();
		int c = ax ? z : x, c0 = ax ? k.z0() : k.x0();
		boolean doorEnd = k.doorsLow() ? a == a0 : a == a1;
		int facing = ax ? (k.doorsLow() ? 1 : 3) : (k.doorsLow() ? 2 : 0);
		int ci = c - c0;
		for (int t = 0; t < k.tiers(); t++) {
			for (int lv = 0; lv < 3; lv++) {
				int y = 1 + t * 3 + lv;
				if (y >= out.length) return;
				boolean hollow = t == 0 && k.open() && ci == 1 && lv < 2 && a != (k.doorsLow() ? a1 : a0);
				if (hollow) {
					if (k.lit() && lv == 1 && a == (k.doorsLow() ? a1 - 1 : a0 + 1)) out[y] = new Prop(Kind.CONTAINER_LAMP, 0, 0);
					continue;
				}
				if (doorEnd && !(t == 0 && k.open())) {
					// slot seen from outside: left to right
					int slot = facingSlot(facing, ci);
					out[y] = new Prop(Kind.CONTAINER_DOOR, facing, k.color() * 9 + lv * 3 + slot);
				} else {
					out[y] = new Prop(Kind.CONTAINER, ax ? 0 : 1, k.color() * 3 + lv);
				}
			}
		}
	}

	/** 0 left, 1 middle, 2 right for someone outside a door end that looks out toward {@code facing} (ci counts from the low x or z). */
	private static int facingSlot(int facing, int ci) {
		return facing == 0 || facing == 1 ? ci : 2 - ci;
	}

	// ---- mezzanines and site offices ----

	private void mezzanine(Prop[] out, int x, int z, int f, int m) {
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		int face = l.mezzanineFacing(dx, dz);
		int deck = Level1Layout.MEZZANINE_Y - f;
		if (m == 7) {
			int[] s = l.mezzanineStair(x, z);
			out[s[0] - f] = new Prop(Kind.STEEL_STAIR, s[1], 0);
			return;
		}
		out[deck] = new Prop(Kind.GRATING, 0, 0);
		int edgeAxis = face % 2 == 0 ? 0 : 1;   // the deck's open edge runs across its facing
		switch (m) {
			case 2 -> out[deck + 1] = new Prop(Kind.RAILING, 0, edgeAxis);
			case 4 -> { for (int y = deck + 1; y <= deck + 4; y++) out[y] = new Prop(Kind.OFFICE_WALL, 0, 0); }
			case 5 -> {
				for (int y = deck + 1; y <= deck + 4; y++) {
					out[y] = y == deck + 2 || y == deck + 3 ? new Prop(Kind.OFFICE_WINDOW, 0, edgeAxis) : new Prop(Kind.OFFICE_WALL, 0, 0);
				}
			}
			case 6 -> {
				out[deck + 1] = new Prop(Kind.OFFICE_DOOR, face, 0);
				out[deck + 2] = new Prop(Kind.OFFICE_DOOR, face, 1);
				out[deck + 3] = new Prop(Kind.OFFICE_WALL, 0, 0);
				out[deck + 4] = new Prop(Kind.OFFICE_WALL, 0, 0);
			}
			default -> {}
		}
		if (m >= 3 && m <= 6) out[deck + 5] = new Prop(Kind.OFFICE_WALL, 0, 0);   // the office's roof
	}

	// ---- rails ----

	private int railAxis(int x, int z) {
		// a rail runs along its neighbouring rails
		boolean xRun = l.wellRail(x - 1, z) || l.wellRail(x + 1, z);
		return xRun ? 0 : 1;
	}

	// ---- Cold Storage: freezer rooms ----

	private boolean freezer(Prop[] out, int x, int z) {
		if (l.weight(Region.COLD_STORAGE, x, z) < 0.4) return false;
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		if (l.kind(dx, dz) != Level1Layout.Kind.CAGES) return false;
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		int ci = lx / 12, cj = lz / 12, ox = lx % 12, oz = lz % 12;
		if (!l.cage(dx, dz, ci, cj) || ox < 3 || ox > 9 || oz < 3 || oz > 9) return false;
		int roof = Level1Layout.CAGE_TOP + 1;
		boolean ring = ox == 3 || ox == 9 || oz == 3 || oz == 9;
		if (!ring) {
			out[roof] = new Prop(Kind.FREEZER, 0, 0);
			return false;   // the inside keeps its stock
		}
		if (l.cageFence(x, z)) {
			for (int y = 1; y <= roof; y++) out[y] = new Prop(Kind.FREEZER, 0, 0);
		} else {
			// the gate: a strip curtain under a panel
			int axis = ox == 3 || ox == 9 ? 1 : 0;
			for (int y = 1; y < roof; y++) out[y] = new Prop(Kind.CURTAIN, 0, axis);
			out[roof] = new Prop(Kind.FREEZER, 0, 0);
		}
		return true;
	}

	// ---- Machine Hall: machines ----

	/**
	 * Machines stand in Machine Hall's open-floor districts: per 12 x 12 cell (not the middle one), a 5 x 3 casing three
	 * high with a control panel in the middle of each long side, odds by region weight.
	 */
	private boolean machine(Prop[] out, int x, int z) {
		int[] mc = machineCell(x, z);
		if (mc == null) return false;
		int ox = mc[0], oz = mc[1];
		boolean alongX = mc[2] == 0;
		int a = alongX ? ox : oz, c = alongX ? oz : ox;
		if (a < 4 || a > 8 || c < 5 || c > 7) return false;
		for (int y = 1; y <= 3; y++) out[y] = new Prop(Kind.MACHINE, 0, 0);
		if (a == 6 && c != 6) {
			int face = alongX ? (c == 5 ? 2 : 0) : (c == 5 ? 1 : 3);
			out[2] = new Prop(Kind.MACHINE_PANEL, face, 0);
		}
		return true;
	}

	/** {cell offset x, cell offset z, 0 machine along x / 1 along z} when (x, z)'s 12 x 12 cell holds a machine; else null. */
	int[] machineCell(int x, int z) {
		double w = l.weight(Region.MACHINE_HALL, x, z);
		if (w < 0.3) return null;
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		if (l.kind(dx, dz) != Level1Layout.Kind.OPEN || l.landing(dx, dz) || l.lift(dx, dz) || l.containerYard(x, z)) return null;
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		int ci = lx / 12, cj = lz / 12;
		if (ci == 2 && cj == 2) return null;
		int bx = dx * Level1Layout.DISTRICT + ci * 12, bz = dz * Level1Layout.DISTRICT + cj * 12;
		if (l.roll(260, bx, bz) >= 0.55 * w) return null;
		// keep clear of catwalk stairs
		for (int i = 3; i <= 9; i++) for (int j = 3; j <= 9; j++) if (l.catwalk(bx + i, bz + j) == 3) return null;
		return new int[] {lx % 12, lz % 12, l.roll(261, bx, bz) < 0.5 ? 0 : 1};
	}

	// ---- Drainage: pipes ----

	private void pipe(Prop[] out, int x, int z) {
		double w = l.weight(Region.DRAINAGE, x, z);
		if (w < 0.3) return;
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		boolean alongX = l.roll(270, dx, dz) < 0.5;
		int across = alongX ? lz : lx, along = alongX ? lx : lz;
		if (across % 12 != 7 || along < 1 || along > 46) return;
		if (l.roll(271, dx * 8 + across / 12, dz) >= 0.4 + 0.5 * w) return;
		int top = out.length - 1;
		if (out[top] == null) out[top] = new Prop(Kind.PIPE, 0, alongX ? 0 : 1);
	}
}
