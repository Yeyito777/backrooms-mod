package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Power;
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
		if (state.getValue(RUNNING) == power) return;
		level.setBlock(pos, state.setValue(RUNNING, power), Block.UPDATE_ALL);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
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
