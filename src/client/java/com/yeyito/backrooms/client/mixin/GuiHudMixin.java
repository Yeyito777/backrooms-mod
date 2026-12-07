package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The HUD stays hidden behind the paper doll (the mockups show only the world). */
@Mixin(Gui.class)
public abstract class GuiHudMixin {
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Hud;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void backrooms$hideHud(Hud hud, GuiGraphicsExtractor g, DeltaTracker delta, Operation<Void> original) {
		if (((Gui) (Object) this).screen() instanceof PaperDollScreen) return;
		original.call(hud, g, delta);
	}
}
