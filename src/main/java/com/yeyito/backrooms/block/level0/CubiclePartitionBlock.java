package com.yeyito.backrooms.block.level0;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;

/**
 * A fabric-covered office partition: one block that stands a block and a half tall (its model and collision rise
 * past the block's top, like a fence), so you can just see over a cubicle farm but not climb it. Joins its own kind,
 * walls and solid faces like a pane. {@link #POST}: an aluminium post stands where a run ends, turns or branches, and
 * every other block of a straight run.
 */
public class CubiclePartitionBlock extends CrossCollisionBlock {
	public static final BooleanProperty POST = BooleanProperty.create("post");
	public static final int POST_SPACING = 2;

	public CubiclePartitionBlock(Properties properties) {
		super(3.0F, 24.0F, 2.0F, 24.0F, 24.0F, properties);
		registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false)
				.setValue(WEST, false).setValue(WATERLOGGED, false).setValue(POST, true));
	}

	public boolean attachsTo(BlockState state, boolean faceSolid) {
		return state.getBlock() instanceof CubiclePartitionBlock || state.is(BlockTags.WALLS) || (faceSolid && !isExceptionForConnection(state));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockGetter level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState s = defaultBlockState().setValue(WATERLOGGED, level.getFluidState(pos).is(Fluids.WATER));
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos n = pos.relative(d);
			BlockState ns = level.getBlockState(n);
			s = s.setValue(PROPERTY_BY_DIRECTION.get(d), attachsTo(ns, ns.isFaceSturdy(level, n, d.getOpposite())));
		}
		return s.setValue(POST, post(s, pos));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		if (!direction.getAxis().isHorizontal()) return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
		BlockState s = state.setValue(PROPERTY_BY_DIRECTION.get(direction),
				attachsTo(neighbourState, neighbourState.isFaceSturdy(level, neighbourPos, direction.getOpposite())));
		return s.setValue(POST, post(s, pos));
	}

	/** A post at ends, corners and branches, and every {@link #POST_SPACING} blocks along a straight run. */
	public static boolean post(BlockState state, BlockPos pos) {
		boolean n = state.getValue(NORTH), s = state.getValue(SOUTH), e = state.getValue(EAST), w = state.getValue(WEST);
		boolean straight = (n && s && !e && !w) || (e && w && !n && !s);
		return !straight || Math.floorMod(pos.getX() + pos.getZ(), POST_SPACING) == 0;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(NORTH, EAST, WEST, SOUTH, WATERLOGGED, POST);
	}
}
