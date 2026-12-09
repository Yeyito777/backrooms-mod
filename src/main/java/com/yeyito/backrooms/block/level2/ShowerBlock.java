package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.item.RagItem;
import com.yeyito.backrooms.world.Level2Heat;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A workers' shower: a head on a gooseneck from the wall at head height with a pull chain ({@link #FACING} looks into
 * the room). Pull it and cold water runs for {@link #RUN_STEPS} half seconds ({@link #RUNNING} counts down): standing
 * under it cools you for {@link Level2Heat#SHOWER_TICKS} (Level 2's heat stops doubling thirst) and soaks every rag you
 * carry. Hung one block below the ceiling on the wall; the spray falls on the cell in front of it.
 */
public class ShowerBlock extends HorizontalDirectionalBlock {
	public static final int RUN_STEPS = 40;
	public static final IntegerProperty RUNNING = IntegerProperty.create("running", 0, RUN_STEPS);
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(4, 2, 4, 12, 14, 16));

	public ShowerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, RUNNING);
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
		if (level instanceof ServerLevel server) start(server, pos, state);
		return InteractionResult.SUCCESS;
	}

	public static void start(ServerLevel level, BlockPos pos, BlockState state) {
		boolean was = state.getValue(RUNNING) > 0;
		level.setBlock(pos, state.setValue(RUNNING, RUN_STEPS), Block.UPDATE_ALL);
		level.playSound(null, pos, Level2Things.SHOWER_CHAIN, SoundSource.BLOCKS, 0.8F, 1.0F);
		if (!was) level.scheduleTick(pos, state.getBlock(), 1);
	}

	/** Where the spray falls: the column in front of the head, down to the floor. */
	public static AABB spray(BlockPos pos, Direction f) {
		BlockPos c = pos.relative(f);
		return new AABB(c.getX() + 0.1, c.getY() - 3, c.getZ() + 0.1, c.getX() + 0.9, c.getY() + 0.6, c.getZ() + 0.9);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int left = state.getValue(RUNNING);
		if (left <= 0) return;
		Direction f = state.getValue(FACING);
		double x = pos.getX() + 0.5 + f.getStepX() * 0.55, z = pos.getZ() + 0.5 + f.getStepZ() * 0.55;
		// a column of falling drops, head to floor, and the splash where it lands
		for (int k = 0; k < 4; k++) level.sendParticles(ParticleTypes.FALLING_WATER, x, pos.getY() + 0.1 - k * 0.7, z, 12, 0.16, 0.3, 0.16, 0);
		level.sendParticles(ParticleTypes.SPLASH, x, pos.getY() - 2.9, z, 14, 0.3, 0.02, 0.3, 0.05);
		if (left % 4 == 0) level.playSound(null, pos, Level2Things.SHOWER_RUN, SoundSource.BLOCKS, 0.7F, 0.95F + random.nextFloat() * 0.1F);
		for (ServerPlayer p : level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.getBoundingBox().intersects(spray(pos, f)))) {
			Level2Heat.cool(p, Level2Heat.SHOWER_TICKS);
			RagItem.soakAll(p);
			p.clearFire();
		}
		level.setBlock(pos, state.setValue(RUNNING, left - 1), Block.UPDATE_CLIENTS);
		if (left > 1) level.scheduleTick(pos, this, 10);
	}
}
