package com.yeyito.backrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Recessed fluorescent troffer: emits light and hums (a looped 120 Hz mains buzz, layered randomly). */
public class FixtureBlock extends Block {
	public FixtureBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(4) == 0) {
			level.playLocalSound(pos, Backrooms.BUZZ, SoundSource.BLOCKS, 0.35F, 0.95F + random.nextFloat() * 0.1F, false);
		}
	}
}
