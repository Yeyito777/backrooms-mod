package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.yeyito.backrooms.client.menu.WidgetSkin;
import com.yeyito.backrooms.client.text.AdvancementStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Social interactions' player rows as dark slots (vanilla fills them flat gray). */
@Mixin(PlayerEntry.class)
public abstract class SocialPlayerEntryMixin {
	@WrapWithCondition(method = "extractContent", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private boolean backrooms$row(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int col) {
		if (!WidgetSkin.on() || (col != PlayerEntry.BG_FILL && col != PlayerEntry.BG_FILL_REMOVED)) return true;
		g.fill(x0, y0, x1, y1, col == PlayerEntry.BG_FILL ? 0xFF0E0E0F : 0xFF070707);
		AdvancementStyle.ring(g, x0, y0, x1 - x0, y1 - y0, AdvancementStyle.P.edge());
		return false;
	}
}
