package com.yeyito.backrooms.block.level1;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A section of rack gone over at 45 degrees, its top end against the next row (world/Level1Landmarks COLLAPSED_AISLE).
 * {@link #FACING} is the way it rises. Its shape is a stair's, so you can climb the fallen racks as well as go under.
 */
public class FallenRackBlock extends MountedBlock {
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(
			Shapes.or(Block.box(0, 0, 0, 16, 8, 16), Block.box(0, 8, 0, 16, 16, 8)));

	public FallenRackBlock(Properties properties) {
		super(Shapes.block(), properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}
}
