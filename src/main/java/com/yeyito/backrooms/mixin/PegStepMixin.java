package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.health.PegLeg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Footsteps on a peg leg: every other step (the peg's) is a hollow wooden knock instead of the floor's step. */
@Mixin(Player.class)
public abstract class PegStepMixin {
	@Unique
	private int backrooms$steps;

	@Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
	private void backrooms$pegStep(BlockPos pos, BlockState state, CallbackInfo ci) {
		if (PegLeg.step((Player) (Object) this, ++backrooms$steps)) ci.cancel();
	}
}
