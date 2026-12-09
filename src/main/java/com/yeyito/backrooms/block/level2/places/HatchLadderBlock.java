package com.yeyito.backrooms.block.level2.places;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Steel rungs up the surface hatch's shaft; seeing them close by is how the client learns of the hatch (KnownExits). */
public class HatchLadderBlock extends LadderBlock {
	public static Consumer<BlockPos> seen = pos -> {};

	public HatchLadderBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		seen.accept(pos);
	}
}
