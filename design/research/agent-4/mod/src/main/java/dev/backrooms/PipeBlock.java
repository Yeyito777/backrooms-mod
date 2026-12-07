package dev.backrooms;

import java.util.EnumMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One pipe block that joins itself up. Each side is NONE, PIPE/JOINT (a neighbouring pipe, or a valve/gauge whose pipe
 * runs along that axis) or WALL (the pipe runs into a sturdy block face). A pipe-to-pipe side is a flanged JOINT when
 * either block is a fitting, a valve/gauge or leaking; two plain straight sections just continue as one long pipe. Walls are only entered where the pipe would
 * otherwise end: a dead end continues straight into the wall behind it, and a lone pipe spans the nearest walls
 * (vertical first). FITTING marks every shape that is not a plain straight run (elbows, tees, crosses, ends), which
 * the model draws as a cast junction body. LEAKING is set by hand and makes the first joint drip.
 */
public class PipeBlock extends Block {
	public static final Map<Direction, EnumProperty<PipeConnection>> SIDES = new EnumMap<>(Direction.class);
	public static final BooleanProperty FITTING = BooleanProperty.create("fitting");
	public static final BooleanProperty LEAKING = BooleanProperty.create("leaking");
	private static final Direction[] LEAK_ORDER = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};
	private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();
	private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
	private static final VoxelShape BODY = Block.box(4, 4, 4, 12, 12, 12);
	private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class);

	static {
		for (Direction d : Direction.values()) {
			SIDES.put(d, EnumProperty.create(d.getSerializedName(), PipeConnection.class));
		}
		ARMS.put(Direction.DOWN, Shapes.or(Block.box(5, 0, 5, 11, 5, 11), Block.box(3, 0, 3, 13, 1, 13)));
		ARMS.put(Direction.UP, Shapes.or(Block.box(5, 11, 5, 11, 16, 11), Block.box(3, 15, 3, 13, 16, 13)));
		ARMS.put(Direction.NORTH, Shapes.or(Block.box(5, 5, 0, 11, 11, 5), Block.box(3, 3, 0, 13, 13, 1)));
		ARMS.put(Direction.SOUTH, Shapes.or(Block.box(5, 5, 11, 11, 11, 16), Block.box(3, 3, 15, 13, 13, 16)));
		ARMS.put(Direction.WEST, Shapes.or(Block.box(0, 5, 5, 5, 11, 11), Block.box(0, 3, 3, 1, 13, 13)));
		ARMS.put(Direction.EAST, Shapes.or(Block.box(11, 5, 5, 16, 11, 11), Block.box(15, 3, 3, 16, 13, 13)));
	}

	public PipeBlock(BlockBehaviour.Properties properties) {
		super(properties);
		BlockState state = stateDefinition.any().setValue(FITTING, true).setValue(LEAKING, false);
		for (EnumProperty<PipeConnection> side : SIDES.values()) state = state.setValue(side, PipeConnection.NONE);
		registerDefaultState(state);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		for (EnumProperty<PipeConnection> side : SIDES.values()) builder.add(side);
		builder.add(FITTING, LEAKING);
	}

	/** True if the block next to a pipe, in direction {@code dir}, carries pipe along that direction. */
	public static boolean carriesPipe(BlockState neighbour, Direction dir) {
		if (neighbour.getBlock() instanceof PipeBlock) return true;
		return neighbour.getBlock() instanceof InlinePipeBlock
				&& neighbour.getValue(InlinePipeBlock.AXIS) == dir.getAxis();
	}

	private static boolean isWall(BlockGetter level, BlockPos pos, Direction dir) {
		BlockPos at = pos.relative(dir);
		BlockState neighbour = level.getBlockState(at);
		return !carriesPipe(neighbour, dir) && neighbour.isFaceSturdy(level, at, dir.getOpposite());
	}

	/** True for blocks whose pipe ends carry a flange: fittings (elbows, tees, ends), leaking sections, valves, gauges. */
	private static boolean flanged(BlockState s) {
		if (s.getBlock() instanceof InlinePipeBlock) return true;
		return s.getBlock() instanceof PipeBlock && (s.getValue(FITTING) || s.getValue(LEAKING));
	}

	/** Recomputes every derived property of a pipe at {@code pos} from its six neighbours. */
	public static BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
		Map<Direction, PipeConnection> sides = new EnumMap<>(Direction.class);
		int pipes = 0;
		Direction only = null;
		for (Direction d : Direction.values()) {
			boolean pipe = carriesPipe(level.getBlockState(pos.relative(d)), d);
			sides.put(d, pipe ? PipeConnection.PIPE : PipeConnection.NONE);
			if (pipe) {
				pipes++;
				only = d;
			}
		}
		if (pipes == 1 && isWall(level, pos, only.getOpposite())) {
			sides.put(only.getOpposite(), PipeConnection.WALL);
		} else if (pipes == 0) {
			for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z}) {
				Direction neg = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE);
				Direction posDir = neg.getOpposite();
				boolean a = isWall(level, pos, neg), b = isWall(level, pos, posDir);
				if (a) sides.put(neg, PipeConnection.WALL);
				if (b) sides.put(posDir, PipeConnection.WALL);
				if (a || b) break;
			}
		}
		int count = 0;
		Direction first = null;
		for (Direction d : Direction.values()) {
			if (sides.get(d).connected()) {
				count++;
				if (first == null) first = d;
			}
		}
		boolean straight = count == 2 && sides.get(first.getOpposite()).connected();
		boolean selfFlanged = !straight || state.getValue(LEAKING);
		for (Direction d : Direction.values()) {
			if (sides.get(d) == PipeConnection.PIPE
					&& (selfFlanged || flanged(level.getBlockState(pos.relative(d))))) {
				sides.put(d, PipeConnection.JOINT);
			}
		}
		for (Direction d : Direction.values()) state = state.setValue(SIDES.get(d), sides.get(d));
		return state.setValue(FITTING, !straight);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return connect(defaultBlockState(), context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
		return connect(state, level, pos);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.computeIfAbsent(state, s -> {
			VoxelShape shape = s.getValue(FITTING) ? BODY : CORE;
			for (Direction d : Direction.values()) {
				if (s.getValue(SIDES.get(d)).connected()) shape = Shapes.or(shape, ARMS.get(d));
			}
			return shape;
		});
	}

	/** Water drips from the first pipe-to-pipe joint (east, south, west, north), or from the upper joint of a riser. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LEAKING)) return;
		for (Direction d : LEAK_ORDER) {
			if (state.getValue(SIDES.get(d)) == PipeConnection.JOINT) {
				double x = pos.getX() + 0.5 + d.getStepX() * 0.5;
				double z = pos.getZ() + 0.5 + d.getStepZ() * 0.5;
				level.addParticle(ParticleTypes.DRIPPING_WATER, x, pos.getY() + 1.0 / 16.0, z, 0, 0, 0);
				return;
			}
		}
		if (state.getValue(SIDES.get(Direction.UP)) == PipeConnection.JOINT) {
			level.addParticle(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5, pos.getY() + 11.0 / 16.0,
					pos.getZ() + 12.0 / 16.0, 0, 0, 0);
		}
	}
}
