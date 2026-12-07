package com.yeyito.backrooms;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One pipe block that shapes itself from its neighbours: plain arms on straight runs, flanged arms on every fitting
 * (elbow, tee, cross, dead end) and where it plugs into a wall, and a clamp to a nearby surface on every other block of
 * a straight run.
 */
public class PipeBlock extends Block {
	public enum Conn implements StringRepresentable {
		NONE("none"), PIPE("pipe"), FLANGE("flange");
		private final String name;
		Conn(String name) { this.name = name; }
		@Override public String getSerializedName() { return name; }
	}

	public enum Mount implements StringRepresentable {
		NONE("none"), UP("up"), DOWN("down"), NORTH("north"), SOUTH("south"), EAST("east"), WEST("west");
		private final String name;
		Mount(String name) { this.name = name; }
		@Override public String getSerializedName() { return name; }
		static Mount of(Direction d) { return valueOf(d.name()); }
	}

	public static final Map<Direction, EnumProperty<Conn>> CONN = new EnumMap<>(Direction.class);
	static {
		for (Direction d : Direction.values()) CONN.put(d, EnumProperty.create(d.getSerializedName(), Conn.class));
	}
	public static final BooleanProperty LEAKING = BooleanProperty.create("leaking");
	public static final EnumProperty<Mount> MOUNT = EnumProperty.create("mount", Mount.class);

	public PipeBlock(Properties properties) {
		super(properties);
		BlockState s = stateDefinition.any().setValue(LEAKING, false).setValue(MOUNT, Mount.NONE);
		for (Direction d : Direction.values()) s = s.setValue(CONN.get(d), Conn.NONE);
		registerDefaultState(s);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		for (Direction d : Direction.values()) builder.add(CONN.get(d));
		builder.add(LEAKING, MOUNT);
	}

	/** True when the block at {@code pos} (seen from a pipe on its {@code from} side) carries pipe along that axis. */
	static boolean carriesPipe(BlockState state, Direction from) {
		if (state.getBlock() instanceof PipeBlock) return true;
		if (state.getBlock() instanceof InlinePipeFitting fitting) return fitting.pipeAxis(state) == from.getAxis();
		return false;
	}

	static boolean solid(BlockGetter level, BlockPos pos, Direction dir) {
		BlockPos n = pos.relative(dir);
		BlockState s = level.getBlockState(n);
		return !(s.getBlock() instanceof PipeBlock) && s.isFaceSturdy(level, n, dir.getOpposite());
	}

	public static BlockState shape(BlockState state, BlockGetter level, BlockPos pos) {
		EnumMap<Direction, Boolean> pipe = new EnumMap<>(Direction.class);
		int n = 0;
		for (Direction d : Direction.values()) {
			boolean p = carriesPipe(level.getBlockState(pos.relative(d)), d);
			pipe.put(d, p);
			if (p) n++;
		}
		EnumMap<Direction, Boolean> wall = new EnumMap<>(Direction.class);
		for (Direction d : Direction.values()) wall.put(d, false);
		if (n == 0) {
			for (Direction d : Direction.values()) if (solid(level, pos, d)) wall.put(d, true);
		} else if (n == 1) {
			Direction only = null;
			for (Direction d : Direction.values()) if (pipe.get(d)) only = d;
			if (solid(level, pos, only.getOpposite())) wall.put(only.getOpposite(), true);
		}
		int total = 0;
		Direction first = null;
		for (Direction d : Direction.values()) {
			if (pipe.get(d) || wall.get(d)) {
				total++;
				if (first == null) first = d;
			}
		}
		boolean straight = total == 2 && (pipe.get(first.getOpposite()) || wall.get(first.getOpposite()))
				&& !wall.get(first) && !wall.get(first.getOpposite());
		for (Direction d : Direction.values()) {
			Conn c = Conn.NONE;
			if (wall.get(d)) c = Conn.FLANGE;
			else if (pipe.get(d)) c = straight ? Conn.PIPE : Conn.FLANGE;
			state = state.setValue(CONN.get(d), c);
		}
		Mount mount = Mount.NONE;
		if (straight) {
			Direction.Axis axis = first.getAxis();
			int along = switch (axis) { case X -> pos.getX(); case Y -> pos.getY(); case Z -> pos.getZ(); };
			if ((along & 1) == 0) {
				Direction[] order = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN};
				for (Direction d : order) {
					if (d.getAxis() != axis && solid(level, pos, d)) {
						mount = Mount.of(d);
						break;
					}
				}
			}
		}
		return state.setValue(MOUNT, mount);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return shape(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return shape(state, level, pos);
	}

	/** Commands (/setblock, /fill) skip getStateForPlacement; shape the pipe once it is in the world. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
		BlockState shaped = shape(state, level, pos);
		if (shaped != state) level.setBlock(pos, shaped, 2);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		level.setBlock(pos, state.cycle(LEAKING), 3);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LEAKING) || random.nextInt(3) != 0) return;
		level.addParticle(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.08,
				pos.getY() + 3.6 / 16.0, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.08, 0, 0, 0);
	}

	private static final VoxelShape CORE = Block.box(4, 4, 4, 12, 12, 12);
	private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Direction.class);
	static {
		ARM.put(Direction.NORTH, Block.box(4.5, 4.5, 0, 11.5, 11.5, 8));
		ARM.put(Direction.SOUTH, Block.box(4.5, 4.5, 8, 11.5, 11.5, 16));
		ARM.put(Direction.WEST, Block.box(0, 4.5, 4.5, 8, 11.5, 11.5));
		ARM.put(Direction.EAST, Block.box(8, 4.5, 4.5, 16, 11.5, 11.5));
		ARM.put(Direction.DOWN, Block.box(4.5, 0, 4.5, 11.5, 8, 11.5));
		ARM.put(Direction.UP, Block.box(4.5, 8, 4.5, 11.5, 16, 11.5));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		VoxelShape shape = CORE;
		for (Direction d : Direction.values()) {
			if (state.getValue(CONN.get(d)) != Conn.NONE) shape = Shapes.or(shape, ARM.get(d));
		}
		return shape;
	}
}
