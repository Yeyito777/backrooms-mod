package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: scrollbars as a 1 px track with a 2 px thumb. */
@Mixin(AbstractScrollArea.class)
public abstract class SkinScrollAreaMixin {
	@Shadow private boolean scrolling;

	@Shadow protected abstract boolean scrollable();

	@Shadow public abstract int scrollbarWidth();

	@Shadow protected abstract int scrollerHeight();

	@Shadow protected abstract int scrollBarX();

	@Shadow public abstract int scrollBarY();

	@Shadow protected abstract boolean isOverScrollbar(double x, double y);

	@Inject(method = "extractScrollbar", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
		if (!WidgetSkin.on()) return;
		ci.cancel();
		if (!scrollable()) return;
		AbstractScrollArea self = (AbstractScrollArea) (Object) this;
		WidgetSkin.scrollbar(g, scrollBarX(), self.getY(), scrollbarWidth(), self.getHeight(), scrollBarY(), scrollerHeight(),
				scrolling || isOverScrollbar(mouseX, mouseY));
	}
}
