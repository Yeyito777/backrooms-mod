package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Death screen: the camera does not move when you die (no roll, no zoom); only the view goes dark. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@WrapOperation(method = {"extractRenderState", "modifyFovBasedOnDeathOrFluid"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isDeadOrDying()Z"), require = 2)
	private boolean backrooms$stillCamera(LivingEntity entity, Operation<Boolean> original) {
		return false;
	}
}
