package com.yeyito.backrooms.block.level2.places;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The storm drain's culvert lining: where the client learns of the outfall (KnownExits: {@link #culvertSeen}). */
public class SeenBlock extends Block {
	public static Consumer<BlockPos> culvertSeen = pos -> {};

	public SeenBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		culvertSeen.accept(pos);
	}
}
