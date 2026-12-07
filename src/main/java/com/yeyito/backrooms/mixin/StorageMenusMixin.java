package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.inventory.StorageLayout;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Containers K1: storage menus take the paper doll's layout (StorageLayout). */
public final class StorageMenusMixin {
	private StorageMenusMixin() {}

	@Mixin(ChestMenu.class)
	public abstract static class Chest {
		@Inject(method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;I)V", at = @At("TAIL"))
		private void backrooms$layout(MenuType<?> type, int id, Inventory inv, Container container, int rows, CallbackInfo ci) {
			StorageLayout.apply((AbstractContainerMenu) (Object) this, inv);
		}

		@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
		private void backrooms$quickMove(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
			cir.setReturnValue(StorageLayout.quickMove((AbstractContainerMenu) (Object) this, player, index));
		}
	}

	@Mixin(ShulkerBoxMenu.class)
	public abstract static class Shulker {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)V", at = @At("TAIL"))
		private void backrooms$layout(int id, Inventory inv, Container container, CallbackInfo ci) {
			StorageLayout.apply((AbstractContainerMenu) (Object) this, inv);
		}

		@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
		private void backrooms$quickMove(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
			cir.setReturnValue(StorageLayout.quickMove((AbstractContainerMenu) (Object) this, player, index));
		}
	}

	@Mixin(DispenserMenu.class)
	public abstract static class Dispenser {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)V", at = @At("TAIL"))
		private void backrooms$layout(int id, Inventory inv, Container container, CallbackInfo ci) {
			StorageLayout.apply((AbstractContainerMenu) (Object) this, inv);
		}

		@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
		private void backrooms$quickMove(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
			cir.setReturnValue(StorageLayout.quickMove((AbstractContainerMenu) (Object) this, player, index));
		}
	}

	@Mixin(HopperMenu.class)
	public abstract static class Hopper {
		@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)V", at = @At("TAIL"))
		private void backrooms$layout(int id, Inventory inv, Container container, CallbackInfo ci) {
			StorageLayout.apply((AbstractContainerMenu) (Object) this, inv);
		}

		@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
		private void backrooms$quickMove(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
			cir.setReturnValue(StorageLayout.quickMove((AbstractContainerMenu) (Object) this, player, index));
		}
	}
}
