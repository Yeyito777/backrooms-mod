package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.yeyito.backrooms.client.inventory.CreativeStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fabric's creative tab-page arrows in the panel style. Fabric blits its sheet with u = (hovered ? 20 : 0) + (next ?
 * 10 : 0) and v = active ? 0 : 12; those pick our chevron's direction and colour instead.
 */
@Mixin(targets = "net.fabricmc.fabric.impl.client.creativetab.FabricCreativeGuiComponents$CreativeModeTabButton")
public abstract class FabricCreativePageButtonMixin {
	@WrapOperation(method = "extractContents", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void backrooms$arrow(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier tex, int x, int y, float u, float v,
			int w, int h, int tw, int th, Operation<Void> original) {
		int ui = (int) u;
		CreativeStyle.pageArrow(g, x, y, ui % 20 == 10, v == 0, ui >= 20);
	}
}
