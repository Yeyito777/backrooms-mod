package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: skinned screens get the dim (in a world) or the title room (outside one), no blur, no dirt. */
@Mixin(Screen.class)
public abstract class SkinScreenMixin {
	@Shadow public int width;
	@Shadow public int height;

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$background(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!WidgetSkin.on((Screen) (Object) this)) return;
		ci.cancel();
		WidgetSkin.backdrop((Screen) (Object) this, g, width, height);
		Minecraft.getInstance().gui.hud.extractDeferredSubtitles();
	}

	@Inject(method = "extractBlurredBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$blur(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (WidgetSkin.on((Screen) (Object) this)) ci.cancel();
	}

	@Inject(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V", at = @At("HEAD"), cancellable = true)
	private void backrooms$menuBackground(GuiGraphicsExtractor g, int x, int y, int w, int h, CallbackInfo ci) {
		if (WidgetSkin.on((Screen) (Object) this)) ci.cancel();
	}
}
