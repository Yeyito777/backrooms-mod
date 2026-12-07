package dev.backrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A recessed troffer that sits in the ceiling grid in place of a ceiling tile; the recess opens downwards. */
public class FluorescentLightBlock extends Block {
	private static final VoxelShape SHAPE = Shapes.or(
			Block.box(0, 4, 0, 16, 16, 16),
			Block.box(0, 0, 0, 16, 4, 2), Block.box(0, 0, 14, 16, 4, 16),
			Block.box(0, 0, 2, 2, 4, 14), Block.box(14, 0, 2, 16, 4, 14));

	public FluorescentLightBlock(Properties props) {
		super(props);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}
}
