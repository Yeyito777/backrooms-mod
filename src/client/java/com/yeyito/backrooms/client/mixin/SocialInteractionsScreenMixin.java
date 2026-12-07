package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.yeyito.backrooms.client.inventory.CreativeStyle;
import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Social interactions (with WidgetSkin): the player list sits in the dark panel instead of vanilla's window. */
@Mixin(SocialInteractionsScreen.class)
public abstract class SocialInteractionsScreenMixin {
	@WrapWithCondition(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private boolean backrooms$window(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		if (!WidgetSkin.on() || !sprite.getPath().equals("social_interactions/background")) return true;
		CreativeStyle.panel(g, x, y, w, h);
		return false;
	}
}
