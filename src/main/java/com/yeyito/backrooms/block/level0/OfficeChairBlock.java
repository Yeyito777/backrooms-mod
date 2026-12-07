package com.yeyito.backrooms.block.level0;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.yeyito.backrooms.entity.SeatEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A swivel office chair on a five-star base. FACING is where the seat faces (towards the player who placed it).
 * Using it sits you down facing that way ({@link SeatEntity}); sneak to stand up.
 */
public class OfficeChairBlock extends HorizontalDirectionalBlock {
	/** Top of the cushion above the block's bottom: where a sitter's seat goes. */
	public static final double SEAT_HEIGHT = 9.5 / 16;

	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
			Block.box(1, 0, 1, 15, 3, 15),          // base and casters
			Block.box(6.5, 3, 6.5, 9.5, 6, 9.5),    // gas lift
			Block.box(2, 6, 2, 14, 9.5, 14),        // seat
			Block.box(3, 9.5, 12.5, 13, 16, 14.5),  // back rest
			Block.box(0, 6, 5, 2, 12, 11),          // arm rests
			Block.box(14, 6, 5, 16, 12, 11)));

	public OfficeChairBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player.isSecondaryUseActive() || player.isPassenger()) return InteractionResult.PASS;
		if (level instanceof ServerLevel server) SeatEntity.sit(server, pos, state, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}
}
