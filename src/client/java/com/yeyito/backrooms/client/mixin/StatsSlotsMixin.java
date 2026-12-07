package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.yeyito.backrooms.client.text.AdvancementStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Statistics' item slots and sort headers as dark panel slots. */
@Mixin(targets = {"net.minecraft.client.gui.screens.achievement.StatsScreen$ItemStatisticsList$ItemRow$ItemRowWidget",
		"net.minecraft.client.gui.screens.achievement.StatsScreen$ItemStatisticsList$HeaderEntry$StatSortButton"})
public abstract class StatsSlotsMixin {
	@WrapWithCondition(method = {"extractWidgetRenderState", "extractContents"}, require = 1, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private boolean backrooms$slot(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		String path = sprite.getPath();
		if (path.equals("container/slot") || path.startsWith("statistics/header")) {
			AdvancementStyle.slot(g, x, y, path.contains("highlighted"));
			return false;
		}
		return true;
	}
}
