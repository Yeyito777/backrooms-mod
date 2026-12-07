package com.yeyito.backroomsl1;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A caged industrial lamp hanging from the block above. Its bulb texture flickers on its own
 * (three irregular schedules picked per position); on top of that the lamp really dips its
 * light now and then: {@code lit} goes false for a few ticks on an irregular schedule.
 */
public class CagedLampBlock extends Block {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final int LIGHT_ON = 14;
	public static final int LIGHT_DIPPED = 6;
	private static final VoxelShape SHAPE = Block.column(12.0, 2.0, 16.0);

	public CagedLampBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, true));
	}

	public static int lightLevel(BlockState state) {
		return state.getValue(LIT) ? LIGHT_ON : LIGHT_DIPPED;
	}

	/** Ticks until the next change: long steady stretches, short dips, sometimes a double flicker. */
	static int nextDelay(boolean litNow, RandomSource random) {
		if (litNow) {
			return random.nextFloat() < 0.3F ? 2 + random.nextInt(5) : 120 + random.nextInt(1100);
		}
		return 2 + random.nextInt(7);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState();
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return hasCeiling(level, pos);
	}

	/** Same rule as a hanging lantern: the block above must hold up the centre of its underside. */
	static boolean hasCeiling(BlockGetter level, BlockPos pos) {
		BlockPos above = pos.above();
		BlockState ceiling = level.getBlockState(above);
		return !ceiling.is(BlockTags.UNSTABLE_BOTTOM_CENTER)
				&& ceiling.isFaceSturdy(level, above, Direction.DOWN, SupportType.CENTER);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		if (direction == Direction.UP && !state.canSurvive(level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!oldState.is(this)) {
			level.scheduleTick(pos, this, nextDelay(true, level.getRandom()));
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean lit = state.getValue(LIT);
		level.setBlock(pos, state.setValue(LIT, !lit), Block.UPDATE_ALL);
		level.scheduleTick(pos, this, nextDelay(!lit, random));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
