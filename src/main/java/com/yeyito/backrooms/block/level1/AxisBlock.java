package com.yeyito.backrooms.block.level1;

import java.util.function.Function;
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

/** A block that runs along x or z (a floor line, a shutter, a cage panel); its shape is given running along z. */
public class AxisBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

	private final java.util.Map<Direction.Axis, VoxelShape> shapes;

	public AxisBlock(VoxelShape alongZ, Properties properties) {
		super(properties);
		this.shapes = Shapes.rotateHorizontalAxis(alongZ);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X));
	}

	public static Function<Properties, Block> full() {
		return p -> new AxisBlock(Shapes.block(), p);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(AXIS));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction.Axis a = context.getHorizontalDirection().getAxis();
		return defaultBlockState().setValue(AXIS, a == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS);
	}
}
