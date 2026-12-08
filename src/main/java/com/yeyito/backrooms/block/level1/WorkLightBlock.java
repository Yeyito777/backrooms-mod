package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Lights;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A battery work light on a short tripod: set it down, switch it on, and it throws a small lit circle (real block light,
 * {@link #LIGHT}) for {@link #CHARGE} x {@link #STEP} ticks (4 minutes) of on-time, dimming in its last half-minute.
 * A battery used on it fills it again. Picked back up, it keeps what charge it had (the block state rides on the item).
 */
public class WorkLightBlock extends com.yeyito.backrooms.block.level0.FacingPropBlock {
	public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 8);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final int LIGHT = 14, DIM = 10;
	/** Ticks per step of charge: 30 s. */
	public static final int STEP = 600;

	public WorkLightBlock(Properties properties) {
		super(properties, net.minecraft.world.phys.shapes.Shapes.rotateHorizontal(Block.box(3, 0, 3, 13, 12, 13)), true);
		registerDefaultState(defaultBlockState().setValue(CHARGE, 8).setValue(LIT, false));
	}

	public static int light(BlockState s) {
		return !s.getValue(LIT) ? 0 : s.getValue(CHARGE) <= 1 ? DIM : LIGHT;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!stack.is(BackroomsItems.BATTERY) || state.getValue(CHARGE) == 8) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel server) {
			stack.consume(1, player);
			server.setBlock(pos, state.setValue(CHARGE, 8), Block.UPDATE_ALL);
			server.playSound(null, pos, Lights.BATTERY_IN, SoundSource.BLOCKS, 0.8F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		boolean on = !state.getValue(LIT);
		if (on && state.getValue(CHARGE) == 0) {
			server.playSound(null, pos, Lights.FLASHLIGHT_DIE, SoundSource.BLOCKS, 0.6F, 1.2F);
			return InteractionResult.SUCCESS;
		}
		server.setBlock(pos, state.setValue(LIT, on), Block.UPDATE_ALL);
		server.playSound(null, pos, on ? Lights.FLASHLIGHT_ON : Lights.FLASHLIGHT_OFF, SoundSource.BLOCKS, 0.8F, 0.8F);
		if (on) server.scheduleTick(pos, this, STEP);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) return;
		int charge = state.getValue(CHARGE) - 1;
		if (charge <= 0) {
			level.setBlock(pos, state.setValue(CHARGE, 0).setValue(LIT, false), Block.UPDATE_ALL);
			level.playSound(null, pos, Lights.FLASHLIGHT_DIE, SoundSource.BLOCKS, 0.7F, 0.8F);
			return;
		}
		level.setBlock(pos, state.setValue(CHARGE, charge), Block.UPDATE_ALL);
		level.scheduleTick(pos, this, STEP);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (state.getValue(LIT) && !old.is(this) && level instanceof ServerLevel s) s.scheduleTick(pos, this, STEP);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(CHARGE, LIT);
	}
}
