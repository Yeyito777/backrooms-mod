package com.yeyito.backrooms.world;

import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level1.ConveyorBlock;
import com.yeyito.backrooms.block.level1.Level1Things;
import com.yeyito.backrooms.block.level1.PartPropBlock;
import com.yeyito.backrooms.block.level1.PortableGeneratorBlock;
import com.yeyito.backrooms.block.level1.ToolCageBlock;
import com.yeyito.backrooms.block.level1.VendingMachineBlock;
import com.yeyito.backrooms.block.level1.WorkLightBlock;
import com.yeyito.backrooms.world.Level1Details.Thing;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Turns a {@link Level1Details} prop into its block state (y: height over the column's floor). */
final class Level1DetailStates {
	private Level1DetailStates() {}

	/** About one district breaker in six is faulty (sparks; shocks bare hands): never the landing's or a lift's. */
	static boolean faulty(Level1Layout l, int dx, int dz) {
		if (l.landing(dx, dz) || l.lift(dx, dz)) return false;
		return l.roll(740, dx, dz) < Level1Details.odds(l, dx, dz, 0.17, 0.8, 1.0, 1.6, 2.0, 0.8, 0.8);
	}

	static BlockState state(Level1Props props, Level1Props.Prop p, int x, int y, int z) {
		Level1Layout l = props.layout();
		Direction f = Direction.from2DDataValue(p.facing());
		int part = Level1Details.part(p);
		boolean lit = l.litAtStart(Level1Layout.district(x), Level1Layout.district(z));
		Thing t = Level1Details.thing(p);
		return switch (t) {
			case OIL_STAIN -> Level1Things.OIL_STAIN.defaultBlockState();
			case FLOOR_DRAIN -> Level1Things.FLOOR_DRAIN.defaultBlockState();
			case CHAIN -> Blocks.IRON_CHAIN.defaultBlockState();
			case CARDBOARD_HEAP -> parts(Level1Things.CARDBOARD_HEAP, f, 0);
			case PALLET_JACK -> parts(Level1Things.PALLET_JACK, f, 0);
			case FORKLIFT -> parts(Level1Things.FORKLIFT, f, part);
			case SCISSOR_LIFT -> parts(Level1Things.SCISSOR_LIFT, f, part);
			case CONVEYOR -> facing(Level1Things.CONVEYOR, f).setValue(ConveyorBlock.RUNNING, lit);
			case WORK_LIGHT -> facing(Level1Things.WORK_LIGHT, f).setValue(WorkLightBlock.LIT, false)
					.setValue(WorkLightBlock.CHARGE, (int) (l.roll(741, x, z) * 9));
			case GENERATOR -> facing(Level1Things.PORTABLE_GENERATOR, f).setValue(PortableGeneratorBlock.RUNNING, false)
					.setValue(PortableGeneratorBlock.FUEL, 1 + (int) (l.roll(742, x, z) * 4));
			case VENDING -> facing(Level1Things.VENDING_MACHINE, f).setValue(VendingMachineBlock.LIT, lit)
					.setValue(VendingMachineBlock.HALF, part == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(VendingMachineBlock.STOCK, (int) (l.roll(743, x, z) * 5));
			case TOOL_CAGE -> facing(Level1Things.TOOL_CAGE, f).setValue(ToolCageBlock.LOCKED, true);
			case EXTINGUISHER -> facing(Level1Things.EXTINGUISHER_CABINET, f);
			case FIRST_AID -> facing(Level1Things.FIRST_AID_STATION, f);
			case TRAILER_WALL -> axis(Level1Things.TRAILER_SIDING, p.variant() >> 8);
			case TRAILER_WINDOW -> axis(Level1Things.TRAILER_WINDOW, p.variant() >> 8);
			case TRAILER_ROOF -> Level1Things.TRAILER_ROOF.defaultBlockState();
			case TRAILER_DOOR -> facing(Level1Things.TRAILER_DOOR, f).setValue(DoorBlock.HALF, part == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false);
			case TRAILER_DESK -> facing(Level0Storage.OFFICE_DESK, f);
			case TRAILER_CABINET -> facing(Level0Storage.FILING_CABINET, f);
		};
	}

	private static BlockState parts(Block b, Direction f, int part) {
		return facing(b, f).setValue(PartPropBlock.PART, part);
	}

	private static BlockState facing(Block block, Direction f) {
		return block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f);
	}

	private static BlockState axis(Block block, int axis) {
		return block.defaultBlockState().setValue(AxisBlock.AXIS, axis == 0 ? Direction.Axis.X : Direction.Axis.Z);
	}
}
