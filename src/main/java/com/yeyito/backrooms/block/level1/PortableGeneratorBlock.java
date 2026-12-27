package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A wheeled petrol generator someone left in the dark with a little fuel in it ({@link #FUEL}, minutes). Pull the cord
 * (use; it may take a couple of pulls) and it chugs into life and powers its whole district, no fuses needed, until the
 * fuel runs out or you shut it off (sneak-use); then the district falls back to its own breaker. Loud while it runs.
 */
public class PortableGeneratorBlock extends com.yeyito.backrooms.block.level0.FacingPropBlock {
	public static final BooleanProperty RUNNING = BooleanProperty.create("running");
	public static final IntegerProperty FUEL = IntegerProperty.create("fuel", 0, 4);
	/** Ticks a unit of fuel lasts: a minute. */
	public static final int MINUTE = 1200;
	private static final int CHUG = 40;

	public PortableGeneratorBlock(Properties properties) {
		super(properties, net.minecraft.world.phys.shapes.Shapes.rotateHorizontal(Block.box(1, 0, 3, 15, 12, 13)), true);
		registerDefaultState(defaultBlockState().setValue(RUNNING, false).setValue(FUEL, 3));
	}

	public static int light(BlockState s) {
		return s.getValue(RUNNING) ? 4 : 0;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		if (state.getValue(RUNNING)) {
			if (player.isSecondaryUseActive()) stop(server, pos, state);
			return InteractionResult.SUCCESS;
		}
		if (state.getValue(FUEL) == 0) {
			server.playSound(null, pos, Level1Things.GENERATOR_PULL, SoundSource.BLOCKS, 0.8F, 1.1F);
			return InteractionResult.SUCCESS;
		}
		// a cold engine catches on about every other pull
		if (server.getRandom().nextFloat() < 0.45F) {
			server.playSound(null, pos, Level1Things.GENERATOR_PULL, SoundSource.BLOCKS, 0.9F, 0.9F + server.getRandom().nextFloat() * 0.2F);
			return InteractionResult.SUCCESS;
		}
		start(server, pos, state);
		return InteractionResult.SUCCESS;
	}

	public static void start(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(RUNNING, true), Block.UPDATE_ALL);
		level.playSound(null, pos, Level1Things.GENERATOR_START, SoundSource.BLOCKS, 1.2F, 1.0F);
		level.scheduleTick(pos, state.getBlock(), CHUG);
		feed(level, pos, true);
	}

	public static void stop(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(RUNNING, false), Block.UPDATE_ALL);
		level.playSound(null, pos, Level1Things.GENERATOR_STOP, SoundSource.BLOCKS, 1.0F, 1.0F);
		feed(level, pos, false);
	}

	private static void feed(ServerLevel level, BlockPos pos, boolean on) {
		if (level.dimension() != Level1.LEVEL) return;
		Level1Power.get(level).feed(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), on, pos);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(RUNNING)) return;
		level.playSound(null, pos, Level1Things.GENERATOR_RUN, SoundSource.BLOCKS, 1.0F, 0.95F + random.nextFloat() * 0.1F);
		level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.3, pos.getY() + 0.85, pos.getZ() + 0.3, 2, 0.05, 0.05, 0.05, 0.01);
		// fuel burns by the minute, counted in chugs
		if (level.dimension() == Level1.LEVEL ? Level1Power.get(level).burn(level, pos, CHUG) : level.getGameTime() % MINUTE < CHUG) {
			int fuel = state.getValue(FUEL) - 1;
			if (fuel <= 0) {
				stop(level, pos, state.setValue(FUEL, 0));
				return;
			}
			level.setBlock(pos, state = state.setValue(FUEL, fuel), Block.UPDATE_ALL);
		}
		level.scheduleTick(pos, this, CHUG);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
		feed(level, pos, false);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(RUNNING, FUEL);
	}
}
