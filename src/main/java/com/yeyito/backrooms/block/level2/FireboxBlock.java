package com.yeyito.backrooms.block.level2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** The boiler's firebox door: a riveted iron frame with glowing slots, {@link #FACING} out of the boiler. Throws the odd spark. */
public class FireboxBlock extends HorizontalDirectionalBlock {
	public FireboxBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(4) != 0) return;
		Direction f = state.getValue(FACING);
		double x = pos.getX() + 0.5 + f.getStepX() * 0.55 + (random.nextDouble() - 0.5) * 0.6 * Math.abs(f.getStepZ());
		double z = pos.getZ() + 0.5 + f.getStepZ() * 0.55 + (random.nextDouble() - 0.5) * 0.6 * Math.abs(f.getStepX());
		level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMALL_FLAME, x, pos.getY() + 0.2 + random.nextDouble() * 0.5, z, 0, 0.01, 0);
	}
}
