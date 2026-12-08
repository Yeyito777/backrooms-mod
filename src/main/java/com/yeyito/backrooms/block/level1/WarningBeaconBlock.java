package com.yeyito.backrooms.block.level1;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * The amber rotating beacon on each side of the freight lift's cage top: on a battery, so it turns in the dark and
 * can be seen from far off. The lift's cables hum from up here.
 */
public class WarningBeaconBlock extends MountedBlock {
	public static final int LIGHT = 9;
	/** Client hook: the player has a beacon in view; gets the lift's centre column (the Level tab's known exits). */
	public static java.util.function.Consumer<BlockPos> seen = pos -> {};

	public WarningBeaconBlock(Properties properties) {
		super(Shapes.block(), properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		seen.accept(pos.relative(state.getValue(FACING).getOpposite(), 2));
		if (random.nextInt(150) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, Level1Blocks.LIFT_HUM, SoundSource.BLOCKS,
					1.0F, 0.95F + random.nextFloat() * 0.1F, false);
		}
	}

}
