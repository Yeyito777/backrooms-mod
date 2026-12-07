package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.toasts.ToastManager;
import com.yeyito.backrooms.client.menu.BackroomsDeathScreen;
import com.yeyito.backrooms.client.level.WakingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The HUD stays hidden behind the paper doll (the mockups show only the world); toasts wait out the death screen's blackout and the waking. */
@Mixin(Gui.class)
public abstract class GuiHudMixin {
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Hud;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void backrooms$hideHud(Hud hud, GuiGraphicsExtractor g, DeltaTracker delta, Operation<Void> original) {
		if (((Gui) (Object) this).screen() instanceof PaperDollScreen) return;
		original.call(hud, g, delta);
	}

	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/toasts/ToastManager;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void backrooms$hideToasts(ToastManager toasts, GuiGraphicsExtractor g, Operation<Void> original) {
		var screen = ((Gui) (Object) this).screen();
		if (screen instanceof BackroomsDeathScreen || screen instanceof WakingScreen) return;
		original.call(toasts, g);
	}
}
