package com.yeyito.backrooms.block.level0;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A galvanised chain-link panel. Connects like iron bars and glass panes (to its own kind, other bars, walls and
 * solid faces). {@link #POST}: a pipe post stands where the fence ends, turns or branches, and every 4th block of a
 * straight run; {@link #TOP}: no chain-link above, so the panel gets its top rail and the post its cap.
 */
public class ChainLinkFenceBlock extends IronBarsBlock {
	public static final BooleanProperty POST = BooleanProperty.create("post");
	public static final BooleanProperty TOP = BooleanProperty.create("top");
	/** Line posts along a straight run, every this many blocks. */
	public static final int POST_SPACING = 4;

	public ChainLinkFenceBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(POST, true).setValue(TOP, true));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return withPostAndTop(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		return withPostAndTop(super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random), level, pos);
	}

	/** Sets {@link #POST} and {@link #TOP} from the connections already on {@code state} and the block above. */
	public BlockState withPostAndTop(BlockState state, BlockGetter level, BlockPos pos) {
		return state.setValue(POST, post(state, pos)).setValue(TOP, !level.getBlockState(pos.above()).is(this));
	}

	public static boolean post(BlockState state, BlockPos pos) {
		boolean n = state.getValue(NORTH), s = state.getValue(SOUTH), e = state.getValue(EAST), w = state.getValue(WEST);
		boolean straight = (n && s && !e && !w) || (e && w && !n && !s);
		return !straight || Math.floorMod(pos.getX() + pos.getZ(), POST_SPACING) == 0;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POST, TOP);
	}
}
