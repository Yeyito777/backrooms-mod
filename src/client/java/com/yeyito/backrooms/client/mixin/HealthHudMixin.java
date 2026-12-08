package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.hud.HealthFx;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The body's view effects: blood loss and a bleeding head under the HUD, the lids over it. */
@Mixin(Hud.class)
public abstract class HealthHudMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void backrooms$under(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		HealthFx.under(g);
	}

	/** Eyes shut (passed out): no crosshair (its blend shows through the dark). */
	@Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
	private void backrooms$crosshair(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		if (HealthFx.eyesShut()) ci.cancel();
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void backrooms$over(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		HealthFx.over(g);
	}
}
