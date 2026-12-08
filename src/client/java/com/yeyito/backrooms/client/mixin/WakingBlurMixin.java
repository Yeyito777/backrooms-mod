package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.level.WakingScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The waking blur clears frame by frame, so it sets the blur radius itself instead of the menu-blur option. */
@Mixin(GameRenderer.class)
public abstract class WakingBlurMixin {
	@Shadow @Final private GameRenderState gameRenderState;

	@Inject(method = "extractOptions", at = @At("TAIL"))
	private void backrooms$wakingBlur(CallbackInfo ci) {
		int r = Math.max(WakingScreen.blurRadius(), com.yeyito.backrooms.client.hud.HealthFx.blurRadius());
		if (r <= 0) return;
		// one blur serves the frame: with a screen open it is also the screen's background blur, so never less than that
		var screen = net.minecraft.client.Minecraft.getInstance().gui.screen();
		int own = gameRenderState.optionsRenderState.menuBackgroundBlurriness;
		gameRenderState.optionsRenderState.menuBackgroundBlurriness = screen != null ? Math.max(own, r) : r;
	}
}
