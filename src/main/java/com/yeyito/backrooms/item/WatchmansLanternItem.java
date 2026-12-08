package com.yeyito.backrooms.item;

import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Night Watchman's bull's-eye lantern (its drop): a light that never runs out. Held or worn in the Light slot,
 * open, it lights round you at {@link Lights#WATCHMANS_LEVEL} (item/Lights); use slides its shutter shut or open
 * again. It comes off the Watchman open.
 */
public final class WatchmansLanternItem extends Item {
	public WatchmansLanternItem(Item.Properties p) {
		super(p.component(Lights.LIT, Unit.INSTANCE));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) return InteractionResult.CONSUME;
		if (Lights.lit(stack)) {
			stack.remove(Lights.LIT);
			Lights.play(player, Lights.SHUTTER_CLOSE, 0.7F, 1.0F);
		} else {
			stack.set(Lights.LIT, Unit.INSTANCE);
			Lights.play(player, Lights.SHUTTER_OPEN, 0.7F, 1.0F);
		}
		return InteractionResult.CONSUME;
	}
}
