package com.yeyito.backrooms.block.level1;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of the express lift's brushed-steel doors, three wide and two high ({@link #PART} 0 left, 1 middle, 2 right
 * seen from outside; {@link #TOP} the upper row). Shut it is a panel across the front; open (slid into the frame) it
 * leaves the way clear. ExpressLiftBlockEntity opens and shuts them.
 */
public class ExpressDoorBlock extends MountedBlock {
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	public static final BooleanProperty TOP = BooleanProperty.create("top");
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
	private static final Map<Direction, VoxelShape> SHUT = Shapes.rotateHorizontal(Block.box(0, 0, 13, 16, 16, 16));

	public ExpressDoorBlock(Properties properties) {
		super(Shapes.block(), properties);
		registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(TOP, false).setValue(PART, 1));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(OPEN) ? Shapes.empty() : SHUT.get(state.getValue(FACING));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(OPEN, TOP, PART);
	}
}
