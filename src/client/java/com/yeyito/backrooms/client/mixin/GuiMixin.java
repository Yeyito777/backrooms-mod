package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.CalibrationScreen;
import com.yeyito.backrooms.client.BackroomsConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps vanilla screens for the Backrooms ones: title screen, and the survival inventory (creative keeps its own). */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen backrooms$paperDoll(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		if ((screen == null && mc.level == null) || (screen != null && screen.getClass() == TitleScreen.class)) {
			if (!BackroomsConfig.calibrated() && !FabricLoader.getInstance().isModLoaded("backrooms-gametest")) return CalibrationScreen.firstLaunch();
			return new BackroomsTitleScreen();
		}
		if (screen != null && screen.getClass() == InventoryScreen.class && mc.player != null && !mc.player.hasInfiniteMaterials()) {
			return new PaperDollScreen(mc.player);
		}
		return screen;
	}
}
