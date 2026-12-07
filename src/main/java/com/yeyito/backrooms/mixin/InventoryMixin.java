package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.inventory.PlayerStorage;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static com.yeyito.backrooms.inventory.PlayerStorage.EXTRA_MAIN;
import static com.yeyito.backrooms.inventory.PlayerStorage.EXTRA_SIZE;
import static com.yeyito.backrooms.inventory.PlayerStorage.EXTRA_START;

/** Adds the 13 x 3 grid's extra columns and the gear slots to the player's inventory at indices 43+. */
@Mixin(Inventory.class)
public abstract class InventoryMixin implements PlayerStorage.Holder {
	@Shadow @Final public Player player;
	@Shadow public abstract ItemStack getItem(int slot);

	@Unique private final NonNullList<ItemStack> backrooms$extra = NonNullList.withSize(EXTRA_SIZE, ItemStack.EMPTY);

	@Override
	public NonNullList<ItemStack> backrooms$extra() {
		return backrooms$extra;
	}

	@Inject(method = "getContainerSize", at = @At("RETURN"), cancellable = true)
	private void backrooms$size(CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(cir.getReturnValue() + EXTRA_SIZE);
	}

	@Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
	private void backrooms$get(int slot, CallbackInfoReturnable<ItemStack> cir) {
		if (PlayerStorage.isExtra(slot)) cir.setReturnValue(backrooms$extra.get(slot - EXTRA_START));
	}

	@Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
	private void backrooms$set(int slot, ItemStack stack, CallbackInfo ci) {
		if (PlayerStorage.isExtra(slot)) {
			backrooms$extra.set(slot - EXTRA_START, stack);
			ci.cancel();
		}
	}

	@Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
	private void backrooms$remove(int slot, int count, CallbackInfoReturnable<ItemStack> cir) {
		if (PlayerStorage.isExtra(slot)) cir.setReturnValue(ContainerHelper.removeItem(backrooms$extra, slot - EXTRA_START, count));
	}

	@Inject(method = "removeItemNoUpdate", at = @At("HEAD"), cancellable = true)
	private void backrooms$removeNoUpdate(int slot, CallbackInfoReturnable<ItemStack> cir) {
		if (PlayerStorage.isExtra(slot)) cir.setReturnValue(ContainerHelper.takeItem(backrooms$extra, slot - EXTRA_START));
	}

	@Inject(method = "removeItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("TAIL"))
	private void backrooms$removeStack(ItemStack stack, CallbackInfo ci) {
		for (int i = 0; i < EXTRA_SIZE; i++) {
			if (backrooms$extra.get(i) == stack) {
				backrooms$extra.set(i, ItemStack.EMPTY);
				return;
			}
		}
	}

	@Inject(method = "isEmpty", at = @At("RETURN"), cancellable = true)
	private void backrooms$isEmpty(CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()) {
			for (ItemStack stack : backrooms$extra) {
				if (!stack.isEmpty()) {
					cir.setReturnValue(false);
					return;
				}
			}
		}
	}

	// Pickups: once vanilla's 36 slots are full (or have no room), use the extra grid columns. Gear slots are never filled automatically.
	@Inject(method = "getFreeSlot", at = @At("RETURN"), cancellable = true)
	private void backrooms$freeSlot(CallbackInfoReturnable<Integer> cir) {
		if (cir.getReturnValueI() != -1) return;
		for (int i = 0; i < EXTRA_MAIN; i++) {
			if (backrooms$extra.get(i).isEmpty()) {
				cir.setReturnValue(EXTRA_START + i);
				return;
			}
		}
	}

	@Inject(method = "getSlotWithRemainingSpace", at = @At("RETURN"), cancellable = true)
	private void backrooms$roomySlot(ItemStack incoming, CallbackInfoReturnable<Integer> cir) {
		if (cir.getReturnValueI() != -1) return;
		for (int i = 0; i < EXTRA_MAIN; i++) {
			ItemStack here = backrooms$extra.get(i);
			if (!here.isEmpty() && ItemStack.isSameItemSameComponents(here, incoming) && here.isStackable()
					&& here.getCount() < ((Inventory) (Object) this).getMaxStackSize(here)) {
				cir.setReturnValue(EXTRA_START + i);
				return;
			}
		}
	}

	// add() and addAndPickItem() index the vanilla list directly with slots from getFreeSlot(); route ours.
	@WrapOperation(method = {"add(ILnet/minecraft/world/item/ItemStack;)Z", "addAndPickItem"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;"))
	private Object backrooms$listSet(NonNullList<ItemStack> list, int index, Object value, Operation<Object> original) {
		if (PlayerStorage.isExtra(index)) return backrooms$extra.set(index - EXTRA_START, (ItemStack) value);
		return original.call(list, index, value);
	}

	@WrapOperation(method = {"add(ILnet/minecraft/world/item/ItemStack;)Z", "addAndPickItem"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;"))
	private Object backrooms$listGet(NonNullList<ItemStack> list, int index, Operation<Object> original) {
		if (PlayerStorage.isExtra(index)) return backrooms$extra.get(index - EXTRA_START);
		return original.call(list, index);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void backrooms$tick(CallbackInfo ci) {
		for (ItemStack stack : backrooms$extra) {
			if (!stack.isEmpty()) stack.inventoryTick(player.level(), player, null);
		}
	}

	@Inject(method = "dropAll", at = @At("TAIL"))
	private void backrooms$dropAll(CallbackInfo ci) {
		for (int i = 0; i < EXTRA_SIZE; i++) {
			ItemStack stack = backrooms$extra.get(i);
			if (stack.isEmpty()) continue;
			ItemEntity drop = player.createItemStackToDrop(stack, true, false);
			if (drop != null) player.level().addFreshEntity(drop);
			backrooms$extra.set(i, ItemStack.EMPTY);
		}
	}

	@Inject(method = "clearContent", at = @At("TAIL"))
	private void backrooms$clear(CallbackInfo ci) {
		backrooms$extra.clear();
	}

	@Inject(method = "fillStackedContents", at = @At("TAIL"))
	private void backrooms$stacked(StackedItemContents contents, CallbackInfo ci) {
		for (int i = 0; i < EXTRA_MAIN; i++) contents.accountSimpleStack(backrooms$extra.get(i));
	}
}
