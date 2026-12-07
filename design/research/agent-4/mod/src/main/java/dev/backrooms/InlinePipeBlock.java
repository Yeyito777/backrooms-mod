package dev.backrooms;

import java.util.EnumMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pipe section with something mounted on it (a valve wheel or a pressure gauge). The pipe runs along {@link #AXIS};
 * the fitting points to {@link #FACING}, which is always across the pipe. Pipes next to it join it along its axis.
 */
public class InlinePipeBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();
	private static final Map<Direction, VoxelShape> FEATURE = new EnumMap<>(Direction.class);

	static {
		FEATURE.put(Direction.UP, Block.box(3, 8, 3, 13, 16, 13));
		FEATURE.put(Direction.DOWN, Block.box(3, 0, 3, 13, 8, 13));
		FEATURE.put(Direction.NORTH, Block.box(3, 3, 0, 13, 13, 8));
		FEATURE.put(Direction.SOUTH, Block.box(3, 3, 8, 13, 13, 16));
		FEATURE.put(Direction.WEST, Block.box(0, 3, 3, 8, 13, 13));
		FEATURE.put(Direction.EAST, Block.box(8, 3, 3, 16, 13, 13));
	}

	public InlinePipeBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(FACING, Direction.UP));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction.Axis axis = context.getClickedFace().getAxis();
		Direction facing = Direction.UP;
		for (Direction look : context.getNearestLookingDirections()) {
			if (look.getAxis() != axis) {
				facing = look.getOpposite();
				break;
			}
		}
		return defaultBlockState().setValue(AXIS, axis).setValue(FACING, facing);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.computeIfAbsent(state, s -> {
			VoxelShape pipe = switch (s.getValue(AXIS)) {
				case X -> Block.box(0, 4, 4, 16, 12, 12);
				case Y -> Block.box(4, 0, 4, 12, 16, 12);
				case Z -> Block.box(4, 4, 0, 12, 12, 16);
			};
			return Shapes.or(pipe, FEATURE.get(s.getValue(FACING)));
		});
	}
}
