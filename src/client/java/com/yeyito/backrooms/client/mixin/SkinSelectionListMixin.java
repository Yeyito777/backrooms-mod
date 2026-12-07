package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: lists without vanilla's list background and separators; the selected row as a faint lit box. */
@Mixin(AbstractSelectionList.class)
public abstract class SkinSelectionListMixin {
	@Inject(method = "extractListBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$background(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (WidgetSkin.on()) ci.cancel();
	}

	@Inject(method = "extractListSeparators", at = @At("HEAD"), cancellable = true)
	private void backrooms$separators(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (WidgetSkin.on()) ci.cancel();
	}

	@WrapWithCondition(method = "extractSelection", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private boolean backrooms$outline(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int col) {
		if (!WidgetSkin.on()) return true;
		WidgetSkin.selection(g, x0, y0, x1, y1, col == -1);
		return false;
	}

	@WrapWithCondition(method = "extractSelection", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private boolean backrooms$inside(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int col) {
		return !WidgetSkin.on();
	}
}
