package com.yeyito.backrooms.block.level1;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * The freight lift's call button beside its gate. Its lamp shows whether the lift's district has power
 * ({@link #POWERED}); pressing it without power only buzzes. It carries the lift's controller
 * ({@link FreightLiftBlockEntity}).
 */
public class LiftCallBlock extends MountedBlock implements EntityBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public LiftCallBlock(Properties properties) {
		super(Block.box(4, 2, 12, 12, 14, 16), properties);
		registerDefaultState(defaultBlockState().setValue(POWERED, false));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof FreightLiftBlockEntity lift) lift.call(server);
		return InteractionResult.SUCCESS;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FreightLiftBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != Level1Blocks.FREIGHT_LIFT) return null;
		return (l, p, s, be) -> ((FreightLiftBlockEntity) be).tick((ServerLevel) l);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POWERED);
	}
}
