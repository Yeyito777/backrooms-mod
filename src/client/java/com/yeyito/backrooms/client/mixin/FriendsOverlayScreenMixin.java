package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.yeyito.backrooms.client.inventory.CreativeStyle;
import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Friends overlay (with WidgetSkin): the screen it opened over stays drawn, dimmed instead of blurred, and the list
 * sits in the dark panel; tabs, buttons and the add-friend field take the skin.
 */
@Mixin(FriendsOverlayScreen.class)
public abstract class FriendsOverlayScreenMixin {
	@WrapWithCondition(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private boolean backrooms$panel(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		if (!WidgetSkin.on()) return true;
		Screen self = (Screen) (Object) this;
		g.fill(0, 0, self.width, self.height, 0xA0000000);
		CreativeStyle.panel(g, x - 2, y - 24, w + 4, h + 25);
		return false;
	}
}
