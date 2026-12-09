package com.yeyito.backrooms.block.level2.places;

import com.yeyito.backrooms.world.Level2LandmarkBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A place's walls and floor that now and then stir where you aren't looking (client side, from animateTick): the
 * cistern's pool bed sends up one heavy splash somewhere out over the water behind you; the collapsed tunnel's roof of
 * rubble lets a trickle of dust down over the way. Never in front of you, never often, never explained.
 */
public class StirringBlock extends Block {
	public StirringBlock(Properties properties) {
		super(properties);
	}

	/** Whether the nearest player is at least {@code min} away and isn't facing pos (more than ~65 degrees off). */
	static boolean behind(Level level, BlockPos pos, double min, double max) {
		Player p = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, max, false);
		if (p == null) return false;
		Vec3 to = Vec3.atCenterOf(pos).subtract(p.getEyePosition());
		double d = to.length();
		return d >= min && to.scale(1 / d).dot(p.getLookAngle()) < 0.42;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.is(Level2PlaceBlocks.CISTERN_BRICK)) {
			// the pool's bed: ~140 of them sampled ~0.02 a tick each, so one splash every half a minute or so
			if (pos.getY() != Level2LandmarkBlocks.CISTERN_BED || random.nextInt(2000) != 0) return;
			BlockPos top = pos.atY(Level2LandmarkBlocks.CISTERN_WATER);
			if (!level.getFluidState(top).isSource() || !level.getBlockState(top.above()).isAir() || !behind(level, top, 7, 28)) return;
			double x = top.getX() + 0.5, y = top.getY() + 1.0, z = top.getZ() + 0.5;
			level.playLocalSound(x, y, z, SoundEvents.GENERIC_SPLASH, SoundSource.AMBIENT, 0.55F, 0.55F + random.nextFloat() * 0.15F, false);
			for (int i = 0; i < 10; i++)
				level.addParticle(ParticleTypes.SPLASH, x + random.nextGaussian() * 0.4, y, z + random.nextGaussian() * 0.4, 0, 0.1, 0);
			level.addParticle(ParticleTypes.BUBBLE_POP, x, y - 0.1, z, 0, 0, 0);
		} else if (state.is(Level2PlaceBlocks.RUBBLE)) {
			// rubble roofing the way through: dust sifting down, and once in a while the sound of it settling
			if (random.nextInt(260) != 0 || !level.getBlockState(pos.below()).isAir()) return;
			for (int i = 0; i < 3 + random.nextInt(4); i++)
				level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, state), pos.getX() + random.nextDouble(), pos.getY() - 0.05,
						pos.getZ() + random.nextDouble(), 0, 0, 0);
			if (random.nextInt(5) == 0 && behind(level, pos, 3, 20))
				level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.GRAVEL_BREAK, SoundSource.AMBIENT,
						0.18F, 0.55F + random.nextFloat() * 0.2F, false);
		}
	}
}
