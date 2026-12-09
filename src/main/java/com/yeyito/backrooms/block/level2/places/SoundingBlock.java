package com.yeyito.backrooms.block.level2.places;

import com.yeyito.backrooms.block.level1.MountedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A facing place block with a sound loop (PlaceSoundBlockEntity): the pump, the surface hatch's lid. */
public class SoundingBlock extends MountedBlock implements EntityBlock {
	public SoundingBlock(VoxelShape north, Properties properties) {
		super(north, properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new PlaceSoundBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return PlaceSoundBlockEntity.ticker(level, type);
	}
}
