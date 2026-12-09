package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.block.level0.StorageBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Level 1's containers, on Level 0's storage block entity (StorageBlockEntity; registered as valid blocks for it). */
public final class Level1Storage {
	private Level1Storage() {}

	/** A low pine crate on a pallet: 27 slots, opens like a barrel. */
	public static class PalletCrate extends StorageBlock {
		public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

		public PalletCrate(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		}

		@Override
		public int rows() { return 3; }

		@Override
		public SoundEvent openSound() { return SoundEvents.BARREL_OPEN; }

		@Override
		public SoundEvent closeSound() { return SoundEvents.BARREL_CLOSE; }

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING);
		}
	}

	/** A rack cell stocked with labelled cases you can go through: 18 slots, cardboard sounds. */
	public static class StockedShelf extends StorageBlock {
		public static final EnumProperty<Direction.Axis> AXIS = AxisBlock.AXIS;

		public StockedShelf(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(MetalShelfBlock.POSTS, MetalShelfBlock.Posts.NONE));
		}

		@Override
		public int rows() { return 2; }

		@Override
		public SoundEvent openSound() { return SoundEvents.BOOK_PAGE_TURN; }

		@Override
		public SoundEvent closeSound() { return SoundEvents.BUNDLE_INSERT; }

		/** Outline: the rack cell's deck and uprights, and the cases on it. It collides as a full rack cell (MetalShelfBlock). */
		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return shapes.computeIfAbsent(state, s -> MetalShelfBlock.rack(s.getValue(AXIS), s.getValue(MetalShelfBlock.POSTS), Block.box(2, 1, 2, 14, 10, 14)));
		}

		private final java.util.Map<BlockState, VoxelShape> shapes = new java.util.concurrent.ConcurrentHashMap<>();

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.block();
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			Direction.Axis a = context.getHorizontalDirection().getAxis();
			return defaultBlockState().setValue(AXIS, a == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(AXIS, MetalShelfBlock.POSTS);
		}
	}
}
