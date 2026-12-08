package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.world.Levels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The bottom of Level 0's stairwell (design/LOOP.md): empty dark air over the last landing and in the well. Whoever
 * gets down to it goes one level deeper (and whoever jumps the rail falls into it before hitting the floor).
 */
public class StairwellDarkBlock extends Block {
	public StairwellDarkBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (entity instanceof ServerPlayer player) {
			double fell = player.fallDistance;
			player.resetFallDistance();
			if (Levels.descend(player)) level.playSound(null, pos, Level0Exits.NOCLIP, SoundSource.BLOCKS, 0.6F, 0.7F);
			else player.fallDistance = fell;
		}
	}
}
