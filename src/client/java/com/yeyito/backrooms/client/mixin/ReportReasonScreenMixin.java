package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuStyle;
import net.minecraft.client.gui.screens.reporting.ReportReasonSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Report reasons: the description box as a faint well with a dim ring instead of black with a white outline. */
@Mixin(ReportReasonSelectionScreen.class)
public abstract class ReportReasonScreenMixin {
	@ModifyArg(method = "extractRenderState", index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;outline(IIIII)V"))
	private int backrooms$ring(int color) {
		return MenuStyle.DIM;
	}

	@ModifyArg(method = "extractRenderState", index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private int backrooms$well(int color) {
		return 0x70000000;
	}
}
