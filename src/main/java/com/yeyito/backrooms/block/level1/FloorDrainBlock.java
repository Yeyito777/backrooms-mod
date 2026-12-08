package com.yeyito.backrooms.block.level1;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A round cast-iron drain set in the concrete floor; now and then something drips far down inside it. */
public class FloorDrainBlock extends Block {
	public FloorDrainBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(90) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, Level1Things.DRAIN_DRIP, SoundSource.BLOCKS,
					0.35F, 0.8F + random.nextFloat() * 0.4F, false);
		}
	}
}
