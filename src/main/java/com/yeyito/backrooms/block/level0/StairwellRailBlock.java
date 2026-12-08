package com.yeyito.backrooms.block.level0;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A stairwell's steel handrail on posts, along the left edge of the block as you face FACING. SLOPED: it runs down a
 * flight of stairs (FACING is downhill; the block sits on a step); otherwise level, along a landing's edge. Fence-high
 * to collide with, so nobody goes over it into the well.
 */
public class StairwellRailBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty SLOPED = BooleanProperty.create("sloped");
	// rotateHorizontal takes the NORTH shape; facing north the left edge is the west one (the model is authored facing
	// south, rail on the east edge at x 13.5-15.5, so north is its mirror at 0.5-2.5)
	private static final Map<Direction, VoxelShape> OUTLINE = Shapes.rotateHorizontal(Block.box(0.5, 0, 0, 2.5, 16, 16));
	private static final Map<Direction, VoxelShape> COLLISION = Shapes.rotateHorizontal(Block.box(0, 0, 0, 2.5, 24, 16));

	public StairwellRailBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(SLOPED, false));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return OUTLINE.get(state.getValue(FACING));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return COLLISION.get(state.getValue(FACING));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, SLOPED);
	}
}
