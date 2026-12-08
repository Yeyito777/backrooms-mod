package com.yeyito.backrooms.item;

import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Right click switches it on and off; on, held in either hand or worn in the Light slot, it throws a beam (item/Lights).
 * The bar is its charge. Flat, a right click puts in a battery from the inventory if there is one; a battery dropped
 * onto it in the inventory (or it onto a battery) tops it up too.
 */
public final class FlashlightItem extends Item {
	public FlashlightItem(Item.Properties p) {
		super(p.durability(Lights.FLASHLIGHT_CHARGE));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) return InteractionResult.CONSUME;
		if (Lights.left(stack) <= 0) {
			int slot = batterySlot(player.getInventory());
			if (slot < 0) {
				Lights.play(player, Lights.FLASHLIGHT_OFF, 0.5F, 0.7F);   // a dead click
				return InteractionResult.CONSUME;
			}
			player.getInventory().getItem(slot).shrink(1);
			charge(stack, player);
		} else if (Lights.lit(stack)) {
			stack.remove(Lights.LIT);
			Lights.play(player, Lights.FLASHLIGHT_OFF, 0.6F, 1.0F);
		} else {
			stack.set(Lights.LIT, Unit.INSTANCE);
			Lights.play(player, Lights.FLASHLIGHT_ON, 0.6F, 1.0F);
		}
		return InteractionResult.CONSUME;
	}

	/** A fresh battery in: full charge, switched on. */
	private static void charge(ItemStack flashlight, Player player) {
		flashlight.setDamageValue(0);
		flashlight.set(Lights.LIT, Unit.INSTANCE);
		Lights.play(player, Lights.BATTERY_IN, 0.8F, 1.0F);
	}

	private static int batterySlot(Inventory inv) {
		for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(BackroomsItems.BATTERY)) return i;
		return -1;
	}

	/** A battery on the cursor clicked onto the flashlight. */
	@Override
	public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
		if (!other.is(BackroomsItems.BATTERY) || action != ClickAction.PRIMARY || !slot.allowModification(player)) return false;
		if (self.getDamageValue() > 0) {
			other.shrink(1);
			if (!player.level().isClientSide()) charge(self, player);
			slot.setChanged();
		}
		return true;
	}

	/** The flashlight on the cursor clicked onto a battery. */
	@Override
	public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction action, Player player) {
		ItemStack battery = slot.getItem();
		if (!battery.is(BackroomsItems.BATTERY) || action != ClickAction.PRIMARY || !slot.allowModification(player)) return false;
		if (self.getDamageValue() > 0) {
			battery.shrink(1);
			slot.setChanged();
			if (!player.level().isClientSide()) charge(self, player);
		}
		return true;
	}

	@Override
	public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}
}
