package com.yeyito.backrooms.block.level0;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A steel office desk with a laminate top, flush with the block top so things sit on the block above. FACING is the
 * side you sit at (it faces the player who placed it). Desks side by side with the same facing join into one long
 * desk: {@link #LEFT}/{@link #RIGHT} say a desk continues on the sitter's left/right. The run has a steel end panel
 * at its left end, the drawer pedestal at its right end and a modesty panel along the back.
 */
public class OfficeDeskBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty LEFT = BooleanProperty.create("left");
	public static final BooleanProperty RIGHT = BooleanProperty.create("right");
	private static final Map<Integer, Map<Direction, VoxelShape>> SHAPES = new HashMap<>();

	static {
		for (int i = 0; i < 4; i++) {
			boolean left = (i & 1) != 0, right = (i & 2) != 0;
			// drawn facing north: the sitter's right is west (-x), left is east (+x)
			VoxelShape s = Shapes.or(Block.box(0, 14, 0, 16, 16, 16), Block.box(right ? 0 : 6, 4, 13, left ? 16 : 14, 14, 14));
			if (!left) s = Shapes.or(s, Block.box(14, 0, 1, 16, 14, 15));
			if (!right) s = Shapes.or(s, Block.box(0, 0, 1, 6, 14, 15));
			SHAPES.put(i, Shapes.rotateHorizontal(s));
		}
	}

	public OfficeDeskBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEFT, false).setValue(RIGHT, false));
	}

	/** The direction from a desk facing {@code facing} to the desk on its sitter's right. */
	public static Direction rightOf(Direction facing) {
		return facing.getCounterClockWise();
	}

	public static Direction leftOf(Direction facing) {
		return facing.getClockWise();
	}

	private static boolean joins(BlockState self, BlockState other) {
		return other.getBlock() instanceof OfficeDeskBlock && other.getValue(FACING) == self.getValue(FACING);
	}

	static BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
		Direction f = state.getValue(FACING);
		return state.setValue(LEFT, joins(state, level.getBlockState(pos.relative(leftOf(f)))))
				.setValue(RIGHT, joins(state, level.getBlockState(pos.relative(rightOf(f)))));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
		return connect(state, context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
			BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		Direction f = state.getValue(FACING);
		if (directionToNeighbour == leftOf(f)) return state.setValue(LEFT, joins(state, neighbourState));
		if (directionToNeighbour == rightOf(f)) return state.setValue(RIGHT, joins(state, neighbourState));
		return state;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int i = (state.getValue(LEFT) ? 1 : 0) | (state.getValue(RIGHT) ? 2 : 0);
		return SHAPES.get(i).get(state.getValue(FACING));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		BlockState turned = state.rotate(mirror.getRotation(state.getValue(FACING)));
		return mirror == Mirror.NONE ? turned : turned.setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LEFT, RIGHT);
	}
}
