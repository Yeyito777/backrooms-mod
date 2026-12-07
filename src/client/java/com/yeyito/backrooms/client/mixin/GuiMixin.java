package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every vanilla survival inventory opens as the paper doll instead. Creative keeps its own screen. */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen backrooms$paperDoll(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		if (screen != null && screen.getClass() == InventoryScreen.class && mc.player != null && !mc.player.hasInfiniteMaterials()) {
			return new PaperDollScreen(mc.player);
		}
		return screen;
	}
}
