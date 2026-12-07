package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.inventory.PlayerStorage;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Creative's survival-inventory tab mirrors the player's menu slots; keep the Backrooms extras off screen there. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
	@ModifyArgs(method = "selectTab", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V"))
	private void backrooms$hideExtras(Args args) {
		int index = args.get(1);
		if (index >= PlayerStorage.MENU_EXTRA_START) {
			args.set(2, -2000);
			args.set(3, -2000);
		}
	}
}
