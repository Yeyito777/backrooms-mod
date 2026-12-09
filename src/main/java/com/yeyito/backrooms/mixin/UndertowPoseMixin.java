package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.entity.Undertow;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player the Undertow holds under lies flat (the swimming pose), on both sides, so their eyes are under the water. */
@Mixin(Player.class)
public abstract class UndertowPoseMixin {
	@Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
	private void backrooms$heldUnder(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (Undertow.heldUnder(self)) {
			self.setPose(Pose.SWIMMING);
			ci.cancel();
		}
	}
}
