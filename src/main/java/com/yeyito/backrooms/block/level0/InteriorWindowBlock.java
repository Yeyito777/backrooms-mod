package com.yeyito.backrooms.block.level0;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A fixed office window set in a wall: one pane across the wall's middle and a frame the wall's depth around the
 * whole window. Neighbouring windows in the same wall join (no frame between them), so a 3 x 2 window is one pane.
 * {@code axis}: the wall's run; {@code left}/{@code right}: joined toward -axis/+axis; {@code up}/{@code down}: joined above/below.
 */
public class InteriorWindowBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final BooleanProperty UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;
	public static final BooleanProperty LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right");

	public InteriorWindowBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X)
				.setValue(UP, false).setValue(DOWN, false).setValue(LEFT, false).setValue(RIGHT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, UP, DOWN, LEFT, RIGHT);
	}

	/** The state for a window in a wall running along {@code axis}, joined as given. */
	public BlockState joined(Direction.Axis axis, boolean up, boolean down, boolean left, boolean right) {
		return defaultBlockState().setValue(AXIS, axis).setValue(UP, up).setValue(DOWN, down).setValue(LEFT, left).setValue(RIGHT, right);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState s = defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis());
		return connect(s, context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		return connect(state, level, pos);
	}

	private BlockState connect(BlockState s, BlockGetter level, BlockPos pos) {
		Direction.Axis axis = s.getValue(AXIS);
		Direction neg = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE);
		return s.setValue(UP, joins(s, level.getBlockState(pos.above()))).setValue(DOWN, joins(s, level.getBlockState(pos.below())))
				.setValue(LEFT, joins(s, level.getBlockState(pos.relative(neg)))).setValue(RIGHT, joins(s, level.getBlockState(pos.relative(neg.getOpposite()))));
	}

	private boolean joins(BlockState s, BlockState other) {
		return other.is(this) && other.getValue(AXIS) == s.getValue(AXIS);
	}

	@Override
	protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0F;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}
}
