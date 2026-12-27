package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Levels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * An office door that is always locked. It keeps vanilla's door states and models (so it places, pairs and hinges like
 * any door), but nothing opens it: a hand only rattles the handle, redstone and wind charges do nothing, and
 * villagers and zombies treat it as a locked (non-wooden) door.
 *
 * <p>Except a keycard, on a door with an exit sign over it (design/LOOP.md): the card is spent, the door swings open
 * for {@link #OPEN_TICKS}, and anyone who steps into the doorway goes down a level. Then it shuts and locks again.
 * The Custodian's key ring (legendary) opens any locked door the same way, exit sign or not, and is never used up.
 */
public class LockedDoorBlock extends DoorBlock {
	public static final BlockSetType LOCKED = new BlockSetType("backrooms_locked", false, false, false,
			BlockSetType.PressurePlateSensitivity.EVERYTHING, SoundType.WOOD,
			SoundEvents.WOODEN_DOOR_CLOSE, SoundEvents.WOODEN_DOOR_OPEN, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundEvents.WOODEN_TRAPDOOR_OPEN,
			SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_OFF, SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON,
			SoundEvents.WOODEN_BUTTON_CLICK_OFF, SoundEvents.WOODEN_BUTTON_CLICK_ON);

	private final SoundEvent rattle;

	public LockedDoorBlock(SoundEvent rattle, Properties properties) {
		super(LOCKED, properties);
		this.rattle = rattle;
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = super.getStateForPlacement(context);
		return state == null ? null : state.setValue(OPEN, false).setValue(POWERED, false);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			level.playSound(null, pos, rattle, SoundSource.BLOCKS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		}
		return InteractionResult.SUCCESS;
	}

	/** How long a keycard holds the door open. */
	public static final int OPEN_TICKS = 600;

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean ring = stack.is(BackroomsItems.KEY_RING);   // the Custodian's key ring: opens it the same, and stays
		if (!stack.is(BackroomsItems.KEYCARD) && !ring || state.getValue(OPEN)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
		if (!ring && !signedExit(level, lower)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!level.isClientSide()) {
			if (!ring) stack.consume(1, player);
			unlock((ServerLevel) level, lower);
		}
		return InteractionResult.SUCCESS;
	}

	/** An exit sign hangs within a few blocks of this door's lower half: on the wall over it or in the doorway by it. */
	public static boolean signedExit(net.minecraft.world.level.BlockGetter level, BlockPos lower) {
		for (BlockPos p : BlockPos.betweenClosed(lower.offset(-3, 0, -3), lower.offset(3, 4, 3))) {
			if (level.getBlockState(p).is(Level0Fixtures.EXIT_SIGN)) return true;
		}
		// In a tall hall the door's own wall sign can be much higher, just below the ceiling.
		BlockState door = level.getBlockState(lower);
		if (!(door.getBlock() instanceof LockedDoorBlock)) return false;
		Direction out = door.getValue(FACING).getOpposite();
		BlockPos wall = lower.relative(out);
		for (int dy = 5; dy < Level0Layout.MAX_CEILING_Y; dy++) {
			BlockState sign = level.getBlockState(wall.above(dy));
			if (sign.is(Level0Fixtures.EXIT_SIGN) && !sign.getValue(ExitSignBlock.HANGING) && sign.getValue(ExitSignBlock.FACING) == out) return true;
		}
		return false;
	}

	/** Opens the door at {@code lower} (both halves) and shuts it again after OPEN_TICKS. */
	public static void unlock(ServerLevel level, BlockPos lower) {
		BlockState state = level.getBlockState(lower);
		if (!(state.getBlock() instanceof LockedDoorBlock)) return;
		level.setBlock(lower, state.setValue(OPEN, true), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
		BlockState upper = level.getBlockState(lower.above());
		if (upper.getBlock() instanceof LockedDoorBlock) level.setBlock(lower.above(), upper.setValue(OPEN, true), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
		level.playSound(null, lower, Level0Exits.UNLOCK, SoundSource.BLOCKS, 1.0F, 1.0F);
		level.playSound(null, lower, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.8F);
		level.scheduleTick(lower, state.getBlock(), OPEN_TICKS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(OPEN) || state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
		level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
		BlockState upper = level.getBlockState(pos.above());
		if (upper.getBlock() instanceof LockedDoorBlock) level.setBlock(pos.above(), upper.setValue(OPEN, false), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
		level.playSound(null, pos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (state.getValue(OPEN) && entity instanceof ServerPlayer player && Levels.descend(player)) {
			level.playSound(null, pos, Level0Exits.NOCLIP, SoundSource.BLOCKS, 1.0F, 1.2F);
		}
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {}

	@Override
	public void setOpen(@Nullable Entity sourceEntity, Level level, BlockState state, BlockPos pos, boolean shouldOpen) {}
}
