package com.yeyito.backrooms.block.level0;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A duplex outlet on a wall. Once in a long while it arcs: a few sparks from the plate and a quiet zap. */
public class ElectricalOutletBlock extends WallFixtureBlock {
	/** Chance per client animate tick (a block within 16 gets one about every two seconds): a spark every few minutes. */
	private static final int SPARK_ODDS = 150;

	public ElectricalOutletBlock(Properties properties) {
		super(Block.box(5, 5, 15, 11, 13, 16), properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(SPARK_ODDS) != 0) return;
		Direction facing = state.getValue(FACING);
		Direction wall = facing.getOpposite();
		// the face of the plate, 7/16 from the block's centre towards the wall
		double x = pos.getX() + 0.5 + wall.getStepX() * 0.4 + (random.nextDouble() - 0.5) * 0.2;
		double y = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 0.3;
		double z = pos.getZ() + 0.5 + wall.getStepZ() * 0.4 + (random.nextDouble() - 0.5) * 0.2;
		int sparks = 2 + random.nextInt(4);
		for (int i = 0; i < sparks; i++) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z,
					facing.getStepX() * 0.6 + (random.nextDouble() - 0.5) * 0.8, (random.nextDouble() - 0.3) * 0.6,
					facing.getStepZ() * 0.6 + (random.nextDouble() - 0.5) * 0.8);
		}
		level.playLocalSound(pos, Level0Fixtures.OUTLET_ZAP, SoundSource.BLOCKS, 1.0F, 0.9F + random.nextFloat() * 0.3F, false);
	}
}
