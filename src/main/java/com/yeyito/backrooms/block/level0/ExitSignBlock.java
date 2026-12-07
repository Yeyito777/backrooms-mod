package com.yeyito.backrooms.block.level0;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A lit EXIT sign, flat on a wall or hanging from the ceiling on a stem (then lettered on both sides). {@link #FACING}
 * is the side the lettering faces; a wall sign hangs on the block behind that side.
 */
public class ExitSignBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty HANGING = BlockStateProperties.HANGING;
	public static final int LIGHT = 7;

	private static final Map<Direction, VoxelShape> WALL = Shapes.rotateHorizontal(Block.box(0.5, 5, 13, 15.5, 12, 16));
	private static final Map<Direction, VoxelShape> HUNG = Shapes.rotateHorizontal(Shapes.or(
			Block.box(0.5, 4, 6.5, 15.5, 11, 9.5),
			Block.box(7, 11, 7, 9, 15, 9),
			Block.box(5, 15, 5, 11, 16, 11)));

	public ExitSignBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HANGING, false));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return (state.getValue(HANGING) ? HUNG : WALL).get(state.getValue(FACING));
	}

	private static Direction support(BlockState state) {
		return state.getValue(HANGING) ? Direction.UP : state.getValue(FACING).getOpposite();
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		if (state.getValue(HANGING)) {
			return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
		}
		Direction facing = state.getValue(FACING);
		BlockPos behind = pos.relative(facing.getOpposite());
		return level.getBlockState(behind).isFaceSturdy(level, behind, facing);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		LevelReader level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState hung = defaultBlockState().setValue(HANGING, true).setValue(FACING, context.getHorizontalDirection().getOpposite());
		if (context.getClickedFace() == Direction.DOWN && hung.canSurvive(level, pos)) {
			return hung;
		}
		for (Direction direction : context.getNearestLookingDirections()) {
			BlockState state = direction == Direction.UP ? hung
					: direction.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, direction.getOpposite()) : null;
			if (state != null && state.canSurvive(level, pos)) {
				return state;
			}
		}
		return null;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
			BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		return directionToNeighbour == support(state) && !state.canSurvive(level, pos)
				? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HANGING);
	}
}
