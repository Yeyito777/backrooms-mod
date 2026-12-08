package com.yeyito.backrooms.item;

import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Work gloves: held in either hand, a faulty breaker can't shock you (BreakerBoxBlock.shock). Sneaking with
 * something in hand never reaches a block, so the gloves pass a sneak-use on a breaker box through to it: you can
 * work a box with them on.
 */
public class WorkGlovesItem extends Item {
	public WorkGlovesItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		BlockState state = context.getLevel().getBlockState(context.getClickedPos());
		if (context.getPlayer() == null || !context.getPlayer().isSecondaryUseActive() || !(state.getBlock() instanceof BreakerBoxBlock)) {
			return InteractionResult.PASS;
		}
		if (context.getLevel() instanceof ServerLevel server) BreakerBoxBlock.sneak(server, context.getClickedPos(), state, context.getPlayer());
		return InteractionResult.SUCCESS;
	}
}
