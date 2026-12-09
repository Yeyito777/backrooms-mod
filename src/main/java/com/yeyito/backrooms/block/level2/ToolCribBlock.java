package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.block.level0.StorageBlock;
import com.yeyito.backrooms.item.Level2Items;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The maintenance gang's tool crib: a steel-mesh locker against the wall, its door held by a bolted hasp
 * ({@link #BOLTED}). You can see the tools and can't get at them; a pipe wrench backs the bolt out and it opens like
 * any container (loot: chests/level_2/tool_crib). {@link #FACING} looks away from the wall.
 */
public class ToolCribBlock extends StorageBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty BOLTED = FloorHatchBlock.BOLTED;
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 3, 15, 16, 16));

	public ToolCribBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(BOLTED, true));
	}

	@Override
	public int rows() { return 2; }

	@Override
	public SoundEvent openSound() { return SoundEvents.IRON_TRAPDOOR_OPEN; }

	@Override
	public SoundEvent closeSound() { return SoundEvents.IRON_TRAPDOOR_CLOSE; }

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!state.getValue(BOLTED) || !stack.is(Level2Items.PIPE_WRENCH)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel server) {
			server.setBlock(pos, state.setValue(BOLTED, false), Block.UPDATE_ALL);
			server.playSound(null, pos, Level2Items.WRENCH_TURN, SoundSource.BLOCKS, 1.0F, 0.8F + server.getRandom().nextFloat() * 0.2F);
			stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(BOLTED)) {
			if (level instanceof ServerLevel server) server.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.9F,
					0.8F + level.getRandom().nextFloat() * 0.2F);
			return InteractionResult.SUCCESS;
		}
		return super.useWithoutItem(state, level, pos, player, hit);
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
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, BOLTED);
	}
}
