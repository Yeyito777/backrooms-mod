package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.inventory.StationLayout;
import com.yeyito.backrooms.inventory.StorageLayout;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Workstation menus take the paper doll's layout (StationLayout) at the end of their constructors. */
public final class StationMenusMixin {
	private StationMenusMixin() {}


	@Mixin(net.minecraft.world.inventory.AbstractFurnaceMenu.class)
	public abstract static class Furnace {
		@Inject(method = "<init>(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/inventory/RecipeBookType;ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.BrewingStandMenu.class)
	public abstract static class Brewing {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.EnchantmentMenu.class)
	public abstract static class Enchanting {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	/** Anvil and smithing table. */
	@Mixin(net.minecraft.world.inventory.ItemCombinerMenu.class)
	public abstract static class Combiner {
		@Inject(method = "<init>", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.GrindstoneMenu.class)
	public abstract static class Grindstone {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.StonecutterMenu.class)
	public abstract static class Stonecutter {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.LoomMenu.class)
	public abstract static class Loom {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.CartographyTableMenu.class)
	public abstract static class Cartography {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	/** Both constructors add the slots themselves (no delegation). */
	@Mixin(net.minecraft.world.inventory.CrafterMenu.class)
	public abstract static class Crafter {
		@Inject(method = "<init>", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.BeaconMenu.class)
	public abstract static class Beacon {
		@Inject(method = "<init>(ILnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
		private void backrooms$layout(int id, Container inv, net.minecraft.world.inventory.ContainerData data,
				net.minecraft.world.inventory.ContainerLevelAccess access, CallbackInfo ci) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.MerchantMenu.class)
	public abstract static class Merchant {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.HorseInventoryMenu.class)
	public abstract static class Horse {
		@Inject(method = "<init>", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	@Mixin(net.minecraft.world.inventory.NautilusInventoryMenu.class)
	public abstract static class Nautilus {
		@Inject(method = "<init>", at = @At("TAIL"))
		private void backrooms$layout(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Inventory inv) {
			StationLayout.apply(this, inv);
		}
	}

	/**
	 * Shift-click in a workstation: the slots we appended (extra grid columns, armor, gear) go through StorageLayout;
	 * vanilla's moves into your inventory spill over into the extra columns once vanilla's 36 slots are full.
	 */
	@Mixin(AbstractContainerMenu.class)
	public abstract static class Menu {
		@Shadow protected abstract boolean moveItemStackTo(ItemStack stack, int start, int end, boolean backwards);

		@WrapOperation(method = "doClick", at = @At(value = "INVOKE",
				target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
		private ItemStack backrooms$appendedQuickMove(AbstractContainerMenu menu, Player player, int index, Operation<ItemStack> original) {
			if (StationLayout.isStation(menu) && index >= 0 && index < menu.slots.size()
					&& StationLayout.isAppended(menu.slots.get(index), player.getInventory())) {
				return StorageLayout.quickMove(menu, player, index);
			}
			return original.call(menu, player, index);
		}

		@Inject(method = "moveItemStackTo", at = @At("RETURN"), cancellable = true)
		private void backrooms$spillIntoExtras(ItemStack stack, int start, int end, boolean backwards, CallbackInfoReturnable<Boolean> cir) {
			AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
			if (stack.isEmpty() || !StationLayout.isStation(self)) return;
			boolean mainRange = false;
			Inventory inv = null;
			for (int i = Math.max(0, start); i < Math.min(end, self.slots.size()); i++) {
				Slot s = self.slots.get(i);
				if (s.container instanceof Inventory in && s.getContainerSlot() < 36) {
					mainRange = true;
					inv = in;
				}
			}
			if (!mainRange) return;
			int first = -1, last = -1;
			for (Slot s : self.slots) {
				if (s.container == inv && com.yeyito.backrooms.inventory.PlayerStorage.isExtra(s.getContainerSlot())
						&& s.getContainerSlot() < com.yeyito.backrooms.inventory.PlayerStorage.EXTRA_START + com.yeyito.backrooms.inventory.PlayerStorage.EXTRA_MAIN) {
					if (first < 0) first = s.index;
					last = s.index + 1;
				}
			}
			if (first >= 0 && moveItemStackTo(stack, first, last, false)) cir.setReturnValue(true);
		}
	}
}
