package com.yeyito.backrooms.block.level0;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A Level 0 container block: opens a vanilla ChestMenu of {@link #rows()} rows (see StorageBlockEntity). */
public abstract class StorageBlock extends BaseEntityBlock {
	protected StorageBlock(Properties properties) {
		super(properties);
	}

	public abstract int rows();

	public abstract SoundEvent openSound();

	public abstract SoundEvent closeSound();

	public float soundPitch() {
		return 0.9F;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof StorageBlockEntity storage) {
			player.openMenu(storage);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		Containers.updateNeighboursAfterDestroy(state, level, pos);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.getBlockEntity(pos) instanceof StorageBlockEntity storage) {
			storage.recheckOpen();
		}
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StorageBlockEntity(pos, state);
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
	}

	/** A plain pine shipping crate: a full block of 27 slots that sounds like a barrel. */
	public static class WoodenCrate extends StorageBlock {
		public WoodenCrate(Properties properties) {
			super(properties);
		}

		@Override
		public int rows() {
			return 3;
		}

		@Override
		public SoundEvent openSound() {
			return SoundEvents.BARREL_OPEN;
		}

		@Override
		public SoundEvent closeSound() {
			return SoundEvents.BARREL_CLOSE;
		}
	}

	/** A taped moving box, 14x16x14: one row of 9 slots. Its flaps rustle like paper. */
	public static class CardboardBox extends StorageBlock {
		private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

		public CardboardBox(Properties properties) {
			super(properties);
		}

		@Override
		public int rows() {
			return 1;
		}

		@Override
		public SoundEvent openSound() {
			return SoundEvents.BOOK_PAGE_TURN;
		}

		@Override
		public SoundEvent closeSound() {
			return SoundEvents.BUNDLE_INSERT;
		}

		@Override
		public float soundPitch() {
			return 0.8F;
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}
	}

	/**
	 * A four-drawer steel filing cabinet, 27 slots. Faces the player who placed it; the top drawer slides out
	 * ({@code open}) while someone has it open.
	 */
	public static class FilingCabinet extends StorageBlock {
		public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
		public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
		private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 1, 15, 16, 16));

		public FilingCabinet(Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
		}

		@Override
		public int rows() {
			return 3;
		}

		@Override
		public SoundEvent openSound() {
			return SoundEvents.COPPER_CHEST_OPEN;
		}

		@Override
		public SoundEvent closeSound() {
			return SoundEvents.COPPER_CHEST_CLOSE;
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPES.get(state.getValue(FACING));
		}

		@Override
		protected BlockState rotate(BlockState state, Rotation rotation) {
			return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
		}

		@Override
		protected BlockState mirror(BlockState state, Mirror mirror) {
			return state.rotate(mirror.getRotation(state.getValue(FACING)));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, OPEN);
		}
	}
}
