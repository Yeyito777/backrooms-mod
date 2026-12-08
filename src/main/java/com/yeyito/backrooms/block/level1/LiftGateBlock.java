package com.yeyito.backrooms.block.level1;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of the freight lift's 3-wide collapsible gate. Closed, it is a steel scissor lattice across the cage's front;
 * open, the lattice bunches up in the {@code left} cell against the post and the rest is clear. The lift's call button
 * (FreightLiftBlockEntity) opens and closes it.
 */
public class LiftGateBlock extends MountedBlock {
	public enum Part implements StringRepresentable {
		LEFT, MIDDLE, RIGHT;

		@Override
		public String getSerializedName() {
			return name().toLowerCase();
		}
	}

	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	private static final Map<Direction, VoxelShape> BUNCH = Shapes.rotateHorizontal(Block.box(0, 0, 6.5, 4, 16, 9.5));

	public LiftGateBlock(Properties properties) {
		super(Block.box(0, 0, 7, 16, 16, 9), properties);
		registerDefaultState(defaultBlockState().setValue(PART, Part.MIDDLE).setValue(OPEN, false));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (!state.getValue(OPEN)) return super.getShape(state, level, pos, context);
		return state.getValue(PART) == Part.LEFT ? BUNCH.get(state.getValue(FACING)) : Shapes.empty();
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(PART, OPEN);
	}
}
