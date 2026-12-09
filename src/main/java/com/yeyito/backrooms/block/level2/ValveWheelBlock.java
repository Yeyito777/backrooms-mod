package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The wheel at the head of a steam line: a standpipe through the block with a painted handwheel on its {@link #FACING}
 * side. A valve key turns it and the whole line goes live or dead ({@link #OPEN}); bare hands can't shift it.
 */
public class ValveWheelBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	/** A valve chain is locked round it (the Stoker's drop): nothing turns it, not a valve key, not the Stoker. */
	public static final BooleanProperty CHAINED = BooleanProperty.create("chained");
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(
			Shapes.or(Block.box(5, 0, 5, 11, 16, 11), Block.box(1, 1, 0, 15, 15, 5)));

	public ValveWheelBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LineColour.LINES, LineColour.RED).setValue(OPEN, false).setValue(CHAINED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LineColour.LINES, OPEN, CHAINED);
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
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(BackroomsItems.VALVE_CHAIN) && !state.getValue(CHAINED)) {
			if (level instanceof ServerLevel) {
				level.setBlock(pos, state.setValue(CHAINED, true), Block.UPDATE_CLIENTS);
				level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
				stack.consume(1, player);
			}
			return InteractionResult.SUCCESS;
		}
		if (!stack.is(BackroomsItems.VALVE_KEY)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (state.getValue(CHAINED)) {
			if (!level.isClientSide()) rattle(level, pos);
			return InteractionResult.SUCCESS;
		}
		if (level instanceof ServerLevel server) Level2Pressure.turn(server, pos, state);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(CHAINED) && player.isSecondaryUseActive()) {
			// sneak-use takes the chain back off
			if (!level.isClientSide()) {
				level.setBlock(pos, state.setValue(CHAINED, false), Block.UPDATE_CLIENTS);
				level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
				if (!player.getInventory().add(new ItemStack(BackroomsItems.VALVE_CHAIN))) player.spawnAtLocation((ServerLevel) level, new ItemStack(BackroomsItems.VALVE_CHAIN));
			}
			return InteractionResult.SUCCESS;
		}
		if (state.getValue(CHAINED)) {
			if (!level.isClientSide()) rattle(level, pos);
			return InteractionResult.SUCCESS;
		}
		if (!level.isClientSide()) level.playSound(null, pos, Level2Blocks.VALVE_STUCK, SoundSource.BLOCKS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		return InteractionResult.SUCCESS;
	}

	/** The chain rattling against the wheel: someone (or something) tried to turn a chained valve. */
	public static void rattle(Level level, BlockPos pos) {
		level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1.2F, 0.8F + level.getRandom().nextFloat() * 0.2F);
		level.playSound(null, pos, Level2Blocks.VALVE_STUCK, SoundSource.BLOCKS, 0.7F, 0.9F);
	}
}
