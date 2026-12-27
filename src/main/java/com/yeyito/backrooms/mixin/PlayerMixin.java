package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.inventory.StationLayout;
import java.util.ArrayList;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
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

		// A crash after an autosave loses the cursor and temporary inputs: menus aren't re-opened on join.
		// Skip normal logout; vanilla drops these stacks when it removes the disconnected player.
		if ((Object) this instanceof ServerPlayer p && !p.hasDisconnected() && p.isAlive()) {
			var menu = p.containerMenu;
			var pending = new ArrayList<ItemStack>();
			if (!menu.getCarried().isEmpty()) pending.add(menu.getCarried());
			if (menu instanceof AbstractCraftingMenu crafting) {
				for (var slot : crafting.getInputGridSlots()) if (slot.hasItem()) pending.add(slot.getItem());
			} else {
				int inputs = StationLayout.temporaryInputs(menu);
				for (int i = 0; i < inputs; i++) if (menu.getSlot(i).hasItem()) pending.add(menu.getSlot(i).getItem());
			}
			if (!pending.isEmpty()) output.store("BackroomsMenu", ItemStack.CODEC.listOf(), pending);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void backrooms$load(ValueInput input, CallbackInfo ci) {
		NonNullList<ItemStack> extra = ((PlayerStorage.Holder) getInventory()).backrooms$extra();
		extra.clear();
		for (ItemStackWithSlot item : input.listOrEmpty("BackroomsInventory", ItemStackWithSlot.CODEC)) {
			if (item.isValidInContainer(extra.size())) extra.set(item.slot(), item.stack());
		}
		if ((Object) this instanceof ServerPlayer p) {
			input.read("BackroomsMenu", ItemStack.CODEC.listOf()).ifPresent(items -> p.setAttached(PlayerStorage.RETURN_ON_JOIN, items));
		}
	}
}
