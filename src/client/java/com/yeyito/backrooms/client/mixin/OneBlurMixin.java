package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A frame blurs once. The body's view (HealthFx) blurs under the HUD; a screen opened on top asks again for its
 * background. The second ask is dropped instead of crashing, so the health blur stays while a screen is open.
 */
@Mixin(GuiRenderState.class)
public abstract class OneBlurMixin {
	@Shadow private int firstStratumAfterBlur;

	@Inject(method = "blurBeforeThisStratum", at = @At("HEAD"), cancellable = true)
	private void backrooms$once(CallbackInfo ci) {
		if (firstStratumAfterBlur != Integer.MAX_VALUE) ci.cancel();
	}
}
