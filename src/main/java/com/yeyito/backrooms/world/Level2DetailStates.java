package com.yeyito.backrooms.world;

import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.Level0Workshop;
import com.yeyito.backrooms.block.level1.PartPropBlock;
import com.yeyito.backrooms.block.level2.FloorHatchBlock;
import com.yeyito.backrooms.block.level2.GateValveBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.Level2Things;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.ReliefValveBlock;
import com.yeyito.backrooms.world.Level2Details.Placed;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Turns {@link Level2Details} into blocks in a generated column (the generator calls {@link #fill} last). */
public final class Level2DetailStates {
	private static final Direction[] DIRS = {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};

	private Level2DetailStates() {}

	/**
	 * Puts column (x, z)'s details into {@code c} (block states by y): things in the open only into empty cells, floor
	 * things only over plain tunnel floor, a cubby only into the subfloor. {@code floor} is the column's floor block y.
	 */
	public static void fill(Level2Layout l, int x, int z, int floor, BlockState[] c) {
		if (floor < 0 || floor >= c.length) return;
		// floor things (and a hatch's cubby) only over the Mains' concrete floor: brick setts and frosted floor stay bare
		boolean concrete = c[floor] != null && c[floor].is(Level2Blocks.TUNNEL_FLOOR);
		for (Placed p : Level2Details.column(l, x, z)) {
			int y = floor + p.dy();
			if (y < 0 || y >= c.length) continue;
			BlockState s = state(p);
			if (p.thing() == Level2Details.Thing.GATE_VALVE) {
				if (c[y] != null && c[y].is(Level2Blocks.STEAM_PIPE)) c[y] = s;   // set into the line's pipe, never in the air
			} else if (p.dy() == 0) {
				if (concrete) c[y] = s;
			} else if (p.dy() < 0) {
				if (concrete && c[y] != null && c[y].is(Level2Blocks.SUBFLOOR)) c[y] = s;
			} else if (c[y] == null) c[y] = s;
		}
	}

	public static BlockState state(Placed p) {
		Direction f = DIRS[p.facing()];
		return switch (p.thing()) {
			case PUDDLE -> Level2Things.PUDDLE.defaultBlockState();
			case SOOT -> Level2Things.SOOT.defaultBlockState();
			case DRAIN_GRATE -> Level2Things.DRAIN_GRATE.defaultBlockState();
			case RAG_PILE -> facing(Level2Things.RAG_PILE, f);
			case JUNCTION_BOX -> facing(Level2Things.JUNCTION_BOX, f);
			case FALLEN_PIPE -> facing(Level2Things.FALLEN_PIPE, f).setValue(PartPropBlock.PART, p.part());
			case GATE_VALVE -> Level2Things.GATE_VALVE.defaultBlockState().setValue(GateValveBlock.AXIS, f.getAxis())
					.setValue(LineColour.LINES, LineColour.of(p.arg() & 3));
			case RELIEF_VALVE -> facing(Level2Things.RELIEF_VALVE, f).setValue(LineColour.LINES, LineColour.of(p.arg() & 3))
					.setValue(ReliefValveBlock.WEEPING, (p.arg() & 4) != 0);
			case SHOWER -> facing(Level2Things.SHOWER, f);
			case TOOL_CRIB -> facing(Level2Things.TOOL_CRIB, f);
			case SUMP_PUMP -> facing(Level2Things.SUMP_PUMP, f);
			case FLOOR_HATCH -> facing(Level2Things.FLOOR_HATCH, f).setValue(FloorHatchBlock.BOLTED, true);
			case CUBBY, NOOK_CRATE -> Level0Storage.WOODEN_CRATE.defaultBlockState();
			case WORKBENCH -> facing(Level0Workshop.WORKBENCH, f);
			case TOOLBOX -> facing(Level0Workshop.TOOLBOX, f);
			case BEDROLL -> facing(Level0Workshop.BEDROLL, f);
			case LOCKER -> facing(com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks.LOCKER, f);
			case LOCKER_TOP -> facing(com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks.LOCKER_TOP, f);
			case COAL_HEAP -> com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks.COAL_HEAP.defaultBlockState()
					.setValue(com.yeyito.backrooms.block.level2.places.PileBlock.LAYERS, p.arg());
		};
	}

	private static BlockState facing(Block b, Direction f) {
		return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f);
	}
}
