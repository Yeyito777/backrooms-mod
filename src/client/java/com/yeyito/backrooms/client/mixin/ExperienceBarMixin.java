package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.hud.DarkHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** There is no XP in the Backrooms: the XP bar's place shows sanity. */
@Mixin(ExperienceBar.class)
public abstract class ExperienceBarMixin {
	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$sanity(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) DarkHud.sanityBar(g, mc.player, g.guiWidth() / 2 - 91, g.guiHeight() - 29);
		ci.cancel();
	}
}
