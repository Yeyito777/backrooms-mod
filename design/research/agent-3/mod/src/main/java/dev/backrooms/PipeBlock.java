package dev.backrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Plain pipe; leaking=true drips water from its joint. */
public class PipeBlock extends BasePipeBlock {
	public static final BooleanProperty LEAKING = BooleanProperty.create("leaking");
	public static final EnumProperty<PipeJoint> JOINT = EnumProperty.create("joint", PipeJoint.class);
	/** Straight runs get a coupling collar every this many blocks. */
	private static final int COLLAR_EVERY = 4;

	public PipeBlock(Properties props) {
		super(props);
		registerDefaultState(defaultBlockState().setValue(LEAKING, false).setValue(JOINT, PipeJoint.FITTING));
	}

	@Override
	public BlockState connect(BlockGetter level, BlockPos pos, BlockState state, Direction hint) {
		state = super.connect(level, pos, state, hint);
		Direction.Axis axis = straightAxis(state);
		PipeJoint joint;
		if (axis == null) joint = PipeJoint.FITTING;
		else if (state.getValue(LEAKING) || Math.floorMod(pos.get(axis), COLLAR_EVERY) == 0) joint = PipeJoint.COLLAR;
		else joint = PipeJoint.STRAIGHT;
		return state.setValue(JOINT, joint);
	}

	/** The axis of a plain straight length (exactly two connections, opposite each other), else null. */
	public static Direction.Axis straightAxis(BlockState state) {
		Direction.Axis axis = null;
		int count = 0;
		for (Direction d : Direction.values()) {
			if (state.getValue(SIDES.get(d)) != PipeSide.NONE) {
				count++;
				if (axis == null) axis = d.getAxis();
				else if (axis != d.getAxis()) return null;
			}
		}
		return count == 2 ? axis : null;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LEAKING, JOINT);
	}

	/** Where the leak hangs, in model units; mirrors the drip element choice in the blockstate. */
	public static double[] dripPoint(BlockState state) {
		if (state.getValue(JOINT) == PipeJoint.FITTING) return new double[]{8, 3.0, 8};
		Direction.Axis axis = straightAxis(state);
		if (axis == Direction.Axis.Y) return new double[]{8, 6.0, 3.5};
		return new double[]{8, 3.0, 8};
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LEAKING) || random.nextInt(3) != 0) return;
		double[] p = dripPoint(state);
		level.addParticle(ParticleTypes.DRIPPING_WATER,
				pos.getX() + p[0] / 16.0, pos.getY() + p[1] / 16.0, pos.getZ() + p[2] / 16.0, 0, 0, 0);
	}
}
