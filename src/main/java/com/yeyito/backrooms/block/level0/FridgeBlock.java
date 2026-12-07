package com.yeyito.backrooms.block.level0;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Level 0's fridges: enamel boxes whose door swings open ({@code open}) while someone has them open, lighting the
 * inside. {@code facing} is the side the door is on (toward the player who placed it); the models are drawn facing
 * north and turned by the blockstate.
 */
public abstract class FridgeBlock extends StorageBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

	protected FridgeBlock(Properties properties) {
		super(properties);
	}

	@Override
	public SoundEvent openSound() {
		return SoundEvents.COPPER_DOOR_OPEN;
	}

	@Override
	public SoundEvent closeSound() {
		return SoundEvents.COPPER_DOOR_CLOSE;
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	/** A dorm mini fridge, 12x13x14, that fits under a desk: two rows of 18 slots. */
	public static class Mini extends FridgeBlock {
		private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(2, 0, 1, 14, 13, 15));

		public Mini(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
		}

		@Override
		public int rows() {
			return 2;
		}

		@Override
		public float soundPitch() {
			return 1.2F;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPES.get(state.getValue(FACING));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, OPEN);
		}
	}

	/**
	 * A break-room fridge two blocks tall (freezer door on top, main door below): 27 slots. Like a door, it is two
	 * blocks ({@code half}); only the lower one holds the inventory, and using the upper one opens it. The upper half
	 * copies the lower's {@code open} and {@code facing}; breaking either half takes both and drops one fridge.
	 */
	public static class Office extends FridgeBlock {
		public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
		private static final Map<Direction, VoxelShape> LOWER_SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 0, 15, 16, 16));
		private static final Map<Direction, VoxelShape> UPPER_SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 0, 15, 14, 16));

		public Office(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
					.setValue(HALF, DoubleBlockHalf.LOWER));
		}

		/** The fridge light: on in the lower (fresh food) half while it is open. */
		public static int light(BlockState state) {
			return state.getValue(OPEN) && state.getValue(HALF) == DoubleBlockHalf.LOWER ? 7 : 0;
		}

		@Override
		public int rows() {
			return 3;
		}

		@Override
		public float soundPitch() {
			return 0.95F;
		}

		static BlockPos lowerPos(BlockState state, BlockPos pos) {
			return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
		}

		@Override
		public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
			BlockPos pos = context.getClickedPos();
			Level level = context.getLevel();
			if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
				return null;
			}
			return super.getStateForPlacement(context).setValue(HALF, DoubleBlockHalf.LOWER);
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
			level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
		}

		@Override
		protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
				BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
			DoubleBlockHalf half = state.getValue(HALF);
			if (direction.getAxis() != Direction.Axis.Y || (half == DoubleBlockHalf.LOWER) != (direction == Direction.UP)) {
				return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
			}
			if (!neighbourState.is(this) || neighbourState.getValue(HALF) == half) {
				return Blocks.AIR.defaultBlockState();
			}
			// the lower half (with the inventory) is the one that opens; the upper follows it
			return half == DoubleBlockHalf.UPPER
					? state.setValue(OPEN, neighbourState.getValue(OPEN)).setValue(FACING, neighbourState.getValue(FACING))
					: state;
		}

		@Override
		public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
			// creative (or no drops): breaking the upper half removes the lower without dropping the fridge
			if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER
					&& (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(state))) {
				BlockPos below = pos.below();
				BlockState lower = level.getBlockState(below);
				if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
					BlockState gone = lower.getFluidState().is(Fluids.WATER) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
					level.setBlock(below, gone, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
					level.levelEvent(player, 2001, below, Block.getId(lower));
				}
			}
			return super.playerWillDestroy(level, pos, state, player);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
			return super.useWithoutItem(state, level, lowerPos(state, pos), player, hitResult);
		}

		@Override
		public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return state.getValue(HALF) == DoubleBlockHalf.LOWER ? super.newBlockEntity(pos, state) : null;
		}

		@Override
		protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
			return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(lowerPos(state, pos)));
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return (state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPES : UPPER_SHAPES).get(state.getValue(FACING));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(HALF, FACING, OPEN);
		}
	}
}
