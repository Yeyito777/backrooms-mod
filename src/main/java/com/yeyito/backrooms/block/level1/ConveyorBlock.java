package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Landmarks;
import com.yeyito.backrooms.item.BackroomsItems;
import net.minecraft.world.entity.item.ItemEntity;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A roller-bed conveyor section, belt 10 px up. It runs on its district's power ({@link #RUNNING}, a
 * {@link Level1Power.Follower}): running, whatever stands or lies on it (players, creatures, dropped things) is carried
 * along {@link #FACING} at {@link #SPEED} blocks a tick (each side moves its own: the client its player), so you can ride
 * a line; still, it's a bench to walk along.
 */
public class ConveyorBlock extends HorizontalDirectionalBlock implements Level1Power.Follower {
	public static final BooleanProperty RUNNING = BooleanProperty.create("running");
	public static final double SPEED = 0.1;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 10, 16);

	public ConveyorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		carry(state, entity);
		// a sorting line's last section: what rides off its end drops into the sorter
		if (entity instanceof ItemEntity item && level instanceof ServerLevel server && state.getValue(RUNNING) && !next(level, pos, state)) {
			Direction f = state.getValue(FACING);
			double ahead = (item.getX() - pos.getX() - 0.5) * f.getStepX() + (item.getZ() - pos.getZ() - 0.5) * f.getStepZ();
			if (ahead > 0.3 && sortingLine(server, pos)) item.discard();
		}
	}

	/** Whether the belt goes on past this section (another section ahead of it, running the same way). */
	private static boolean next(Level level, BlockPos pos, BlockState state) {
		BlockState n = level.getBlockState(pos.relative(state.getValue(FACING)));
		return n.getBlock() instanceof ConveyorBlock && n.getValue(FACING) == state.getValue(FACING);
	}

	/** The first section of a run: nothing feeds it from behind. */
	private static boolean first(Level level, BlockPos pos, BlockState state) {
		BlockState b = level.getBlockState(pos.relative(state.getValue(FACING).getOpposite()));
		return !(b.getBlock() instanceof ConveyorBlock && b.getValue(FACING) == state.getValue(FACING));
	}

	/** Inside a sorting line (Level1Landmarks): it runs whatever the district's power, and things come along it. */
	public static boolean sortingLine(ServerLevel level, BlockPos pos) {
		if (level.dimension() != Level1.LEVEL) return false;
		Level1Landmarks.Site s = Level1.props(level.getSeed()).landmarks().at(pos.getX(), pos.getZ());
		return s != null && s.kind() == Level1Landmarks.Kind.SORTING_LINE;
	}

	/** What a sorting line carries past: mostly boxes and scrap, now and then something worth taking. */
	private static ItemStack cargo(RandomSource r) {
		float f = r.nextFloat();
		if (f < 0.45F) return new ItemStack(Level1Things.CARDBOARD_HEAP);
		if (f < 0.75F) return new ItemStack(BackroomsItems.SCRAP_METAL);
		if (f < 0.88F) return new ItemStack(BackroomsItems.CLOTH_SCRAP);
		if (f < 0.94F) return new ItemStack(BackroomsItems.DUCT_TAPE);
		if (f < 0.98F) return new ItemStack(BackroomsItems.BATTERY);
		return new ItemStack(BackroomsItems.FUSE);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(RUNNING);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		// a sorting line's feed wakes up when its chunk is about (worldgen schedules nothing)
		if (first(level, pos, state) && sortingLine(level, pos) && !level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, 20);
	}

	/** Moves an entity standing on a running belt along it, easing it toward the belt's middle line. */
	public static void carry(BlockState state, Entity entity) {
		if (!state.getValue(RUNNING)) return;
		Direction f = state.getValue(FACING);
		Vec3 v = entity.getDeltaMovement();
		double along = f.getAxis() == Direction.Axis.X ? v.x : v.z;
		double want = SPEED * (f.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : -1);
		double next = Math.abs(along) < Math.abs(want) || Math.signum(along) != Math.signum(want) ? want : along;
		entity.setDeltaMovement(f.getAxis() == Direction.Axis.X ? next : v.x, v.y, f.getAxis() == Direction.Axis.Z ? next : v.z);
	}

	@Override
	public void follow(ServerLevel level, BlockPos pos, BlockState state, boolean power) {
		if (sortingLine(level, pos)) power = true;
		if (state.getValue(RUNNING) == power) return;
		level.setBlock(pos, state.setValue(RUNNING, power), Block.UPDATE_ALL);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (sortingLine(level, pos)) {
			// the feed: something drops on every few seconds, while anyone is near enough to see it
			if (state.getValue(RUNNING) && first(level, pos, state)) {
				if (level.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 64, false) != null) {
					ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, cargo(random));
					item.setDeltaMovement(Vec3.ZERO);
					level.addFreshEntity(item);
				}
				level.scheduleTick(pos, this, 60 + random.nextInt(100));
			}
			return;
		}
		follow(level, pos, state, level.dimension() == Level1.LEVEL && Level1Power.get(level).powered(level, pos.getX(), pos.getZ()));
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		if (level instanceof ServerLevel s) s.scheduleTick(pos, this, 1);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(RUNNING) && random.nextInt(30) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, Level1Things.CONVEYOR_RUN, SoundSource.BLOCKS,
					0.25F, 0.9F + random.nextFloat() * 0.2F, false);
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, RUNNING);
	}
}
