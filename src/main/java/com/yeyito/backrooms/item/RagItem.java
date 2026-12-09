package com.yeyito.backrooms.item;

import com.yeyito.backrooms.world.Level2Heat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A rag. Dipped in water (use, looking at water, or a shower) it turns into a wet rag; a wet rag wrung out round your
 * neck cools you for {@link Level2Heat#RAG_TICKS} (Level 2's heat stops doubling your thirst), and it's a dry rag again.
 */
public class RagItem extends Item {
	public RagItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
		BlockPos pos = hit.getBlockPos();
		if (!level.getFluidState(pos).is(FluidTags.WATER)) return InteractionResult.PASS;
		level.playSound(player, pos, Level2Items.RAG_SOAK, SoundSource.PLAYERS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		ItemStack stack = player.getItemInHand(hand);
		return InteractionResult.SUCCESS.heldItemTransformedTo(ItemUtils.createFilledResult(stack, player, new ItemStack(Level2Items.WET_RAG)));
	}

	/** Soaks every dry rag a player carries (under a shower). */
	public static void soakAll(Player player) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(Level2Items.RAG)) inv.setItem(i, new ItemStack(Level2Items.WET_RAG, s.getCount()));
		}
	}

	public static class Wet extends Item {
		public Wet(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			level.playSound(player, player.blockPosition(), Level2Items.RAG_WRING, SoundSource.PLAYERS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
			if (player instanceof ServerPlayer sp) Level2Heat.cool(sp, Level2Heat.RAG_TICKS);
			return InteractionResult.SUCCESS.heldItemTransformedTo(ItemUtils.createFilledResult(stack, player, new ItemStack(Level2Items.RAG)));
		}
	}
}
