package com.yeyito.backrooms.block.level0;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A water-stained ceiling tile that drips (flooded regions): now and then a drop gathers on its underside, falls and
 * taps on the carpet, the way dripstone drips.
 */
public class LeakingCeilingTileBlock extends Block {
	public LeakingCeilingTileBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextFloat() >= 0.35F || !level.getBlockState(pos.below()).isAir()) return;
		// the drop gathers at one of a few spots in the middle of the stain, not anywhere on the tile
		int spot = Math.floorMod(pos.getX() * 31 + pos.getZ() * 17 + random.nextInt(2), 3);
		double x = pos.getX() + 0.5 + (spot - 1) * 0.12 + (random.nextDouble() - 0.5) * 0.06;
		double z = pos.getZ() + 0.5 + (spot == 2 ? -0.1 : 0.08) + (random.nextDouble() - 0.5) * 0.06;
		level.addParticle(ParticleTypes.DRIPPING_DRIPSTONE_WATER, x, pos.getY() - 0.06, z, 0, 0, 0);
	}
}
