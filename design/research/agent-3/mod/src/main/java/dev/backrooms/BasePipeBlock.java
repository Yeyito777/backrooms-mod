package dev.backrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * A pipe that joins every neighbouring pipe (any of the six sides). A pipe end (fewer than two pipe
 * neighbours) also runs into a solid wall, floor or ceiling beside it, preferring the side straight
 * across from its one pipe neighbour, so runs end in wall flanges instead of open stubs.
 */
public abstract class BasePipeBlock extends Block {
	public static final EnumProperty<PipeSide> NORTH = EnumProperty.create("north", PipeSide.class);
	public static final EnumProperty<PipeSide> EAST = EnumProperty.create("east", PipeSide.class);
	public static final EnumProperty<PipeSide> SOUTH = EnumProperty.create("south", PipeSide.class);
	public static final EnumProperty<PipeSide> WEST = EnumProperty.create("west", PipeSide.class);
	public static final EnumProperty<PipeSide> UP = EnumProperty.create("up", PipeSide.class);
	public static final EnumProperty<PipeSide> DOWN = EnumProperty.create("down", PipeSide.class);
	public static final Map<Direction, EnumProperty<PipeSide>> SIDES = new EnumMap<>(Map.of(
			Direction.NORTH, NORTH, Direction.EAST, EAST, Direction.SOUTH, SOUTH,
			Direction.WEST, WEST, Direction.UP, UP, Direction.DOWN, DOWN));
	/** Order in which a pipe end looks for a wall when nothing better applies. */
	private static final Direction[] WALL_ORDER = {
			Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN};

	private static final VoxelShape CORE = Block.box(4, 4, 4, 12, 12, 12);
	private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class);
	private final Map<BlockState, VoxelShape> shapeCache = new HashMap<>();

	static {
		ARMS.put(Direction.NORTH, Block.box(3, 3, 0, 13, 13, 8));
		ARMS.put(Direction.SOUTH, Block.box(3, 3, 8, 13, 13, 16));
		ARMS.put(Direction.WEST, Block.box(0, 3, 3, 8, 13, 13));
		ARMS.put(Direction.EAST, Block.box(8, 3, 3, 16, 13, 13));
		ARMS.put(Direction.DOWN, Block.box(3, 0, 3, 13, 8, 13));
		ARMS.put(Direction.UP, Block.box(3, 8, 3, 13, 16, 13));
	}

	protected BasePipeBlock(Properties props) {
		super(props);
		BlockState def = stateDefinition.any();
		for (EnumProperty<PipeSide> p : SIDES.values()) def = def.setValue(p, PipeSide.NONE);
		registerDefaultState(def);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
	}

	public static boolean isPipe(BlockState state) {
		return state.getBlock() instanceof BasePipeBlock;
	}

	/** Recomputes all six sides from the world. {@code hint} is the preferred wall side for a lone pipe. */
	public BlockState connect(BlockGetter level, BlockPos pos, BlockState state, Direction hint) {
		int pipes = 0;
		Direction onlyPipe = null;
		for (Direction d : Direction.values()) {
			boolean pipe = isPipe(level.getBlockState(pos.relative(d)));
			state = state.setValue(SIDES.get(d), pipe ? PipeSide.PIPE : PipeSide.NONE);
			if (pipe) {
				pipes++;
				onlyPipe = d;
			}
		}
		if (pipes >= 2) return state;
		Direction wall = null;
		if (pipes == 1 && isWall(level, pos, onlyPipe.getOpposite())) wall = onlyPipe.getOpposite();
		if (wall == null && pipes == 0 && hint != null && isWall(level, pos, hint)) wall = hint;
		if (wall == null) {
			for (Direction d : WALL_ORDER) {
				if (d != onlyPipe && isWall(level, pos, d)) {
					wall = d;
					break;
				}
			}
		}
		return wall == null ? state : state.setValue(SIDES.get(wall), PipeSide.WALL);
	}

	private static boolean isWall(BlockGetter level, BlockPos pos, Direction d) {
		BlockPos at = pos.relative(d);
		BlockState s = level.getBlockState(at);
		return !isPipe(s) && s.isFaceSturdy(level, at, d.getOpposite());
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return connect(ctx.getLevel(), ctx.getClickedPos(), defaultState(ctx), ctx.getClickedFace().getOpposite());
	}

	/** Non-connection properties for a freshly placed block. */
	protected BlockState defaultState(BlockPlaceContext ctx) {
		return defaultBlockState();
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		return connect(level, pos, state, currentWall(state));
	}

	/** Keeps placed-by-command pipes (/setblock, /fill) joined to what is already around them. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		super.onPlace(state, level, pos, old, moved);
		if (level.isClientSide()) return;
		BlockState joined = connect(level, pos, state, currentWall(state));
		if (joined != state) level.setBlock(pos, joined, Block.UPDATE_ALL);
	}

	private static Direction currentWall(BlockState state) {
		for (Map.Entry<Direction, EnumProperty<PipeSide>> e : SIDES.entrySet()) {
			if (state.getValue(e.getValue()) == PipeSide.WALL) return e.getKey();
		}
		return null;
	}

	protected VoxelShape extraShape(BlockState state) {
		return Shapes.empty();
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shapeCache.computeIfAbsent(state, s -> {
			VoxelShape shape = CORE;
			for (Map.Entry<Direction, EnumProperty<PipeSide>> e : SIDES.entrySet()) {
				if (s.getValue(e.getValue()) != PipeSide.NONE) shape = Shapes.or(shape, ARMS.get(e.getKey()));
			}
			return Shapes.or(shape, extraShape(s));
		});
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		BlockState out = state;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			out = out.setValue(SIDES.get(rotation.rotate(d)), state.getValue(SIDES.get(d)));
		}
		return out;
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		BlockState out = state;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			out = out.setValue(SIDES.get(mirror.mirror(d)), state.getValue(SIDES.get(d)));
		}
		return out;
	}
}
