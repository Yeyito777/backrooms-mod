package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.text.Paper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.PageButton;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Book page arrows drawn in ink on the paper page. */
@Mixin(PageButton.class)
public abstract class PageButtonMixin {
	@Shadow @Final private boolean isForward;

	@Inject(method = "extractContents", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		PageButton self = (PageButton) (Object) this;
		Paper.arrow(g, self.getX(), self.getY(), isForward, self.isHoveredOrFocused());
	}
}
