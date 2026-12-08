package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.curio.CraftingPack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A crafting menu opened by a worn Crafting Backpack has no table to stand by: it lasts while the pack is worn. */
@Mixin(CraftingMenu.class)
public abstract class CraftingPackMixin {
	@Shadow
	@Final
	private ContainerLevelAccess access;

	@Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
	private void backrooms$packValid(Player player, CallbackInfoReturnable<Boolean> cir) {
		if (this.access instanceof CraftingPack.Access) cir.setReturnValue(CraftingPack.worn(player));
	}
}
