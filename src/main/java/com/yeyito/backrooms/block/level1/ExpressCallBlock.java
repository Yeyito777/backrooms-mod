package com.yeyito.backrooms.block.level1;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
 * The express lift's call button beside its doors, under the control room. Its lamp ({@link #POWERED}) lights once the
 * sector's master panel has been thrown; before that it only buzzes. It carries the lift's controller.
 */
public class ExpressCallBlock extends MountedBlock implements EntityBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	/** Client hook: the button near the player (the Level tab's known exits); gets the button's position. */
	public static java.util.function.Consumer<BlockPos> seen = pos -> {};

	public ExpressCallBlock(Properties properties) {
		super(Block.box(5, 3, 14, 11, 13, 16), properties);
		registerDefaultState(defaultBlockState().setValue(POWERED, false));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof ExpressLiftBlockEntity lift) lift.call(server);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		seen.accept(pos);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ExpressLiftBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != Level1PlaceBlocks.EXPRESS_LIFT) return null;
		return (l, p, s, be) -> ((ExpressLiftBlockEntity) be).tick((ServerLevel) l);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POWERED);
	}
}
