package com.yeyito.backrooms.block.level1;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A portable radio on the break room's table, still playing something thin and far away (SoundLoopBlockEntity). */
public class RadioBlock extends MountedBlock implements EntityBlock {
	public RadioBlock(Properties properties) {
		super(Block.box(3, 0, 5, 13, 7, 11), properties);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SoundLoopBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return SoundLoopBlockEntity.ticker(level, type);
	}
}
