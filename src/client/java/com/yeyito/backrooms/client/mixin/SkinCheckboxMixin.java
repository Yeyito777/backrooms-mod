package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: checkboxes as a thin ring, filled while checked. */
@Mixin(Checkbox.class)
public abstract class SkinCheckboxMixin {
	@Shadow private boolean selected;
	@Shadow @Final private MultiLineTextWidget textWidget;

	@Inject(method = "extractContents", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!WidgetSkin.on()) return;
		ci.cancel();
		Checkbox self = (Checkbox) (Object) this;
		Font font = Minecraft.getInstance().font;
		int box = Checkbox.getBoxSize(font);
		boolean lit = self.isHoveredOrFocused();
		WidgetSkin.checkbox(graphics, self.getX(), self.getY(), box, selected, lit);
		textWidget.setPosition(self.getX() + box + 4, self.getY() + box / 2 - textWidget.getHeight() / 2);
		textWidget.visitLines(graphics.textRendererForWidget(self, GuiGraphicsExtractor.HoveredTextEffects.notClickable(self.isHovered())));
	}
}
