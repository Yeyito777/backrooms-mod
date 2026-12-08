package com.yeyito.backrooms.item;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * Right click flicks it open and lit, again shuts it; the flame is a small light (item/Lights) and a little warmth
 * (sleep/Warmth) while it's in hand, and burns fuel (the bar). Put away, it shuts. Lit, it lights candles and
 * campfires, and sets fire to things that burn, like flint and steel.
 */
public final class LighterItem extends Item {
	/** Fuel (seconds) lighting something costs. */
	private static final int LIGHT_COST = 5;

	public LighterItem(Item.Properties p) {
		super(p.durability(Lights.LIGHTER_FUEL));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) return InteractionResult.CONSUME;
		if (Lights.lit(stack)) {
			stack.remove(Lights.LIT);
			Lights.play(player, Lights.LIGHTER_CLOSE, 0.7F, 1.0F);
		} else if (Lights.left(stack) > 0) {
			stack.set(Lights.LIT, Unit.INSTANCE);
			Lights.play(player, Lights.LIGHTER_OPEN, 0.7F, 0.95F + player.getRandom().nextFloat() * 0.1F);
		} else {
			Lights.play(player, Lights.LIGHTER_SPARK, 0.6F, 1.0F);   // out of fuel: sparks, no flame
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		ItemStack stack = context.getItemInHand();
		if (!Lights.lit(stack)) return InteractionResult.PASS;
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		Player player = context.getPlayer();
		if (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)) {
			if (!level.isClientSide()) {
				level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
				level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
				burnFor(stack, player);
			}
			return InteractionResult.SUCCESS;
		}
		BlockPos fire = pos.relative(context.getClickedFace());
		if (state.ignitedByLava() && BaseFireBlock.canBePlacedAt(level, fire, context.getHorizontalDirection())) {
			if (!level.isClientSide()) {
				level.setBlock(fire, BaseFireBlock.getState(level, fire), Block.UPDATE_ALL_IMMEDIATE);
				level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
				burnFor(stack, player);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	private static void burnFor(ItemStack stack, Player player) {
		if (player != null && player.hasInfiniteMaterials()) return;
		if (!Lights.spend(stack, LIGHT_COST)) stack.remove(Lights.LIT);
	}

	@Override
	public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}
}
