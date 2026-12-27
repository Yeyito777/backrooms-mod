package com.yeyito.backrooms.world;

import java.util.ArrayDeque;
import java.util.function.BiPredicate;

/**
 * Level 0's floor plan: a pure function of the world seed and a column (x, z), so every chunk generates on its own
 * and the same seed always gives the same maze. No Minecraft types in here (tools/level0map renders it to a PNG).
 *
 * <p>Walls stand on an irregular lattice: every 32 blocks of each axis is cut into strips by one of {@link #PARTS},
 * so rooms run from 3-wide corridors to 15-wide halls. Each lattice edge between two corners is a wall segment that
 * is absent, full, has a doorway, or is a stub; how many are present follows a slow "openness" field, which gives
 * cramped mazes in some places and big pillared halls in others. A room never ends up sealed unless you can see
 * into it: if all four of its walls came out full, one of them gets a doorway, or else windows.
 *
 * <p>Shapes on top of the lattice: raised and sunken floors with carpet steps between them, rare tall halls (8-11
 * blocks high, pillared when big enough; doorways into them stay 4 high under a lintel), long one-wide corridors
 * that cut straight through everything, fake doorways with wall right behind them, and windows. Heights are per
 * column ({@link #shape}); walls rise as high as the tallest open column next to them.
 */
public final class Level0Layout {
	/** Carpet. Walls stand on {@code FLOOR_Y + 1 .. CEILING_Y - 1}; the ceiling (tiles and lights) is at CEILING_Y. */
	public static final int FLOOR_Y = 0;
	public static final int CEILING_Y = 5;
	/** The highest any ceiling goes (tall halls); the dimension is 16 high. */
	public static final int MAX_CEILING_Y = 13;

	/** STANDING: soaked carpet under a film of standing water (the wettest parts of flooded regions). */
	public enum Floor { CARPET, PUDDLE, SOAKED, STANDING }
	public enum Ceiling { TILE, LIGHT }

	/**
	 * Large areas, a few hundred blocks across, each with its own character. PLAIN is the default Level 0 (and where
	 * the spawn is); the others bias the shell and props: OFFICE (desks, cubicles), STORAGE (crates, cages), FLOODED
	 * (soaked carpet), DEAD (lights mostly out), OLD (peeling, broken tiles, thin walls).
	 */
	public enum Region { PLAIN, OFFICE, STORAGE, FLOODED, DEAD, OLD }

	/** Region cells: a jittered grid of this many blocks; each column belongs to the nearest cell centre. */
	private static final int REGION_CELL = 192;
	private static final Region[] REGION_ODDS = {
			Region.PLAIN, Region.PLAIN, Region.PLAIN, Region.OFFICE, Region.OFFICE, Region.STORAGE, Region.STORAGE,
			Region.FLOODED, Region.DEAD, Region.OLD, Region.OLD,
	};

	private static final int SPAN = 32;
	private static final int[][] PARTS = {
			{8, 8, 8, 8}, {6, 10, 6, 10}, {10, 6, 10, 6}, {5, 6, 5, 6, 5, 5}, {12, 4, 12, 4}, {4, 12, 4, 12},
			{7, 9, 7, 9}, {16, 16}, {11, 10, 11}, {6, 6, 6, 6, 8}, {8, 4, 8, 4, 8}, {9, 7, 8, 8}, {4, 8, 4, 8, 8},
			{13, 6, 13},
	};
	private static final int LIGHT_GRID = 4;

	/**
	 * Partitions for a 32-block strip that carries a long corridor: the 2 is a strip one block wide between two lattice
	 * lines. Where a run of the corridor is on, its two sides are solid and it crosses everything in its way.
	 */
	private static final int[][] CORRIDOR_PARTS = {{14, 2, 16}, {10, 2, 10, 10}, {16, 2, 14}, {6, 10, 2, 14}, {8, 8, 2, 14}};
	/** Share of 32-block strips (per axis) with a corridor strip, and of a strip's 32-block stretches where it is a corridor. */
	private static final double CORRIDOR_STRIP = 0.12, CORRIDOR_RUN = 0.35, CORRIDOR_DOOR = 0.06;

	/** Floors: share of rooms raised (a slow field), pits in raised areas, platforms in level ones, second-tier platforms. */
	private static final double RAISED = 0.66, PIT_ODDS = 0.3, PLATFORM_ODDS = 0.045, HIGH_ODDS = 0.12;
	/** FULL walls that are fake doorways (a gap with wall right behind it); rooms with all walls full left sealed, windowed. */
	private static final double FAKE_ODDS = 0.1, SEALED_ODDS = 0.7, STRAY_WINDOW_ODDS = 0.04;

	static {
		for (int[] p : CORRIDOR_PARTS) {
			int sum = 0;
			for (int len : p) sum += len;
			if (sum != SPAN) throw new IllegalStateException("partition does not add up to " + SPAN);
		}
		for (int[] p : PARTS) {
			int sum = 0;
			for (int len : p) sum += len;
			if (sum != SPAN) throw new IllegalStateException("partition does not add up to " + SPAN);
		}
	}

	private final long seed;

	public Level0Layout(long seed) {
		this.seed = seed;
	}

	public long seed() { return seed; }

	// ---- columns ----

	/** True where a wall (or pillar) fills the column from floor to ceiling. */
	public boolean wall(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		int lx = x - xs.start, lz = z - zs.start;
		if (lx == 0 && lz == 0) return corner(x, z);
		if (lx == 0) return segment(0, x, zs).wallAt(lz);
		if (lz == 0) return segment(1, z, xs).wallAt(lx);
		return roomPillar(xs, zs, lx, lz) || fakeBack(xs, zs, lx, lz);
	}

	/**
	 * The carpet at a column. Flooded regions lift the wetness field and lower the bar for soaked carpet until nearly
	 * all the floor is wet, with standing water over about half of it and puddles in what is left.
	 */
	public Floor floor(int x, int z) {
		double f = weight(Region.FLOODED, x, z);
		double wet = noise(50, x, z, 20) * (1 - 0.6 * f) + 0.6 * f;   // flooded: the field is lifted, so no dry stretches
		double soaked = 0.83 - 0.2 * f;
		if (f > 0.4 && wet > 0.82 + 0.25 * (1 - f)) return Floor.STANDING;
		if (wet > soaked) return Floor.SOAKED;
		double r = unit(hash(51, x, z));
		if (wet > soaked - 0.06) return r < 0.15 + 0.25 * f ? Floor.PUDDLE : Floor.CARPET;
		return r < 1.0 / 110 + 0.09 * f ? Floor.PUDDLE : Floor.CARPET;
	}

	/**
	 * Pillar fields (an epic sub-biome, design/rarity/WORLD.md): patches {@value #FIELD_R_MIN}-{@value #FIELD_R_MAX}
	 * blocks in radius where the walls between rooms fall away, leaving open carpet with a pillar at every lattice
	 * corner, level floors and the lights on. At most one per {@value #FIELD_CELL}-block cell, held well inside it, none
	 * within {@value #FIELD_CLEAR} of the origin. Whole lattice rooms are in or out (by their centre), so the edge is ragged.
	 */
	public static final int FIELD_CELL = 384, FIELD_R_MIN = 36, FIELD_R_MAX = 52, FIELD_CLEAR = 220;
	private static final double FIELD_ODDS = 0.6;

	/** In a pillar field: an open column of a field room or a lattice column with field rooms on every side. */
	public boolean pillarField(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		Span xb = x == xs.start ? span(0, x - 1) : xs, zb = z == zs.start ? span(1, z - 1) : zs;
		return fieldCell(xs, zs) && fieldCell(xb, zs) && fieldCell(xs, zb) && fieldCell(xb, zb);
	}

	/** {centre x, centre z, radius} of field cell (i, j)'s patch, or null when it has none. */
	private int @org.jspecify.annotations.Nullable [] field(int i, int j) {
		if (unit(hash(90, i, j)) >= FIELD_ODDS) return null;
		int r = FIELD_R_MIN + (int) (unit(hash(91, i, j)) * (FIELD_R_MAX - FIELD_R_MIN + 1));
		int room = FIELD_CELL - 2 * (r + 24);
		int cx = i * FIELD_CELL + r + 24 + (int) (unit(hash(92, i, j)) * room), cz = j * FIELD_CELL + r + 24 + (int) (unit(hash(93, i, j)) * room);
		if ((long) cx * cx + (long) cz * cz < (long) (FIELD_CLEAR + r) * (FIELD_CLEAR + r)) return null;
		return new int[] {cx, cz, r};
	}

	/** A lattice room in a pillar field (its centre inside a patch). */
	private boolean fieldCell(Span xs, Span zs) {
		int cx = xs.start + xs.length / 2, cz = zs.start + zs.length / 2;
		int[] f = field(Math.floorDiv(cx, FIELD_CELL), Math.floorDiv(cz, FIELD_CELL));
		if (f == null) return false;
		long dx = cx - f[0], dz = cz - f[1];
		return dx * dx + dz * dz <= (long) f[2] * f[2];
	}

	/** The nearest pillar field's centre {x, z} to (x, z), looking {@code cells} field cells around; null if none. */
	public int @org.jspecify.annotations.Nullable [] nearestField(int x, int z, int cells) {
		int ci = Math.floorDiv(x, FIELD_CELL), cj = Math.floorDiv(z, FIELD_CELL);
		int[] best = null;
		long bestD = Long.MAX_VALUE;
		for (int i = ci - cells; i <= ci + cells; i++) for (int j = cj - cells; j <= cj + cells; j++) {
			int[] f = field(i, j);
			if (f == null) continue;
			long dx = f[0] - x, dz = f[1] - z, d = dx * dx + dz * dz;
			if (d < bestD) {
				bestD = d;
				best = new int[] {f[0], f[1]};
			}
		}
		return best;
	}

	/** Dead regions keep a lone light burning here and there among the dark ones. */
	public Ceiling ceiling(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		boolean alongX = zs.length == 2 && z == zs.start + 1, alongZ = xs.length == 2 && x == xs.start + 1;
		if (alongX || alongZ) {
			// A one-wide corridor: a light every few blocks down its middle.
			if (Math.floorMod(alongX ? x : z, LIGHT_GRID) != 1) return Ceiling.TILE;
		} else if (Math.floorMod(x, LIGHT_GRID) != 1 || Math.floorMod(z, LIGHT_GRID) != 1) return Ceiling.TILE;
		if (unit(hash(41, x, z)) < 0.05 || wall(x, z)) return Ceiling.TILE;
		if (dark(x, z) && !loneLight(x, z)) return Ceiling.TILE;
		int[] o = open(x, z);
		return o[2] == o[3] ? Ceiling.LIGHT : Ceiling.TILE;
	}

	/** A light left working deep in a dead region, where everything around it is out. */
	public boolean loneLight(int x, int z) {
		return unit(hash(42, x, z)) < 0.035 * weight(Region.DEAD, x, z);
	}

	/** Patches where the lights are out; in dead regions, nearly everywhere. */
	public boolean dark(int x, int z) {
		double dead = weight(Region.DEAD, x, z);
		if (dead < 0.5 && pillarField(x, z)) return false;   // a pillar field keeps its lights on, unless the region is dead
		return noise(40, x, z, 36) > 0.8 - 0.66 * dead;
	}

	// ---- heights ----

	/**
	 * A column's heights. {@code floor}: the floor block's y (open space starts one above); {@code ceiling}: the first
	 * solid block over the open space (for a wall, the top of the wall); {@code top}: the column's highest block, above
	 * {@code ceiling} only over an opening between rooms of different heights (wallpaper fills the gap, like a lintel);
	 * {@code step}: a carpet step (half a block) on the floor, where rooms of different floor heights meet.
	 */
	public record Shape(boolean wall, int floor, int ceiling, int top, boolean step) {}

	public Shape shape(int x, int z) {
		if (wall(x, z)) {
			int[] w = wallHeights(x, z);
			return new Shape(true, w[0], w[1], w[1], false);
		}
		int[] o = open(x, z);
		return new Shape(false, o[0], o[2], o[3], o[1] > o[0]);
	}

	/** The floor block's y at a column (carpet here; open space starts one above); for a wall, where it stands. */
	public int floorY(int x, int z) {
		return wall(x, z) ? wallHeights(x, z)[0] : open(x, z)[0];
	}

	/** The ceiling block's y at a column (tiles and lights); for a wall column, the top of the wall. */
	public int ceilingY(int x, int z) {
		return wall(x, z) ? wallHeights(x, z)[1] : open(x, z)[2];
	}

	/** The column's highest block: the ceiling, or over an opening into a taller room the top of the wallpaper above it. */
	public int topY(int x, int z) {
		return wall(x, z) ? wallHeights(x, z)[1] : open(x, z)[3];
	}

	/** A carpet step (a half block) on the floor of this open column. */
	public boolean step(int x, int z) {
		if (wall(x, z)) return false;
		int[] o = open(x, z);
		return o[1] > o[0];
	}

	/** In a room 8 or more blocks high. */
	public boolean tall(int x, int z) {
		int[] r = room(x, z);
		return r != null && cell(span(0, x), span(1, z)).tall;
	}

	/**
	 * {minFloor, maxFloor, minCeiling, maxCeiling} over the rooms an open column belongs to: its own room, or for a
	 * column on the lattice (a doorway, a gap where a wall is missing) the two or four rooms it joins.
	 */
	private int[] open(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		Span xb = x == xs.start ? span(0, x - 1) : xs, zb = z == zs.start ? span(1, z - 1) : zs;
		int f0 = Integer.MAX_VALUE, f1 = Integer.MIN_VALUE, c0 = Integer.MAX_VALUE, c1 = Integer.MIN_VALUE;
		for (Span a : xb == xs ? new Span[] {xs} : new Span[] {xb, xs}) {
			for (Span b : zb == zs ? new Span[] {zs} : new Span[] {zb, zs}) {
				Cell c = cell(a, b);
				f0 = Math.min(f0, c.floor);
				f1 = Math.max(f1, c.floor);
				c0 = Math.min(c0, c.ceil);
				c1 = Math.max(c1, c.ceil);
			}
		}
		return new int[] {f0, f1, c0, c1};
	}

	/** {floor, top} of a wall column: down to the lowest floor beside it and up to the highest top beside it (diagonals too). */
	private int[] wallHeights(int x, int z) {
		int floor = Integer.MAX_VALUE, top = CEILING_Y;
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				if ((ox == 0 && oz == 0) || wall(x + ox, z + oz)) continue;
				int[] o = open(x + ox, z + oz);
				floor = Math.min(floor, o[0]);
				top = Math.max(top, o[3]);
			}
		}
		return new int[] {floor == Integer.MAX_VALUE ? FLOOR_Y : floor, top};
	}

	/** A lattice cell's floor and ceiling, and whether it is a tall hall. */
	private record Cell(int floor, int ceil, boolean tall) {}

	/**
	 * Floors come in levels 0-2. A slow field raises whole groups of rooms to 1 (rooms take it at their centre), and
	 * some of their bigger rooms are pits back at 0; in level parts, the odd big room is a platform at 1, and in raised
	 * parts at 2 when every room around it is raised. Neighbouring rooms so never differ by more than one, which a
	 * carpet step takes. Ceilings keep four open blocks over the level around (a pit keeps its surroundings' ceiling),
	 * except tall halls: rare big rooms 8-11 blocks high.
	 */
	private Cell cell(Span xs, Span zs) {
		Caches c = caches.get();
		long key = ((long) xs.start << 32) ^ (zs.start & 0xFFFFFFFFL);
		int i = (int) (mix(key) & (Caches.CELLS - 1));
		if (c.cellKeys[i] == key && c.cells[i] != null) return c.cells[i];
		Cell cell = computeCell(xs, zs);
		c.cellKeys[i] = key;
		c.cells[i] = cell;
		return cell;
	}

	/** Per-thread memo of cells and strip partitions: the same few are asked for many times per chunk. */
	private static final class Caches {
		static final int CELLS = 1024, STRIPS = 256, SEGMENTS = 2048;
		final long[] segmentKeys = new long[SEGMENTS];
		final Segment[] segments = new Segment[SEGMENTS];
		final long[] cellKeys = new long[CELLS];
		final Cell[] cells = new Cell[CELLS];
		final int[] stripKeys = new int[STRIPS * 2];
		final int[][] strips = new int[STRIPS * 2][];
	}

	private final ThreadLocal<Caches> caches = ThreadLocal.withInitial(Caches::new);

	private Cell computeCell(Span xs, Span zs) {
		if (fieldCell(xs, zs)) return new Cell(FLOOR_Y, CEILING_Y, false);   // a pillar field is level
		int base = raised(xs, zs) ? 1 : 0;
		int level = base;
		if (xs.length >= 6 && zs.length >= 6) {
			if (base == 1 && pit(xs, zs)) level = 0;
			else if (base == 0 && unit(hash(82, xs.start, zs.start)) < PLATFORM_ODDS) level = 1;
			else if (base == 1 && unit(hash(83, xs.start, zs.start)) < HIGH_ODDS && highOk(xs, zs)) level = 2;
		}
		if (level == base && tallHall(xs, zs)) {
			int ceil = Math.min(MAX_CEILING_Y, level + 9 + (int) (unit(hash(85, xs.start, zs.start)) * 3));
			return new Cell(level, ceil, true);
		}
		return new Cell(level, CEILING_Y + Math.max(level, base), false);
	}

	private boolean raised(Span xs, Span zs) {
		return noise(80, xs.start + xs.length / 2, zs.start + zs.length / 2, 72) > RAISED;
	}

	private boolean pit(Span xs, Span zs) {
		return xs.length >= 6 && zs.length >= 6 && raised(xs, zs) && unit(hash(81, xs.start, zs.start)) < PIT_ODDS;
	}

	/** A second-tier platform needs raised, non-pit rooms on all four sides. */
	private boolean highOk(Span xs, Span zs) {
		Span[][] around = {
				{span(0, xs.start - 1), zs}, {span(0, xs.start + xs.length), zs}, {xs, span(1, zs.start - 1)}, {xs, span(1, zs.start + zs.length)},
		};
		for (Span[] n : around) if (!raised(n[0], n[1]) || pit(n[0], n[1]) || fieldCell(n[0], n[1])) return false;
		return true;
	}

	/** Odds of a tall hall by region: commonest in storage (warehouse), rare among offices. */
	private boolean tallHall(Span xs, Span zs) {
		if (xs.length < 8 || zs.length < 8) return false;
		double r = unit(hash(84, xs.start, zs.start));
		if (r >= 0.06) return false;
		double odds = switch (region(xs.start + xs.length / 2, zs.start + zs.length / 2)) {
			case STORAGE -> 0.06;
			case OFFICE -> 0.008;
			case DEAD, OLD -> 0.03;
			default -> 0.022;
		};
		return r < odds;
	}

	// ---- windows, fake doorways, corridors ----

	/**
	 * A window in this wall column: {lowest y (two blocks high), orient, sealed side} where orient 0 means the wall
	 * runs along z, and the sealed side is the side of the line the room you can't enter is on (0: the low
	 * coordinate side, 1: the high, -1: neither); null for none. Rooms left sealed (all four walls full) get windows in one or two walls, so you can look into a
	 * room you can't reach; once in a while an ordinary wall gets one too.
	 */
	public int[] window(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		int lx = x - xs.start, lz = z - zs.start;
		if ((lx == 0) == (lz == 0)) return null;
		int orient = lx == 0 ? 0 : 1, perp = orient == 0 ? 0 : 1;
		Span along = orient == 0 ? zs : xs;
		int line = orient == 0 ? x : z, pos = orient == 0 ? lz : lx;
		if (along.length < 5 || segment(orient, line, along).kind != FULL) return null;
		int w = Math.min(3, along.length - 4), a = 1 + (along.length - 1 - w) / 2;
		if (pos < a || pos >= a + w) return null;
		Span before = span(perp, line - 1), after = span(perp, line);
		Span[] beforeCell = orient == 0 ? new Span[] {before, along} : new Span[] {along, before};
		Span[] afterCell = orient == 0 ? new Span[] {after, along} : new Span[] {along, after};
		int sealed = windowWall(beforeCell[0], beforeCell[1], orient * 2 + 1) ? 0 : windowWall(afterCell[0], afterCell[1], orient * 2) ? 1 : -1;
		if (sealed < 0 && (before.length < 5 || after.length < 5 || unit(hash(34, line, along.start)) >= STRAY_WINDOW_ODDS)) return null;
		int floor = Math.max(cell(beforeCell[0], beforeCell[1]).floor, cell(afterCell[0], afterCell[1]).floor);
		return new int[] {floor + 2, orient, sealed};
	}

	/** Whether the room xs x zs is sealed and has a window in its wall {@code which} (0/1: low/high x line, 2/3: z). */
	private boolean windowWall(Span xs, Span zs, int which) {
		if (!sealed(xs, zs)) return false;
		int pick = (int) Long.remainderUnsigned(hash(32, xs.start, zs.start), 4);
		return which == pick || (which == (pick + 2) % 4 && unit(hash(35, xs.start, zs.start)) < 0.5);
	}

	/** A room whose walls all came out full, left sealed instead of given a doorway: it gets windows. */
	private boolean sealed(Span xs, Span zs) {
		if (xs.length < 5 || zs.length < 5 || unit(hash(33, xs.start, zs.start)) >= SEALED_ODDS) return false;
		Segment[] walls = {
				baseSegment(0, xs.start, zs), baseSegment(0, xs.start + xs.length, zs),
				baseSegment(1, zs.start, xs), baseSegment(1, zs.start + zs.length, xs),
		};
		for (Segment w : walls) if (w.kind != FULL && w.kind != FAKE) return false;
		return true;
	}

	/** An open column that is a fake doorway: a gap in a wall with wall right behind it. */
	public boolean fakeDoor(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		int lx = x - xs.start, lz = z - zs.start;
		if ((lx == 0) == (lz == 0)) return false;
		Segment seg = lx == 0 ? segment(0, x, zs) : segment(1, z, xs);
		int pos = lx == 0 ? lz : lx;
		return seg.kind == FAKE && pos >= seg.a && pos <= seg.b;
	}

	/** In the middle of a one-wide corridor run (not where it opens out). */
	public boolean corridor(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		if (zs.length == 2 && z == zs.start + 1) return corridorRun(1, Math.floorDiv(zs.start, SPAN), Math.floorDiv(x, SPAN));
		if (xs.length == 2 && x == xs.start + 1) return corridorRun(0, Math.floorDiv(xs.start, SPAN), Math.floorDiv(z, SPAN));
		return false;
	}

	/** The wall that closes a fake doorway, on the room side behind the gap. */
	private boolean fakeBack(Span xs, Span zs, int lx, int lz) {
		if (lx == 1 && behind(segment(0, xs.start, zs), 1, lz)) return true;
		if (lx == xs.length - 1 && behind(segment(0, xs.start + xs.length, zs), 0, lz)) return true;
		if (lz == 1 && behind(segment(1, zs.start, xs), 1, lx)) return true;
		return lz == zs.length - 1 && behind(segment(1, zs.start + zs.length, xs), 0, lx);
	}

	private static boolean behind(Segment s, int side, int pos) {
		return s.kind == FAKE && s.back == side && pos >= s.a && pos <= s.b;
	}

	private boolean corridorStrip(int axis, int s) {
		return unit(hash(12 + axis, s, 0)) < CORRIDOR_STRIP;
	}

	/** Whether the corridor strip {@code s} on {@code axis} is a corridor through the 32-block stretch {@code block} of the other axis. */
	private boolean corridorRun(int axis, int s, int block) {
		return corridorStrip(axis, s) && unit(hash(14 + axis, s, block)) < CORRIDOR_RUN;
	}

	/**
	 * Long corridors override the lattice: across a corridor run nothing stands (it crosses rooms and other
	 * corridors); its two sides are solid but for the odd doorway; where a run ends, the corridor opens out on both
	 * sides into the rooms around. Null where no corridor has a say.
	 */
	private Segment corridorSegment(int orient, int line, Span along) {
		if (along.length == 2) {
			int axis = orient == 0 ? 1 : 0, s = Math.floorDiv(along.start, SPAN);
			if (corridorRun(axis, s, Math.floorDiv(line - 1, SPAN)) || corridorRun(axis, s, Math.floorDiv(line, SPAN))) return Segment.NONE;
		}
		int perp = orient == 0 ? 0 : 1;
		Span before = span(perp, line - 1), after = span(perp, line);
		Span strip = before.length == 2 ? before : after.length == 2 ? after : null;
		if (strip == null) return null;
		int s = Math.floorDiv(strip.start, SPAN), b = Math.floorDiv(along.start, SPAN);
		if (corridorRun(perp, s, b)) {
			long h = hash(17, line, along.start);
			if (unit(h) >= CORRIDOR_DOOR) return new Segment(FULL, 0, 0);
			int a = 1 + (int) (unit(mix(h + 1)) * (along.length - 1));
			return new Segment(DOOR, a, a);
		}
		boolean first = along.start == b * SPAN, last = along.start + along.length == (b + 1) * SPAN;
		if ((first && corridorRun(perp, s, b - 1)) || (last && corridorRun(perp, s, b + 1))) return Segment.NONE;
		return null;
	}

	// ---- regions ----

	/**
	 * The region of a column: the nearest of a jittered grid of cell centres, with a little noise on the border so it
	 * isn't a straight line. The spawn's cell is always PLAIN and one of its neighbours is always OLD (so a thin wall,
	 * Level 0's exit, is near a newcomer).
	 */
	public Region region(int x, int z) {
		return regionAt(x, z).region;
	}

	/**
	 * How far inside its region a column is: 0 on the border, rising to 1 about {@link #REGION_BLEND} blocks in. A
	 * region's biases scale with it, so two regions meet through a stretch of ordinary Level 0 rather than at a line.
	 */
	public double regionWeight(int x, int z) {
		return regionAt(x, z).weight;
	}

	/** {@link #regionWeight} if the column is in region {@code r}, else 0. */
	public double weight(Region r, int x, int z) {
		RegionAt at = regionAt(x, z);
		return at.region == r ? at.weight : 0;
	}

	/** The region of the room holding (x, z) (lattice columns take the room on their high side), and its weight there. */
	public Region roomRegion(int x, int z, double[] weightOut) {
		int[] r = room(x, z);
		if (r == null) r = room(x + 1, z + 1);
		RegionAt at = r == null ? regionAt(x, z) : regionAt(r[0] + r[1] / 2, r[2] + r[3] / 2);
		weightOut[0] = at.weight;
		return at.region;
	}

	/** Border blend width, in blocks. */
	private static final double REGION_BLEND = 16;

	private record RegionAt(Region region, double weight) {}

	/** Last few region lookups per thread: every column asks for its region several times (floor, dark, decay...). */
	private final ThreadLocal<long[]> regionKeys = ThreadLocal.withInitial(() -> {
		long[] k = new long[64];
		java.util.Arrays.fill(k, Long.MIN_VALUE);
		return k;
	});
	private final ThreadLocal<RegionAt[]> regionVals = ThreadLocal.withInitial(() -> new RegionAt[64]);

	private RegionAt regionAt(int x, int z) {
		long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
		int slot = (int) (mix(key) & 63);
		long[] keys = regionKeys.get();
		RegionAt[] vals = regionVals.get();
		if (keys[slot] == key) return vals[slot];
		RegionAt at = computeRegion(x, z);
		keys[slot] = key;
		vals[slot] = at;
		return at;
	}

	/**
	 * The grid is shifted half a cell so the spawn sits in the middle of cell (0, 0), whose centre is held near the
	 * origin: the spawn is always well inside its plain region.
	 */
	private RegionAt computeRegion(int x, int z) {
		double wx = x + REGION_CELL / 2.0 + (noise(70, x, z, 24) - 0.5) * 40, wz = z + REGION_CELL / 2.0 + (noise(71, x, z, 24) - 0.5) * 40;
		int gx = Math.floorDiv((int) Math.floor(wx), REGION_CELL), gz = Math.floorDiv((int) Math.floor(wz), REGION_CELL);
		int bx = 0, bz = 0;
		double best = Double.MAX_VALUE, second = Double.MAX_VALUE;
		for (int i = gx - 1; i <= gx + 1; i++) {
			for (int j = gz - 1; j <= gz + 1; j++) {
				double jitter = (i == 0 && j == 0) || isOldNeighbour(i, j) ? 0.1 : 0.35;
				double cx = (i + 0.5 + jitter * (2 * unit(hash(72, i, j)) - 1)) * REGION_CELL;
				double cz = (j + 0.5 + jitter * (2 * unit(hash(73, i, j)) - 1)) * REGION_CELL;
				double d = Math.sqrt((wx - cx) * (wx - cx) + (wz - cz) * (wz - cz));
				if (d < best) { second = best; best = d; bx = i; bz = j; }
				else if (d < second) second = d;
			}
		}
		double depth = (second - best) / 2;   // about the distance to the border with the nearest other cell
		double w = clamp((depth - 2) / REGION_BLEND);
		return new RegionAt(regionOfCell(bx, bz), smooth(w));
	}

	/** The region of a room, taken at its centre so a room is all one region; for a lattice column, its own region. */
	public Region roomRegion(int x, int z) {
		int[] r = room(x, z);
		return r == null ? region(x, z) : region(r[0] + r[1] / 2, r[2] + r[3] / 2);
	}

	private Region regionOfCell(int i, int j) {
		int si = 0, sj = 0;   // the spawn's cell (the grid is shifted so the origin is its middle)
		if (i == si && j == sj) return Region.PLAIN;
		if (isOldNeighbour(i, j)) return Region.OLD;
		return REGION_ODDS[(int) (unit(hash(75, i, j)) * REGION_ODDS.length)];
	}

	/**
	 * The spawn cell's old neighbour: one of the four beside it (not a diagonal), its centre held near the middle of
	 * its cell like the spawn's, so the border between them is about 96 blocks out and the nearest thin wall a little
	 * past it.
	 */
	private boolean isOldNeighbour(int i, int j) {
		int[][] side = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
		int[] o = side[(int) (unit(hash(74, 0, 0)) * 4)];
		return i == o[0] && j == o[1];
	}

	/** The room whose interior holds (x, z): {xStart, xLength, zStart, zLength} (walls on the lattice lines at the starts and ends), or null on a lattice line. */
	public int[] room(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		if (x == xs.start || z == zs.start) return null;
		return new int[] {xs.start, xs.length, zs.start, zs.length};
	}

	/**
	 * The doorway through (x, z): {orient, first, width} where orient 0 means the wall runs along z (the doorway is
	 * crossed along x), first is the doorway's lowest coordinate along the wall and width its size; null if (x, z) is
	 * not inside a doorway cut into a wall segment with wall on both sides.
	 */
	public int[] doorway(int x, int z) {
		Span xs = span(0, x), zs = span(1, z);
		int lx = x - xs.start, lz = z - zs.start;
		if ((lx == 0) == (lz == 0)) return null;
		int orient = lx == 0 ? 0 : 1;
		Span along = orient == 0 ? zs : xs;
		int line = orient == 0 ? x : z;
		Segment seg = segment(orient, line, along);
		if (seg.kind != DOOR) return null;
		int pos = orient == 0 ? lz : lx;
		if (pos < seg.a || pos > seg.b) return null;
		int first = along.start + seg.a, last = along.start + seg.b;
		boolean closedLow = orient == 0 ? wall(x, first - 1) : wall(first - 1, z);
		boolean closedHigh = orient == 0 ? wall(x, last + 1) : wall(last + 1, z);
		return closedLow && closedHigh ? new int[] {orient, first, seg.b - seg.a + 1} : null;
	}

	/**
	 * Slow field for wall decay: peeling wallpaper and broken ceiling tiles bunch up where it is high, and thin walls
	 * (Level 0's way out) only stand where it is over 0.8. Old regions lift it: their floor is 0.5, so they are worn
	 * throughout and hold most thin walls.
	 */
	public double decay(int x, int z) {
		double o = weight(Region.OLD, x, z);
		return noise(60, x, z, 44) * (1 - 0.5 * o) + 0.5 * o;
	}

	/** A per-position random number in [0, 1) for decoration rolls, independent per salt. */
	public double roll(int salt, int x, int z) {
		return unit(hash(1000 + salt, x, z));
	}

	/** A per-position random long, independent per salt (seeds for loot rolls). */
	public long random(int salt, int x, int z) {
		return hash(5000 + salt, x, z);
	}

	// ---- spawn ----

	/** An open, lit spot near the origin with plenty of maze reachable from it: {x, z}. */
	public int[] findSpawn() {
		return findSpawn((x, z) -> true);
	}

	/** Like {@link #findSpawn()}, also requiring {@code clear} on the spot and its 8 neighbours. */
	public int[] findSpawn(BiPredicate<Integer, Integer> clear) {
		// Keep the original y=0 choice wherever possible. A whole neighbourhood can be raised,
		// in which case the same checks on its raised floor beat the unchecked origin (often a wall).
		int[] raised = null, openFloor = null, bare = null;
		int x = 0, z = 0, dx = 0, dz = -1;
		for (int i = 0; i < 129 * 129; i++) {
			if (!wall(x, z)) {
				int[] heights = open(x, z);
				int floor = heights[0];
				if (openFloor == null && floor == heights[1]) {
					if (bare == null) bare = new int[] {x, z};
					if (clear.test(x, z) && reaches(x, z, 128, 0)) openFloor = new int[] {x, z};
				}
				if ((floor == FLOOR_Y || raised == null) && goodSpawn(x, z, floor)
						&& clearAround(clear, x, z) && noteBySpawn(x, z, clear) != null && reaches(x, z, 128, 0)) {
					if (floor == FLOOR_Y) return new int[] {x, z};
					raised = new int[] {x, z};
				}
			}
			if (x == z || (x < 0 && x == -z) || (x > 0 && x == 1 - z)) {
				int t = dx;
				dx = -dz;
				dz = t;
			}
			x += dx;
			z += dz;
		}
		if (raised != null) return raised;
		// A caller's filter may reject every column. Even then bare is set by (2,2): every strip starts
		// at least 4 wide, fake backs are only one in from an edge and pillars start at least four in.
		return openFloor != null ? openFloor : bare;
	}

	// Keep the old order, then try the remaining spots 2-3 blocks away if those were walls or steps.
	private static final int[][] NOTE_OFFSETS = {
			{2, 1}, {1, 2}, {-2, 1}, {1, -2}, {2, -1}, {-1, 2}, {-2, -1}, {-1, -2}, {3, 0}, {0, 3}, {-3, 0}, {0, -3},
			{2, 0}, {0, 2}, {-2, 0}, {0, -2}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}
	};

	/** The opening note needs a free block over carpet, in sight from the spawn. Check before settling on a room. */
	int @org.jspecify.annotations.Nullable [] noteBySpawn(int sx, int sz, BiPredicate<Integer, Integer> clear) {
		int fy = floorY(sx, sz);
		for (int[] o : NOTE_OFFSETS) {
			int x = sx + o[0], z = sz + o[1];
			if (wall(x, z) || step(x, z) || floorY(x, z) != fy || floor(x, z) != Floor.CARPET || doorway(x, z) != null || !clear.test(x, z)) continue;
			// The first ring is already clear. A spot three blocks away can be behind a wall on the second ring.
			if (Math.abs(o[0]) == 3 || Math.abs(o[1]) == 3) {
				int mx = x - Integer.signum(o[0]), mz = z - Integer.signum(o[1]);
				if (wall(mx, mz) || !clear.test(mx, mz)) continue;
			}
			return new int[] {x, z};
		}
		return null;
	}

	private static boolean clearAround(BiPredicate<Integer, Integer> clear, int x, int z) {
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) if (!clear.test(x + ox, z + oz)) return false;
		return true;
	}

	private boolean goodSpawn(int x, int z, int floor) {
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
			if (wall(x + ox, z + oz)) return false;
			int[] o = open(x + ox, z + oz);
			if (o[0] != floor || o[1] != floor || o[2] != CEILING_Y + floor || o[3] != CEILING_Y + floor) return false;
		}
		if (corridor(x, z) || dark(x, z) || floor(x, z) != Floor.CARPET || region(x, z) != Region.PLAIN) return false;
		return reaches(x, z, 24, 600);
	}

	/**
	 * Reach at least count open columns inside a square, or its edge when count is zero.
	 * A large cluster can still be sealed. Search depth first so the longer check usually finds a way out quickly.
	 */
	private boolean reaches(int x0, int z0, int radius, int count) {
		return reaches(x0, z0, radius, count, null);
	}

	boolean reaches(int x0, int z0, int radius, int count, @org.jspecify.annotations.Nullable BiPredicate<Integer, Integer> blocked) {
		int size = radius * 2 + 1;
		boolean[] seen = new boolean[size * size];
		ArrayDeque<int[]> stack = new ArrayDeque<>();
		stack.push(new int[] {x0, z0});
		seen[radius * size + radius] = true;
		int visited = 0;
		int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		while (!stack.isEmpty()) {
			int[] p = stack.pop();
			if (count == 0) {
				if (Math.abs(p[0] - x0) == radius || Math.abs(p[1] - z0) == radius) return true;
			} else if (++visited >= count) return true;
			for (int[] s : steps) {
				int nx = p[0] + s[0], nz = p[1] + s[1];
				int ix = nx - x0 + radius, iz = nz - z0 + radius;
				if (ix < 0 || iz < 0 || ix >= size || iz >= size || seen[iz * size + ix]) continue;
				seen[iz * size + ix] = true;
				if (!wall(nx, nz) && (blocked == null || !blocked.test(nx, nz))) stack.push(new int[] {nx, nz});
			}
		}
		return false;
	}

	// ---- lattice ----

	private record Span(int start, int length) {}

	/** The strip of the lattice that contains coordinate c on axis 0 (x) or 1 (z). */
	private Span span(int axis, int c) {
		int s = Math.floorDiv(c, SPAN);
		int off = c - s * SPAN;
		int[] parts = parts(axis, s);
		int start = 0;
		for (int len : parts) {
			if (off < start + len) return new Span(s * SPAN + start, len);
			start += len;
		}
		throw new IllegalStateException();
	}

	private int[] parts(int axis, int s) {
		Caches c = caches.get();
		int i = axis * Caches.STRIPS + (s & (Caches.STRIPS - 1));
		int[] parts = c.strips[i];
		if (parts != null && c.stripKeys[i] == s) return parts;
		parts = corridorStrip(axis, s)
				? CORRIDOR_PARTS[(int) Long.remainderUnsigned(hash(16 + axis, s, 0), CORRIDOR_PARTS.length)]
				: PARTS[(int) Long.remainderUnsigned(hash(10 + axis, s, 0), PARTS.length)];
		c.stripKeys[i] = s;
		c.strips[i] = parts;
		return parts;
	}

	/** How open the maze is around (x, z): 0 = cramped rooms, 1 = open halls. */
	private double openness(int x, int z) {
		return clamp((noise(1, x, z, 56) - 0.38) / 0.4);
	}

	private boolean corner(int x, int z) {
		Span zBefore = span(1, z - 1), zAfter = span(1, z), xBefore = span(0, x - 1), xAfter = span(0, x);
		if (fieldCell(xBefore, zBefore) && fieldCell(xAfter, zBefore) && fieldCell(xBefore, zAfter) && fieldCell(xAfter, zAfter)) return true;
		if (segment(0, x, zBefore).wallAt(zBefore.length - 1) || segment(0, x, zAfter).wallAt(1)
				|| segment(1, z, xBefore).wallAt(xBefore.length - 1) || segment(1, z, xAfter).wallAt(1)) return true;
		return unit(hash(31, x, z)) < 0.12 + 0.4 * openness(x, z);
	}

	private boolean roomPillar(Span xs, Span zs, int lx, int lz) {
		if (xs.length < 10 || zs.length < 10) return false;
		if (unit(hash(30, xs.start, zs.start)) >= 0.6 && !cell(xs, zs).tall) return false;
		return pillarAt(xs.length, lx) && pillarAt(zs.length, lz);
	}

	private static boolean pillarAt(int len, int l) {
		if (len >= 14) return l == len / 3 || l == len - len / 3;
		return l == len / 2;
	}

	// ---- wall segments ----

	private static final int ABSENT = 0, FULL = 1, DOOR = 2, STUB = 3, FAKE = 4;

	/**
	 * A lattice edge; positions 1..length-1 run between its two corners. DOOR: gap at [a, b]; STUB: wall at [a, b];
	 * FAKE: a gap at [a, b] with wall right behind it, in the room on side {@code back} (0: before the line, 1: after).
	 */
	private record Segment(int kind, int a, int b, int back) {
		static final Segment NONE = new Segment(ABSENT, 0, 0);

		Segment(int kind, int a, int b) {
			this(kind, a, b, 0);
		}

		boolean wallAt(int pos) {
			return switch (kind) {
				case FULL -> true;
				case DOOR, FAKE -> pos < a || pos > b;
				case STUB -> pos >= a && pos <= b;
				default -> false;
			};
		}
	}

	/**
	 * The segment on lattice line {@code line} of orientation {@code orient} (0: the line is x = line and runs along
	 * z; 1: z = line, along x), over the strip {@code along}.
	 */
	private Segment segment(int orient, int line, Span along) {
		Caches c = caches.get();
		long key = ((long) line << 33) ^ ((long) orient << 32) ^ (along.start & 0xFFFFFFFFL);
		int i = (int) (mix(key) & (Caches.SEGMENTS - 1));
		if (c.segments[i] != null && c.segmentKeys[i] == key) return c.segments[i];
		Segment seg = computeSegment(orient, line, along);
		c.segmentKeys[i] = key;
		c.segments[i] = seg;
		return seg;
	}

	private Segment computeSegment(int orient, int line, Span along) {
		int perp0 = orient == 0 ? 0 : 1;
		Span b0 = span(perp0, line - 1), a0 = span(perp0, line);
		if (orient == 0 ? fieldCell(b0, along) && fieldCell(a0, along) : fieldCell(along, b0) && fieldCell(along, a0)) return Segment.NONE;
		Segment base = baseSegment(orient, line, along);
		if (base.kind != FULL && base.kind != FAKE) return base;
		int perp = orient == 0 ? 0 : 1;
		Span before = span(perp, line - 1), after = span(perp, line);
		if (opens(orient, before, along, 1) || opens(orient, after, along, 0)) {
			int w = Math.min(2, along.length - 2);
			int a = Math.max(1, (along.length - w) / 2);
			return new Segment(DOOR, a, a + w - 1);
		}
		return base;
	}

	/**
	 * Whether the room spanning {@code across} x {@code along} (across is on the segment's perpendicular axis) picks its
	 * {@code side} wall on this orientation (0 = low side, 1 = high side) to cut a doorway, because all four of its
	 * walls came out full.
	 */
	private boolean opens(int orient, Span across, Span along, int side) {
		Span xs = orient == 0 ? across : along, zs = orient == 0 ? along : across;
		Segment[] walls = {
				baseSegment(0, xs.start, zs), baseSegment(0, xs.start + xs.length, zs),
				baseSegment(1, zs.start, xs), baseSegment(1, zs.start + zs.length, xs),
		};
		for (Segment w : walls) if (w.kind != FULL && w.kind != FAKE) return false;
		if (sealed(xs, zs)) return false;
		int pick = (int) Long.remainderUnsigned(hash(32, xs.start, zs.start), 4);
		return pick == orient * 2 + side;
	}

	private Segment baseSegment(int orient, int line, Span along) {
		Segment corridor = corridorSegment(orient, line, along);
		if (corridor != null) return corridor;
		long h = hash(20 + orient, line, along.start);
		int mid = along.start + along.length / 2;
		double open = orient == 0 ? openness(line, mid) : openness(mid, line);
		if (unit(h) >= 0.93 - 0.7 * open) return Segment.NONE;
		int len = along.length;
		double kind = unit(mix(h + 1));
		if (kind < 0.3) {
			if (len >= 6 && unit(mix(h + 6)) < FAKE_ODDS) {
				int back = unit(mix(h + 7)) < 0.5 ? 0 : 1, perp = orient == 0 ? 0 : 1;
				if ((back == 0 ? span(perp, line - 1) : span(perp, line)).length >= 5) {
					int w = 1 + (int) (unit(mix(h + 8)) * 2);
					int a = 2 + (int) (unit(mix(h + 9)) * (len - 3 - w));
					return new Segment(FAKE, a, a + w - 1, back);
				}
			}
			return new Segment(FULL, 0, 0);
		}
		if (kind < 0.85 || len < 4) {
			int w = 1 + (int) (unit(mix(h + 2)) * Math.min(3, len - 2));
			int a = 1 + (int) (unit(mix(h + 3)) * (len - w));
			return new Segment(DOOR, a, a + w - 1);
		}
		int k = 1 + (int) (unit(mix(h + 4)) * (len - 2));
		return unit(mix(h + 5)) < 0.5 ? new Segment(STUB, 1, k) : new Segment(STUB, len - k, len - 1);
	}

	// ---- randomness ----

	private long hash(int salt, int a, int b) {
		return mix(seed ^ mix(salt * 0x9E3779B97F4A7C15L ^ mix(((long) a << 32) ^ (b & 0xFFFFFFFFL))));
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	private static double unit(long h) {
		return (h >>> 11) * 0x1.0p-53;
	}

	/** Smooth value noise in [0, 1] on a lattice of {@code cell} blocks. */
	private double noise(int salt, int x, int z, int cell) {
		int cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
		double fx = smooth((x - cx * cell + 0.5) / cell), fz = smooth((z - cz * cell + 0.5) / cell);
		double a = unit(hash(salt, cx, cz)), b = unit(hash(salt, cx + 1, cz));
		double c = unit(hash(salt, cx, cz + 1)), d = unit(hash(salt, cx + 1, cz + 1));
		return lerp(fz, lerp(fx, a, b), lerp(fx, c, d));
	}

	private static double smooth(double t) { return t * t * (3 - 2 * t); }
	private static double lerp(double t, double a, double b) { return a + (b - a) * t; }
	private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
}
