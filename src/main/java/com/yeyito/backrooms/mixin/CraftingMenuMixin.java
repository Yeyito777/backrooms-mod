package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.inventory.StorageLayout;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Crafting C1 v2: the workbench's 3x3 grid sits on the right of the Inventory tab's free space with no result slot;
 * the Craft button (menu button 0) takes one result into your inventory, dropping it if there is no room. Any block in
 * {@code #backrooms:workbenches} keeps the menu open (vanilla only accepts the crafting table).
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
	@Shadow @Final private ContainerLevelAccess access;

	@Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
	private void backrooms$anyWorkbench(Player player, CallbackInfoReturnable<Boolean> cir) {
		if (access instanceof com.yeyito.backrooms.curio.CraftingPack.Access) return;   // the Crafting Backpack's own rule (CraftingPackMixin)
		cir.setReturnValue(access.evaluate((level, pos) -> level.getBlockState(pos).is(com.yeyito.backrooms.block.level0.Level0Workshop.WORKBENCHES)
				&& player.isWithinBlockInteractionRange(pos, 4.0), true));
	}

	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
	private void backrooms$layout(int id, Inventory inv, ContainerLevelAccess access, CallbackInfo ci) {
		StorageLayout.applyWorkbench((AbstractContainerMenu) (Object) this, inv);
	}

	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void backrooms$quickMove(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
		if (index == 0) return;
		cir.setReturnValue(StorageLayout.quickMove((AbstractContainerMenu) (Object) this, player, index));
	}

	public boolean clickMenuButton(Player player, int buttonId) {
		if (buttonId != 0) return false;
		Slot result = ((AbstractContainerMenu) (Object) this).slots.get(0);
		if (!result.hasItem()) return false;
		ItemStack made = result.safeTake(result.getItem().getCount(), Integer.MAX_VALUE, player);
		if (made.isEmpty()) return false;
		player.getInventory().placeItemBackInInventory(made, net.minecraft.util.Prediction.SERVER_ONLY);
		return true;
	}
}
