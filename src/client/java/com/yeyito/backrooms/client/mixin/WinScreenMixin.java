package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The credits roll (and the End poem) in the title screen's look: plain black, no logo, no vignette, no dirt; the
 * names roll up in the menu's colours (headings lit, roles grey, names a step brighter) and the ==== rules are gone.
 */
@Mixin(WinScreen.class)
public abstract class WinScreenMixin extends Screen {
	protected WinScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$black(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		g.fill(0, 0, width, height, 0xFF000000);
		ci.cancel();
	}

	@Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
	private void backrooms$noVignette(GuiGraphicsExtractor g, CallbackInfo ci) {
		ci.cancel();
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V"))
	private void backrooms$noLogo(LogoRenderer logo, GuiGraphicsExtractor g, int width, float alpha, int y) {
	}

	/** Without the logo the text starts right below the screen instead of a logo's height further down. */
	@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 50))
	private int backrooms$start(int fifty) {
		return -90;
	}

	@ModifyVariable(method = "addCreditsLine", at = @At("HEAD"), argsOnly = true)
	private Component backrooms$colours(Component line) {
		String s = line.getString();
		if (!s.isEmpty() && s.chars().allMatch(ch -> ch == '=')) return Component.empty();
		TextColor c = line.getStyle().getColor();
		int rgb;
		if (c != null && c.equals(TextColor.fromLegacyFormat(ChatFormatting.YELLOW))) rgb = MenuStyle.LIT;
		else if (c != null && c.equals(TextColor.fromLegacyFormat(ChatFormatting.GRAY))) rgb = MenuStyle.GRAY;
		else rgb = MenuStyle.MID;
		return line.copy().withStyle(st -> st.withColor(TextColor.fromRgb(rgb & 0xFFFFFF)));
	}
}
