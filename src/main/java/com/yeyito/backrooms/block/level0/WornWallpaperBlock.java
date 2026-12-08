package com.yeyito.backrooms.block.level0;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Old regions' wallpaper. {@link #DAMP}: the row just above the baseboard, browned by rising damp up to a tide line. */
public class WornWallpaperBlock extends Block {
	public static final BooleanProperty DAMP = BooleanProperty.create("damp");

	public WornWallpaperBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(DAMP, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(DAMP);
	}
}
