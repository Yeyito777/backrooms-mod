package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.item.Level2Items;
import com.yeyito.backrooms.world.Level2Layout;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A gate valve set into a line's ceiling pipe out in the tunnels, its handwheel long gone: a bare square stem under a
 * painted bonnet. The portable valve handle fits the stem and turns the whole line live or dead from here
 * (Level2Pressure.turnLine), as its wheel would; bare hands can't shift it.
 */
public class GateValveBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	private static final Map<Direction.Axis, VoxelShape> SHAPES = Shapes.rotateHorizontalAxis(
			Shapes.or(Block.box(5, 5, 0, 11, 11, 16), Block.box(4, 1, 4, 12, 12, 12)));

	public GateValveBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LineColour.LINES, LineColour.RED));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, LineColour.LINES);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(AXIS));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(Level2Items.PORTABLE_VALVE_HANDLE)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel server) turn(server, pos, state);
		return InteractionResult.SUCCESS;
	}

	/** The handle on the stem: the line this valve sits on turns. Returns whether it's live now (false if it's on no line). */
	public static boolean turn(ServerLevel level, BlockPos pos, BlockState state) {
		Level2Layout layout = Level2Pressure.layout(level);
		boolean live = false;
		if (layout != null) {
			Level2Layout.Sector s = layout.sectorAt(pos.getX(), pos.getZ());
			int line = Level2Pressure.lineOfColour(s, state.getValue(LineColour.LINES).ordinal());
			if (line >= 0 && Level2Pressure.chained(level, s, line)) {
				// a chain round the line's wheel holds the whole line: the handle seats, the stem won't give
				level.playSound(null, pos, Level2Items.HANDLE_FIT, SoundSource.BLOCKS, 0.9F, 1.0F);
				level.playSound(null, pos, Level2Blocks.VALVE_STUCK, SoundSource.BLOCKS, 0.8F, 0.85F);
				return Level2Pressure.get(level).live(s, line);
			}
			if (line >= 0) live = Level2Pressure.turnLine(level, s, line);
		}
		level.playSound(null, pos, Level2Items.HANDLE_FIT, SoundSource.BLOCKS, 0.9F, 1.0F);
		level.playSound(null, pos, Level2Blocks.VALVE_TURN, SoundSource.BLOCKS, 1.0F, live ? 0.95F : 0.8F);
		return live;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) level.playSound(null, pos, Level2Blocks.VALVE_STUCK, SoundSource.BLOCKS, 0.7F, 1.1F + level.getRandom().nextFloat() * 0.2F);
		return InteractionResult.SUCCESS;
	}
}
