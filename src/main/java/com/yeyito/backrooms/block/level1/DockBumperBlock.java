package com.yeyito.backrooms.block.level1;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A rubber dock bumper on the wall beside a bay door. The dispatch bay's tell the Level tab where it is ({@link #seen}). */
public class DockBumperBlock extends MountedBlock {
	/** Client hook: a bumper near the player (the Level tab checks it is the dispatch bay's); gets its position. */
	public static java.util.function.Consumer<BlockPos> seen = pos -> {};

	public DockBumperBlock(Properties properties) {
		super(Block.box(2, 0, 10, 14, 12, 16), properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		seen.accept(pos);
	}
}
