package dev.backrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An inline pipe fitting (valve, gauge): the pipe runs along AXIS, the stem/handle points to FACING. */
public class FittingBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

	public FittingBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(AXIS, Direction.Axis.Z));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, AXIS);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		Direction facing = ctx.getClickedFace();
		Direction.Axis axis = ctx.getHorizontalDirection().getAxis();
		if (axis == facing.getAxis()) axis = facing.getAxis() == Direction.Axis.Y ? Direction.Axis.Z
				: (axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
		return defaultBlockState().setValue(FACING, facing).setValue(AXIS, axis);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		VoxelShape run = switch (state.getValue(AXIS)) {
			case X -> Block.box(0, 5, 5, 16, 11, 11);
			case Y -> Block.box(5, 0, 5, 11, 16, 11);
			case Z -> Block.box(5, 5, 0, 11, 11, 16);
		};
		return Shapes.or(run, Block.box(3, 3, 3, 13, 13, 13));
	}
}
