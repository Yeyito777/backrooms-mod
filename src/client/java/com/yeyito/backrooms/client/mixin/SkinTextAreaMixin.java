package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: multi-line text areas as a dark well with a thin ring. */
@Mixin(AbstractTextAreaWidget.class)
public abstract class SkinTextAreaMixin {
	@Inject(method = "extractBorder", at = @At("HEAD"), cancellable = true)
	private void backrooms$border(GuiGraphicsExtractor g, int x, int y, int w, int h, CallbackInfo ci) {
		if (!WidgetSkin.on()) return;
		ci.cancel();
		WidgetSkin.area(g, x, y, w, h, ((AbstractTextAreaWidget) (Object) this).isFocused());
	}
}
