package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.moodle.MoodleRender;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Status effects E1: the moodle row in the bottom-left replaces vanilla's effect boxes in the top-right. */
@Mixin(Hud.class)
public abstract class MoodleHudMixin {
	@Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
	private void backrooms$moodles(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		MoodleRender.hud(g);
		ci.cancel();
	}
}
