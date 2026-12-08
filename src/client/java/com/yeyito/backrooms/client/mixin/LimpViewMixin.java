package com.yeyito.backrooms.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yeyito.backrooms.client.render.Limp;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First-person limp: the view dips on the bad leg's step. Rides on the hurt tilt, which runs whether or not view bobbing is on. */
@Mixin(GameRenderer.class)
public abstract class LimpViewMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"))
	private void backrooms$limp(CameraRenderState camera, PoseStack pose, CallbackInfo ci) {
		if (camera.entityRenderState.isPlayer)
			Limp.view(camera.entityRenderState.backwardsInterpolatedWalkDistance, camera.entityRenderState.bob, pose);
	}
}
