package com.yeyito.backrooms.block.level2;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A painted steam pipe that joins its neighbours on any of the six sides (like a chorus plant). The generator sets the
 * joins from the layout and nothing changes them afterwards, so a run that ends turning up into the ceiling stays that
 * way. Placed by hand, it joins pipes of its colour around it. Drips now and then.
 */
public class SteamPipeBlock extends Block {
	public static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;
	private final Map<Integer, VoxelShape> shapes = new HashMap<>();
	private final double radius;

	public SteamPipeBlock(Properties properties, double radius) {
		super(properties);
		this.radius = radius;
		BlockState s = stateDefinition.any().setValue(LineColour.PROPERTY, LineColour.GREY);
		for (BooleanProperty p : SIDES.values()) s = s.setValue(p, false);
		registerDefaultState(s);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LineColour.PROPERTY);
		SIDES.values().forEach(builder::add);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int mask = 0;
		for (Direction d : Direction.values()) if (state.getValue(SIDES.get(d))) mask |= 1 << d.ordinal();
		return shapes.computeIfAbsent(mask, this::shape);
	}

	private VoxelShape shape(int mask) {
		double lo = 8 - radius, hi = 8 + radius;
		VoxelShape s = Block.box(lo, lo, lo, hi, hi, hi);
		for (Direction d : Direction.values()) {
			if ((mask & 1 << d.ordinal()) == 0) continue;
			s = Shapes.or(s, switch (d) {
				case DOWN -> Block.box(lo, 0, lo, hi, lo, hi);
				case UP -> Block.box(lo, hi, lo, hi, 16, hi);
				case NORTH -> Block.box(lo, lo, 0, hi, hi, lo);
				case SOUTH -> Block.box(lo, lo, hi, hi, hi, 16);
				case WEST -> Block.box(0, lo, lo, lo, hi, hi);
				case EAST -> Block.box(hi, lo, lo, 16, hi, hi);
			});
		}
		return s;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState s = defaultBlockState();
		LineColour colour = LineColour.GREY;
		Level level = context.getLevel();
		for (Direction d : Direction.values()) {
			BlockState n = level.getBlockState(context.getClickedPos().relative(d));
			if (n.getBlock() instanceof SteamPipeBlock) {
				s = s.setValue(SIDES.get(d), true);
				colour = n.getValue(LineColour.PROPERTY);
			}
		}
		if (!s.getValue(SIDES.get(Direction.EAST)) && !s.getValue(SIDES.get(Direction.WEST)) && !s.getValue(SIDES.get(Direction.NORTH))
				&& !s.getValue(SIDES.get(Direction.SOUTH)) && !s.getValue(SIDES.get(Direction.UP)) && !s.getValue(SIDES.get(Direction.DOWN))) {
			Direction.Axis axis = context.getHorizontalDirection().getAxis();
			s = s.setValue(SIDES.get(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)), true)
					.setValue(SIDES.get(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE)), true);
		}
		return s.setValue(LineColour.PROPERTY, colour);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(260) == 0 && level.getBlockState(pos.below()).isAir()) {
			level.addParticle(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.5 - radius / 16,
					pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0, 0);
		}
	}
}
