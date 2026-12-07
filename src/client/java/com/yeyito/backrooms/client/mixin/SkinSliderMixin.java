package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: sliders as a label over a thin track and knob (like the option rows). */
@Mixin(AbstractSliderButton.class)
public abstract class SkinSliderMixin {
	@Shadow protected double value;

	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!WidgetSkin.on()) return;
		ci.cancel();
		AbstractSliderButton self = (AbstractSliderButton) (Object) this;
		WidgetSkin.slider(g, Minecraft.getInstance().font, self.getX(), self.getY(), self.getWidth(), self.getHeight(), self.getMessage(), value,
				self.active, self.isHoveredOrFocused());
	}
}
