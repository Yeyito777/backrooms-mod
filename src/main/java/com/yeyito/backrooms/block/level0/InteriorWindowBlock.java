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

	private final java.util.Map<BlockState, VoxelShape> shapes = new java.util.HashMap<>();

	public InteriorWindowBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X)
				.setValue(UP, false).setValue(DOWN, false).setValue(LEFT, false).setValue(RIGHT, false));
		for (BlockState s : stateDefinition.getPossibleStates()) shapes.put(s, shape(s));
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

	/** The pane, and the frame (the wall's depth) wherever the window doesn't join a neighbour: what the model draws. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state);
	}

	private static VoxelShape shape(BlockState s) {
		boolean up = s.getValue(UP), down = s.getValue(DOWN), left = s.getValue(LEFT), right = s.getValue(RIGHT);
		VoxelShape v = Block.box(0, 0, 7.5, 16, 16, 8.5);
		if (!down) v = Shapes.or(v, Block.box(2, 0, 0, 14, 2, 16));
		if (!up) v = Shapes.or(v, Block.box(2, 14, 0, 14, 16, 16));
		if (!left) v = Shapes.or(v, Block.box(0, 2, 0, 2, 14, 16));
		if (!right) v = Shapes.or(v, Block.box(14, 2, 0, 16, 14, 16));
		if (!down || !left) v = Shapes.or(v, Block.box(0, 0, 0, 2, 2, 16));
		if (!down || !right) v = Shapes.or(v, Block.box(14, 0, 0, 16, 2, 16));
		if (!up || !left) v = Shapes.or(v, Block.box(0, 14, 0, 2, 16, 16));
		if (!up || !right) v = Shapes.or(v, Block.box(14, 14, 0, 16, 16, 16));
		return s.getValue(AXIS) == Direction.Axis.X ? v : Shapes.rotateHorizontal(v).get(Direction.EAST); // the model's y 90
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
