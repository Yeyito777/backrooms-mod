package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.inventory.Gear;
import com.yeyito.backrooms.inventory.GearSlot;
import com.yeyito.backrooms.inventory.PlayerStorage;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static com.yeyito.backrooms.inventory.DollLayout.*;
import static com.yeyito.backrooms.inventory.PlayerStorage.*;

/**
 * The player's own menu laid out for the paper doll: no crafting grid (moved off screen), armor left of the doll,
 * offhand + gear right of it, the 13 x 3 grid and the 9-slot hotbar in the panel.
 * Menu slots: vanilla 0-45, extra grid columns 46-57, gear (light, backpack, charm) 58-60, a worn backpack's grid 61-151 (13 x 7).
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractCraftingMenu {
	private InventoryMenuMixin(MenuType<?> type, int id, int w, int h) {
		super(type, id, w, h);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void backrooms$layout(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
		for (int i = 0; i <= 45; i++) {
			int x, y;
			if (i < 5) { x = HIDDEN; y = HIDDEN; }
			else if (i < 9) { x = ARMOR_X; y = GEAR_Y + (i - 5) * GEAR_STEP; }
			else if (i < 36) { x = GRID_X + (i - 9) % 9 * 18; y = GRID_Y + (i - 9) / 9 * 18; }
			else if (i < 45) { x = HOTBAR_X + (i - 36) * 18; y = HOTBAR_Y; }
			else { x = GEAR_X; y = GEAR_Y; }
			SlotAccessor slot = (SlotAccessor) this.slots.get(i);
			slot.backrooms$setX(x);
			slot.backrooms$setY(y);
		}
		for (int row = 0; row < ROWS; row++) {
			for (int c = 0; c < 4; c++) {
				this.addSlot(new Slot(inventory, EXTRA_START + row * 4 + c, GRID_X + (9 + c) * 18, GRID_Y + row * 18));
			}
		}
		this.addSlot(new GearSlot(inventory, LIGHT, GEAR_X, GEAR_Y + GEAR_STEP, Gear.LIGHT, Gear.LIGHT_ICON));
		this.addSlot(new GearSlot(inventory, BACKPACK, GEAR_X, GEAR_Y + 2 * GEAR_STEP, Gear.BACKPACK, Gear.BACKPACK_ICON));
		this.addSlot(new GearSlot(inventory, CHARM, GEAR_X, GEAR_Y + 3 * GEAR_STEP, Gear.CHARM, Gear.CHARM_ICON));
		com.yeyito.backrooms.curio.Backpack.addSlots(inventory, this::addSlot);
	}

	/** Shift-click across the whole 13 x 3 grid, the hotbar and the gear slots. Crafting result/grid and armor stay vanilla. */
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void backrooms$quickMove(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
		if (index < 9 || index == 45) return;
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			cir.setReturnValue(ItemStack.EMPTY);
			return;
		}
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		EquipmentSlot eq = player.getEquipmentSlotForItem(before);
		boolean fromPack = index >= MENU_END;
		boolean fromGear = index >= MENU_GEAR_START && !fromPack;
		boolean moved = false;
		if (fromPack) {
			moved = this.moveItemStackTo(stack, 9, 36, false);
			if (!stack.isEmpty()) moved |= this.moveItemStackTo(stack, MENU_EXTRA_START, MENU_GEAR_START, false);
			if (!stack.isEmpty()) moved |= this.moveItemStackTo(stack, 36, 45, false);
		} else if (!fromGear && eq.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && !this.slots.get(8 - eq.getIndex()).hasItem()) {
			int pos = 8 - eq.getIndex();
			moved = this.moveItemStackTo(stack, pos, pos + 1, false);
		} else if (!fromGear && eq == EquipmentSlot.OFFHAND && !this.slots.get(45).hasItem()) {
			moved = this.moveItemStackTo(stack, 45, 46, false);
		} else {
			int gear = fromGear ? -1 : backrooms$gearFor(stack);
			if (gear != -1) {
				moved = this.moveItemStackTo(stack, gear, gear + 1, false);
			} else if (fromGear || (index >= 36 && index < 45)) {
				moved = this.moveItemStackTo(stack, 9, 36, false);
				if (!stack.isEmpty()) moved |= this.moveItemStackTo(stack, MENU_EXTRA_START, MENU_GEAR_START, false);
				if (fromGear && !stack.isEmpty()) moved |= this.moveItemStackTo(stack, 36, 45, false);
			} else {
				// your grid -> a worn backpack's grid first, then the hotbar
				int packEnd = MENU_END + com.yeyito.backrooms.curio.Backpack.SIZE;
				if (this.slots.size() >= packEnd && this.slots.get(MENU_END).isActive()) moved = this.moveItemStackTo(stack, MENU_END, packEnd, false);
				if (!stack.isEmpty()) moved |= this.moveItemStackTo(stack, 36, 45, false);
			}
		}
		if (!moved) {
			cir.setReturnValue(ItemStack.EMPTY);
			return;
		}
		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY, before);
		else slot.setChanged();
		if (stack.getCount() == before.getCount()) {
			cir.setReturnValue(ItemStack.EMPTY);
			return;
		}
		slot.onTake(player, stack);
		cir.setReturnValue(before);
	}

	private int backrooms$gearFor(ItemStack stack) {
		for (int i = MENU_GEAR_START; i < MENU_END; i++) {
			Slot s = this.slots.get(i);
			if (s instanceof GearSlot g && g.accepts(stack) && !s.hasItem()) return i;
		}
		return -1;
	}
}
