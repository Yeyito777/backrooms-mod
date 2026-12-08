package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.item.BackroomsItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A sump's grate, flush with the floor over the pit (world/Level1Landmarks SUMP). Bolted down: by hand it only
 * rattles; a crowbar pries the whole grate (every grate block within two) up and off, and the pit is open. Water
 * gurgles somewhere under it now and then. Seeing one tells the Level tab where it is.
 */
public class SumpGrateBlock extends Block {
	/** Client hook: a grate near the player (the Level tab's known exits); gets the grate's column. */
	public static java.util.function.Consumer<BlockPos> seen = pos -> {};

	public SumpGrateBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!stack.is(BackroomsItems.CROWBAR)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel server) {
			pry(server, pos);
			stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) level.playSound(null, pos, Level1PlaceBlocks.GRATE_RATTLE, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		return InteractionResult.SUCCESS;
	}

	/** Lifts every grate block within two of {@code pos} (the whole grate) off the pit. */
	public static void pry(ServerLevel level, BlockPos pos) {
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
			if (level.getBlockState(p).is(Level1PlaceBlocks.SUMP_GRATE)) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				level.sendParticles(ParticleTypes.SPLASH, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.0);
			}
		}
		level.playSound(null, pos, Level1PlaceBlocks.GRATE_PRY, SoundSource.BLOCKS, 1.2F, 1.0F);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		seen.accept(pos);
		if (random.nextInt(220) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() - 1.0, pos.getZ() + 0.5, Level1PlaceBlocks.SUMP_GURGLE, SoundSource.BLOCKS,
					0.8F, 0.85F + random.nextFloat() * 0.3F, false);
		}
	}
}
