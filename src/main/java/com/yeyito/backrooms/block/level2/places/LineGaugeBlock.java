package com.yeyito.backrooms.block.level2.places;

import com.yeyito.backrooms.block.level1.MountedBlock;
import com.yeyito.backrooms.block.level2.LineColour;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A big dial on the gauge hall's wall, a band of a line's colour under it: its needle ({@link #NEEDLE}, 0-4) reads that
 * line's pressure in the sector (world/Level2Places keeps it in step). Grey ones are dead, their needles stuck.
 */
public class LineGaugeBlock extends MountedBlock {
	public static final IntegerProperty NEEDLE = IntegerProperty.create("needle", 0, 4);

	public LineGaugeBlock(Properties properties) {
		super(Block.box(1, 1, 13, 15, 15, 16), properties);
		registerDefaultState(defaultBlockState().setValue(LineColour.PROPERTY, LineColour.RED).setValue(NEEDLE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LineColour.PROPERTY, NEEDLE);
	}
}
