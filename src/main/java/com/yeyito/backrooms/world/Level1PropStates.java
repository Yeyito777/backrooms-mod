package com.yeyito.backrooms.world;

import com.yeyito.backrooms.block.level0.ChainLinkFenceBlock;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.FreightSignBlock;
import com.yeyito.backrooms.block.level1.IndustrialLampBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.LiftCallBlock;
import com.yeyito.backrooms.block.level1.LiftGateBlock;
import com.yeyito.backrooms.block.level1.MetalShelfBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import com.yeyito.backrooms.block.level1.Level1WorldBlocks;

/** Turns a {@link Level1Props.Prop} into the block state the generator writes. */
final class Level1PropStates {
	private Level1PropStates() {}

	static BlockState state(Level1Props props, Level1Props.Prop p, int x, int y, int z) {
		Level1Layout l = props.layout();
		Direction f = Direction.from2DDataValue(p.facing());
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		return switch (p.kind()) {
			case PILLAR -> Level1Blocks.CONCRETE_PILLAR.defaultBlockState();
			case PILLAR_BASE -> Level1Blocks.CONCRETE_PILLAR_BASE.defaultBlockState();
			case WALL -> Level1Blocks.WAREHOUSE_WALL.defaultBlockState();
			case WALL_BASE -> Level1Blocks.WAREHOUSE_WALL_BASE.defaultBlockState();
			case SHUTTER -> axis(Level1Blocks.ROLL_UP_DOOR, p.variant());
			case SHUTTER_HOUSING -> axis(Level1Blocks.SHUTTER_HOUSING, p.variant());
			case LAMP -> Level1Blocks.INDUSTRIAL_LAMP.defaultBlockState().setValue(IndustrialLampBlock.LIT, l.litAtStart(dx, dz));
			case CHAIN -> Blocks.IRON_CHAIN.defaultBlockState();
			case SHELF -> axis(Level1Blocks.METAL_SHELF, p.facing()).setValue(MetalShelfBlock.GOODS, p.variant())
					.setValue(MetalShelfBlock.POSTS, MetalShelfBlock.Posts.values()[l.rackPosts(x, z)]);
			case STOCKED_SHELF -> axis(Level1Blocks.STOCKED_SHELF, p.facing())
					.setValue(MetalShelfBlock.POSTS, MetalShelfBlock.Posts.values()[l.rackPosts(x, z)]);
			case PALLET -> facing(Level1Blocks.PALLET, f);
			case PALLET_CRATE -> Level1Blocks.PALLET_CRATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f);
			case PALLET_GOODS -> facing(Level1Blocks.PALLET_GOODS, f);
			case CRATE -> Level0Storage.WOODEN_CRATE.defaultBlockState();
			case BOX -> Level0Storage.CARDBOARD_BOX.defaultBlockState();
			case FENCE -> fence(props, x, y, z);
			case BREAKER -> {
				boolean lit = l.litAtStart(dx, dz);
				int need = l.fusesNeeded(dx, dz);
				yield facing(Level1Blocks.BREAKER_BOX, f).setValue(BreakerBoxBlock.NEED, need)
						.setValue(BreakerBoxBlock.FUSES, lit ? need : 0).setValue(BreakerBoxBlock.POWERED, lit)
						.setValue(BreakerBoxBlock.FAULTY, Level1DetailStates.faulty(l, dx, dz));
			}
			case EMERGENCY_LIGHT -> facing(Level1Blocks.EMERGENCY_LIGHT, f);
			case FREIGHT_SIGN -> facing(Level1Blocks.FREIGHT_SIGN, f)
					.setValue(FreightSignBlock.ARROW, p.variant() == 1 ? FreightSignBlock.Arrow.RIGHT : FreightSignBlock.Arrow.LEFT);
			case LIFT_CAGE -> {
				boolean alongU = p.variant() == 0;
				boolean uIsX = p.facing() % 2 == 0;
				yield Level1Blocks.LIFT_CAGE.defaultBlockState().setValue(AxisBlock.AXIS, alongU == uIsX ? Direction.Axis.X : Direction.Axis.Z);
			}
			case LIFT_POST, LIFT_HEADER -> Level1Blocks.HAZARD_BEAM.defaultBlockState();
			case LIFT_ROOF -> Level1Blocks.LIFT_FLOOR.defaultBlockState();
			case LIFT_GATE -> facing(Level1Blocks.LIFT_GATE, f).setValue(LiftGateBlock.PART, LiftGateBlock.Part.values()[p.variant()]);
			case LIFT_CALL -> facing(Level1Blocks.LIFT_CALL, f).setValue(LiftCallBlock.POWERED, false);
			case LIFT_PANEL -> facing(Level1Blocks.LIFT_PANEL, f);
			case BEACON -> facing(Level1Blocks.WARNING_BEACON, f);
			case NOTE -> com.yeyito.backrooms.block.level0.Level0Exits.LOOSE_NOTE.defaultBlockState()
					.setValue(com.yeyito.backrooms.block.level0.LooseNoteBlock.FACING, f);
			case GRATING -> com.yeyito.backrooms.block.level1.Level1PlaceBlocks.STEEL_GRATING.defaultBlockState();
			case RAILING -> axis(Level1WorldBlocks.STEEL_RAILING, p.variant());
			case STEEL_STAIR -> com.yeyito.backrooms.block.level1.Level1PlaceBlocks.STEEL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, f);
			case POST -> com.yeyito.backrooms.block.level1.Level1PlaceBlocks.STEEL_POST.defaultBlockState();
			case CURTAIN -> axis(Level1WorldBlocks.STRIP_CURTAIN, p.variant());
			case FREEZER -> Level1WorldBlocks.FREEZER_PANEL.defaultBlockState();
			case MACHINE -> Level1WorldBlocks.MACHINE_CASING.defaultBlockState();
			case MACHINE_PANEL -> facing(Level1WorldBlocks.MACHINE_PANEL, f);
			case OFFICE_WALL -> Level1WorldBlocks.SITE_OFFICE_WALL.defaultBlockState();
			case OFFICE_WINDOW -> axis(Level1WorldBlocks.SITE_OFFICE_WINDOW, p.variant());
			case OFFICE_DOOR -> Level1WorldBlocks.SITE_OFFICE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, f)
					.setValue(DoorBlock.HALF, p.variant() == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			case PIPE -> axis(Level1WorldBlocks.DRAIN_PIPE, p.variant());
			case CONTAINER -> axis(Level1WorldBlocks.SHIPPING_CONTAINER, p.facing())
					.setValue(Level1WorldBlocks.COLOR, p.variant() / 3).setValue(Level1WorldBlocks.LEVEL, p.variant() % 3);
			case CONTAINER_DOOR -> facing(Level1WorldBlocks.CONTAINER_DOORS, f).setValue(Level1WorldBlocks.COLOR, p.variant() / 9)
					.setValue(Level1WorldBlocks.LEVEL, p.variant() / 3 % 3).setValue(Level1WorldBlocks.SLOT, p.variant() % 3);
			case CONTAINER_LAMP -> Level1Blocks.INDUSTRIAL_LAMP.defaultBlockState().setValue(IndustrialLampBlock.LIT, true);
			case DETAIL -> Level1DetailStates.state(props, p, x, y, z);
		};
	}

	private static BlockState axis(Block block, int axis) {
		return block.defaultBlockState().setValue(AxisBlock.AXIS, axis == 0 ? Direction.Axis.X : Direction.Axis.Z);
	}

	private static BlockState facing(Block block, Direction f) {
		return block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f);
	}

	/** Chain-link joins pillars and the next panel of its cage. */
	private static BlockState fence(Level1Props props, int x, int y, int z) {
		BlockState s = Level0Barriers.CHAIN_LINK_FENCE.defaultBlockState();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int nx = x + d.getStepX(), nz = z + d.getStepZ();
			boolean join = props.layout().solid(nx, nz) || props.layout().cageFence(nx, nz);
			s = s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(d), join);
		}
		return s.setValue(ChainLinkFenceBlock.POST, ChainLinkFenceBlock.post(s, new BlockPos(x, y, z)))
				.setValue(ChainLinkFenceBlock.TOP, y == Level1Layout.CAGE_TOP);
	}
}
