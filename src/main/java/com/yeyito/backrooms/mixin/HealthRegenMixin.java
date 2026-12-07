package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.Health;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hearts are blood: vanilla's food regeneration is off, and any other healing (potions, regeneration) adds blood. */
public final class HealthRegenMixin {
	private HealthRegenMixin() {}

	@Mixin(FoodData.class)
	public abstract static class Food {
		@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isHurt()Z"))
		private boolean backrooms$noRegen(ServerPlayer p, Operation<Boolean> op) {
			return !Health.active(p) && op.call(p);
		}
	}

	@Mixin(LivingEntity.class)
	public abstract static class Heal {
		@Inject(method = "heal", at = @At("HEAD"), cancellable = true)
		private void backrooms$blood(float amount, CallbackInfo ci) {
			if ((Object) this instanceof ServerPlayer p && Health.active(p)) {
				Body b = Health.body(p);
				b.blood = Math.min(Body.BLOOD_FULL, b.blood + amount * 0.0625f);
				Health.markDirty(p);
				ci.cancel();
			}
		}
	}
}
