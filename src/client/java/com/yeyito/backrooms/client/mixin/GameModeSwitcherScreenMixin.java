package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.inventory.CreativeStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * F3+F4 in the inventory panel style: the four modes as dark slots on one near-black gold-ringed panel, the picked
 * one in the hotbar's gold selection, its name above. Vanilla's "F4 Next" line is dropped. Input is vanilla's.
 */
@Mixin(GameModeSwitcherScreen.class)
public abstract class GameModeSwitcherScreenMixin extends Screen {
	protected GameModeSwitcherScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$panel(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		g.fill(0, 0, width, height, 0x50000000);
		int slotsW = 4 * 31 - 5;
		CreativeStyle.panel(g, width / 2 - slotsW / 2 - 5, height / 2 - 31 - 5, slotsW + 10, 36);
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
	private void backrooms$name(GuiGraphicsExtractor g, Font font, Component name, int x, int y, int color) {
		g.centeredText(font, name, x, height / 2 - 31 - 18, 0xFFECE8D6);
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
	private void backrooms$noHint(GuiGraphicsExtractor g, Font font, Component hint, int x, int y, int color) {
	}
}
