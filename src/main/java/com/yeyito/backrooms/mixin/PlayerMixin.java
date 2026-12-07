package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.inventory.PlayerStorage;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Saves the extra grid columns and gear slots next to vanilla's "Inventory" list. */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Shadow public abstract Inventory getInventory();

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void backrooms$save(ValueOutput output, CallbackInfo ci) {
		NonNullList<ItemStack> extra = ((PlayerStorage.Holder) getInventory()).backrooms$extra();
		ValueOutput.TypedOutputList<ItemStackWithSlot> list = output.list("BackroomsInventory", ItemStackWithSlot.CODEC);
		for (int i = 0; i < extra.size(); i++) {
			if (!extra.get(i).isEmpty()) list.add(new ItemStackWithSlot(i, extra.get(i)));
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void backrooms$load(ValueInput input, CallbackInfo ci) {
		NonNullList<ItemStack> extra = ((PlayerStorage.Holder) getInventory()).backrooms$extra();
		extra.clear();
		for (ItemStackWithSlot item : input.listOrEmpty("BackroomsInventory", ItemStackWithSlot.CODEC)) {
			if (item.isValidInContainer(extra.size())) extra.set(item.slot(), item.stack());
		}
	}
}
