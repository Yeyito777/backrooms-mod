package com.yeyito.backrooms.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Right click cracks one: it glows (item/Lights) held, worn in the Light slot or lying on the floor, for
 * {@link Lights#GLOW_SECONDS}, its bar running down, then it's spent and gone. A cracked one no longer stacks; the
 * rest of a stack goes back into the inventory so the lit one is the one in hand.
 */
public final class GlowstickItem extends Item {
	public GlowstickItem(Item.Properties p) {
		super(p);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (Lights.lit(stack)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		ItemStack rest = stack.copy();
		rest.shrink(1);
		player.setItemInHand(hand, crack(stack.copyWithCount(1)));
		if (!rest.isEmpty() && !player.getInventory().add(rest)) player.drop(rest, false, net.minecraft.util.Prediction.SERVER_ONLY);
		Lights.play(player, Lights.GLOWSTICK_CRACK, 0.8F, 0.9F + player.getRandom().nextFloat() * 0.2F);
		return InteractionResult.SUCCESS;
	}

	/** One glowstick, cracked: lit, unstackable, its glow time as the bar. */
	public static ItemStack crack(ItemStack one) {
		one.set(DataComponents.MAX_STACK_SIZE, 1);
		one.set(DataComponents.MAX_DAMAGE, Lights.GLOW_SECONDS);
		one.set(DataComponents.DAMAGE, 0);
		one.set(Lights.LIT, Unit.INSTANCE);
		return one;
	}

	@Override
	public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}
}
