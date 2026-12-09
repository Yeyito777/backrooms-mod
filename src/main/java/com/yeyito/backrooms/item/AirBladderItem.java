package com.yeyito.backrooms.item;

import com.yeyito.backrooms.entity.Bellows;
import com.yeyito.backrooms.player.Vitals;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The air bladder, the Bellows' drop: a lung full of its warm, stale breath. Short of air (under water), a squeeze
 * fills your lungs again, {@link #USES} times. The air is the inside of that thing: each breath of it costs
 * {@link #SANITY} sanity.
 */
public final class AirBladderItem extends Item {
	public static final int USES = 6;
	public static final float SANITY = 0.12F;

	public AirBladderItem(Item.Properties p) {
		super(p);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player.getAirSupply() >= player.getMaxAirSupply()) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		breathe((ServerPlayer) player, player.getItemInHand(hand), hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		return InteractionResult.SUCCESS;
	}

	/** One breath from it: lungs full, sanity down, a use gone. */
	public static void breathe(ServerPlayer p, ItemStack stack, EquipmentSlot slot) {
		p.setAirSupply(p.getMaxAirSupply());
		Vitals.setSanity(p, Math.max(0, Vitals.sanity(p) - SANITY));
		p.level().playSound(null, p.blockPosition(), Bellows.BLADDER, SoundSource.PLAYERS, 1.0F, 0.9F + p.getRandom().nextFloat() * 0.2F);
		p.getCooldowns().addCooldown(stack, 20);
		stack.hurtAndBreak(1, p, slot);
	}
}
