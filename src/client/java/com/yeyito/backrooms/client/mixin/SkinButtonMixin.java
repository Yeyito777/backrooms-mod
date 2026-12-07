package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: plain buttons (and cycle buttons) as text items on skinned screens. */
@Mixin(AbstractButton.class)
public abstract class SkinButtonMixin extends AbstractWidget.WithInactiveMessage {
	private SkinButtonMixin(int x, int y, int w, int h, Component message) {
		super(x, y, w, h, message);
	}

	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
	private void backrooms$graphics(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		WidgetSkin.graphics = graphics;
	}

	@Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
	private void backrooms$sprite(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (WidgetSkin.on()) ci.cancel();
	}

	@Inject(method = "extractDefaultLabel", at = @At("HEAD"), cancellable = true)
	private void backrooms$label(ActiveTextCollector output, CallbackInfo ci) {
		if (!WidgetSkin.on() || WidgetSkin.graphics == null) return;
		ci.cancel();
		WidgetSkin.button(WidgetSkin.graphics, Minecraft.getInstance().font, getX(), getY(), getWidth(), getHeight(), getMessage(), active, isHoveredOrFocused());
	}
}
