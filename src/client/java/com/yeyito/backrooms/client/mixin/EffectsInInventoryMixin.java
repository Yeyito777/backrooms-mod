package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.moodle.MoodleRender;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inventory screens that list effects beside the panel (creative) show the moodle row with hover text instead. */
@Mixin(EffectsInInventory.class)
public abstract class EffectsInInventoryMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$moodles(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
		MoodleRender.inventory(g, mouseX, mouseY);
		ci.cancel();
	}

	/** The corner row always fits, so the HUD never draws a second copy under the screen. */
	@Inject(method = "canSeeEffects", at = @At("HEAD"), cancellable = true)
	private void backrooms$alwaysFits(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}
}
