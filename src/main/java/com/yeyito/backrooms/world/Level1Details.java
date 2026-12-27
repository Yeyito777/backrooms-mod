package com.yeyito.backrooms.world;

import com.yeyito.backrooms.world.Level1Layout.Region;
import com.yeyito.backrooms.world.Level1Props.Kind;
import com.yeyito.backrooms.world.Level1Props.Prop;
import com.yeyito.backrooms.world.Level1Props.Stock;
import java.util.ArrayList;
import java.util.List;

/**
 * Level 1's details and furnishings (the things lane): a pure function of the layout, like {@link Level1Props}, which
 * calls it for every column. No Minecraft types; Level1PropStates turns a {@link Kind#DETAIL} prop into a block.
 *
 * <p>Two kinds of placement:
 * <ul>
 * <li>Per column (common): oil stains in the floor, floor drains, hanging chains from the deck.</li>
 * <li>Per district, a plan ({@link #plan}): each 12x12 cell of the district (between pillar lines) may hold one
 * furnishing in its <em>bay</em>, the strip of it nothing else uses (beside the pallet stacks in open floor, the end
 * lanes of a rack district, the empty cells of a cage district). Pillars carry the wall things (extinguisher cabinet,
 * first-aid station, tool cage) through {@link #mount}.</li>
 * </ul>
 * Rates are per cell or per pillar and lean by region (Level1Layout.Region, weighted by how deep in it the district
 * is): see {@link #odds}. The tier arithmetic (one per N blocks, design/rarity/WORLD.md) is in
 * design/levels/level1/THINGS.md and measured by the census.
 */
public final class Level1Details {
	/** What a DETAIL prop is (its variant's low byte); the high bits carry a part number. */
	public enum Thing {
		OIL_STAIN, FLOOR_DRAIN, CHAIN, CARDBOARD_HEAP, PALLET_JACK, FORKLIFT, SCISSOR_LIFT, CONVEYOR, WORK_LIGHT,
		GENERATOR, VENDING, TOOL_CAGE, EXTINGUISHER, FIRST_AID, TRAILER_WALL, TRAILER_WINDOW, TRAILER_ROOF, TRAILER_DOOR,
		TRAILER_DESK, TRAILER_CABINET
	}

	/** Furnishings a cell's bay can hold. */
	public enum Furnishing { NONE, CARDBOARD, PALLET_JACK, FORKLIFT, SCISSOR_LIFT, CONVEYOR, GENERATOR, VENDING, TRAILER, BOOTH }

	private Level1Details() {}

	public static Prop prop(Thing t, int facing, int part) {
		return new Prop(Kind.DETAIL, facing, t.ordinal() | part << 8);
	}

	public static Prop prop(Thing t, int facing, int part, Stock stock) {
		return new Prop(Kind.DETAIL, facing, t.ordinal() | part << 8, stock);
	}

	public static Thing thing(Prop p) {
		return Thing.values()[p.variant() & 0xFF];
	}

	public static int part(Prop p) {
		return p.variant() >> 8;
	}

	// ---- region odds ----

	/** A rate leaned by region: {@code base} x (1 + (mult[region] - 1) x weight). Order: Region.values(). */
	static double odds(Level1Layout l, int dx, int dz, double base, double... mult) {
		Region r = l.districtRegion(dx, dz);
		double w = l.districtWeight(dx, dz);
		return base * (1 + (mult[r.ordinal()] - 1) * w);
	}

	// ---- per column ----

	/** Fills what's still empty in column (x, z): call last, after everything else in it is placed. */
	static void column(Level1Props props, Prop[] out, int x, int z) {
		Level1Layout l = props.layout();
		if (props.landmarks().covers(x, z)) return;   // a landmark owns its footprint
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		if (l.shape(dx, dz) == Level1Layout.Shape.YARD) return;   // the container yard is the world lane's, kept as it is
		if (l.landing(dx, dz) || nearLift(l, x, z, dx, dz)) {
			floor(l, out, x, z, dx, dz, true);
			return;
		}
		for (Placed p : cachedPlan(props, dx, dz)) {
			if (p.covers(x, z)) {
				// only into empty cells: where the district's shape stands in the way, this column of it is left out
				Prop[] mine = new Prop[out.length];
				p.fill(mine, x, z);
				boolean clash = false;
				for (int i = 0; i < out.length; i++) clash |= mine[i] != null && out[i] != null;
				if (!clash) for (int i = 0; i < out.length; i++) if (mine[i] != null) out[i] = mine[i];
				break;
			}
		}
		floor(l, out, x, z, dx, dz, false);
	}

	/** Oil stains and floor drains in the floor, chains hanging from the deck: in open floor only. */
	private static void floor(Level1Layout l, Prop[] out, int x, int z, int dx, int dz, boolean quiet) {
		if (out[0] != null || out[1] != null || l.onWallLine(x, z) || l.pillar(x, z)) return;
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		if (lx == 0 || lz == 0 || l.floor(x, z) != Level1Layout.Floor.CONCRETE) return;
		if (l.waterY(x, z) > l.floorY(x, z) || l.stairs(x, z) >= 0) return;
		// floor drains: one spot per 12x12 cell (offset 6, 6, between the lamps), about a third of the cells; Drainage most
		if (lx % 12 == 6 && lz % 12 == 6) {
			double p = odds(l, dx, dz, 0.36, 0.8, 0.5, 3.0, 1.0, 1.4, 0.6);
			if (l.roll(700, x, z) < p) out[0] = prop(Thing.FLOOR_DRAIN, 0, 0);
			return;
		}
		if (quiet) return;
		// oil stains: a few hundred columns apart; Machine hall and Parking most, never in Cold storage or Drainage
		double stain = odds(l, dx, dz, 1.0 / 260, 1.0, 0.0, 0.2, 2.5, 3.0, 0.4);
		if (l.roll(701, x, z) < stain) {
			out[0] = prop(Thing.OIL_STAIN, 0, 0);
			return;
		}
		// a loose heap of flattened boxes; Loading and Offices most
		if (l.roll(704, x, z) < odds(l, dx, dz, 1.0 / 450, 1.4, 0.8, 0.3, 1.0, 0.6, 1.6)) {
			out[1] = prop(Thing.CARDBOARD_HEAP, (int) (l.roll(705, x, z) * 4), 0);
			return;
		}
		// a length of chain hanging from the deck, ending 3-4 above the floor; not over the lamp rows
		if (lx % 6 != 3 && lz % 6 != 3 && out.length > 7 && l.roll(702, x, z) < odds(l, dx, dz, 1.0 / 240, 1.0, 0.6, 1.0, 2.0, 0.3, 0.5)) {
			int bottom = 4 + (int) (l.roll(703, x, z) * 2);
			for (int y = bottom; y < out.length; y++) if (out[y] == null) out[y] = prop(Thing.CHAIN, 0, 0);
		}
	}

	private static boolean nearLift(Level1Layout l, int x, int z, int dx, int dz) {
		if (!l.lift(dx, dz)) return false;
		int[] c = Level1Layout.liftCentre(dx, dz);
		return Math.abs(x - c[0]) <= 5 && Math.abs(z - c[1]) <= 5;
	}

	// ---- on pillars ----

	/**
	 * A pillar face cell (the column just in front of face {@code f} of the pillar at (px, pz)) may take a wall
	 * thing at y 1-2: a tool cage on the floor, or an extinguisher cabinet / first-aid station at chest height. One per
	 * pillar at most, on a face picked by the pillar's roll.
	 */
	static void mount(Level1Layout l, Prop[] out, int px, int pz, int f, int i) {
		int dx = Level1Layout.district(px), dz = Level1Layout.district(pz);
		if (l.lift(dx, dz) || l.shape(dx, dz) == Level1Layout.Shape.YARD || out[1] != null || out[2] != null) return;
		int[] mid = Level1Layout.middlePillar(dx, dz);
		if (px == mid[0] && pz == mid[1]) return;   // the breaker's pillar stays clear
		if ((int) (l.roll(720, px, pz) * 8) != f * 2 + i) return;
		double r = l.roll(721, px, pz);
		boolean landing = l.landing(dx, dz);
		double cage = landing ? 0 : odds(l, dx, dz, l.kind(dx, dz) == Level1Layout.Kind.CAGES ? 0.12 : 0.05, 0.8, 0.6, 0.6, 2.2, 1.2, 1.0);
		double ext = odds(l, dx, dz, 0.07, 1.0, 1.0, 0.7, 1.4, 1.0, 1.6);
		double aid = odds(l, dx, dz, 0.016, 0.8, 1.2, 0.6, 1.0, 0.8, 2.5) * (landing ? 3 : 1);
		if (r < cage) out[1] = prop(Thing.TOOL_CAGE, f, 0, Stock.TOOL_CAGE);
		else if (r < cage + ext) out[2] = prop(Thing.EXTINGUISHER, f, 0, Stock.SAFETY);
		else if (r < cage + ext + aid) out[2] = prop(Thing.FIRST_AID, f, 0, Stock.MEDICAL);
	}

	// ---- the district plan ----

	/** One furnishing placed in a cell: its kind, the bay's corner and size (local), along x or z, facing. */
	public record Placed(Furnishing what, int x0, int z0, boolean alongX, int facing, long seed, Level1Layout l) {
		/** Footprint length along the bay and width across it. */
		int length() {
			return switch (what) {
				case FORKLIFT -> 2;
				case CONVEYOR -> 4 + (int) (seed & 1) + (int) ((seed >> 1) & 1);
				case TRAILER -> 7;
				case BOOTH -> 4;
				case GENERATOR -> 3;
				default -> 1;
			};
		}

		int width() {
			return what == Furnishing.TRAILER || what == Furnishing.BOOTH ? 3 : what == Furnishing.GENERATOR ? 2 : 1;
		}

		/** Bay-relative {along, across} of a world column, or null when outside the footprint. */
		int[] rel(int x, int z) {
			int a = alongX ? x - x0 : z - z0, c = alongX ? z - z0 : x - x0;
			return a >= 0 && a < length() && c >= 0 && c < width() ? new int[] {a, c} : null;
		}

		boolean covers(int x, int z) {
			return rel(x, z) != null;
		}

		/** Facing toward +along (0 south +z, 1 west, 2 north, 3 east). */
		int forward() {
			return alongX ? 3 : 0;
		}

		void fill(Prop[] out, int x, int z) {
			int[] r = rel(x, z);
			int a = r[0], c = r[1];
			int fwd = forward(), back = (fwd + 2) % 4;
			int side = alongX ? 0 : 3;   // the +across side faces: +z (south) when along x, +x (east) when along z
			int top = out.length - 1;
			switch (what) {
				case CARDBOARD -> out[1] = prop(Thing.CARDBOARD_HEAP, (int) (seed & 3), 0);
				case PALLET_JACK -> out[1] = prop(Thing.PALLET_JACK, facing, 0);
				case FORKLIFT -> {
					// forks at a = 1 pointing forward, body at a = 0
					boolean forks = a == 1;
					out[1] = prop(Thing.FORKLIFT, fwd, forks ? 0 : 2);
					out[2] = prop(Thing.FORKLIFT, fwd, forks ? 1 : 3);
				}
				case SCISSOR_LIFT -> {
					if (top < 6) return;
					out[1] = prop(Thing.SCISSOR_LIFT, facing, 0);
					out[2] = prop(Thing.SCISSOR_LIFT, facing, 1);
					out[3] = prop(Thing.SCISSOR_LIFT, facing, 1);
					out[4] = prop(Thing.SCISSOR_LIFT, facing, 2);
				}
				case CONVEYOR -> out[1] = prop(Thing.CONVEYOR, (seed & 4) == 0 ? fwd : back, 0);
				case GENERATOR -> {
					// the generator in the middle of a little kit: work lights on either side of it
					if (c == 0 && a == 1) out[1] = prop(Thing.GENERATOR, side, 0);
					else if (c == 0 && (a == 0 || a == 2) && ((seed >> (3 + a)) & 1) == 0) out[1] = prop(Thing.WORK_LIGHT, side, a);
				}
				case VENDING -> {
					out[1] = prop(Thing.VENDING, facing, 0);
					out[2] = prop(Thing.VENDING, facing, 1);
				}
				case TRAILER -> trailer(out, a, c, side, top);
				case BOOTH -> booth(out, a, c, side, top);
				case NONE -> {}
			}
		}

		/**
		 * A site trailer, 3 wide x 7 long: siding walls 3 high with windows, a roof at y 4, a door in the middle of the
		 * +across long side, and inside a desk with a drawer (stores).
		 */
		private void trailer(Prop[] out, int a, int c, int side, int top) {
			if (top < 5) return;
			boolean wall = a == 0 || a == 6 || c == 0 || c == 2;
			int axis = (a == 0 || a == 6) == alongX ? 1 : 0;   // the siding's ribs run along the wall
			out[4] = prop(Thing.TRAILER_ROOF, 0, 0);
			if (!wall) {
				if (a == 5 && c == 1) out[1] = prop(Thing.TRAILER_DESK, (forward() + 2) % 4, 0);
				if (a == 1 && c == 1) out[1] = prop(Thing.TRAILER_CABINET, forward(), 0, Stock.OFFICE);
				return;
			}
			if (c == 2 && a == 3) {
				out[1] = prop(Thing.TRAILER_DOOR, side, 0);
				out[2] = prop(Thing.TRAILER_DOOR, side, 1);
				out[3] = prop(Thing.TRAILER_WALL, 0, axis);
				return;
			}
			boolean window = (c == 0 || c == 2) && (a == 1 || a == 5) || (a == 0 || a == 6) && c == 1;
			for (int y = 1; y <= 3; y++) out[y] = prop(y == 2 && window ? Thing.TRAILER_WINDOW : Thing.TRAILER_WALL, 0, axis);
		}

		/**
		 * A security booth, 3 x 4: the trailer's siding with a band of window right round at eye height, a door on the
		 * +across side, a desk inside facing the door's end.
		 */
		private void booth(Prop[] out, int a, int c, int side, int top) {
			if (top < 5) return;
			boolean wall = a == 0 || a == 3 || c == 0 || c == 2;
			boolean corner = (a == 0 || a == 3) && (c == 0 || c == 2);
			int axis = (a == 0 || a == 3) == alongX ? 1 : 0;
			out[4] = prop(Thing.TRAILER_ROOF, 0, 0);
			if (!wall) {
				if (a == 2) out[1] = prop(Thing.TRAILER_DESK, (forward() + 2) % 4, 0);
				return;
			}
			if (c == 2 && a == 1) {
				out[1] = prop(Thing.TRAILER_DOOR, side, 0);
				out[2] = prop(Thing.TRAILER_DOOR, side, 1);
				out[3] = prop(Thing.TRAILER_WALL, 0, axis);
				return;
			}
			for (int y = 1; y <= 3; y++) out[y] = prop(y == 2 && !corner ? Thing.TRAILER_WINDOW : Thing.TRAILER_WALL, 0, axis);
		}
	}

	private record CachedPlan(Level1Props props, int dx, int dz, List<Placed> plan) {}
	/** Plans by district, per thread (generation and spawn checks ask column by column, a few districts at a time). */
	private static final ThreadLocal<CachedPlan[]> PLANS = ThreadLocal.withInitial(() -> new CachedPlan[64]);

	static List<Placed> cachedPlan(Level1Props props, int dx, int dz) {
		CachedPlan[] plans = PLANS.get();
		int slot = (int) (Level1Layout.key(dx, dz) * 0x9E3779B97F4A7C15L >>> 58);
		CachedPlan c = plans[slot];
		if (c != null && c.props() == props && c.dx() == dx && c.dz() == dz) return c.plan();
		List<Placed> plan = plan(props, dx, dz);
		plans[slot] = new CachedPlan(props, dx, dz, plan);
		return plan;
	}

	/** Headroom a furnishing needs over its floor (ceiling - floor). */
	private static int headroom(Furnishing f) {
		return switch (f) {
			case TRAILER, BOOTH, SCISSOR_LIFT -> 5;
			case VENDING, FORKLIFT -> 3;
			default -> 2;
		};
	}

	/**
	 * Whether a furnishing fits where the plan put it: every column of its footprint on one floor with its headroom,
	 * dry, no stairs, nothing of the warehouse's or the district's shape (decks, posts, offices, machines) in it.
	 */
	private static boolean fits(Level1Props props, Placed p) {
		Level1Layout l = props.layout();
		int floor = l.floorY(p.x0(), p.z0());
		int landing = 0;
		for (int a = 0; a < p.length(); a++) {
			for (int c = 0; c < p.width(); c++) {
				int x = p.alongX() ? p.x0() + a : p.x0() + c, z = p.alongX() ? p.z0() + c : p.z0() + a;
				if (l.floorY(x, z) != floor || l.ceilingY(x, z) - floor < headroom(p.what())) return false;
				if (l.pillar(x, z) || l.onWallLine(x, z) || l.inLift(x, z) || l.rack(x, z) || l.cageFence(x, z) || l.inCage(x, z)) return false;
				if (l.waterY(x, z) > floor || l.stairs(x, z) >= 0 || l.corridor(x, z)) return false;
				// Keep at least one way past the siding at the bottom of the only ramp.
				if ((p.what() == Furnishing.TRAILER || p.what() == Furnishing.BOOTH)
						&& l.dockLanding(x, z) && ++landing == 4) return false;
				if (props.landmarks().covers(x, z)) return false;
				if (props.regions().column(new Prop[l.ceilingY(x, z) - floor], x, z)) return false;
			}
		}
		return true;
	}

	/**
	 * What district (dx, dz) holds, cell by cell: at most one furnishing per 12x12 cell, in its bay. Lifts and the
	 * landing hold none (the lift's surroundings and the camp stay clear); the middle cell keeps the breaker clear.
	 */
	public static List<Placed> plan(Level1Props props, int dx, int dz) {
		Level1Layout l = props.layout();
		List<Placed> out = new ArrayList<>(4);
		if (l.landing(dx, dz) || l.lift(dx, dz) || l.shape(dx, dz) == Level1Layout.Shape.YARD) return List.of();
		Level1Layout.Kind kind = l.kind(dx, dz);
		for (int ci = 0; ci < 4; ci++) {
			for (int cj = 0; cj < 4; cj++) {
				if ((ci == 1 || ci == 2) && (cj == 1 || cj == 2)) continue;   // the cells round the breaker's pillar
				int[] bay = bay(l, kind, dx, dz, ci, cj);
				if (bay == null) continue;
				int cx = dx * 4 + ci, cz = dz * 4 + cj;
				Furnishing f = pick(l, kind, dx, dz, l.roll(730, cx, cz));
				if (f == Furnishing.NONE) continue;
				long seed = l.random(731, cx, cz);
				boolean alongX = bay[4] == 1;
				int len = bay[2], wid = bay[3];
				Placed probe = new Placed(f, 0, 0, alongX, 0, seed, l);
				if (probe.length() > len || probe.width() > wid) continue;
				// slide it somewhere along the bay, keep to the bay's near side across it
				int slack = len - probe.length();
				int along = slack == 0 ? 0 : (int) Long.remainderUnsigned(seed >>> 8, slack + 1);
				int x0 = dx * Level1Layout.DISTRICT + bay[0] + (alongX ? along : 0);
				int z0 = dz * Level1Layout.DISTRICT + bay[1] + (alongX ? 0 : along);
				int facing = (int) Long.remainderUnsigned(seed >>> 20, 4);
				if (f == Furnishing.VENDING) facing = alongX ? 0 : 3;   // its front to the bay's open side
				Placed placed = new Placed(f, x0, z0, alongX, facing, seed, l);
				if (fits(props, placed)) out.add(placed);
			}
		}
		return List.copyOf(out);
	}

	/**
	 * The free strip of a cell: {local x0, z0, length, width, alongX 1|0}, or null. Open floor: the 4-wide strip
	 * beside the cell's pallet spots (offsets 3-6 across, 2-11 along). Racks: the end lanes before and after the rack
	 * runs. Cages: a cell with no cage, its middle.
	 */
	static int[] bay(Level1Layout l, Level1Layout.Kind kind, int dx, int dz, int ci, int cj) {
		boolean flip = l.roll(732, dx * 4 + ci, dz * 4 + cj) < 0.5;
		return switch (kind) {
			case OPEN -> flip ? new int[] {ci * 12 + 2, cj * 12 + 3, 10, 4, 1} : new int[] {ci * 12 + 3, cj * 12 + 2, 10, 4, 0};
			case RACKS -> {
				boolean ax = l.racksAlongX(dx, dz);
				int c = ax ? ci : cj;   // along-the-racks cell index
				if (c != 0 && c != 3) yield null;
				int a0 = c == 0 ? 2 : 41;
				int k = ax ? cj : ci;
				yield ax ? new int[] {a0, k * 12 + 2, 6, 5, 1} : new int[] {k * 12 + 2, a0, 6, 5, 0};
			}
			case CAGES -> l.cage(dx, dz, ci, cj) ? null : flip ? new int[] {ci * 12 + 2, cj * 12 + 4, 10, 4, 1} : new int[] {ci * 12 + 4, cj * 12 + 2, 10, 4, 0};
		};
	}

	/** A cell's furnishing from its roll, by the district's kind and region. Order of mult: Region.values(). */
	private static Furnishing pick(Level1Layout l, Level1Layout.Kind kind, int dx, int dz, double r) {
		boolean open = kind == Level1Layout.Kind.OPEN;
		// per-cell chances (12 usable cells a district): uncommon ~ one per 50-60 blocks, rare ~ one per 120-130 (THINGS.md)
		double[] p = {
				odds(l, dx, dz, 0.10, 1.0, 1.0, 0.0, 0.8, 0.8, 1.2),        // CARDBOARD heap (common with the column ones)
				odds(l, dx, dz, 0.11, 1.6, 0.8, 0.5, 1.0, 1.0, 0.6),        // PALLET_JACK
				odds(l, dx, dz, open ? 0.13 : 0.08, 1.8, 0.6, 0.3, 1.0, 1.2, 0.4),   // FORKLIFT
				odds(l, dx, dz, 0.09, 0.8, 0.8, 0.6, 1.6, 2.0, 0.8),        // SCISSOR_LIFT
				odds(l, dx, dz, 0.09, 1.0, 0.8, 0.5, 3.5, 0.4, 0.4),        // CONVEYOR
				odds(l, dx, dz, 0.016, 0.8, 0.8, 0.6, 2.2, 1.2, 0.8),       // GENERATOR
				odds(l, dx, dz, 0.018, 0.8, 1.0, 0.4, 0.8, 1.2, 2.6),       // VENDING
				open ? odds(l, dx, dz, 0.16, 1.2, 0.6, 0.3, 0.6, 0.8, 3.0) : 0,   // TRAILER (site office)
				odds(l, dx, dz, 0.02, 1.6, 0.6, 0.4, 1.0, 2.5, 1.4),        // BOOTH (security)
		};
		Furnishing[] f = {Furnishing.CARDBOARD, Furnishing.PALLET_JACK, Furnishing.FORKLIFT, Furnishing.SCISSOR_LIFT,
				Furnishing.CONVEYOR, Furnishing.GENERATOR, Furnishing.VENDING, Furnishing.TRAILER, Furnishing.BOOTH};
		double acc = 0;
		for (int i = 0; i < p.length; i++) {
			acc += p[i];
			if (r < acc) return f[i];
		}
		return Furnishing.NONE;
	}
}
