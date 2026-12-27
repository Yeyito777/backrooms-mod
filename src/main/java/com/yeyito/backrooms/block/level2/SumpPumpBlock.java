package com.yeyito.backrooms.block.level2;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
 * A petrol sump pump with its suction hose in the water. Pull the cord (it catches two times in three) and it runs for
 * {@link #RUN_TICKS}: the water it can reach (connected to it, within {@link #REACH} blocks, down to a block under its
 * feet) goes, top layer first, {@link #PER_STEP} blocks every {@link #STEP} ticks. Enough to empty a flooded tunnel
 * stretch in a run or two. A drained block stays drained.
 */
public class SumpPumpBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty RUNNING = BlockStateProperties.POWERED;
	public static final int RUN_TICKS = 60 * 20, STEP = 4, PER_STEP = 10, REACH = 20;
	private static final int MAX_NODES = 6000;
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(2, 0, 3, 14, 12, 13));
	/** Pump -> game time it runs out. Not saved: a pump left running when the world closes stops. */
	private static final AttachmentType<Map<Long, Long>> RUNS = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("backrooms", "pump_runs"), b -> b.initializer(HashMap::new));

	public SumpPumpBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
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
		if (level instanceof ServerLevel server) pull(server, pos, state, server.getRandom().nextInt(3) != 0);
		return InteractionResult.SUCCESS;
	}

	/** The cord: if {@code catches}, the pump starts (or runs on for a fresh minute). */
	public static void pull(ServerLevel level, BlockPos pos, BlockState state, boolean catches) {
		level.playSound(null, pos, Level2Things.PUMP_PULL, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		if (!catches) return;
		Map<Long, Long> runs = level.getAttachedOrCreate(RUNS);
		long now = level.getGameTime();
		runs.values().removeIf(until -> until <= now);   // pumps that ran out while unloaded
		runs.put(pos.asLong(), now + RUN_TICKS);
		if (!state.getValue(RUNNING)) {
			level.setBlock(pos, state.setValue(RUNNING, true), Block.UPDATE_ALL);
			level.scheduleTick(pos, state.getBlock(), STEP);
			level.playSound(null, pos, Level2Things.PUMP_START, SoundSource.BLOCKS, 1.2F, 1.0F);
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
		if (state.getValue(RUNNING)) level.getAttachedOrCreate(RUNS).remove(pos.asLong());
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(RUNNING)) return;
		Map<Long, Long> runs = level.getAttachedOrCreate(RUNS);
		Long until = runs.get(pos.asLong());
		if (until == null || until <= level.getGameTime()) {
			runs.remove(pos.asLong());
			level.setBlock(pos, state.setValue(RUNNING, false), Block.UPDATE_ALL);
			level.playSound(null, pos, Level2Things.PUMP_STOP, SoundSource.BLOCKS, 1.0F, 1.0F);
			return;
		}
		if (level.getGameTime() % 20 < STEP) level.playSound(null, pos, Level2Things.PUMP_RUN, SoundSource.BLOCKS, 1.0F, 0.95F + random.nextFloat() * 0.1F);
		int drained = drain(level, pos, PER_STEP);
		if (drained > 0) {
			Direction f = state.getValue(FACING);
			level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5 - f.getStepX() * 0.6, pos.getY() + 0.3, pos.getZ() + 0.5 - f.getStepZ() * 0.6,
					4, 0.1, 0.05, 0.1, 0.1);
		}
		level.scheduleTick(pos, this, STEP);
	}

	/** Takes away up to {@code n} of the highest water blocks connected to the pump. Returns how many went. */
	public static int drain(ServerLevel level, BlockPos pump, int n) {
		List<BlockPos> water = reach(level, pump);
		if (water.isEmpty()) return 0;
		water.sort((a, b) -> a.getY() != b.getY() ? b.getY() - a.getY() : Double.compare(b.distSqr(pump), a.distSqr(pump)));
		int k = 0;
		for (BlockPos p : water) {
			if (k >= n) break;
			BlockState st = level.getBlockState(p);
			if (st.is(Blocks.WATER)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			else if (st.hasProperty(BlockStateProperties.WATERLOGGED)) level.setBlock(p, st.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
			else continue;
			k++;
		}
		return k;
	}

	/** Water (sources and flow) connected to the cells around the pump, within REACH and from a block under it up. */
	public static List<BlockPos> reach(ServerLevel level, BlockPos pump) {
		List<BlockPos> out = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		for (Direction d : Direction.values()) queue.add(pump.relative(d));
		while (!queue.isEmpty() && seen.size() < MAX_NODES) {
			BlockPos p = queue.poll();
			if (!seen.add(p)) continue;
			if (Math.abs(p.getX() - pump.getX()) > REACH || Math.abs(p.getZ() - pump.getZ()) > REACH || p.getY() < pump.getY() - 1) continue;
			if (!level.isLoaded(p) || !level.getFluidState(p).is(FluidTags.WATER)) continue;
			out.add(p.immutable());
			for (Direction d : Direction.values()) queue.add(p.relative(d));
		}
		return out;
	}
}
