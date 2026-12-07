package com.yeyito.backrooms.client.mixin;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.yeyito.backrooms.client.inventory.CreativeStyle;
import com.yeyito.backrooms.inventory.PlayerStorage;
import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Creative inventory in the mod's panel style (CreativeStyle): the background, tabs, slots, scrollbar and search
 * field are repainted; layout, hit boxes and behaviour stay vanilla's. Its survival-inventory tab mirrors the
 * player's menu slots; the Backrooms extras stay off screen there.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
	@Shadow private static CreativeModeTab selectedTab;
	@Shadow private float scrollOffs;
	@Shadow private boolean scrolling;
	@Shadow private EditBox searchBox;
	@Shadow private @Nullable Slot destroyItemSlot;

	@Shadow protected abstract boolean insideScrollbar(double xm, double ym);
	@Shadow private int getTabX(CreativeModeTab tab) { throw new AssertionError(); }
	@Shadow private boolean canScroll() { throw new AssertionError(); }

	private CreativeModeInventoryScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@ModifyArgs(method = "selectTab", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V"))
	private void backrooms$hideExtras(Args args) {
		int index = args.get(1);
		if (index >= PlayerStorage.MENU_EXTRA_START) {
			args.set(2, -2000);
			args.set(3, -2000);
		}
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$searchText(CallbackInfo ci) {
		searchBox.setTextColor(CreativeStyle.textColor());
	}

	/** No tab title over the grid (the tab's tooltip names it). */
	@Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
	private void backrooms$noTitle(GuiGraphicsExtractor g, int xm, int ym, CallbackInfo ci) {
		ci.cancel();
	}

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$background(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		extractBlurredBackground(g);
		CreativeStyle.backdrop(g, width, height);
		int top = topPos, bottom = topPos + imageHeight;
		FabricCreativeModeInventoryScreen fab = (FabricCreativeModeInventoryScreen) this;
		boolean selectedShown = false;
		for (CreativeModeTab tab : CreativeModeTabs.tabs()) {
			if (fab.getPage(tab) != fab.getCurrentPage()) continue;
			int x = leftPos + getTabX(tab);
			boolean isTop = tab.row() == CreativeModeTab.Row.TOP, sel = tab == selectedTab;
			int y0 = isTop ? top - 32 : bottom;
			boolean hovered = mouseX >= x && mouseX <= x + 26 && mouseY >= y0 && mouseY <= y0 + 32;
			if (!sel && hovered) g.requestCursor(CursorTypes.POINTING_HAND);
			if (sel) selectedShown = true;
			CreativeStyle.tab(g, tab.getIconItem(), x, top, bottom, isTop, sel, hovered);
		}
		CreativeStyle.panel(g, leftPos, top, imageWidth, imageHeight);
		if (selectedShown) {
			CreativeStyle.openTab(g, leftPos + getTabX(selectedTab), leftPos, imageWidth, top, bottom,
					selectedTab.row() == CreativeModeTab.Row.TOP);
		}

		boolean inventory = selectedTab.getType() == CreativeModeTab.Type.INVENTORY;
		if (inventory) CreativeStyle.well(g, leftPos + 73, top + 6, leftPos + 105, top + 49);
		for (Slot s : menu.slots) {
			if (s.x < -1000 || !s.isActive()) continue;
			if (s == destroyItemSlot) CreativeStyle.trash(g, leftPos + s.x, top + s.y);
			else CreativeStyle.slot(g, leftPos + s.x, top + s.y);
		}

		if (insideScrollbar(mouseX, mouseY)) {
			g.requestCursor(canScroll() ? (scrolling ? CursorTypes.RESIZE_NS : CursorTypes.POINTING_HAND) : CursorTypes.NOT_ALLOWED);
		}
		if (selectedTab.getType() == CreativeModeTab.Type.SEARCH) {
			CreativeStyle.searchFrame(g, searchBox.getX(), searchBox.getY(), searchBox.getWidth(), searchBox.getHeight());
		}
		searchBox.extractRenderState(g, mouseX, mouseY, a);
		if (selectedTab.canScroll()) {
			int xs = leftPos + 175, ys = top + 18;
			int thumb = ys + (int) ((112 - 17) * scrollOffs);
			boolean hot = scrolling || insideScrollbar(mouseX, mouseY) && mouseY >= thumb && mouseY < thumb + 15;
			CreativeStyle.scrollbar(g, xs, ys, 112, thumb, canScroll(), hot);
		}
		if (inventory) {
			InventoryScreen.extractEntityInInventoryFollowsMouse(g, leftPos + 73, top + 6, leftPos + 105, top + 49, 20, 0.0625F,
					mouseX, mouseY, minecraft.player);
		}
	}
}
