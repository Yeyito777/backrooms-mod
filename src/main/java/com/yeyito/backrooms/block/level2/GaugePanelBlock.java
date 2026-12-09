package com.yeyito.backrooms.block.level2;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Three pressure gauges on one wall plate, one per line (red, yellow, blue), each needle 0 (dead) to 4 (full). Level2Pressure
 * moves them. The plate stands 3 px off the wall at head height: players bump into it, creatures pass (WallPipesBlock).
 */
public class GaugePanelBlock extends HorizontalDirectionalBlock {
	public static final IntegerProperty RED = IntegerProperty.create("red", 0, 4);
	public static final IntegerProperty YELLOW = IntegerProperty.create("yellow", 0, 4);
	public static final IntegerProperty BLUE = IntegerProperty.create("blue", 0, 4);
	public static final IntegerProperty[] NEEDLES = {RED, YELLOW, BLUE};
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 2, 13, 16, 14, 16));

	public GaugePanelBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RED, 0).setValue(YELLOW, 0).setValue(BLUE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, RED, YELLOW, BLUE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return WallPipesBlock.playerOnly(context, SHAPES.get(state.getValue(FACING)));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction face = context.getClickedFace();
		return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
	}
}
