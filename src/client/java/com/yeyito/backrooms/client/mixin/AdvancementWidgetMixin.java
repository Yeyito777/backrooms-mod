package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.yeyito.backrooms.client.text.AdvancementStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Advancement frames, hover bars and links in the panel style (AdvancementStyle). */
@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetMixin {
	@org.spongepowered.asm.mixin.Unique
	private static boolean backrooms$draw(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h) {
		String path = sprite.getPath();
		if (!path.startsWith("advancements/")) return true;
		String name = path.substring("advancements/".length());
		boolean obtained = name.endsWith("_obtained") && !name.endsWith("_unobtained");
		if (name.startsWith("box_")) {
			AdvancementStyle.bar(g, x, y, w, h, obtained);
		} else if (name.startsWith("title_box")) {
			AdvancementStyle.box(g, x, y, w, h);
		} else if (name.contains("_frame_")) {
			int kind = name.startsWith("goal") ? 1 : name.startsWith("challenge") ? 2 : 0;
			AdvancementStyle.frame(g, x, y, kind, obtained);
		} else {
			return true;
		}
		return false;
	}

	@WrapWithCondition(method = {"extractRenderState", "extractHover"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private boolean backrooms$sprite(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		return backrooms$draw(g, sprite, x, y, w, h);
	}

	@WrapWithCondition(method = "extractHover", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V"))
	private boolean backrooms$part(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int sw, int sh, int u, int v, int x, int y, int w, int h) {
		return backrooms$draw(g, sprite, x, y, w, h);
	}

	@ModifyArg(method = "extractConnectivity", index = 3, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;horizontalLine(IIII)V"))
	private int backrooms$hLine(int col) {
		return col == -1 ? AdvancementStyle.line() : col;
	}

	@ModifyArg(method = "extractConnectivity", index = 3, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;verticalLine(IIII)V"))
	private int backrooms$vLine(int col) {
		return col == -1 ? AdvancementStyle.line() : col;
	}
}
