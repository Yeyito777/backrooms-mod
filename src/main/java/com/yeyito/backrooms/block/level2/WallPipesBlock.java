package com.yeyito.backrooms.block.level2;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Service pipes run along a tunnel wall: plain iron, canvas-lagged, copper conduit or rusted mains, never painted
 * like the three steam lines. {@link #FACING} looks away from the wall. A run ends at a flanged cap ({@link #END}; side A
 * is the facing's counter-clockwise side, B its clockwise side). Brackets and small dials now and then, and a few joints
 * weep. No collision: they hug the wall and never snag a player.
 */
public class WallPipesBlock extends HorizontalDirectionalBlock {
	public enum Kind implements StringRepresentable {
		PAIR, LAGGED, BUNDLE, MAIN;

		@Override
		public String getSerializedName() {
			return name().toLowerCase();
		}
	}

	public enum End implements StringRepresentable {
		NONE, A, B, BOTH;

		@Override
		public String getSerializedName() {
			return name().toLowerCase();
		}

		public static End of(boolean a, boolean b) {
			return a ? (b ? BOTH : A) : (b ? B : NONE);
		}
	}

	public enum Decor implements StringRepresentable {
		PLAIN, BRACKET, GAUGE;

		@Override
		public String getSerializedName() {
			return name().toLowerCase();
		}
	}

	public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
	public static final EnumProperty<End> END = EnumProperty.create("end", End.class);
	public static final EnumProperty<Decor> DECOR = EnumProperty.create("decor", Decor.class);
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 2, 7, 16, 14, 16));

	public WallPipesBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(KIND, Kind.PAIR)
				.setValue(END, End.NONE).setValue(DECOR, Decor.PLAIN));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, KIND, END, DECOR);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction face = context.getClickedFace();
		return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
	}

	/** One joint in nine weeps: a drop now and then from under the run. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (Math.floorMod(pos.getX() * 31 + pos.getZ() * 17 + pos.getY() * 7, 9) != 0 || random.nextInt(6) != 0) return;
		Direction f = state.getValue(FACING);
		double out = 0.5 - 0.22; // pipes sit against the wall: a little in from the wall face
		double x = pos.getX() + 0.5 - f.getStepX() * out + (f.getAxis() == Direction.Axis.Z ? random.nextDouble() * 0.8 - 0.4 : 0);
		double z = pos.getZ() + 0.5 - f.getStepZ() * out + (f.getAxis() == Direction.Axis.X ? random.nextDouble() * 0.8 - 0.4 : 0);
		level.addParticle(ParticleTypes.DRIPPING_WATER, x, pos.getY() + 0.15, z, 0, 0, 0);
	}
}
