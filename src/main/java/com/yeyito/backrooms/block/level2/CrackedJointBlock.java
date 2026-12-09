package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.item.BackroomsItems;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rusted, cracked joint in a line's ceiling pipe. While its line is live ({@link #LIVE}, kept by Level2Pressure) it
 * hisses and then jets a curtain of steam down across the tunnel. A pipe patch seals it for good ({@link #PATCHED});
 * plumber's tape wrapped round it holds for {@link #TAPE_TICKS} ({@link #TAPED}), then blows off with a pop.
 */
public class CrackedJointBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final BooleanProperty LIVE = BooleanProperty.create("live");
	public static final BooleanProperty PATCHED = BooleanProperty.create("patched");
	public static final BooleanProperty TAPED = BooleanProperty.create("taped");
	/** How long plumber's tape holds a joint: three minutes. */
	public static final int TAPE_TICKS = 3 * 60 * 20;
	private static final Map<Direction.Axis, VoxelShape> SHAPES = Shapes.rotateHorizontalAxis(Block.box(4, 4, 0, 12, 12, 16));

	public CrackedJointBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LineColour.LINES, LineColour.RED)
				.setValue(LIVE, false).setValue(PATCHED, false).setValue(TAPED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, LineColour.LINES, LIVE, PATCHED, TAPED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(AXIS));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
	}

	/** Patched or taped: it can't jet, and nothing gets out through it. */
	public static boolean sealed(BlockState state) {
		return state.getValue(PATCHED) || state.getValue(TAPED);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(com.yeyito.backrooms.item.Level2Items.PLUMBERS_TAPE) && !sealed(state)) {
			if (level instanceof ServerLevel server) {
				server.setBlock(pos, state.setValue(TAPED, true).setValue(LIVE, false), Block.UPDATE_CLIENTS);
				server.scheduleTick(pos, this, TAPE_TICKS);
				server.playSound(null, pos, com.yeyito.backrooms.item.Level2Items.TAPE_WRAP, SoundSource.BLOCKS, 1.0F, 0.9F + server.getRandom().nextFloat() * 0.2F);
				stack.consume(1, player);
			}
			return InteractionResult.SUCCESS;
		}
		if (!stack.is(BackroomsItems.PIPE_PATCH) || state.getValue(PATCHED)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel) {
			level.setBlock(pos, state.setValue(PATCHED, true).setValue(TAPED, false).setValue(LIVE, false), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, Level2Blocks.PATCH_SOUND, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	/** The tape gives: the joint is open again (Level2Pressure makes it live on its next step if the line is up). */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(TAPED)) return;
		level.setBlock(pos, state.setValue(TAPED, false), Block.UPDATE_CLIENTS);
		level.playSound(null, pos, com.yeyito.backrooms.item.Level2Items.TAPE_POP, SoundSource.BLOCKS, 1.0F, 0.9F + random.nextFloat() * 0.2F);
		level.sendParticles(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.03);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIVE) || random.nextInt(3) != 0) return;
		double x = pos.getX() + 0.5, y = pos.getY() + 0.35, z = pos.getZ() + 0.5;
		level.addParticle(ParticleTypes.WHITE_SMOKE, x + (random.nextDouble() - 0.5) * 0.4, y, z + (random.nextDouble() - 0.5) * 0.4,
				(random.nextDouble() - 0.5) * 0.02, -0.02, (random.nextDouble() - 0.5) * 0.02);
	}
}
