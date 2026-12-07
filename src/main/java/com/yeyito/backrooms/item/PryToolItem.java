package com.yeyito.backrooms.item;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hand tool for one job (the crowbar on boards, the box cutter on cardboard): its Tool component makes it fast on
 * the blocks in {@code tag}, and taking one of those apart makes {@code sound} on top of the block's own break sound.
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
}
