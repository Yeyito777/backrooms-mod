package dev.backrooms;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pipe that links to neighbouring pipes and fittings on all six sides. A pipe end (at most one pipe link) also runs
 * into an adjacent solid wall, preferring the wall straight ahead. FITTING is false only on plain straight runs; every
 * other shape (ends, elbows, tees, crosses) shows a cast junction body with bolted flanges.
 */
public class PipeBlock extends Block {
	public enum Link implements StringRepresentable {
		NONE, PIPE, WALL;
		@Override public String getSerializedName() { return name().toLowerCase(); }
	}

	public static final Map<Direction, EnumProperty<Link>> LINKS = new EnumMap<>(Direction.class);
	static {
		for (Direction d : Direction.values()) LINKS.put(d, EnumProperty.create(d.getSerializedName(), Link.class));
	}
	public static final BooleanProperty FITTING = BooleanProperty.create("fitting");
	private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();

	public PipeBlock(Properties props) {
		super(props);
		BlockState s = stateDefinition.any().setValue(FITTING, true);
		for (EnumProperty<Link> p : LINKS.values()) s = s.setValue(p, Link.NONE);
		registerDefaultState(s);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		LINKS.values().forEach(builder::add);
		builder.add(FITTING);
	}

	/** Whether the block at pos accepts a pipe arriving from direction `from` (the side of that block facing us). */
	static boolean acceptsPipe(BlockState state, Direction from) {
		if (state.getBlock() instanceof PipeBlock) return true;
		if (state.getBlock() instanceof FittingBlock) return state.getValue(FittingBlock.AXIS) == from.getAxis();
		return false;
	}

	protected boolean alwaysFitting() { return false; }

	public BlockState compute(BlockGetter level, BlockPos pos) {
		Map<Direction, Link> links = new EnumMap<>(Direction.class);
		int pipes = 0;
		Direction only = null;
		for (Direction d : Direction.values()) {
			BlockState n = level.getBlockState(pos.relative(d));
			boolean p = acceptsPipe(n, d.getOpposite());
			links.put(d, p ? Link.PIPE : Link.NONE);
			if (p) { pipes++; only = d; }
		}
		if (pipes <= 1) {
			Direction[] order = only != null
					? new Direction[]{only.getOpposite()}
					: new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN};
			for (Direction d : order) {
				BlockPos np = pos.relative(d);
				BlockState n = level.getBlockState(np);
				if (!(n.getBlock() instanceof PipeBlock) && !(n.getBlock() instanceof FittingBlock)
						&& n.isFaceSturdy(level, np, d.getOpposite())) {
					links.put(d, Link.WALL);
					break;
				}
			}
		}
		int count = 0;
		Direction any = null;
		BlockState s = defaultBlockState();
		for (Direction d : Direction.values()) {
			s = s.setValue(LINKS.get(d), links.get(d));
			if (links.get(d) != Link.NONE) { count++; any = d; }
		}
		boolean straight = count == 2 && links.get(any.getOpposite()) != Link.NONE;
		return s.setValue(FITTING, alwaysFitting() || !straight);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return compute(ctx.getLevel(), ctx.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction dir, BlockPos npos, BlockState neighbour, RandomSource random) {
		return compute(level, pos);
	}

	/** Blocks placed by /fill or /setblock skip getStateForPlacement; fix them up one tick later. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (!level.isClientSide() && !old.is(this)) level.scheduleTick(pos, this, 1);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		BlockState next = compute(level, pos);
		if (next != state) level.setBlock(pos, next, Block.UPDATE_ALL);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPES.computeIfAbsent(state, s -> {
			VoxelShape shape = s.getValue(FITTING) ? Block.box(4, 4, 4, 12, 12, 12) : Block.box(5, 5, 5, 11, 11, 11);
			for (Direction d : Direction.values()) {
				if (s.getValue(LINKS.get(d)) == Link.NONE) continue;
				shape = Shapes.or(shape, switch (d) {
					case NORTH -> Block.box(5, 5, 0, 11, 11, 5);
					case SOUTH -> Block.box(5, 5, 11, 11, 11, 16);
					case WEST -> Block.box(0, 5, 5, 5, 11, 11);
					case EAST -> Block.box(11, 5, 5, 16, 11, 11);
					case DOWN -> Block.box(5, 0, 5, 11, 5, 11);
					case UP -> Block.box(5, 11, 5, 11, 16, 11);
				});
			}
			return shape;
		});
	}
}
