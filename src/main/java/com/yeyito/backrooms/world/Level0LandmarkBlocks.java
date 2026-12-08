package com.yeyito.backrooms.world;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.block.level0.CrackedWallBlock;
import com.yeyito.backrooms.block.level0.ExitSignBlock;
import com.yeyito.backrooms.block.level0.Landmarks;
import com.yeyito.backrooms.block.level0.Level0Fixtures;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.StairwellLampBlock;
import com.yeyito.backrooms.block.level0.StairwellRailBlock;
import com.yeyito.backrooms.block.level0.CrtComputerBlock;
import com.yeyito.backrooms.world.Level0Landmarks.Site;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.world.Level0Landmarks.CORE_U;
import static com.yeyito.backrooms.world.Level0Landmarks.CORE_V;
import static com.yeyito.backrooms.world.Level0Landmarks.DIRS;
import static com.yeyito.backrooms.world.Level0Landmarks.FLIGHT;
import static com.yeyito.backrooms.world.Level0Landmarks.FLIGHTS;
import static com.yeyito.backrooms.world.Level0Landmarks.STAIRWELL_BOTTOM;

/**
 * The blocks of {@link Level0Landmarks}: Level0ChunkGenerator hands each column it builds to {@link #column} (y 0 up)
 * and asks {@link #below} for anything under the floor (only the stairwell and the flooded office go there).
 */
public final class Level0LandmarkBlocks {
	/** The dimension's bottom; {@link #below} arrays are indexed y - MIN_Y. */
	public static final int MIN_Y = -32;

	private Level0LandmarkBlocks() {}

	/** The column (index = y, from 0 to the ceiling) with the landmark at (x, z), if any, built into it. */
	public static BlockState[] column(Level0Props props, int x, int z, BlockState[] col) {
		Site s = props.landmarks().at(x, z);
		if (s == null) return col;
		Level0Layout l = props.layout();
		int floor = l.floorY(x, z), ceil = col.length - 1;
		switch (s.kind()) {
			case LAMP -> lamp(s, x, z, col, floor, ceil);
			case CHAIRS -> { if (s.interior(x, z) && chair(l, s, x, z)) col[floor + 1] = facing(Level0Storage.OFFICE_CHAIR.defaultBlockState(), s.dir()); }
			case SEALED -> sealed(l, s, x, z, col, floor, ceil);
			case FLOODED -> flooded(l, s, x, z, col, floor, ceil);
			case STAIRWELL -> stairwell(l, s, x, z, col, floor, ceil);
		}
		return col;
	}

	/** Blocks under the floor (index y - MIN_Y, null entries are air), or null when there are none. */
	public static BlockState @Nullable [] below(Level0Props props, int x, int z) {
		Site s = props.landmarks().at(x, z);
		if (s == null) return null;
		if (s.kind() == Level0Landmarks.Kind.FLOODED) return floodedBelow(props.layout(), s, x, z);
		if (s.kind() == Level0Landmarks.Kind.STAIRWELL && Level0Landmarks.core(s, x, z)) {
			BlockState[] out = new BlockState[-MIN_Y];
			for (int y = MIN_Y + 1; y < 0; y++) out[y - MIN_Y] = stair(s, x, y, z);
			return out;
		}
		return null;
	}

	// ---- one light in the dark ----

	/** Every ceiling light around dead; in the middle of the hall, a desk with a lamp switched on and a chair pulled out. */
	private static void lamp(Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		if (col[ceil].is(BackroomsBlocks.FLUORESCENT_LIGHT)) col[ceil] = col[ceil].setValue(FluorescentLightBlock.LIT, false);
		Direction front = dir(s.dir());
		if (x == s.ax() && z == s.az()) {
			col[floor + 1] = facing(Level0Storage.OFFICE_DESK.defaultBlockState(), front);
			col[floor + 2] = facing(Landmarks.DESK_LAMP.defaultBlockState(), front.getClockWise());
		} else if (x == s.ax() + front.getStepX() && z == s.az() + front.getStepZ()) {
			col[floor + 1] = facing(Level0Storage.OFFICE_CHAIR.defaultBlockState(), front.getCounterClockWise());
		}
	}

	private static BlockState light(boolean lit) {
		return BackroomsBlocks.FLUORESCENT_LIGHT.defaultBlockState().setValue(FluorescentLightBlock.AXIS, Direction.Axis.X).setValue(FluorescentLightBlock.LIT, lit);
	}

	// ---- chairs ----

	/** Rows of chairs every other block, facing the wall s.dir looks at; none next to a way in or a pillar. */
	private static boolean chair(Level0Layout l, Site s, int x, int z) {
		int[] d = DIRS[s.dir()];
		int depth = (d[0] != 0 ? s.xl() : s.zl()) - 1, width = (d[0] != 0 ? s.zl() : s.xl()) - 1;
		int wall = d[0] > 0 ? s.x0() + s.xl() : d[0] < 0 ? s.x0() : d[1] > 0 ? s.z0() + s.zl() : s.z0();
		int k = Math.abs(wall - (d[0] != 0 ? x : z)), j = d[0] != 0 ? z - s.z0() : x - s.x0();
		int margin = (width - 1) % 2 == 0 ? 2 : 1 + (int) (l.roll(660, s.x0(), s.z0()) * 2);
		if (k < 2 || k > depth - 2 || k % 2 != 0 || j < margin || j > width - 1 || (j - margin) % 2 != 0) return false;
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				int nx = x + ox, nz = z + oz;
				if (l.wall(nx, nz) && !s.ring(nx, nz)) return false; // a pillar
				if (s.ring(nx, nz) && !l.wall(nx, nz)) return false; // a doorway
			}
		}
		return l.roll(661, x, z) >= 0.06;
	}

	// ---- the walled-up room ----

	private static void sealed(Level0Layout l, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		if (s.ring(x, z)) {
			boolean crack = x == s.ax() && z == s.az();
			if (l.wall(x, z) && !crack) return;
			Direction.Axis axis = DIRS[s.dir()][0] != 0 ? Direction.Axis.Z : Direction.Axis.X;
			for (int y = floor + 1; y < ceil; y++) {
				col[y] = y == floor + 1 ? BackroomsBlocks.WALLPAPER_BASEBOARD.defaultBlockState()
						: crack && y == floor + 2 ? Landmarks.CRACKED_WALL.defaultBlockState().setValue(CrackedWallBlock.AXIS, axis).setValue(CrackedWallBlock.HALF, DoubleBlockHalf.LOWER)
						: crack && y == floor + 3 ? Landmarks.CRACKED_WALL.defaultBlockState().setValue(CrackedWallBlock.AXIS, axis).setValue(CrackedWallBlock.HALF, DoubleBlockHalf.UPPER)
						: BackroomsBlocks.WALLPAPER.defaultBlockState();
			}
			col[ceil] = BackroomsBlocks.CEILING_TILE.defaultBlockState();
			return;
		}
		if (!s.interior(x, z) || l.wall(x, z)) return;
		// Clean dry carpet, one light, and the thing under it on the line of sight from the crack.
		col[floor] = BackroomsBlocks.MOIST_CARPET.defaultBlockState();
		int[] d = DIRS[s.dir()];
		int depth = (d[0] != 0 ? s.xl() : s.zl()) - 1;
		int k = d[0] != 0 ? Math.abs(x - s.ax()) : Math.abs(z - s.az());
		boolean onLine = d[0] != 0 ? z == s.az() : x == s.ax();
		col[ceil] = onLine && k == depth - 1 ? light(true) : BackroomsBlocks.CEILING_TILE.defaultBlockState();
		if (!onLine) return;
		Direction in = dir(s.dir());
		if (s.variant() == 0) {
			if (k == depth - 1) col[floor + 1] = Blocks.BED.white().defaultBlockState().setValue(BedBlock.FACING, in).setValue(BedBlock.PART, BedPart.FOOT);
			else if (k == depth) col[floor + 1] = Blocks.BED.white().defaultBlockState().setValue(BedBlock.FACING, in).setValue(BedBlock.PART, BedPart.HEAD);
		} else if (k == depth - 1) {
			col[floor + 1] = Level0Storage.OFFICE_CHAIR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, in.getOpposite());
		}
	}

	// ---- the flooded office ----

	/** The office's floor is 2 below Level 0's: wet carpet at y -2, water at -1 and 0; the walls carry on down around it. */
	private static BlockState[] floodedBelow(Level0Layout l, Site s, int x, int z) {
		BlockState[] out = new BlockState[-MIN_Y];
		boolean inside = s.interior(x, z) && !l.wall(x, z);
		if (!s.interior(x, z) && !s.ring(x, z)) return null;
		for (int y = -3; y < 0; y++) {
			out[y - MIN_Y] = !inside ? BackroomsBlocks.WALLPAPER.defaultBlockState()
					: y == -3 ? BackroomsBlocks.MOIST_CARPET.defaultBlockState()
					: y == -2 ? BackroomsBlocks.WET_CARPET.defaultBlockState()
					: Blocks.WATER.defaultBlockState();
		}
		if (inside) {
			BlockState sunk = drowned(l, s, x, z);
			if (sunk != null) out[-1 - MIN_Y] = sunk;
		}
		return out;
	}

	private static void flooded(Level0Layout l, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		if (col[ceil].is(BackroomsBlocks.FLUORESCENT_LIGHT) && l.roll(670, x, z) < 0.45) col[ceil] = col[ceil].setValue(FluorescentLightBlock.LIT, false);
		if (!s.interior(x, z) || l.wall(x, z)) return;
		col[floor] = Blocks.WATER.defaultBlockState();
		BlockState above = surfacing(l, s, x, z);
		if (above != null) col[floor] = above;
		else if (l.roll(671, x, z) < 0.07) col[floor + 1] = Landmarks.FLOATING_PAPERS.defaultBlockState();
	}

	/** Rows of desks on the sunken floor (y -1), chairs rolled about behind them, filing cabinets along the walls. */
	private static @Nullable BlockState drowned(Level0Layout l, Site s, int x, int z) {
		int i = x - s.x0(), j = z - s.z0();
		boolean inRow = i >= 2 && i <= s.xl() - 2;
		if (inRow && j % 4 == 2 && j < s.zl() - 1) return facing(Level0Storage.OFFICE_DESK.defaultBlockState(), Direction.SOUTH);
		if (inRow && j % 4 == 3 && j < s.zl() - 1 && l.roll(672, x, z) < 0.45) {
			Direction c = Direction.from2DDataValue((int) (l.roll(673, x, z) * 4));
			return facing(Level0Storage.OFFICE_CHAIR.defaultBlockState(), c);
		}
		if ((i == 1 || j == 1 || i == s.xl() - 1 || j == s.zl() - 1) && l.roll(674, x, z) < 0.3 && !nearOpening(l, s, x, z))
			return facing(Level0Storage.FILING_CABINET.defaultBlockState(), wallFacing(s, i, j));
		return null;
	}

	/** What sticks up into the water's top layer (y 0): a computer on some desks, a second cabinet on some cabinets. */
	private static @Nullable BlockState surfacing(Level0Layout l, Site s, int x, int z) {
		BlockState under = drowned(l, s, x, z);
		if (under == null) return null;
		int i = x - s.x0(), j = z - s.z0();
		if (under.is(Level0Storage.OFFICE_DESK) && l.roll(675, x, z) < 0.35)
			return facing(Level0Fixtures.CRT_COMPUTER.defaultBlockState(), Direction.SOUTH).setValue(CrtComputerBlock.LIT, false);
		if (under.is(Level0Storage.FILING_CABINET) && l.roll(676, x, z) < 0.5) return facing(Level0Storage.FILING_CABINET.defaultBlockState(), wallFacing(s, i, j));
		return null;
	}

	private static Direction wallFacing(Site s, int i, int j) {
		return i == 1 ? Direction.EAST : i == s.xl() - 1 ? Direction.WEST : j == 1 ? Direction.SOUTH : Direction.NORTH;
	}

	private static boolean nearOpening(Level0Layout l, Site s, int x, int z) {
		for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) if (s.ring(x + ox, z + oz) && !l.wall(x + ox, z + oz)) return true;
		return false;
	}

	// ---- the stairwell ----

	private static void stairwell(Level0Layout l, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		int[] uv = s.local(x, z);
		int u = uv[0], v = uv[1];
		if (!Level0Landmarks.core(s, x, z)) {
			// The exit sign on the core's wall over its door.
			if (u == 0 && v == -2 && floor + 3 < ceil) col[floor + 3] = Level0Fixtures.EXIT_SIGN.defaultBlockState()
					.setValue(ExitSignBlock.FACING, dir((s.dir() + 2) % 4)).setValue(ExitSignBlock.HANGING, false);
			return;
		}
		for (int y = 0; y <= ceil; y++) {
			BlockState b = y == ceil ? (inner(u, v) ? Landmarks.STAIRWELL_CONCRETE.defaultBlockState() : Landmarks.STAIRWELL_WALL.defaultBlockState())
					: stair(s, x, y, z);
			col[y] = b == null ? Blocks.AIR.defaultBlockState() : b;
		}
		if (u == 2 && v == 0) col[ceil - 1] = Landmarks.STAIRWELL_LAMP.defaultBlockState();
	}

	private static boolean inner(int u, int v) {
		return u >= 0 && u < CORE_U && v >= 0 && v < CORE_V;
	}

	/**
	 * The stair core at one block, below the ceiling (null = air). Inner u 0..4, v 0..6: landings across v 0 and v 6,
	 * flights down +v on u 0-1 and back down -v on u 3-4, the well at u 2 between them; FLIGHTS flights of FLIGHT steps
	 * from the top landing (floor y 0) to the bottom one (y STAIRWELL_BOTTOM), which is where you leave.
	 */
	static @Nullable BlockState stair(Site s, int x, int y, int z) {
		int[] uv = s.local(x, z);
		int u = uv[0], v = uv[1];
		if (!inner(u, v)) {
			if (u == 0 && v == -1 && (y == 1 || y == 2)) return null; // the door
			return y >= STAIRWELL_BOTTOM - 1 ? Landmarks.STAIRWELL_WALL.defaultBlockState() : null;
		}
		if (y <= STAIRWELL_BOTTOM) return y >= STAIRWELL_BOTTOM - 1 ? Landmarks.STAIRWELL_CONCRETE.defaultBlockState() : null;
		Direction down = dir(s.dir()), up = down.getOpposite();
		// the way out: the air over the bottom landing, and the bottom of the well
		if (v == 0 && y == STAIRWELL_BOTTOM + 1) return Landmarks.STAIRWELL_DARK.defaultBlockState();
		if (u == 2 && v >= 1 && v <= FLIGHT && y <= STAIRWELL_BOTTOM + 5) return Landmarks.STAIRWELL_DARK.defaultBlockState();
		// landings
		if (v == 0 && y <= 0 && y % (2 * FLIGHT) == 0) return Landmarks.STAIRWELL_CONCRETE.defaultBlockState();
		if (v == CORE_V - 1 && y < 0 && (y + FLIGHT) % (2 * FLIGHT) == 0 && y > STAIRWELL_BOTTOM) return Landmarks.STAIRWELL_CONCRETE.defaultBlockState();
		// rails across the well's ends on each landing, and round the open side of the top landing
		if (v == 0 && (u == 2 || (y == 1 && u > 2)) && y <= 1 && (y - 1) % (2 * FLIGHT) == 0 && y - 1 > STAIRWELL_BOTTOM)
			return rail(dir((s.dir() + 1) % 4), false);
		if (v == CORE_V - 1 && u == 2 && (y - 1 + FLIGHT) % (2 * FLIGHT) == 0 && y - 1 < 0 && y - 1 > STAIRWELL_BOTTOM)
			return rail(dir((s.dir() + 3) % 4), false);
		// dead bulbs under the landings, going down
		if (u == 2 && (v == 0 || v == CORE_V - 1) && y < 0) {
			int landing = y + 1;
			boolean under = v == 0 ? landing < 0 && landing % (2 * FLIGHT) == 0 : (landing + FLIGHT) % (2 * FLIGHT) == 0 && landing < 0;
			if (under && landing > STAIRWELL_BOTTOM) return Landmarks.STAIRWELL_LAMP.defaultBlockState().setValue(StairwellLampBlock.LIT, false);
		}
		if (v < 1 || v > FLIGHT) return null;
		for (int f = 0; f < FLIGHTS; f++) {
			boolean a = f % 2 == 0;
			if (a ? u > 1 : u < 3) continue;
			int k = a ? v : FLIGHT + 1 - v;          // step number down this flight, 1..FLIGHT
			int step = -FLIGHT * f - (k - 1);       // the step block's y
			Direction downhill = a ? down : up;
			if (y == step) return Landmarks.STAIRWELL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, downhill.getOpposite());
			// the flight's underside: upside-down steps make a sloped soffit
			if (y == step - 1) return Landmarks.STAIRWELL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, downhill)
					.setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
			if (y == step + 1 && u == (a ? 1 : 3)) return rail(downhill, true);
		}
		return null;
	}

	private static BlockState rail(Direction facing, boolean sloped) {
		return Landmarks.STAIRWELL_RAIL.defaultBlockState().setValue(StairwellRailBlock.FACING, facing).setValue(StairwellRailBlock.SLOPED, sloped);
	}

	// ---- helpers ----

	/** DIRS index to a Direction. */
	static Direction dir(int i) {
		return switch (Math.floorMod(i, 4)) { case 0 -> Direction.SOUTH; case 1 -> Direction.WEST; case 2 -> Direction.NORTH; default -> Direction.EAST; };
	}

	private static BlockState facing(BlockState s, int dirIndex) {
		return facing(s, dir(dirIndex));
	}

	private static BlockState facing(BlockState s, Direction d) {
		return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, d) : s;
	}
}
