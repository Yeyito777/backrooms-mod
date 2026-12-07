package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import com.yeyito.backrooms.client.level.WakingScreen;
import com.yeyito.backrooms.client.menu.BackroomsDeathScreen;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.CalibrationScreen;
import com.yeyito.backrooms.client.BackroomsConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps vanilla screens for the Backrooms ones: title screen, pause menu, death screen, level loading on a dimension change, storage containers, and the survival inventory (creative keeps its own). */
@Mixin(Gui.class)
public abstract class GuiMixin {
	/** Storage screens and the workbench, whose menus StorageLayout lays out (Containers K1, Crafting C1 v2). */
	private static final java.util.Set<Class<?>> STORAGE = java.util.Set.of(ContainerScreen.class, ShulkerBoxScreen.class, DispenserScreen.class, HopperScreen.class, CraftingScreen.class);

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen backrooms$paperDoll(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		if ((screen == null && mc.level == null) || (screen != null && screen.getClass() == TitleScreen.class)) {
			if (!BackroomsConfig.calibrated() && !FabricLoader.getInstance().isModLoaded("backrooms-gametest")) return CalibrationScreen.firstLaunch();
			return new BackroomsTitleScreen();
		}
		if (screen != null && screen.getClass() == PauseScreen.class && ((PauseScreen) screen).showsPauseMenu()) {
			return new BackroomsPauseScreen();
		}
		if (screen != null && screen.getClass() == LevelLoadingScreen.class && WakingScreen.consumePending()) {
			LevelLoadingScreenAccessor loading = (LevelLoadingScreenAccessor) screen;
			return new WakingScreen(loading.backrooms$tracker(), loading.backrooms$reason());
		}
		if (screen != null && screen.getClass() == DeathScreen.class) {
			DeathScreenAccessor death = (DeathScreenAccessor) screen;
			return new BackroomsDeathScreen(death.backrooms$cause(), death.backrooms$player());
		}
		if (screen instanceof AbstractContainerScreen<?> storage && STORAGE.contains(screen.getClass()) && mc.player != null) {
			return new PaperDollScreen(storage.getMenu(), mc.player, storage.getTitle());
		}
		if (screen != null && screen.getClass() == InventoryScreen.class && mc.player != null && !mc.player.hasInfiniteMaterials()) {
			return new PaperDollScreen(mc.player);
		}
		return screen;
	}
}
