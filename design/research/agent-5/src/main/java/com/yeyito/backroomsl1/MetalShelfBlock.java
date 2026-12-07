package com.yeyito.backroomsl1;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wall-mounted pressed-steel shelf on an angle bracket. FACING points away from the wall
 * (like a ladder). It holds up to two supply crates: use a crate on it to shelve one, use it
 * with an empty hand to take one back. Shelved crates drop with the shelf.
 */
public class MetalShelfBlock extends HorizontalDirectionalBlock {
	public static final int MAX_CRATES = 2;
	public static final IntegerProperty CRATES = IntegerProperty.create("crates", 0, MAX_CRATES);

	private static final VoxelShape BOARD = Shapes.or(Block.box(0, 6, 6, 16, 8, 16), Block.box(7, 0, 15, 9, 7, 16));
	private static final VoxelShape CRATE_1 = Block.box(1, 8, 8, 7, 14, 15);
	private static final VoxelShape CRATE_2 = Block.box(9, 8, 10, 14, 13, 15);
	private static final Map<Direction, VoxelShape> SHAPE_0 = Shapes.rotateHorizontal(BOARD);
	private static final Map<Direction, VoxelShape> SHAPE_1 = Shapes.rotateHorizontal(Shapes.or(BOARD, CRATE_1));
	private static final Map<Direction, VoxelShape> SHAPE_2 = Shapes.rotateHorizontal(Shapes.or(BOARD, CRATE_1, CRATE_2));

	public MetalShelfBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CRATES, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, CRATES);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		Direction facing = state.getValue(FACING);
		return switch (state.getValue(CRATES)) {
			case 0 -> SHAPE_0.get(facing);
			case 1 -> SHAPE_1.get(facing);
			default -> SHAPE_2.get(facing);
		};
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return hasWall(level, pos, state.getValue(FACING));
	}

	/** The block behind the shelf (opposite FACING) must have a full face toward it. */
	static boolean hasWall(BlockGetter level, BlockPos pos, Direction facing) {
		BlockPos wall = pos.relative(facing.getOpposite());
		return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState();
		Direction clicked = context.getClickedFace();
		if (clicked.getAxis().isHorizontal()) {
			BlockState onFace = state.setValue(FACING, clicked);
			if (onFace.canSurvive(context.getLevel(), context.getClickedPos())) {
				return onFace;
			}
		}
		for (Direction direction : context.getNearestLookingDirections()) {
			if (direction.getAxis().isHorizontal()) {
				BlockState candidate = state.setValue(FACING, direction.getOpposite());
				if (candidate.canSurvive(context.getLevel(), context.getClickedPos())) {
					return candidate;
				}
			}
		}
		return null;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(BackroomsL1.SUPPLY_CRATE.asItem())) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		int crates = state.getValue(CRATES);
		if (crates >= MAX_CRATES) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			level.setBlock(pos, state.setValue(CRATES, crates + 1), Block.UPDATE_ALL);
			stack.consume(1, player);
			level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 0.9F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		int crates = state.getValue(CRATES);
		if (crates == 0) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			level.setBlock(pos, state.setValue(CRATES, crates - 1), Block.UPDATE_ALL);
			ItemStack crate = new ItemStack(BackroomsL1.SUPPLY_CRATE);
			if (!player.hasInfiniteMaterials() && !player.addItem(crate)) {
				Block.popResourceFromFace(level, pos, state.getValue(FACING), crate);
			}
			level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.8F, 1.1F);
		}
		return InteractionResult.SUCCESS;
	}
}
