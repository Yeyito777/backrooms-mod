package com.yeyito.backrooms.block.level0;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A bare bulb in a wire cage on a stairwell's ceiling. The one at the top of Level 0's stairwell is lit; the ones
 * further down are dead. A lit one tells the client it is near ({@link #seen}): that is how the stairwell gets on the
 * Level tab's list of exits.
 */
public class StairwellLampBlock extends Block {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final int LIGHT = 12;
	/** Client: told about each lit stairwell lamp near the local player (KnownExits). */
	public static Consumer<BlockPos> seen = pos -> {};
	private static final VoxelShape SHAPE = Block.box(4.5, 9, 4.5, 11.5, 16, 11.5);

	public StairwellLampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, true));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LIT)) seen.accept(pos);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}
}
