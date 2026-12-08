package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.sleep.Sleep;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Empty cans strung on a line across the floor: anything that walks into it (a creature, a player who isn't
 * crouching) sets the cans rattling, loud enough to hear 32 blocks off, and jolts awake anyone asleep within
 * {@value #WAKE} blocks. Set one across a doorway before you sleep. FACING is the way the placer looked, so the line
 * runs across their path. Rattles at most once every 1.5 s.
 */
public class CanAlarmBlock extends FacingPropBlock {
	public static final BooleanProperty RATTLING = BlockStateProperties.TRIGGERED;
	public static final int WAKE = 24;
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 6, 16, 6, 10));

	public CanAlarmBlock(Properties properties) {
		super(properties, SHAPES, true);
		registerDefaultState(defaultBlockState().setValue(RATTLING, false));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (!(level instanceof ServerLevel server) || state.getValue(RATTLING) || !(entity instanceof LivingEntity)) return;
		if (entity instanceof Player p && (p.isShiftKeyDown() || p.isSpectator())) return;
		if (!SHAPES.get(state.getValue(FACING)).bounds().move(pos).intersects(entity.getBoundingBox())) return;
		rattle(server, pos, state);
	}

	/** The cans go off: the sound, the sleepers nearby woken, quiet again after 1.5 s. */
	public static void rattle(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(RATTLING, true), Block.UPDATE_ALL);
		level.scheduleTick(pos, state.getBlock(), 30);
		level.playSound(null, pos, Level0Workshop.CAN_ALARM_RATTLE, SoundSource.BLOCKS, 2.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		for (ServerPlayer p : level.players()) {
			if (Sleep.asleep(p) && p.blockPosition().distSqr(pos) <= WAKE * WAKE) Sleep.wake(p, true);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(RATTLING)) level.setBlock(pos, state.setValue(RATTLING, false), Block.UPDATE_ALL);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(RATTLING);
	}

	@Override
	protected boolean isPathfindable(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) {
		return true;   // creatures walk over it (that is the point of an alarm)
	}
}
