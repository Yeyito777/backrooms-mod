package dev.backrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A pipe joint that always shows its flanged body and drips from underneath. */
public class LeakingPipeBlock extends PipeBlock {
	public LeakingPipeBlock(Properties props) { super(props); }

	@Override protected boolean alwaysFitting() { return true; }

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LINKS.get(Direction.DOWN)) != Link.NONE) return;
		if (random.nextInt(3) != 0) return;
		double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.15;
		double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.15;
		level.addParticle(ParticleTypes.DRIPPING_WATER, x, pos.getY() + 0.24, z, 0, 0, 0);
	}
}
