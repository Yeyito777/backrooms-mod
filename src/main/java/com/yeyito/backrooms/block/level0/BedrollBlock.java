package com.yeyito.backrooms.block.level0;

import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Flattened cardboard with a blanket on it: sleeping on it is better than carpet (Sleep: right click it to lie down;
 * SleepQuality rates it 0.85, and it keeps you off a wet floor). FACING is where the head end points.
 */
public class BedrollBlock extends FacingPropBlock {
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 0, 16, 2, 16));

	public BedrollBlock(Properties properties) {
		super(properties, SHAPES, true);
	}

	@Override
	protected boolean isPathfindable(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) {
		return true;   // creatures walk over it
	}
}
