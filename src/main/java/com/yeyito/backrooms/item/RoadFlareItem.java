package com.yeyito.backrooms.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A road flare. Use strikes it: a hard red light ({@link Lights#FLARE_LEVEL}) held, or lying where it lands, for
 * {@link Level1Items#FLARE_SECONDS}, its bar burning down, then it's ash. Use a lit one to throw it: it keeps burning on
 * the floor, a pool of light the Burnout won't cross. A struck one no longer stacks; the rest go back to the inventory.
 */
public final class RoadFlareItem extends Item {
	public RoadFlareItem(Item.Properties p) {
		super(p);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (Lights.lit(stack)) {
			throwIt(player, hand, stack);
			return InteractionResult.SUCCESS;
		}
		ItemStack rest = stack.copy();
		rest.shrink(1);
		player.setItemInHand(hand, strike(stack.copyWithCount(1)));
		if (!rest.isEmpty() && !player.getInventory().add(rest)) player.drop(rest, false, Prediction.SERVER_ONLY);
		Lights.play(player, Level1Items.FLARE_STRIKE, 0.9F, 0.9F + player.getRandom().nextFloat() * 0.2F);
		return InteractionResult.SUCCESS;
	}

	/** One flare, struck: lit, unstackable, its burn time as the bar. */
	public static ItemStack strike(ItemStack one) {
		one.set(DataComponents.MAX_STACK_SIZE, 1);
		one.set(DataComponents.MAX_DAMAGE, Level1Items.FLARE_SECONDS);
		one.set(DataComponents.DAMAGE, 0);
		one.set(Lights.LIT, Unit.INSTANCE);
		return one;
	}

	/** Lobs a lit flare ahead, end over end; it lands burning. */
	public static void throwIt(Player player, InteractionHand hand, ItemStack stack) {
		player.setItemInHand(hand, ItemStack.EMPTY);
		ServerLevel level = (ServerLevel) player.level();
		ItemEntity e = new ItemEntity(level, player.getX(), player.getEyeY() - 0.3, player.getZ(), stack);
		Vec3 look = player.getViewVector(1.0F);
		e.setDeltaMovement(look.x * 0.75, look.y * 0.75 + 0.2, look.z * 0.75);
		e.setPickUpDelay(30);
		e.setThrower(player);
		level.addFreshEntity(e);
		Lights.play(player, Level1Items.FLARE_THROW, 0.7F, 1.0F);
	}

	@Override
	public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}
}
