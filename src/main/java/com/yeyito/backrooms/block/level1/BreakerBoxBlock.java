package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import net.minecraft.util.Prediction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.phys.Vec3;

/**
 * A district's breaker box (Level 1's verb). It takes {@link #NEED} fuses (the unused sockets are plated over): use a
 * fuse on it to seat one, then use it with an empty hand to throw the handle, and the district's lamps come on in a
 * sweep from the box. Throwing it short of fuses only clacks. Sneak-use throws the handle back off (the district goes
 * dark), and sneak-use again pulls a fuse out, so power can be carried on to the next district.
 */
public class BreakerBoxBlock extends MountedBlock {
	public static final IntegerProperty FUSES = IntegerProperty.create("fuses", 0, 3);
	public static final IntegerProperty NEED = IntegerProperty.create("need", 1, 3);
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public BreakerBoxBlock(Properties properties) {
		super(Block.box(1, 1, 8, 15, 15, 16), properties);
		registerDefaultState(defaultBlockState().setValue(FUSES, 0).setValue(NEED, 1).setValue(POWERED, false));
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!stack.is(BackroomsItems.FUSE)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (state.getValue(POWERED) || state.getValue(FUSES) >= state.getValue(NEED)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel server) {
			stack.consume(1, player);
			server.setBlock(pos, state.setValue(FUSES, state.getValue(FUSES) + 1), Block.UPDATE_ALL);
			sound(server, pos, Level1Blocks.FUSE_IN, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		boolean on = state.getValue(POWERED);
		int fuses = state.getValue(FUSES);
		if (player.isSecondaryUseActive()) {
			if (on) {
				turn(server, pos, state, false);
			} else if (fuses > 0) {
				server.setBlock(pos, state.setValue(FUSES, fuses - 1), Block.UPDATE_ALL);
				ItemStack fuse = new ItemStack(BackroomsItems.FUSE);
				player.getInventory().placeItemBackInInventory(fuse, Prediction.SERVER_ONLY);
				sound(server, pos, Level1Blocks.FUSE_OUT, 1.0F);
			}
			return InteractionResult.SUCCESS;
		}
		if (on) return InteractionResult.SUCCESS;
		if (fuses < state.getValue(NEED)) {
			sound(server, pos, Level1Blocks.BREAKER_DEAD, 1.0F);
			Vec3 c = Vec3.atCenterOf(pos);
			server.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 3, 0.2, 0.2, 0.2, 0.05);
			return InteractionResult.SUCCESS;
		}
		turn(server, pos, state, true);
		return InteractionResult.SUCCESS;
	}

	/** Throws the handle on or off and sets the district's power (when this box is in Level 1). */
	public static void turn(ServerLevel level, BlockPos pos, BlockState state, boolean on) {
		level.setBlock(pos, state.setValue(POWERED, on), Block.UPDATE_ALL);
		sound(level, pos, on ? Level1Blocks.BREAKER_ON : Level1Blocks.BREAKER_OFF, 1.2F);
		if (level.dimension() == Level1.LEVEL) {
			Level1Power.get(level).set(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), on, pos);
		}
	}

	private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound, float volume) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, 1.0F);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(POWERED) && random.nextInt(50) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, Level1Blocks.BREAKER_HUM, SoundSource.BLOCKS,
					0.35F, 0.9F + random.nextFloat() * 0.2F, false);
		}
	}

	public static Direction facing(BlockState state) {
		return state.getValue(FACING);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FUSES, NEED, POWERED);
	}
}
