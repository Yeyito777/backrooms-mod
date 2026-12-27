package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import com.yeyito.backrooms.client.menu.BackroomsDisconnectedScreen;
import com.yeyito.backrooms.client.menu.BlackScreen;
import com.yeyito.backrooms.client.level.WakingScreen;
import com.yeyito.backrooms.client.menu.BackroomsDeathScreen;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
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

/** Swaps vanilla screens for the Backrooms ones: title screen, pause menu, death screen, loading (black, then waking), disconnects, storage containers, and the survival inventory (creative keeps its own). */
@Mixin(Gui.class)
public abstract class GuiMixin {
	/** Storage screens and the workbench, whose menus StorageLayout lays out (Containers K1, Crafting C1 v2). */
	private static final java.util.Set<Class<?>> STORAGE = java.util.Set.of(ContainerScreen.class, ShulkerBoxScreen.class, DispenserScreen.class, HopperScreen.class, CraftingScreen.class);
	/** Workstations, whose menus StationLayout lays out: their controls fill the same free space. */
	private static final java.util.Set<Class<?>> STATIONS = java.util.Set.of(
			net.minecraft.client.gui.screens.inventory.FurnaceScreen.class, net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen.class,
			net.minecraft.client.gui.screens.inventory.SmokerScreen.class, net.minecraft.client.gui.screens.inventory.BrewingStandScreen.class,
			net.minecraft.client.gui.screens.inventory.EnchantmentScreen.class, net.minecraft.client.gui.screens.inventory.AnvilScreen.class,
			net.minecraft.client.gui.screens.inventory.GrindstoneScreen.class, net.minecraft.client.gui.screens.inventory.SmithingScreen.class,
			net.minecraft.client.gui.screens.inventory.StonecutterScreen.class, net.minecraft.client.gui.screens.inventory.LoomScreen.class,
			net.minecraft.client.gui.screens.inventory.CartographyTableScreen.class, net.minecraft.client.gui.screens.inventory.CrafterScreen.class,
			net.minecraft.client.gui.screens.inventory.BeaconScreen.class, net.minecraft.client.gui.screens.inventory.MerchantScreen.class,
			net.minecraft.client.gui.screens.inventory.HorseInventoryScreen.class, net.minecraft.client.gui.screens.inventory.NautilusInventoryScreen.class);

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen backrooms$paperDoll(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		if ((screen == null && mc.level == null) || (screen != null && screen.getClass() == TitleScreen.class)) {
			return new BackroomsTitleScreen();
		}
		// vanilla's world list, server list and Credits and Attribution (after leaving a server, Back to Server List, quick play)
		if (screen != null && screen.getClass() == net.minecraft.client.gui.screens.worldselection.SelectWorldScreen.class) {
			return BackroomsTitleScreen.openAt(0);
		}
		if (screen != null && screen.getClass() == net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen.class) {
			return BackroomsTitleScreen.openAt(1);
		}
		if (screen != null && screen.getClass() == net.minecraft.client.gui.screens.CreditsAndAttributionScreen.class) {
			return new com.yeyito.backrooms.client.menu.BackroomsCreditsScreen(((CreditsAndAttributionScreenAccessor) screen).backrooms$lastScreen());
		}
		if (screen != null && screen.getClass() == PauseScreen.class && ((PauseScreen) screen).showsPauseMenu()) {
			return new BackroomsPauseScreen();
		}
		Screen options = com.yeyito.backrooms.client.menu.OptionsScreens.replace(screen);
		if (options != null) return options;
		if (screen != null && (screen.getClass() == GenericMessageScreen.class || screen.getClass() == ProgressScreen.class)) {
			return new BlackScreen(screen.getTitle());
		}
		if (screen != null && screen.getClass() == LevelLoadingScreen.class) {
			// joining a world or server, or a dimension change (which also smears the last frame)
			LevelLoadingScreenAccessor loading = (LevelLoadingScreenAccessor) screen;
			return new WakingScreen(loading.backrooms$tracker(), loading.backrooms$reason(), WakingScreen.consumePending());
		}
		if (screen != null && screen.getClass() == DisconnectedScreen.class) {
			DisconnectedScreenAccessor d = (DisconnectedScreenAccessor) screen;
			return new BackroomsDisconnectedScreen(d.backrooms$parent(), screen.getTitle(), d.backrooms$details(), d.backrooms$buttonText());
		}
		// On a dead player's return, closing the loading screen asks Gui to construct
		// the death screen itself. There is no second death packet or cause to intercept.
		if (screen == null && mc.player != null && mc.player.isDeadOrDying() && mc.player.shouldShowDeathScreen()) {
			return new BackroomsDeathScreen(null, mc.player);
		}
		if (screen != null && screen.getClass() == DeathScreen.class) {
			DeathScreenAccessor death = (DeathScreenAccessor) screen;
			return new BackroomsDeathScreen(death.backrooms$cause(), death.backrooms$player());
		}
		if (screen instanceof AbstractContainerScreen<?> storage && (STORAGE.contains(screen.getClass()) || STATIONS.contains(screen.getClass())) && mc.player != null) {
			return new PaperDollScreen(storage.getMenu(), mc.player, storage.getTitle());
		}
		if (screen != null && screen.getClass() == InventoryScreen.class && mc.player != null && !mc.player.hasInfiniteMaterials()) {
			// a worn Crafting Backpack: the server opens your inventory as a workbench
			if (com.yeyito.backrooms.client.curio.ClientCurios.openCraftingPack(mc.player)) return mc.gui.screen();
			return new PaperDollScreen(mc.player);
		}
		return screen;
	}
}
