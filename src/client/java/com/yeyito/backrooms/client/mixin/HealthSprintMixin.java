package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.Health;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No sprinting on a bad leg or while fading (HEALTH.md "What injuries do"). Hearts drain as blood is lost, so a
 * falling health value is not a hit: no hurt flash or camera kick for it (real hits still send a damage event).
 */
@Mixin(LocalPlayer.class)
public abstract class HealthSprintMixin {
	@Inject(method = "hurtTo", at = @At("HEAD"), cancellable = true)
	private void backrooms$noFlash(float health, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (Health.active(self)) {
			self.setHealth(health);
			ci.cancel();
		}
	}

	@Inject(method = "isSprintingPossible", at = @At("HEAD"), cancellable = true)
	private void backrooms$legs(boolean shallowWater, CallbackInfoReturnable<Boolean> cir) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		Body b = self.getAttached(Health.BODY);
		if (b != null && Health.active(self) && (!Health.canSprint(self, b) || !com.yeyito.backrooms.health.Afflictions.canSprint(self))) cir.setReturnValue(false);
	}
}
