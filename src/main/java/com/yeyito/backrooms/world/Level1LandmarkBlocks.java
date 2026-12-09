package com.yeyito.backrooms.world;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.block.level0.ChalkMarkBlock;
import com.yeyito.backrooms.block.level0.CrtComputerBlock;
import com.yeyito.backrooms.block.level0.FridgeBlock;
import com.yeyito.backrooms.block.level0.InteriorWindowBlock;
import com.yeyito.backrooms.block.level0.Landmarks;
import com.yeyito.backrooms.block.level0.Level0Exits;
import com.yeyito.backrooms.block.level0.Level0Fixtures;
import com.yeyito.backrooms.block.level0.Level0Shapes;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.Level0Workshop;
import com.yeyito.backrooms.block.level0.LooseNoteBlock;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level1.ConveyorBlock;
import com.yeyito.backrooms.block.level1.Level1Things;
import com.yeyito.backrooms.block.level1.WorkLightBlock;
import com.yeyito.backrooms.block.level1.ExpressCallBlock;
import com.yeyito.backrooms.block.level1.ExpressDoorBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.Level1PlaceBlocks;
import com.yeyito.backrooms.block.level1.MasterPanelBlock;
import com.yeyito.backrooms.world.Level1Landmarks.Kind;
import com.yeyito.backrooms.world.Level1Landmarks.Site;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.world.Level1Landmarks.*;

/**
 * The blocks of {@link Level1Landmarks}: Level1ChunkGenerator hands each column it built ({@code col[y - MIN_Y]}) to
 * {@link #column}, which builds the landmark covering it (if any) into it. Inside a footprint the landmark owns the
 * column from below the floor (a sump's pit, the engine under the trailer) to the ceiling; it keeps the warehouse's
 * pillars, lamps and walls where it doesn't build over them.
 */
public final class Level1LandmarkBlocks {
	private static final int O = -Level1Layout.MIN_Y;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private Level1LandmarkBlocks() {}

	public static BlockState[] column(Level1Props props, int x, int z, BlockState[] col) {
		Site s = props.landmarks().at(x, z);
		if (s == null) return col;
		Level1Layout l = props.layout();
		if (l.pillar(x, z)) return col;
		int floor = l.floorY(x, z), ceil = l.ceilingY(x, z);
		switch (s.kind()) {
			case SUMP -> sump(s, x, z, col, floor);
			case BREAK_ROOM -> breakRoom(props, s, x, z, col, floor, ceil);
			case CONTROL_ROOM -> controlRoom(props, s, x, z, col, floor, ceil);
			case DISPATCH_BAY -> dispatch(s, x, z, col, floor, ceil);
			case OVERFLOW -> overflow(props, s, x, z, col, floor, ceil);
			case COLLAPSED_AISLE -> collapsed(props, s, x, z, col, floor);
			case TRAILER_CAMP -> trailerCamp(props, s, x, z, col, floor, ceil);
			case SORTING_LINE -> sortingLine(props, s, x, z, col, floor, ceil);
		}
		return col;
	}

	private static void set(BlockState[] col, int y, BlockState s) {
		col[y + O] = s;
	}

	/** Air from floor + h0 to floor + h1, but leaves the warehouse's walls (a dock wall through a footprint). */
	private static void clear(BlockState[] col, int floor, int h0, int h1) {
		for (int h = h0; h <= h1; h++) col[floor + h + O] = AIR;
	}

	private static Direction dir(int facing) {
		return Direction.from2DDataValue(facing & 3);
	}

	private static BlockState facing(Block b, int facing) {
		return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, dir(facing));
	}

	/** The props (pallets, racks, cages) the warehouse put in a column, cleared from floor + 1 to floor + top. */
	private static void clearGoods(Level1Props props, int x, int z, BlockState[] col, int floor, int top) {
		Level1Props.Prop[] here = props.column(x, z);
		for (int h = 1; h <= top && h < here.length; h++) {
			if (here[h] == null) continue;
			switch (here[h].kind()) {
				case PALLET, PALLET_CRATE, PALLET_GOODS, CRATE, BOX, SHELF, STOCKED_SHELF, FENCE -> col[floor + h + O] = AIR;
				default -> {}
			}
		}
	}

	// ---- the sump ----

	private static void sump(Site s, int x, int z, BlockState[] col, int floor) {
		int[] c = sumpCentre(s);
		int r = Math.max(Math.abs(x - c[0]), Math.abs(z - c[1]));
		clear(col, floor, 1, 4);
		if (r == SUMP_R) {
			set(col, floor, Level1Blocks.CONCRETE_PUDDLE.defaultBlockState());
			return;
		}
		if (r == SUMP_R - 1) {
			set(col, floor, Level1PlaceBlocks.HAZARD_FLOOR.defaultBlockState());
			for (int y = floor - 1; y >= floor - SUMP_AIR - SUMP_WATER - 1; y--) set(col, y, Level1PlaceBlocks.SUMP_WALL.defaultBlockState());
			return;
		}
		set(col, floor, Level1PlaceBlocks.SUMP_GRATE.defaultBlockState());
		int y = floor - 1;
		for (int i = 0; i < SUMP_AIR; i++) set(col, y--, AIR);
		for (int i = 0; i < SUMP_WATER; i++) set(col, y--, Blocks.WATER.defaultBlockState());
		set(col, y, Level1PlaceBlocks.SUMP_DRAIN.defaultBlockState());
	}

	/** A window block (two high, at h 2 and 3) in a wall along {@code along}, joined to the windows beside it. */
	private static BlockState window(Direction.Axis along, int x, int z, int h, java.util.function.BiPredicate<Integer, Integer> isWindow) {
		int sx = along == Direction.Axis.X ? 1 : 0, sz = 1 - sx;
		return ((InteriorWindowBlock) Level0Shapes.INTERIOR_WINDOW).joined(along, h == 2, h == 3,
				isWindow.test(x - sx, z - sz), isWindow.test(x + sx, z + sz));
	}

	// ---- the break room ----

	/** The break room's windows: the front either side of the door, and the middle of both side walls. */
	private static boolean roomWindow(Site s, int x, int z) {
		int[] ab = room(s, x, z);
		int a = ab[0], b = ab[1], n = ROOM_HI - ROOM_LO;
		return b == n && (a == 2 || a == 6) || (a == 0 || a == n) && b >= 3 && b <= 5;
	}

	/** Room-frame {a, b} (0..8 across the ring, door in the middle of b = 8) of a column. */
	private static int[] room(Site s, int x, int z) {
		int[] o = Level1Landmarks.roomOrigin(s), uv = s.uv(x, z);
		return new int[] {uv[0] - o[0], uv[1] - o[1]};
	}

	private static void breakRoom(Level1Props props, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		int[] ab = room(s, x, z);
		int a = ab[0], b = ab[1], n = ROOM_HI - ROOM_LO;
		if (b > n) {
			// the apron: whatever the warehouse stacked before the door is moved off
			clearGoods(props, x, z, col, floor, Level1Layout.RACK_TOP);
			return;
		}
		for (int h = 1; floor + h < ceil; h++) col[floor + h + O] = AIR;
		set(col, floor, Level1Blocks.CONCRETE_FLOOR.defaultBlockState());
		set(col, floor + ROOM_TOP + 1, Level1Blocks.WAREHOUSE_WALL.defaultBlockState());
		boolean ring = a == 0 || a == n || b == 0 || b == n;
		int front = s.facing(0); // the door's side looks this way
		if (ring) {
			boolean door = b == n && a == n / 2;
			// windows: the front either side of the door, and the middle of both side walls
			boolean window = roomWindow(s, x, z);
			for (int h = 1; h <= ROOM_TOP; h++) {
				BlockState w = h == 1 ? Level1Blocks.WAREHOUSE_WALL_BASE.defaultBlockState() : Level1Blocks.WAREHOUSE_WALL.defaultBlockState();
				if (door && h <= 2) w = AIR;
				else if (window && (h == 2 || h == 3)) {
					Direction.Axis along = (b == 0 || b == n) == (front % 2 == 0) ? Direction.Axis.X : Direction.Axis.Z;
					w = window(along, x, z, h, (wx, wz) -> roomWindow(s, wx, wz));
				}
				set(col, floor + h, w);
			}
			return;
		}
		// the light, flush in the roof over the table
		if (a == 4 && b == 4) {
			Direction.Axis ax = front % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z;
			set(col, floor + ROOM_TOP + 1, BackroomsBlocks.FLUORESCENT_LIGHT.defaultBlockState().setValue(FluorescentLightBlock.AXIS, ax)
					.setValue(FluorescentLightBlock.LIT, true).setValue(FluorescentLightBlock.TUBE, FluorescentLightBlock.Tube.NEW));
		}
		int toDoor = front, toBack = (front + 2) % 4;
		if (a == 1 && b == 1) {
			set(col, floor + 1, facing(Level0Storage.OFFICE_FRIDGE, toDoor).setValue(FridgeBlock.Office.HALF, DoubleBlockHalf.LOWER));
			set(col, floor + 2, facing(Level0Storage.OFFICE_FRIDGE, toDoor).setValue(FridgeBlock.Office.HALF, DoubleBlockHalf.UPPER));
		} else if (b == 4 && a >= 3 && a <= 5) {
			set(col, floor + 1, facing(Level0Storage.OFFICE_DESK, toDoor));
			if (a == 4) set(col, floor + 2, facing(Level1PlaceBlocks.RADIO, toDoor));
			if (a == 3) set(col, floor + 2, Level0Exits.LOOSE_NOTE.defaultBlockState().setValue(LooseNoteBlock.FACING, dir(toDoor)));
		} else if (b == 5 && (a == 3 || a == 5)) {
			set(col, floor + 1, facing(Level0Storage.OFFICE_CHAIR, toBack));
		} else if (b == 3 && a == 4) {
			set(col, floor + 1, facing(Level0Storage.OFFICE_CHAIR, toDoor));
		} else if (a == 7 && b == 1) {
			set(col, floor + 1, Level0Storage.CARDBOARD_BOX.defaultBlockState());
		}
	}

	// ---- the control room ----

	/** The office's windows: all round its ring but the back wall, the corners and the door. */
	private static boolean officeWindow(Site s, int x, int z) {
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		if (u < OFFICE_U0 || u > OFFICE_U1 || v < OFFICE_V0 || v > OFFICE_V1) return false;
		boolean ring = u == OFFICE_U0 || u == OFFICE_U1 || v == OFFICE_V0 || v == OFFICE_V1;
		boolean door = u == OFFICE_U0 && v >= STAIR_V0 && v <= STAIR_V0 + 1;
		boolean corner = (u == OFFICE_U0 || u == OFFICE_U1) && (v == OFFICE_V0 || v == OFFICE_V1);
		return ring && !corner && v != OFFICE_V1 && !door;
	}

	private static void controlRoom(Level1Props props, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		clearGoods(props, x, z, col, floor, 4);
		int out = s.facing(2); // the office's front looks out over the district (toward -v)
		boolean deck = u >= OFFICE_U0 && u <= OFFICE_U1 && v >= OFFICE_V0 && v <= OFFICE_V1;
		// stairs up to the door, two wide
		if (u >= STAIR_U0 && u < OFFICE_U0 && v >= STAIR_V0 && v <= STAIR_V0 + 1) {
			for (int h = 1; h <= DECK_Y + 2; h++) col[floor + h + O] = AIR;
			int step = u - STAIR_U0 + 1;
			set(col, floor + step, Level1PlaceBlocks.STEEL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dir(s.facing(3))));
			return;
		}
		if (!deck) return;
		for (int h = 1; floor + h < ceil; h++) col[floor + h + O] = AIR;
		// under the deck: legs, and the express lift's car
		boolean leg = (u == OFFICE_U0 || u == OFFICE_U1 || u == (OFFICE_U0 + OFFICE_U1) / 2) && (v == OFFICE_V0 || v == OFFICE_V1);
		if (leg) for (int h = 1; h < DECK_Y; h++) set(col, floor + h, Level1PlaceBlocks.STEEL_POST.defaultBlockState());
		expressLift(s, u, v, col, floor, out);
		set(col, floor + DECK_Y, Level1PlaceBlocks.STEEL_GRATING.defaultBlockState());
		// the office on the deck
		int top = ceil - 1;
		boolean ring = u == OFFICE_U0 || u == OFFICE_U1 || v == OFFICE_V0 || v == OFFICE_V1;
		if (ring) {
			boolean door = u == OFFICE_U0 && v >= STAIR_V0 && v <= STAIR_V0 + 1;
			boolean window = officeWindow(s, x, z);
			for (int y = floor + DECK_Y + 1; y <= top; y++) {
				int h = y - floor - DECK_Y;
				BlockState w = Level1PlaceBlocks.CONTROL_WALL.defaultBlockState();
				if (door && h <= 2) w = AIR;
				else if (window && (h == 2 || h == 3)) {
					Direction.Axis along = (v == OFFICE_V0) == (s.f() % 2 == 0) ? Direction.Axis.X : Direction.Axis.Z;
					w = window(along, x, z, h, (wx, wz) -> officeWindow(s, wx, wz));
				}
				set(col, y, w);
			}
			return;
		}
		int y1 = floor + DECK_Y + 1;
		if (u == PANEL_U && v == OFFICE_V1 - 1) {
			set(col, y1 + 1, facing(Level1PlaceBlocks.MASTER_PANEL, out).setValue(MasterPanelBlock.LIT, false).setValue(MasterPanelBlock.THROWN, false));
		} else if (u >= PANEL_U - 2 && u <= PANEL_U + 2 && u != PANEL_U && v == OFFICE_V1 - 1) {
			set(col, y1, facing(Level0Storage.FILING_CABINET, out));
		} else if (v == OFFICE_V0 + 1 && u >= 40 && u <= 41) {
			// a desk under the front windows, looking out over the floor
			set(col, y1, facing(Level0Storage.OFFICE_DESK, (out + 2) % 4));
			if (u == 40) set(col, y1 + 1, facing(Level0Fixtures.CRT_COMPUTER, (out + 2) % 4).setValue(CrtComputerBlock.LIT, false));
		} else if (v == OFFICE_V0 + 2 && u == 40) {
			set(col, y1, facing(Level0Storage.OFFICE_CHAIR, out));
		} else if (v == OFFICE_V0 + 1 && u == 33) {
			set(col, y1, Level0Exits.LOOSE_NOTE.defaultBlockState().setValue(LooseNoteBlock.FACING, dir(out)));
		}
	}

	/** The express lift under the deck: a steel box round a 3x3 car, its doors toward -v, the call button beside them. */
	private static void expressLift(Site s, int u, int v, BlockState[] col, int floor, int out) {
		int cu = u - XLIFT_U0, cv = v - XLIFT_V0;
		if (cu < -1 || cu > 3 || cv < -1 || cv > 3) {
			if (u == XLIFT_U0 + 3 && v == XLIFT_V0 - 2) set(col, floor + 2, facing(Level1PlaceBlocks.EXPRESS_CALL, out).setValue(ExpressCallBlock.POWERED, false));
			return;
		}
		boolean inside = cu >= 0 && cu <= 2 && cv >= 0 && cv <= 2;
		if (inside) {
			set(col, floor, Level1Blocks.LIFT_FLOOR.defaultBlockState());
			return;
		}
		for (int h = 1; h < DECK_Y; h++) {
			BlockState w = Level1PlaceBlocks.CONTROL_WALL.defaultBlockState();
			if (cv == -1 && cu >= 0 && cu <= 2 && h <= 2) {
				// part seen from outside: 0 left .. 2 right; the viewer faces +v, their right is -u in the unturned frame
				w = facing(Level1PlaceBlocks.EXPRESS_DOOR, out).setValue(ExpressDoorBlock.PART, 2 - cu).setValue(ExpressDoorBlock.TOP, h == 2)
						.setValue(ExpressDoorBlock.OPEN, false);
			}
			set(col, floor + h, w);
		}
	}

	// ---- the dispatch bay ----

	private static void dispatch(Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		int[] uv = s.uv(x, z);
		int u = uv[0], v = uv[1];
		int out = s.facing(2);
		int top = ceil - 1;
		// the apron keeps the warehouse's lamps (and their chains); the dock and the truck are built to the ceiling
		int clearTo = v < DOCK_V ? ceil - Level1Layout.LAMP_DROP - 1 : top;
		for (int h = 1; floor + h <= clearTo; h++) col[floor + h + O] = AIR;
		boolean truckDoor = u >= TRUCK_U0 && u <= TRUCK_U0 + 3;
		boolean shutDoor = u >= TRUCK_U0 - 7 && u <= TRUCK_U0 - 4 || u >= TRUCK_U0 + 7 && u <= TRUCK_U0 + 10;
		if (v < DOCK_V) {
			// the apron: hazard paint along the dock's edge before each door, bumpers on the wall
			if (v == DOCK_V - 1 && (truckDoor || shutDoor)) set(col, floor, Level1PlaceBlocks.HAZARD_FLOOR.defaultBlockState());
			if (v == DOCK_V - 1 && (u == TRUCK_U0 - 1 || u == TRUCK_U0 + 4)) set(col, floor + 1, facing(Level1PlaceBlocks.DOCK_BUMPER, out));
			if (v == DOCK_V - 1 && (u == TRUCK_U0 - 1 || u == TRUCK_U0 + 4)) set(col, floor, Level1PlaceBlocks.HAZARD_FLOOR.defaultBlockState());
			return;
		}
		Direction.Axis faceAxis = s.f() % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z;
		BlockState wall = Level1Blocks.WAREHOUSE_WALL.defaultBlockState(), base = Level1Blocks.WAREHOUSE_WALL_BASE.defaultBlockState();
		boolean trailer = u >= TRUCK_U0 - 1 && u <= TRUCK_U0 + 4 && v > DOCK_V && v <= TRUCK_V1 + 1;
		if (v == DOCK_V) {
			for (int h = 1; floor + h <= top; h++) {
				BlockState b = h == 1 ? base : wall;
				if ((truckDoor || shutDoor) && h <= Level1Layout.DOOR_TOP) {
					b = truckDoor ? AIR : Level1Blocks.ROLL_UP_DOOR.defaultBlockState().setValue(AxisBlock.AXIS, faceAxis);
				} else if ((truckDoor || shutDoor) && h == Level1Layout.DOOR_TOP + 1) {
					b = Level1Blocks.SHUTTER_HOUSING.defaultBlockState().setValue(AxisBlock.AXIS, faceAxis);
				}
				set(col, floor + h, b);
			}
			if (truckDoor) set(col, floor, Level1PlaceBlocks.HAZARD_FLOOR.defaultBlockState());
			return;
		}
		if (!trailer) {
			for (int h = 1; floor + h <= top; h++) set(col, floor + h, h == 1 ? base : wall);
			return;
		}
		// the trailer, backed up to the door: aluminium sides and roof, a hardwood floor
		BlockState side = Level1PlaceBlocks.TRAILER_WALL.defaultBlockState();
		boolean sideWall = u == TRUCK_U0 - 1 || u == TRUCK_U0 + 4 || v == TRUCK_V1 + 1;
		for (int h = 1; floor + h <= top; h++) set(col, floor + h, h >= 5 ? wall : side);
		if (sideWall) {
			// a side door open near the front: daylight
			if (u == TRUCK_U0 + 4 && v >= TRUCK_V1 - 2 && v <= TRUCK_V1) for (int h = 1; h <= 3; h++) set(col, floor + h, Landmarks.OUTSIDE_LIGHT.defaultBlockState());
			return;
		}
		set(col, floor, Level1PlaceBlocks.TRAILER_FLOOR.defaultBlockState());
		for (int h = 1; h <= 3; h++) set(col, floor + h, AIR);
		if (v == DOCK_V + 1) {
			// the trailer's own roll door, half down: daylight comes out under it
			set(col, floor + 3, Level1Blocks.ROLL_UP_DOOR.defaultBlockState().setValue(AxisBlock.AXIS, faceAxis));
		}
		if (u == TRUCK_U0 + 1 && v == TRUCK_V1) set(col, floor - 1, Level1PlaceBlocks.TRUCK_ENGINE.defaultBlockState());
	}

	// ---- the overflow ----

	private static void overflow(Level1Props props, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		Level1Landmarks marks = props.landmarks();
		Level1Layout l = props.layout();
		if (l.onWallLine(x, z)) return;
		if (!marks.stack(s, x, z)) {
			clearGoods(props, x, z, col, floor, 4);
			return;
		}
		Level1Props.Prop[] here = props.column(x, z);
		int stackTop = Math.min(marks.stackTop(x, z), ceil - floor - 1);
		for (int h = 1; floor + h < ceil; h++) {
			if (h < here.length && here[h] != null && switch (here[h].kind()) {
				case BREAKER, EMERGENCY_LIGHT, FREIGHT_SIGN -> true;
				default -> false;
			}) continue;
			col[floor + h + O] = h <= stackTop ? Level1PropStates.state(props, goods(l, x, z, h), x, h, z) : AIR;
		}
	}

	/** The overflow's goods at height h: a crate on its pallet at the bottom, then wrapped goods, crates and boxes. */
	static Level1Props.Prop goods(Level1Layout l, int x, int z, int h) {
		int f = (int) (l.roll(342, x, z) * 4);
		double r = l.roll(343 + h, x, z);
		if (h == 1) return new Level1Props.Prop(r < 0.5 ? Level1Props.Kind.PALLET_CRATE : Level1Props.Kind.PALLET_GOODS, f, 0,
				r < 0.5 && l.roll(350, x, z) < 0.25 ? Level1Props.Stock.PALLET : Level1Props.Stock.NONE);
		if (r < 0.55) return new Level1Props.Prop(Level1Props.Kind.PALLET_GOODS, f, 0, Level1Props.Stock.NONE);
		if (r < 0.8) return new Level1Props.Prop(Level1Props.Kind.CRATE, f, 0, Level1Props.Stock.NONE);
		return new Level1Props.Prop(Level1Props.Kind.BOX, f, 0, Level1Props.Stock.NONE);
	}

	// ---- the collapsed aisle ----

	private static void collapsed(Level1Props props, Site s, int x, int z, BlockState[] col, int floor) {
		Level1Landmarks marks = props.landmarks();
		Level1Layout l = props.layout();
		int d = marks.fallen(s, x, z);
		boolean feet = marks.fallenFeet(s, x, z);
		if (d == 0 && !feet) return;
		clearGoods(props, x, z, col, floor, Level1Layout.RACK_TOP);
		if (d > 0) set(col, floor + d, facing(Level1PlaceBlocks.FALLEN_RACK, s.f()));
		if (feet || d == 1) {
			double r = l.roll(360, x, z);
			if (r < 0.22) set(col, floor + 1, Level1PropStates.state(props, new Level1Props.Prop(Level1Props.Kind.BOX, 0, 0, Level1Props.Stock.NONE), x, 1, z));
			else if (r < 0.34) set(col, floor + 1, Level1PropStates.state(props, new Level1Props.Prop(Level1Props.Kind.CRATE, 0, 0, Level1Props.Stock.SHELF), x, 1, z));
			else if (r < 0.42 && d == 0) set(col, floor + 1, Level1PropStates.state(props, new Level1Props.Prop(Level1Props.Kind.PALLET_GOODS, (int) (l.roll(361, x, z) * 4), 0), x, 1, z));
		}
	}

	// ---- the trailer camp ----

	/** Camp-frame {a, b} of a column: a 0..9 along the trailer (x), b 0..9 over the footprint (z); the trailer is b 2..6. */
	private static int[] camp(Site s, int x, int z) {
		return new int[] {x - s.x0(), z - s.z0()};
	}

	/** Trailer-frame c (0..4 across, the door on c = 4) of footprint row b, or -1 outside the trailer. */
	private static int across(int b) {
		int c = b - (TRAILER_V0 - 2);
		return c >= 0 && c <= TRAILER_V1 - TRAILER_V0 ? c : -1;
	}

	/**
	 * A site trailer somebody lived in (Level1Things' siding, roof and door): its windows boarded but one, a work light
	 * left on inside, a bedroll, a desk and two crates of supplies (the camp table); a chalk cross by the door; a heap
	 * and a crate outside.
	 */
	private static void trailerCamp(Level1Props props, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		Level1Layout l = props.layout();
		if (l.onWallLine(x, z)) return;
		clearGoods(props, x, z, col, floor, Math.min(4, ceil - floor - 1));
		int[] ab = camp(s, x, z);
		int a = ab[0], b = ab[1], c = across(b);
		int n = TRAILER_U1 - TRAILER_U0, w = TRAILER_V1 - TRAILER_V0;
		if (c < 0) {
			// outside: the camp before the door, a heap and a crate of supplies
			if (b == w + 3 && a == 5) set(col, floor + 2, chalk(0));
			if (b == w + 4 && a == 1) set(col, floor + 1, Level1Things.CARDBOARD_HEAP.defaultBlockState());
			if (b == w + 4 && a == 7) set(col, floor + 1, Level1PropStates.state(props, new Level1Props.Prop(Level1Props.Kind.CRATE, 0, 0, Level1Props.Stock.PALLET), x, 1, z));
			return;
		}
		set(col, floor + 4, Level1Things.TRAILER_ROOF.defaultBlockState());
		boolean end = a == 0 || a == n, side = c == 0 || c == w;
		if (!end && !side) {
			set(col, floor, Level1PlaceBlocks.TRAILER_FLOOR.defaultBlockState());
			clear(col, floor, 1, 3);
			if (a == 1 && c == 1) set(col, floor + 1, Level1Things.WORK_LIGHT.defaultBlockState()
					.setValue(WorkLightBlock.FACING, Direction.EAST).setValue(WorkLightBlock.LIT, true));
			else if (a == n - 1 && c == 1) set(col, floor + 1, facing(Level0Storage.OFFICE_DESK, 1));
			else if ((a == 1 || a == n - 1) && c == w - 1) set(col, floor + 1, Level1PropStates.state(props, new Level1Props.Prop(Level1Props.Kind.CRATE, 0, 0, Level1Props.Stock.PALLET), x, 1, z));
			else if ((a == 6 || a == 7) && c == w - 1) set(col, floor + 1, Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.BROWN).defaultBlockState());
			return;
		}
		Direction.Axis along = end && !side ? Direction.Axis.Z : Direction.Axis.X;
		BlockState siding = Level1Things.TRAILER_SIDING.defaultBlockState().setValue(AxisBlock.AXIS, along);
		if (c == w && a == 4) {
			set(col, floor + 1, door(Direction.SOUTH, DoubleBlockHalf.LOWER));
			set(col, floor + 2, door(Direction.SOUTH, DoubleBlockHalf.UPPER));
			set(col, floor + 3, siding);
			return;
		}
		boolean window = side && (a == 2 || a == n - 2) || end && c == w / 2;
		for (int h = 1; h <= 3; h++) {
			BlockState here = siding;
			if (h == 2 && window) {
				// all boarded over but the one by the door
				here = side && c == w && a == 2 ? Level1Things.TRAILER_WINDOW.defaultBlockState().setValue(AxisBlock.AXIS, along)
						: Blocks.SPRUCE_PLANKS.defaultBlockState();
			}
			set(col, floor + h, here);
		}
	}

	private static BlockState door(Direction f, DoubleBlockHalf half) {
		return Level1Things.TRAILER_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, f)
				.setValue(net.minecraft.world.level.block.DoorBlock.HALF, half);
	}

	// ---- the sorting line ----

	/**
	 * A long conveyor (Level1Things.CONVEYOR) that runs whatever the district's power: a crate feeds it at the west end
	 * and the sorter (a stack of crates) takes what rides off the east end (ConveyorBlock). Posts along one side,
	 * boxes fallen beside it.
	 */
	private static void sortingLine(Level1Props props, Site s, int x, int z, BlockState[] col, int floor, int ceil) {
		Level1Layout l = props.layout();
		if (l.onWallLine(x, z)) return;
		clearGoods(props, x, z, col, floor, Math.min(4, ceil - floor - 1));
		int lx = x - s.dx() * Level1Layout.DISTRICT, lz = z - s.dz() * Level1Layout.DISTRICT;
		if (lz == LINE_V) {
			if (lx >= LINE_U0 && lx <= LINE_U1) set(col, floor + 1, Level1Things.CONVEYOR.defaultBlockState()
					.setValue(ConveyorBlock.FACING, Direction.EAST).setValue(ConveyorBlock.RUNNING, true));
			else if (lx == LINE_U0 - 1 || lx == LINE_U1 + 1) {
				set(col, floor + 1, Level1PropStates.state(props, new Level1Props.Prop(Level1Props.Kind.CRATE, 0, 0, Level1Props.Stock.SHELF), x, 1, z));
				set(col, floor + 2, Level1PropStates.state(props, new Level1Props.Prop(Level1Props.Kind.BOX, 0, 0, Level1Props.Stock.NONE), x, 2, z));
			}
			return;
		}
		if (lz == LINE_V - 1 && lx > LINE_U0 && lx < LINE_U1 && lx % 6 == 0) set(col, floor + 1, Level1PlaceBlocks.STEEL_POST.defaultBlockState());
		else if ((lz == LINE_V + 1 || lz == LINE_V + 2) && lx >= LINE_U0 && lx <= LINE_U1 && l.roll(380, x, z) < 0.06)
			set(col, floor + 1, Level1Things.CARDBOARD_HEAP.defaultBlockState());
	}

	// ---- containers ----

	/** The loot table of a landmark's container at (x, y, z), or null. */
	public static @Nullable ResourceKey<LootTable> loot(Level1Props props, int x, int y, int z) {
		Site s = props.landmarks().at(x, z);
		if (s == null) return null;
		Level1Layout l = props.layout();
		int h = y - l.floorY(x, z);
		return switch (s.kind()) {
			case BREAK_ROOM -> {
				int[] ab = room(s, x, z);
				yield ab[0] == 1 && ab[1] == 1 && h == 1 ? Level0Loot.Table.FRIDGE.key : ab[0] == 7 && ab[1] == 1 ? Level1Loot.Table.EMPTIES.key : null;
			}
			case OVERFLOW -> h >= 1 ? Level1Loot.key(l, goods(l, x, z, h), x, h, z) : null;
			case COLLAPSED_AISLE -> Level1Loot.key(l, new Level1Props.Prop(Level1Props.Kind.CRATE, 0, 0, Level1Props.Stock.SHELF), x, h, z);
			case CONTROL_ROOM -> h == DECK_Y + 1 ? Level1Loot.key(l, Level1Loot.Table.OFFICE, x, h, z) : null;
			case TRAILER_CAMP -> {
				int[] ab = camp(s, x, z);
				int c = across(ab[1]);
				// the desk's drawer an office's; the crates inside and out the camp's supplies (its sure fuse is the landing's)
				yield h != 1 ? null : c == 1 && ab[0] == TRAILER_U1 - TRAILER_U0 - 1 ? Level1Loot.key(l, Level1Loot.Table.OFFICE, x, h, z)
						: Level1Loot.key(l, Level1Loot.Table.CAMP_SUPPLIES, x, h, z);
			}
			case SORTING_LINE -> h == 1 ? Level1Loot.key(l, Level1Loot.Table.STORES, x, h, z) : null;
			default -> null;
		};
	}

	/** Chalk marks are unused for now (the trailer camp's lane will draw them); kept for the camp. */
	static BlockState chalk(int facing) {
		return Level0Workshop.CHALK_MARK.defaultBlockState().setValue(ChalkMarkBlock.FACING, dir(facing)).setValue(ChalkMarkBlock.MARK, ChalkMarkBlock.Mark.CROSS);
	}
}
