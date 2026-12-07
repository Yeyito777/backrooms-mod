package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** WidgetSkin: bordered edit boxes as a faint well with an underline. */
@Mixin(EditBox.class)
public abstract class SkinEditBoxMixin {
	@WrapWithCondition(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private boolean backrooms$frame(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		if (!WidgetSkin.on()) return true;
		EditBox self = (EditBox) (Object) this;
		WidgetSkin.field(g, x, y, w, h, self.isActive(), self.isFocused());
		return false;
	}
}
