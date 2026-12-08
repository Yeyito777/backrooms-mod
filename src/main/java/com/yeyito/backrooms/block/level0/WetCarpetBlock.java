package com.yeyito.backrooms.block.level0;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Soaked carpet. {@link #STANDING}: a film of standing water lies on it (the wettest parts of flooded regions). The
 * film is only a translucent plane just above the carpet; you walk on the carpet under it.
 */
public class WetCarpetBlock extends Block {
	public static final BooleanProperty STANDING = BooleanProperty.create("standing");

	public WetCarpetBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(STANDING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STANDING);
	}
}
