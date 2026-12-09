package com.yeyito.backrooms.world;

import com.yeyito.backrooms.block.level0.InteriorWindowBlock;
import com.yeyito.backrooms.block.level0.Landmarks;
import com.yeyito.backrooms.block.level0.Level0Shapes;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.StorageBlock;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.SteamPipeBlock;
import com.yeyito.backrooms.block.level2.WallLampBlock;
import com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks;
import com.yeyito.backrooms.block.level2.places.LineGaugeBlock;
import com.yeyito.backrooms.block.level2.places.OutfallBarsBlock;
import com.yeyito.backrooms.block.level2.places.PileBlock;
import com.yeyito.backrooms.world.Level2Landmarks.Kind;
import com.yeyito.backrooms.world.Level2Landmarks.Site;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

/**
 * The blocks of {@link Level2Landmarks}: Level2ChunkGenerator hands each column it built ({@code col[y - MIN_Y]}) to
 * {@link #column}, which rebuilds it when a landmark covers it. A landmark owns its cells from the bottom of the world
 * to the top; its outer ring is wall, opened where a tunnel runs in. The OUTFALL is the exception: of its three cells
 * only the dead end is rebuilt above the subfloor, the next two keep their tunnels and get the flooded passage and the
 * culvert underneath.
 */
public final class Level2LandmarkBlocks {
	private static final int O = -Level2Layout.MIN_Y;
	private static final int F = Level2Layout.FLOOR_Y, C = Level2Layout.CEILING_Y, P = Level2Layout.PIPE_Y;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final Direction[] DIRS = {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};

	/** Room heights (the roof block's y) by kind. */
	public static final int CISTERN_ROOF = 14, FURNACE_ROOF = 10, PUMP_ROOF = 6, GAUGE_ROOF = 6;
	/** Cistern pool floor and the top of its water. */
	public static final int CISTERN_BED = -8, CISTERN_WATER = 0;
	/** Flooded junction pool floor. */
	public static final int JUNCTION_BED = -5;
	/** Outfall: the passage's floor under the next node, and the culvert's water and roof. */
	public static final int OUTFALL_BED = -6, PASSAGE_TOP = -3;
	/** Outfall, along its run from the dead end's back wall: bars and daylight. */
	public static final int BARS_A = 21, DAYLIGHT_A = 23;
	/** Surface hatch: the shaft runs from the room's roof up to the daylight's underside. */
	public static final int SHAFT_TOP = 30;

	private Level2LandmarkBlocks() {}

	/** Rebuilds column (x, z) if a landmark covers it; returns the column. */
	public static BlockState[] column(Level2Layout l, int x, int z, BlockState[] col) {
		Level2Landmarks marks = Level2Landmarks.of(l);
		Site s = marks.at(x, z);
		if (s == null) return col;
		switch (s.kind()) {
			case OUTFALL -> outfall(marks, s, x, z, col);
			case PUMP_ROOM -> pumpRoom(marks, s, x, z, col);
			case FLOODED_JUNCTION -> junction(marks, s, x, z, col);
			case LOCKER_ROOM -> lockerRoom(marks, s, x, z, col);
			case GAUGE_HALL -> gaugeHall(marks, s, x, z, col);
			case CISTERN -> cistern(marks, s, x, z, col);
			case COLLAPSED_TUNNEL -> collapsed(marks, s, x, z, col);
			case FURNACE -> furnace(marks, s, x, z, col);
			case OVERSEER_OFFICE -> office(marks, s, x, z, col);
			case SURFACE_HATCH -> hatch(marks, s, x, z, col);
		}
		return col;
	}

	/** The loot table a landmark's container at (x, y, z) rolls, or null (an empty one). */
	public static @Nullable String loot(Level2Layout l, int x, int y, int z) {
		Site s = Level2Landmarks.of(l).at(x, z);
		if (s == null) return null;
		return switch (s.kind()) {
			case LOCKER_ROOM -> l.roll(760, x, z) < 0.55 ? "chests/level_2/lockers" : null;
			case OVERSEER_OFFICE -> "chests/level_2/overseer";
			default -> null;
		};
	}

	// ---- helpers ----

	private static void set(BlockState[] col, int y, BlockState s) {
		int i = y + O;
		if (i >= 0 && i < col.length) col[i] = s;
	}

	private static void fill(BlockState[] col, int y0, int y1, BlockState s) {
		for (int y = y0; y <= y1; y++) set(col, y, s);
	}

	private static BlockState facing(Block b, Direction d) {
		return b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
	}

	/** The world direction of a step (du, dv) in the site's frame. */
	private static Direction dir(Site s, int du, int dv) {
		int[] a = s.xz(4, 4), b = s.xz(4 + du, 4 + dv);
		int dx = b[0] - a[0], dz = b[1] - a[1];
		return dx < 0 ? Direction.WEST : dx > 0 ? Direction.EAST : dz < 0 ? Direction.NORTH : Direction.SOUTH;
	}

	/** Solid from the bottom of the world to {@code top}: the landmark's shell. */
	private static void solid(BlockState[] col, int top, BlockState wall) {
		set(col, Level2Layout.MIN_Y, Level2Blocks.SUBFLOOR.defaultBlockState());
		fill(col, Level2Layout.MIN_Y + 1, top, wall);
		fill(col, top + 1, Level2Layout.MAX_Y, AIR);
	}

	/**
	 * A room column: concrete below, {@code floor} at F, air up to the roof at {@code roof}, nothing above; on the outer
	 * ring a wall of {@code wall} (the tunnels' paint band at F + 1) to the roof, opened 3 high where a tunnel runs in.
	 * Returns true for the room's inside (false for wall and doorway).
	 */
	private static boolean room(Level2Landmarks m, Site s, int x, int z, BlockState[] col, int roof, BlockState floor, BlockState wall, @Nullable BlockState band) {
		solid(col, F - 1, Level2Blocks.TUNNEL_CONCRETE.defaultBlockState());
		set(col, F, floor);
		int[] uv = s.uv(x, z);
		boolean ring = uv[0] == 0 || uv[1] == 0 || uv[0] == s.length() - 1 || uv[1] == s.breadth() - 1;
		if (!ring) {
			fill(col, F + 1, roof - 1, AIR);
			set(col, roof, Level2Blocks.TUNNEL_CEILING.defaultBlockState());
			return true;
		}
		fill(col, F + 1, roof, wall);
		if (band != null) set(col, F + 1, band);
		if (m.doorway(s, x, z) != null) {
			set(col, F, Level2Blocks.TUNNEL_FLOOR.defaultBlockState());
			fill(col, F + 1, C - 1, AIR);
			set(col, C, Level2Blocks.TUNNEL_CEILING.defaultBlockState());
		}
		return false;
	}

	private static boolean ring(Site s, int u, int v) {
		return u == 0 || v == 0 || u == s.length() - 1 || v == s.breadth() - 1;
	}

	/** Whether a doorway opens within {@code r} columns of frame cell (u, v) on the ring (furniture keeps clear of it). */
	private static boolean nearDoor(Level2Landmarks m, Site s, int u, int v, int r) {
		for (int du = -r; du <= r; du++)
			for (int dv = -r; dv <= r; dv++) {
				int uu = u + du, vv = v + dv;
				if (uu < 0 || vv < 0 || uu >= s.length() || vv >= s.breadth() || !ring(s, uu, vv)) continue;
				int[] xz = s.xz(uu, vv);
				if (m.doorway(s, xz[0], xz[1]) != null) return true;
			}
		return false;
	}

	/** A caged bulb at (x, y, z) on a wall, facing {@code into} the room. */
	private static BlockState bulb(Direction into, boolean lit) {
		return facing(Level2Blocks.CAGED_BULB, into).setValue(WallLampBlock.LIT, lit);
	}

	/** Bulbs on the room's inner wall face: frame cells next to the ring at every {@code every} along the long walls, middle of the ends. */
	private static void wallBulbs(Level2Landmarks m, Site s, int u, int v, BlockState[] col, int y, int every, double litChance, Level2Layout l, int x, int z) {
		int L = s.length(), B = s.breadth();
		Direction into = null;
		if (v == 1 && u % every == every / 2 && u > 1 && u < L - 2) into = dir(s, 0, 1);
		else if (v == B - 2 && u % every == every / 2 && u > 1 && u < L - 2) into = dir(s, 0, -1);
		if (into == null || nearDoor(m, s, u, v, 1)) return;
		set(col, y, bulb(into, l.roll(761, x, z) < litChance));
	}

	private static BlockState pipe(LineColour c, Direction... joins) {
		BlockState st = Level2Blocks.STEAM_PIPE.defaultBlockState().setValue(LineColour.PROPERTY, c);
		for (Direction d : joins) st = st.setValue(SteamPipeBlock.SIDES.get(d), true);
		return st;
	}

	private static @Nullable Block optional(String id) {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("backrooms", id)).orElse(null);
	}

	// ---- the pump room (2x2) ----

	private static void pumpRoom(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		BlockState concrete = Level2Blocks.TUNNEL_CONCRETE.defaultBlockState();
		if (!room(m, s, x, z, col, PUMP_ROOF, Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), concrete, Level2Blocks.TUNNEL_PAINT.defaultBlockState())) return;
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		// the sump: grating over water down the middle
		if (v >= 5 && v <= 10 && u >= 2 && u <= 13) {
			set(col, F, Level2Blocks.FLOOR_GRATE.defaultBlockState());
			fill(col, F - 2, F - 1, WATER);
		}
		// two rows of three pumps facing the sump, each with its discharge pipe up into the roof
		if ((v == 3 || v == 12) && (u == 3 || u == 7 || u == 11)) {
			set(col, F + 1, facing(Level2PlaceBlocks.PUMP, dir(s, 0, v == 3 ? 1 : -1)));
			for (int y = F + 2; y < PUMP_ROOF; y++) set(col, y, pipe(LineColour.GREY, Direction.UP, Direction.DOWN));
		}
		// a header pipe along each row under the roof, joining the discharges
		if ((v == 3 || v == 12) && u >= 3 && u <= 11) {
			Direction a = dir(s, -1, 0), b = dir(s, 1, 0);
			BlockState h = u == 3 ? pipe(LineColour.GREY, b) : u == 11 ? pipe(LineColour.GREY, a) : pipe(LineColour.GREY, a, b);
			if (u == 3 || u == 7 || u == 11) h = h.setValue(SteamPipeBlock.SIDES.get(Direction.DOWN), true);
			set(col, PUMP_ROOF - 1, h);
		}
		wallBulbs(m, s, u, v, col, PUMP_ROOF - 1, 5, 0.85, l, x, z);
	}

	// ---- the flooded junction (1 node) ----

	private static void junction(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		if (!room(m, s, x, z, col, C, Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2Blocks.TUNNEL_CONCRETE.defaultBlockState(),
				Level2Blocks.TUNNEL_PAINT.defaultBlockState())) return;
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		if (u >= 2 && u <= 5 && v >= 2 && v <= 5) {
			set(col, JUNCTION_BED, Level2Blocks.SUBFLOOR.defaultBlockState());
			fill(col, JUNCTION_BED + 1, F, WATER);
		} else if (l.roll(762, x, z) < 0.3) {
			set(col, F, Level2Blocks.FLOOR_GRATE.defaultBlockState());
		}
		// the line that used to cross it overhead, grey now
		if (v == 4) set(col, P, pipe(LineColour.GREY, dir(s, -1, 0), dir(s, 1, 0)));
		if (u == 1 && v == 2) set(col, P, bulb(dir(s, 1, 0), l.roll(763, s.i0(), s.j0()) < 0.6));
	}

	// ---- the storm-drain outfall (a dead end and the two nodes past it) ----

	/** Along the outfall from the dead end's back wall (0) to the daylight (23), and across its centre line (-4..3). */
	public static int[] run(Site s, int x, int z) {
		int[] d = s.deadEnd();
		int dx0 = d[0] * Level2Layout.GRID, dz0 = d[1] * Level2Layout.GRID;
		return switch (s.ahead()) {
			case Level2Layout.EAST -> new int[] {x - dx0, z - (dz0 + 4)};
			case Level2Layout.WEST -> new int[] {dx0 + 7 - x, z - (dz0 + 4)};
			case Level2Layout.SOUTH -> new int[] {z - dz0, x - (dx0 + 4)};
			default -> new int[] {dz0 + 7 - z, x - (dx0 + 4)};
		};
	}

	/** World column of (along, across) on an outfall. */
	public static int[] runXZ(Site s, int a, int c) {
		int[] d = s.deadEnd();
		int dx0 = d[0] * Level2Layout.GRID, dz0 = d[1] * Level2Layout.GRID;
		return switch (s.ahead()) {
			case Level2Layout.EAST -> new int[] {dx0 + a, dz0 + 4 + c};
			case Level2Layout.WEST -> new int[] {dx0 + 7 - a, dz0 + 4 + c};
			case Level2Layout.SOUTH -> new int[] {dx0 + 4 + c, dz0 + a};
			default -> new int[] {dx0 + 4 + c, dz0 + 7 - a};
		};
	}

	/** The floor of the dead end's slope at {@code a} (0..7): down one a block into the water. */
	public static int slopeFloor(int a) {
		return Math.max(F - a, OUTFALL_BED);
	}

	private static void outfall(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		int[] r = run(s, x, z);
		int a = r[0], c = r[1];
		BlockState culvert = Level2PlaceBlocks.CULVERT.defaultBlockState(), concrete = Level2Blocks.TUNNEL_CONCRETE.defaultBlockState();
		if (a < Level2Layout.GRID) {
			// the dead end: its tunnel runs on, then down into the water, lined with culvert
			solid(col, C, concrete);
			if (Math.abs(c) > 2) return;
			if (Math.abs(c) == 2) {
				if (a >= 1) fill(col, slopeFloor(a) - 1, C - 1, culvert);
				set(col, F + 1, a >= 1 ? culvert : Level2Blocks.TUNNEL_PAINT.defaultBlockState());
				if (a == 1 && c == -2) set(col, P, bulb(across(s, 1), m.layout().roll(764, s.i0(), s.j0()) < 0.7));
				return;
			}
			int floor = slopeFloor(a);
			set(col, floor, a == 0 ? Level2Blocks.TUNNEL_FLOOR.defaultBlockState() : culvert);
			fill(col, floor + 1, F, WATER);
			fill(col, Math.max(floor + 1, F + 1), C - 1, AIR);
			set(col, C, a >= 2 ? culvert : Level2Blocks.TUNNEL_CEILING.defaultBlockState());
			return;
		}
		// under the next two nodes: leave their tunnels, rebuild below the subfloor
		BlockState fillB = concrete;
		for (int y = Level2Layout.MIN_Y + 1; y < 0; y++) set(col, y, fillB);
		if (a < 2 * Level2Layout.GRID) {
			if (Math.abs(c) <= 1) {
				set(col, OUTFALL_BED, culvert);
				fill(col, OUTFALL_BED + 1, PASSAGE_TOP, WATER);
				set(col, PASSAGE_TOP + 1, culvert);
			} else if (Math.abs(c) == 2) fill(col, OUTFALL_BED, PASSAGE_TOP + 1, culvert);
			return;
		}
		// the culvert: shallow water running out, bars across its mouth, daylight
		if (Math.abs(c) > 3) return;
		if (a >= DAYLIGHT_A) {
			fill(col, OUTFALL_BED, 0, Landmarks.OUTSIDE_LIGHT.defaultBlockState());
			return;
		}
		fill(col, OUTFALL_BED - 1, 0, culvert);
		if (Math.abs(c) == 3) return;
		if (a < 2 * Level2Layout.GRID + 1) {
			if (Math.abs(c) <= 1) {
				fill(col, OUTFALL_BED + 1, PASSAGE_TOP, WATER);
				fill(col, PASSAGE_TOP + 1, -1, AIR);
			}
			return;
		}
		int top = Math.abs(c) <= 1 ? -1 : -2;
		set(col, OUTFALL_BED + 1, WATER);
		fill(col, OUTFALL_BED + 2, top, AIR);
		if (a == BARS_A) {
			Direction.Axis axis = s.ahead() == Level2Layout.EAST || s.ahead() == Level2Layout.WEST ? Direction.Axis.Z : Direction.Axis.X;
			for (int y = OUTFALL_BED + 1; y <= top; y++) {
				boolean broken = (c == 0 || c == 1) && y <= OUTFALL_BED + 2;
				set(col, y, Level2PlaceBlocks.OUTFALL_BARS.defaultBlockState().setValue(AxisBlock.AXIS, axis).setValue(OutfallBarsBlock.BROKEN, broken));
			}
		}
	}

	/** The world direction across an outfall's run, toward +c ({@code sign} 1) or -c. */
	private static Direction across(Site s, int sign) {
		int[] a = runXZ(s, 3, 0), b = runXZ(s, 3, sign);
		int dx = b[0] - a[0], dz = b[1] - a[1];
		return dx < 0 ? Direction.WEST : dx > 0 ? Direction.EAST : dz < 0 ? Direction.NORTH : Direction.SOUTH;
	}

	// ---- the locker room (2x1) ----

	private static void lockerRoom(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		if (!room(m, s, x, z, col, C, Level2PlaceBlocks.FLOOR_TILE.defaultBlockState(), Level2PlaceBlocks.WALL_TILE.defaultBlockState(), null)) {
			int[] uv = s.uv(x, z);
			if (m.doorway(s, x, z) == null) set(col, F + 2, Level2PlaceBlocks.WALL_TILE_BAND.defaultBlockState());
			return;
		}
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1], L = s.length(), B = s.breadth();
		// lockers along both long walls, a gap every fifth, none by a doorway
		if ((v == 1 || v == B - 2) && u >= 2 && u <= L - 3 && u % 5 != 0 && !nearDoor(m, s, u, v, 1)) {
			Direction out = dir(s, 0, v == 1 ? 1 : -1);
			set(col, F + 1, Level2PlaceBlocks.LOCKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out));
			set(col, F + 2, facing(Level2PlaceBlocks.LOCKER_TOP, out));
		}
		// a bench down the middle
		if (v == B / 2 - 1 && u >= 4 && u <= L - 5 && u != L / 2) {
			Direction.Axis along = dir(s, 1, 0).getAxis();
			set(col, F + 1, Level2PlaceBlocks.BENCH.defaultBlockState().setValue(AxisBlock.AXIS, along));
		}
		// showers on one end wall (the things lane's shower, if the build has it), a drain under them
		Block shower = optional("shower"), drain = optional("floor_drain");
		if (u == L - 2 && v >= 2 && v <= B - 3 && (v & 1) == 0 && !nearDoor(m, s, u, v, 1)) {
			if (shower != null) set(col, F + 3, shower.defaultBlockState().hasProperty(HorizontalDirectionalBlock.FACING)
					? facing(shower, dir(s, -1, 0)) : shower.defaultBlockState());
			if (drain != null) set(col, F, drain.defaultBlockState());
		}
		// a bulb in the middle of each long wall
		if ((v == 1 || v == B - 2) && u == L / 2) set(col, P, bulb(dir(s, 0, v == 1 ? 1 : -1), l.roll(765, s.i0(), s.j0() + v) < 0.8));
	}

	// ---- the gauge hall (3x1) ----

	/**
	 * The hall's three live dials, one per line of the sector: their frame u (on the back wall's face, v breadth - 2, at
	 * y F + 3), the first three from the middle outward, three apart, with no doorway beside them.
	 */
	public static int[] liveU(Level2Landmarks m, Site s) {
		int[] out = new int[3];
		int n = 0, mid = s.length() / 2, v = s.breadth() - 2;
		for (int k = 0; n < 3 && k < s.length(); k++) {
			int u = mid + (k % 2 == 0 ? k / 2 : -(k / 2 + 1)) * 3;
			if (u < 2 || u > s.length() - 3 || nearDoor(m, s, u, v, 1)) continue;
			boolean clash = false;
			for (int i = 0; i < n; i++) clash |= out[i] == u;
			if (!clash) out[n++] = u;
		}
		while (n < 3) out[n] = out[n++ - 1];
		return out;
	}

	private static void gaugeHall(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		if (!room(m, s, x, z, col, GAUGE_ROOF, Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2Blocks.TUNNEL_CONCRETE.defaultBlockState(),
				Level2Blocks.TUNNEL_PAINT.defaultBlockState())) return;
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1], L = s.length(), B = s.breadth();
		if (v == B - 2 && u >= 2 && u <= L - 3 && !nearDoor(m, s, u, v, 1)) {
			Direction out = dir(s, 0, -1);
			Level2Layout.Sector sec = l.sectorAt(x, z);
			int[] live = liveU(m, s);
			for (int y = F + 2; y <= F + 4; y++) {
				int line = -1;
				for (int k = 0; k < 3; k++) if (y == F + 3 && u == live[k]) line = k;
				if (line < 0 && l.roll(766, x * 31 + y, z) < 0.18) continue;
				LineColour c = line >= 0 ? LineColour.of(sec.lines[line].colour) : LineColour.GREY;
				int needle = line >= 0 ? 0 : (int) (l.roll(767, x * 31 + y, z) * 5);
				set(col, y, Level2PlaceBlocks.LINE_GAUGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out)
						.setValue(LineColour.PROPERTY, c).setValue(LineGaugeBlock.NEEDLE, needle));
			}
		}
		// the watchman's desk and chair facing the dials
		if (v == 2 && u == L / 2) set(col, F + 1, facing(Level0Storage.OFFICE_DESK, dir(s, 0, 1)));
		if (v == 3 && u == L / 2) set(col, F + 1, facing(Level0Storage.OFFICE_CHAIR, dir(s, 0, 1)));
		if (v == 1 && u % 6 == 3 && u > 1 && u < L - 2 && !nearDoor(m, s, u, v, 1)) set(col, F + 3, bulb(dir(s, 0, 1), l.roll(768, x, z) < 0.75));
	}

	// ---- the cistern (2x2) ----

	private static void cistern(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		BlockState brick = Level2PlaceBlocks.CISTERN_BRICK.defaultBlockState();
		if (!room(m, s, x, z, col, CISTERN_ROOF, brick, brick, null)) return;
		set(col, CISTERN_ROOF, brick);
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1], L = s.length(), B = s.breadth();
		boolean rim = u == 1 || v == 1 || u == L - 2 || v == B - 2;
		if (rim) {
			set(col, F, l.roll(769, x, z) < 0.4 ? Level2Blocks.FLOOR_GRATE.defaultBlockState() : brick);
			if ((u == 1 || u == L - 2) && v == B / 2 && !nearDoor(m, s, u, v, 1)) set(col, P, bulb(dir(s, u == 1 ? 1 : -1, 0), u == 1));
			return;
		}
		boolean pillar = (u == 5 || u == 10) && (v == 5 || v == 10);
		if (pillar) {
			fill(col, CISTERN_BED, CISTERN_ROOF, brick);
			return;
		}
		set(col, CISTERN_BED, brick);
		fill(col, CISTERN_BED + 1, CISTERN_WATER, WATER);
		fill(col, CISTERN_WATER + 1, CISTERN_ROOF - 1, AIR);
	}

	// ---- the collapsed tunnel (2x1 or 3x1) ----

	/** The way through's centre line across the tunnel at {@code u}: wanders between v 2 and 5. */
	private static int spine(Level2Layout l, Site s, int u) {
		return 2 + (int) (l.roll(770, s.i0() * 64 + u / 3, s.j0()) * 4);
	}

	/** Whether frame cell (u, v) is on the way through (1 wide, 2 high), which joins every doorway. */
	private static boolean way(Level2Landmarks m, Site s, int u, int v) {
		Level2Layout l = m.layout();
		int L = s.length(), B = s.breadth();
		int sp = spine(l, s, u);
		// the spine, with a step across where it shifts
		if (u >= 1 && u <= L - 2) {
			if (v == sp) return true;
			if (u > 1) {
				int prev = spine(l, s, u - 1);
				if (v >= Math.min(prev, sp) && v <= Math.max(prev, sp)) return true;
			}
		}
		// spurs from each doorway on the long walls straight to the spine; the ends run into it
		for (int uu = 0; uu < L; uu++) {
			for (int side = 0; side < 2; side++) {
				int vv = side == 0 ? 0 : B - 1;
				int[] xz = s.xz(uu, vv);
				int[] d = m.doorway(s, xz[0], xz[1]);
				if (d == null || d[1] != 0) continue;
				int sp2 = spine(l, s, Math.max(1, Math.min(L - 2, uu)));
				if (u == uu && v >= Math.min(vv, sp2) && v <= Math.max(vv, sp2)) return true;
			}
		}
		for (int end = 0; end < 2; end++) {
			int uu = end == 0 ? 0 : L - 1;
			for (int vv = 1; vv < B - 1; vv++) {
				int[] xz = s.xz(uu, vv);
				int[] d = m.doorway(s, xz[0], xz[1]);
				if (d == null || d[1] != 0) continue;
				int ui = end == 0 ? 1 : L - 2;
				int sp2 = spine(l, s, ui);
				if ((u == ui || u == uu) && v >= Math.min(vv, sp2) && v <= Math.max(vv, sp2)) return true;
				if (u == ui && v == vv) return true;
			}
		}
		return false;
	}

	private static void collapsed(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		boolean inside = room(m, s, x, z, col, C, Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2Blocks.TUNNEL_CONCRETE.defaultBlockState(),
				Level2Blocks.TUNNEL_PAINT.defaultBlockState());
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		BlockState rubble = Level2PlaceBlocks.RUBBLE.defaultBlockState();
		if (!inside) {
			// a doorway's side columns: rubble slumped into them
			int[] d = m.doorway(s, x, z);
			if (d != null && d[1] != 0) {
				set(col, F + 1, Level2PlaceBlocks.RUBBLE_PILE.defaultBlockState().setValue(PileBlock.LAYERS, 2 + (int) (l.roll(771, x, z) * 2)));
				set(col, F + 2, rubble);
				set(col, F + 3, rubble);
			}
			return;
		}
		if (way(m, s, u, v)) {
			if (l.roll(772, x, z) < 0.3) set(col, F + 1, Level2PlaceBlocks.RUBBLE_PILE.defaultBlockState().setValue(PileBlock.LAYERS, 1));
			set(col, F + 3, l.roll(773, x, z) < 0.12 ? pipe(LineColour.GREY, dir(s, 1, 0), dir(s, -1, 0)) : rubble);
			return;
		}
		// beside the way: heaped to the roof, the face toward the way slumped
		boolean edge = way(m, s, u + 1, v) || way(m, s, u - 1, v) || way(m, s, u, v + 1) || way(m, s, u, v - 1);
		set(col, F + 1, rubble);
		set(col, F + 2, edge && l.roll(774, x, z) < 0.5 ? Level2PlaceBlocks.RUBBLE_PILE.defaultBlockState().setValue(PileBlock.LAYERS, 2 + (int) (l.roll(775, x, z) * 2)) : rubble);
		set(col, F + 3, rubble);
	}

	// ---- the furnace (2x2) ----

	private static void furnace(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		if (!room(m, s, x, z, col, FURNACE_ROOF, Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2Blocks.TUNNEL_CONCRETE.defaultBlockState(),
				Level2PlaceBlocks.FIREBRICK.defaultBlockState())) return;
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		BlockState brick = Level2PlaceBlocks.FIREBRICK.defaultBlockState();
		Direction out = dir(s, 0, -1);
		// the furnace: firebrick 8 x 5, four high, faced in riveted cast iron between brick cheeks; two fire doors at
		// chest height over their ash doors, a dial between them pinned high; a stepped crown and a stack to the roof
		if (u >= 4 && u <= 11 && v >= 8 && v <= 12) {
			fill(col, F + 1, F + 4, brick);
			if (v == 8 && u >= 5 && u <= 10) {
				fill(col, F + 1, F + 4, facing(Level2PlaceBlocks.FURNACE_FRONT, out));
				if (u == 6 || u == 9) {
					set(col, F + 1, facing(Level2PlaceBlocks.FURNACE_ASH_DOOR, out));
					set(col, F + 2, facing(Level2Blocks.FIREBOX, out));
				}
			}
			if (u >= 5 && u <= 10 && v >= 9) set(col, F + 5, brick);
			if (u >= 7 && u <= 8 && v >= 10 && v <= 11) {
				fill(col, F + 6, FURNACE_ROOF - 2, brick);
				set(col, FURNACE_ROOF - 1, facing(Level2PlaceBlocks.FURNACE_FRONT, out));
			}
			return;
		}
		if (v == 7 && u == 7)
			set(col, F + 3, Level2PlaceBlocks.LINE_GAUGE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out)
					.setValue(LineColour.PROPERTY, LineColour.GREY).setValue(LineGaugeBlock.NEEDLE, 4));
		// ash raked out in front of the doors
		if (v >= 6 && v <= 7 && u >= 5 && u <= 10 && l.roll(776, x, z) < 0.7) set(col, F + 1, Level2PlaceBlocks.ASH.defaultBlockState());
		// the coal bunker in a corner, heaped highest at the back
		int cu = u <= 4 ? u : 15 - u;
		if (v <= 5 && cu <= 4 && ((s.variant() & 1) == 0) == (u <= 4)) {
			int d = Math.max(cu, v) - 1;
			int layers = 4 - d;
			if (layers >= 1) {
				set(col, F + 1, layers >= 4 ? Level2PlaceBlocks.COAL_HEAP.defaultBlockState().setValue(PileBlock.LAYERS, 4)
						: Level2PlaceBlocks.COAL_HEAP.defaultBlockState().setValue(PileBlock.LAYERS, layers));
				if (d == 0) set(col, F + 2, Level2PlaceBlocks.COAL_HEAP.defaultBlockState().setValue(PileBlock.LAYERS, 2));
			}
		}
		// coal trodden out from the bunker toward the doors
		boolean bunkerLeft = (s.variant() & 1) == 0;
		int toward = bunkerLeft ? u : 15 - u;
		if (v >= 4 && v <= 7 && toward >= 2 && toward <= 7 && col[F + 1 + O] == null && l.roll(777, x, z) < 0.3 - 0.03 * toward)
			set(col, F + 1, Level2PlaceBlocks.COAL_HEAP.defaultBlockState().setValue(PileBlock.LAYERS, 1));
	}

	// ---- the overseer's office (2x1) ----

	/** The master valve's frame cell {u, v} (on the back wall's face, at y F + 2). */
	public static int[] valveUV(Site s) {
		return new int[] {s.length() / 2, s.breadth() - 2};
	}

	private static void office(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		Level2Layout l = m.layout();
		boolean inside = room(m, s, x, z, col, C, Level2PlaceBlocks.FLOOR_TILE.defaultBlockState(), Level2Blocks.TUNNEL_CONCRETE.defaultBlockState(),
				Level2Blocks.TUNNEL_PAINT.defaultBlockState());
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1], L = s.length(), B = s.breadth();
		if (!inside) {
			// each way in: a narrow door with a window either side
			int[] d = m.doorway(s, x, z);
			if (d == null) return;
			if (d[1] == 0) {
				set(col, F + 3, Level2Blocks.TUNNEL_CONCRETE.defaultBlockState());
				return;
			}
			Direction.Axis along = d[0] == Level2Layout.WEST || d[0] == Level2Layout.EAST ? Direction.Axis.Z : Direction.Axis.X;
			InteriorWindowBlock w = (InteriorWindowBlock) Level0Shapes.INTERIOR_WINDOW;
			set(col, F + 1, Level2Blocks.TUNNEL_PAINT.defaultBlockState());
			set(col, F + 2, w.joined(along, true, false, false, false));
			set(col, F + 3, w.joined(along, false, true, false, false));
			return;
		}
		int[] vu = valveUV(s);
		Direction out = dir(s, 0, -1);
		if (u == vu[0] && v == vu[1]) {
			set(col, F + 2, facing(Level2PlaceBlocks.MASTER_VALVE, out));
			set(col, F + 3, pipe(LineColour.RED, Direction.UP, Direction.DOWN));
		}
		// the three lines up into the roof either side of it
		if (v == vu[1] && (u == vu[0] - 1 || u == vu[0] + 1)) {
			set(col, F + 2, pipe(u < vu[0] ? LineColour.YELLOW : LineColour.BLUE, Direction.UP, Direction.DOWN));
			set(col, F + 3, pipe(u < vu[0] ? LineColour.YELLOW : LineColour.BLUE, Direction.UP, Direction.DOWN));
		}
		// the desk before it, lamp on, cabinets along the side
		int du = vu[0] - 3;
		if (v == 2 && (u == du || u == du + 1)) {
			set(col, F + 1, facing(Level0Storage.OFFICE_DESK, dir(s, 0, -1)));
			if (u == du) set(col, F + 2, facing(Landmarks.DESK_LAMP, dir(s, 0, -1)));
		}
		// the chair shoved back from it and left turned aside, as if whoever sat there got up in a hurry
		if (v == 4 && u == du) set(col, F + 1, facing(Level0Storage.OFFICE_CHAIR, dir(s, 1, 0)));
		if (v == B - 2 && (u == 2 || u == L - 3) && !nearDoor(m, s, u, v, 1))
			set(col, F + 1, Level0Storage.FILING_CABINET.defaultBlockState().setValue(StorageBlock.FilingCabinet.FACING, out));
		if (v == 1 && u == L - 3 && !nearDoor(m, s, u, v, 1)) set(col, P, bulb(dir(s, 0, 1), true));
	}

	// ---- the surface hatch (1 node) ----

	private static void hatch(Level2Landmarks m, Site s, int x, int z, BlockState[] col) {
		boolean inside = room(m, s, x, z, col, C, Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2Blocks.TUNNEL_CONCRETE.defaultBlockState(),
				Level2Blocks.TUNNEL_PAINT.defaultBlockState());
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		BlockState wall = Level2PlaceBlocks.CULVERT.defaultBlockState();
		boolean shaft = u >= 2 && u <= 4 && v >= 2 && v <= 4, shaftWall = u >= 1 && u <= 5 && v >= 1 && v <= 5 && !shaft;
		if (shaftWall) {
			fill(col, C, SHAFT_TOP, wall);
			set(col, SHAFT_TOP + 1, Landmarks.OUTSIDE_LIGHT.defaultBlockState());
			if (u == 3 && v == 1) fill(col, F + 1, C, wall); // the ladder's backing, down to the floor
			if (u == 2 && v == 5) set(col, SHAFT_TOP, facing(Level2PlaceBlocks.SURFACE_HATCH, dir(s, 0, -1)));
			return;
		}
		if (!shaft || !inside) return;
		fill(col, C, SHAFT_TOP, AIR);
		set(col, SHAFT_TOP + 1, Landmarks.OUTSIDE_LIGHT.defaultBlockState());
		if (u == 3 && v == 2) for (int y = F + 1; y <= SHAFT_TOP; y++) set(col, y, facing(Level2PlaceBlocks.STEEL_LADDER, dir(s, 0, 1)));
		// daylight falling down the shaft (no source to see, just light)
		if (u == 3 && v == 3)
			for (int y = SHAFT_TOP - 4; y > C; y -= 6) set(col, y, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13));
	}
}
