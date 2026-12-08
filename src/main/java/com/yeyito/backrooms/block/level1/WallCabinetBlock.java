package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.block.level0.StorageBlock;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A steel cabinet bolted to a pillar, one row of slots: the fire-extinguisher cabinet (flares, gloves) and the
 * first-aid station (medical). Its back is against the pillar ({@link #FACING} looks away from it), like MountedBlock.
 */
public class WallCabinetBlock extends StorageBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private final Map<Direction, VoxelShape> shapes;

	public WallCabinetBlock(VoxelShape north, Properties properties) {
		super(properties);
		this.shapes = Shapes.rotateHorizontal(north);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	public int rows() { return 1; }

	@Override
	public SoundEvent openSound() { return SoundEvents.IRON_TRAPDOOR_OPEN; }

	@Override
	public SoundEvent closeSound() { return SoundEvents.IRON_TRAPDOOR_CLOSE; }

	@Override
	public float soundPitch() { return 1.3F; }

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(FACING));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}
}
