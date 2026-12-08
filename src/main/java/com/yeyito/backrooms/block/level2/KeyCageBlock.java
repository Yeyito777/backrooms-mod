package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.item.BackroomsItems;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A steel cage on the boiler room floor holding the Key to the Exit, its door latched by a steam piston. When the
 * boiler is at full pressure (all three lines live) Level2Pressure blows the latch ({@link State#OPEN}); then a hand
 * takes the key, and the cage stays empty for good. One per boiler room.
 */
public class KeyCageBlock extends HorizontalDirectionalBlock {
	public enum State implements StringRepresentable {
		LOCKED, OPEN, EMPTY;

		@Override
		public String getSerializedName() {
			return name().toLowerCase();
		}
	}

	public static final EnumProperty<State> STATE = EnumProperty.create("state", State.class);
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(2, 0, 2, 14, 14, 14));

	public KeyCageBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, State.LOCKED));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, STATE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel)) return InteractionResult.SUCCESS;
		switch (state.getValue(STATE)) {
			case LOCKED -> level.playSound(null, pos, Level2Blocks.VALVE_STUCK, SoundSource.BLOCKS, 0.8F, 1.3F);
			case OPEN -> {
				level.setBlock(pos, state.setValue(STATE, State.EMPTY), Block.UPDATE_CLIENTS);
				ItemStack key = new ItemStack(BackroomsItems.EXIT_KEY);
				if (!player.getInventory().add(key)) player.spawnAtLocation((net.minecraft.server.level.ServerLevel) level, key);
				level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.8F, 1.4F);
			}
			case EMPTY -> {}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(STATE) != State.EMPTY && random.nextInt(6) == 0) {
			level.addParticle(state.getValue(STATE) == State.OPEN ? ParticleTypes.END_ROD : ParticleTypes.WHITE_SMOKE,
					pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 0.5, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.3,
					0, 0.01, 0);
		}
		PressureDoorBlock.seenBoiler.accept(pos);
	}
}
