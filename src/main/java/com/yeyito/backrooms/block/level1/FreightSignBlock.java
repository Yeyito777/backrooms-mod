package com.yeyito.backrooms.block.level1;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A stencilled FREIGHT plate on a pillar: the descent pictogram and an arrow pointing the way to the sector's lift. */
public class FreightSignBlock extends MountedBlock {
	public enum Arrow implements StringRepresentable {
		LEFT, RIGHT;

		@Override
		public String getSerializedName() {
			return this == LEFT ? "left" : "right";
		}
	}

	public static final EnumProperty<Arrow> ARROW = EnumProperty.create("arrow", Arrow.class);

	public FreightSignBlock(Properties properties) {
		super(Block.box(0, 2, 15, 16, 14, 16), properties);
		registerDefaultState(defaultBlockState().setValue(ARROW, Arrow.RIGHT));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(ARROW);
	}
}
