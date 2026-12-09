package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A spring relief valve on a tunnel wall, teed off a steam line (its paint says which), with a pull lever and a
 * discharge horn pointing down at the floor in front of it. Pull the lever and the line blows down through it: a roar
 * and a column of steam in front of the valve for two seconds (stand aside), then the line has no pressure for
 * {@link #VENT_TICKS}, so its joints stop jetting and its doors drop (Level2Pressure.vent), and it builds back after.
 * {@link #WEEPING} valves have a tired spring: while their line is up they lift by themselves now and then, a short
 * hiss and a plume, harmless. Hung at y = PIPE_Y - 1 on the wall ({@link #FACING} looks into the tunnel).
 */
public class ReliefValveBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty WEEPING = BooleanProperty.create("weeping");
	public static final int VENT_TICKS = 30 * 20, BLOW_TICKS = 40;
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(3, 0, 7, 13, 16, 16));
	public static SoundEvent blowSound = Level2Blocks.LEAK_JET;

	public ReliefValveBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LineColour.LINES, LineColour.RED).setValue(WEEPING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LineColour.LINES, WEEPING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	private static int[] line(ServerLevel level, BlockPos pos, BlockState state) {
		Level2Layout layout = Level2Pressure.layout(level);
		if (layout == null) return null;
		Level2Layout.Sector s = layout.sectorAt(pos.getX(), pos.getZ());
		int line = Level2Pressure.lineOfColour(s, state.getValue(LineColour.LINES).ordinal());
		return line < 0 ? null : new int[] {s.sx, s.sz, line};
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) pull(server, pos, state);
		return InteractionResult.SUCCESS;
	}

	/** The lever: if the line has pressure, it blows down. Returns whether it vented. */
	public static boolean pull(ServerLevel level, BlockPos pos, BlockState state) {
		int[] l = line(level, pos, state);
		level.playSound(null, pos, Level2Blocks.VALVE_STUCK, SoundSource.BLOCKS, 0.8F, 1.4F);
		if (l == null) return false;
		Level2Layout.Sector s = Level2Pressure.layout(level).sector(l[0], l[1]);
		if (Level2Pressure.get(level).pressure(s, l[2]) < Level2Pressure.LEAK_PRESSURE) return false;
		Level2Pressure.vent(level, s, l[2], VENT_TICKS);
		for (int t = 0; t < BLOW_TICKS; t += 2) {
			int k = t;
			com.yeyito.backrooms.block.level1.Level1Things.later(t, () -> blow(level, pos, state, k));
		}
		return true;
	}

	/** One moment of a blow-down: steam out of the horn to the floor in front of the valve; scalds anyone in it. */
	private static void blow(ServerLevel level, BlockPos pos, BlockState state, int t) {
		Direction f = state.getValue(FACING);
		double x = pos.getX() + 0.5 + f.getStepX() * 0.6, z = pos.getZ() + 0.5 + f.getStepZ() * 0.6, y = pos.getY() + 0.1;
		if (t == 0) level.playSound(null, pos, blowSound, SoundSource.BLOCKS, 2.0F, 0.7F);
		level.sendParticles(ParticleTypes.CLOUD, x, y, z, 6, 0.15, 0.05, 0.15, 0.25);
		level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y - 1, z, 4, 0.4, 0.4, 0.4, 0.05);
		if (t % 10 != 0) return;
		AABB box = new AABB(x - 0.8, pos.getY() - 3, z - 0.8, x + 0.8, pos.getY() + 0.5, z + 0.8);
		for (ServerPlayer p : level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.getBoundingBox().intersects(box)))
			Level2Pressure.scald(level, p, Level2Pressure.steam(level), 2.0F);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(WEEPING);
	}

	/** A weeping valve lifts by itself while its line is up: a hiss and a plume, no harm. */
	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int[] l = line(level, pos, state);
		if (l == null) return;
		Level2Layout.Sector s = Level2Pressure.layout(level).sector(l[0], l[1]);
		if (Level2Pressure.get(level).pressure(s, l[2]) < Level2Pressure.LEAK_PRESSURE) return;
		Direction f = state.getValue(FACING);
		level.playSound(null, pos, Level2Blocks.LEAK_HISS, SoundSource.BLOCKS, 1.0F, 1.2F + random.nextFloat() * 0.2F);
		level.sendParticles(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5 + f.getStepX() * 0.6, pos.getY(), pos.getZ() + 0.5 + f.getStepZ() * 0.6,
				12, 0.1, 0.3, 0.1, 0.03);
	}
}
