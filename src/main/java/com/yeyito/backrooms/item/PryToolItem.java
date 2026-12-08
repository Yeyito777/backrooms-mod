package com.yeyito.backrooms.item;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hand tool for one job (the crowbar on boards, the box cutter on cardboard): its Tool component makes it fast on
 * the blocks in {@code tag}, and taking one of those apart makes {@code sound} on top of the block's own break sound.
 * Used on peeling wallpaper, either one works the loose strip off the wall: a few Wallpaper Scraps, and the wall
 * underneath is plain wallpaper.
 */
public class PryToolItem extends Item {
	private final TagKey<Block> tag;
	private final SoundEvent sound;

	public PryToolItem(Properties properties, TagKey<Block> tag, SoundEvent sound) {
		super(properties);
		this.tag = tag;
		this.sound = sound;
	}

	@Override
	public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
		if (!level.isClientSide() && state.is(tag)) {
			level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		}
		return super.mineBlock(stack, level, state, pos, owner);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		BlockPos pos = ctx.getClickedPos();
		if (!level.getBlockState(pos).is(Level0Barriers.PEELING_WALLPAPER)) return super.useOn(ctx);
		if (!level.isClientSide()) {
			level.setBlock(pos, BackroomsBlocks.WALLPAPER.defaultBlockState(), Block.UPDATE_ALL);
			level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 0.8F + level.getRandom().nextFloat() * 0.2F);
			Block.popResourceFromFace(level, pos, ctx.getClickedFace(),
					new ItemStack(BackroomsItems.WALLPAPER_SCRAP, 1 + level.getRandom().nextInt(3)));
			if (ctx.getPlayer() != null) ctx.getItemInHand().hurtAndBreak(1, ctx.getPlayer(), ctx.getHand());
		}
		return InteractionResult.SUCCESS;
	}
}
