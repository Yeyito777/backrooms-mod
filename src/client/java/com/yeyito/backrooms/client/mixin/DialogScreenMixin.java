package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.DialogStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws vanilla's system dialogs in the mod's style instead of their own (DialogStyle; input goes through Fabric's screen events). */
@Mixin(Screen.class)
public abstract class DialogScreenMixin implements DialogStyle.Host {
	@Unique private DialogStyle.@Nullable View backrooms$dialogView;

	@Override
	public DialogStyle.@Nullable View backrooms$view() {
		return backrooms$dialogView;
	}

	@Override
	public void backrooms$setView(DialogStyle.View view) {
		backrooms$dialogView = view;
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"), cancellable = true)
	private void backrooms$dialog(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (DialogStyle.render((Screen) (Object) this, g, mouseX, mouseY)) ci.cancel();
	}
}
