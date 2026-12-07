package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.inventory.CreativeStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The F3+F4 switcher's slots: a dark inventory slot, and the hotbar's gold selection ring with corner studs. */
@Mixin(GameModeSwitcherScreen.GameModeSlot.class)
public abstract class GameModeSlotMixin {
	@Redirect(method = "extractSlot", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void backrooms$slot(GuiGraphicsExtractor g, com.mojang.renderpearl.api.pipeline.RenderPipeline p, Identifier sprite, int x, int y, int w, int h) {
		CreativeStyle.slot(g, x + 5, y + 5);
	}

	@Redirect(method = "extractSelection", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void backrooms$selection(GuiGraphicsExtractor g, com.mojang.renderpearl.api.pipeline.RenderPipeline p, Identifier sprite, int x, int y, int w, int h) {
		// the 26 px slot area: a 22 px gold ring around the 16 px item (5 px in), black outside it
		int sx = x + 2, sy = y + 2, s = 22;
		ring(g, sx - 1, sy - 1, s + 2, s + 2, 0xFF000000);
		ring(g, sx, sy, s, s, 0xFFC8AA6E);
		int stud = 0xFFDECBA5;
		g.fill(sx, sy, sx + 1, sy + 1, stud);
		g.fill(sx + s - 1, sy, sx + s, sy + 1, stud);
		g.fill(sx, sy + s - 1, sx + 1, sy + s, stud);
		g.fill(sx + s - 1, sy + s - 1, sx + s, sy + s, stud);
	}

	private static void ring(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
		g.fill(x, y, x + w, y + 1, c);
		g.fill(x, y + h - 1, x + w, y + h, c);
		g.fill(x, y + 1, x + 1, y + h - 1, c);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
	}
}
