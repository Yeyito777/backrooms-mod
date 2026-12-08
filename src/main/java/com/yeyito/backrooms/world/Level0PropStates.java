package com.yeyito.backrooms.world;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.level0.ChainLinkFenceBlock;
import com.yeyito.backrooms.block.level0.CrtComputerBlock;
import com.yeyito.backrooms.block.level0.ExitSignBlock;
import com.yeyito.backrooms.block.level0.FridgeBlock;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.block.level0.Level0Fixtures;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.Level0Workshop;
import com.yeyito.backrooms.block.level0.CubiclePartitionBlock;
import com.yeyito.backrooms.block.level0.Level0RegionBlocks;
import com.yeyito.backrooms.block.level0.OfficeDeskBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Turns a {@link Level0Props.Prop} into the block state the generator writes (facing, halves, connections). */
final class Level0PropStates {
	private Level0PropStates() {}

	static BlockState state(Level0Props props, Level0Props.Prop p, int x, int y, int z) {
		Direction f = direction(p.facing());
		return switch (p.kind()) {
			case CRATE -> Level0Storage.WOODEN_CRATE.defaultBlockState();
			case BOX -> Level0Storage.CARDBOARD_BOX.defaultBlockState();
			case FILING_CABINET -> facing(Level0Storage.FILING_CABINET, f);
			case DESK -> desk(props, f, x, y, z);
			case CHAIR -> facing(Level0Storage.OFFICE_CHAIR, f);
			case COMPUTER -> facing(Level0Fixtures.CRT_COMPUTER, f).setValue(CrtComputerBlock.LIT,
					p.variant() < (props.layout().weight(Level0Layout.Region.DEAD, x, z) > 0.5 ? 0.8 : props.layout().dark(x, z) ? 0.5 : 0.1));
			case OUTLET -> facing(Level0Fixtures.ELECTRICAL_OUTLET, f);
			case AIR_VENT -> facing(Level0Fixtures.AIR_VENT, f);
			case EXIT_SIGN -> facing(Level0Fixtures.EXIT_SIGN, f).setValue(ExitSignBlock.HANGING, p.variant() > 0.5);
			case LOCKED_DOOR_LOWER, LOCKED_DOOR_UPPER -> Level0Fixtures.LOCKED_DOOR.defaultBlockState()
					.setValue(DoorBlock.FACING, f)
					.setValue(DoorBlock.HALF, p.kind() == Level0Props.Kind.LOCKED_DOOR_LOWER ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					.setValue(DoorBlock.HINGE, p.variant() < 0.5 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
			case LINTEL -> BackroomsBlocks.WALLPAPER.defaultBlockState();
			case CHAIN_FENCE -> fence(props, x, y, z);
			case BARRICADE -> facing(Level0Barriers.WOODEN_BARRICADE, f);
			case SAWHORSE -> facing(Level0Barriers.SAWHORSE_BARRICADE, f);
			case WET_SIGN -> facing(Level0Barriers.WET_FLOOR_SIGN, f);
			case FALLEN_TILE -> facing(Level0Barriers.FALLEN_CEILING_TILE, f);
			case FRIDGE_LOWER, FRIDGE_UPPER -> facing(Level0Storage.OFFICE_FRIDGE, f).setValue(FridgeBlock.Office.HALF,
					p.kind() == Level0Props.Kind.FRIDGE_LOWER ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			case MINI_FRIDGE -> facing(Level0Storage.MINI_FRIDGE, f);
			case PARTITION -> partition(props, x, y, z);
			case WORKBENCH -> facing(Level0Workshop.WORKBENCH, f);
			case TOOLBOX -> facing(Level0Workshop.TOOLBOX, f);
		};
	}

	private static BlockState facing(Block block, Direction f) {
		BlockState s = block.defaultBlockState();
		return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, f)
				: s.hasProperty(BlockStateProperties.FACING) ? s.setValue(BlockStateProperties.FACING, f) : s;
	}

	/** Chain-link joins walls and the next fence panel, the way it would after a neighbour update. */
	private static BlockState fence(Level0Props props, int x, int y, int z) {
		BlockState s = Level0Barriers.CHAIN_LINK_FENCE.defaultBlockState();
		for (Level0Props.Dir d : new Level0Props.Dir[] {Level0Props.Dir.NORTH, Level0Props.Dir.EAST, Level0Props.Dir.SOUTH, Level0Props.Dir.WEST}) {
			int nx = x + d.dx, nz = z + d.dz;
			boolean join = props.layout().wall(nx, nz);
			if (!join) {
				Level0Props.Prop[] col = props.column(nx, nz);
				Level0Props.Prop n = y < col.length ? col[y] : null;
				join = n != null && n.kind() == Level0Props.Kind.CHAIN_FENCE;
			}
			s = s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction(d)), join);
		}
		Level0Props.Prop above = y + 1 < props.layout().ceilingY(x, z) ? props.column(x, z)[y + 1] : null;
		return s.setValue(ChainLinkFenceBlock.POST, ChainLinkFenceBlock.post(s, new BlockPos(x, y, z)))
				.setValue(ChainLinkFenceBlock.TOP, above == null || above.kind() != Level0Props.Kind.CHAIN_FENCE);
	}

	/** Desks side by side with the same facing join into one long desk, as they would after neighbour updates. */
	private static BlockState desk(Level0Props props, Direction f, int x, int y, int z) {
		BlockState s = facing(Level0Storage.OFFICE_DESK, f);
		Direction left = OfficeDeskBlock.leftOf(f), right = OfficeDeskBlock.rightOf(f);
		return s.setValue(OfficeDeskBlock.LEFT, sameDesk(props, f, x + left.getStepX(), y, z + left.getStepZ()))
				.setValue(OfficeDeskBlock.RIGHT, sameDesk(props, f, x + right.getStepX(), y, z + right.getStepZ()));
	}

	private static boolean sameDesk(Level0Props props, Direction f, int x, int y, int z) {
		if (props.layout().wall(x, z)) return false;
		Level0Props.Prop n = props.column(x, z)[y];
		return n != null && n.kind() == Level0Props.Kind.DESK && direction(n.facing()) == f;
	}

	/** Partitions join walls and the next partition, the way they would after a neighbour update. */
	private static BlockState partition(Level0Props props, int x, int y, int z) {
		BlockState s = Level0RegionBlocks.CUBICLE_PARTITION.defaultBlockState();
		for (Level0Props.Dir d : new Level0Props.Dir[] {Level0Props.Dir.NORTH, Level0Props.Dir.EAST, Level0Props.Dir.SOUTH, Level0Props.Dir.WEST}) {
			int nx = x + d.dx, nz = z + d.dz;
			boolean join = props.layout().wall(nx, nz);
			if (!join) {
				Level0Props.Prop n = props.column(nx, nz)[y];
				join = n != null && n.kind() == Level0Props.Kind.PARTITION;
			}
			s = s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction(d)), join);
		}
		return s.setValue(CubiclePartitionBlock.POST, CubiclePartitionBlock.post(s, new BlockPos(x, y, z)));
	}

	static Direction direction(Level0Props.Dir d) {
		return switch (d) {
			case SOUTH -> Direction.SOUTH; case WEST -> Direction.WEST; case NORTH -> Direction.NORTH;
			case EAST -> Direction.EAST; case UP -> Direction.UP; case DOWN -> Direction.DOWN;
		};
	}
}
