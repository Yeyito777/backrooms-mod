package com.yeyito.backrooms.block.level2.places;

import com.yeyito.backrooms.block.level1.AxisBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Rusted bars across the storm drain's mouth, daylight past them. {@link #BROKEN}: the middle bar snapped short and
 * one bent out, room for a person to get through. Water running out past them can be heard from down the tunnel.
 */
public class OutfallBarsBlock extends AxisBlock implements EntityBlock {
	public static final BooleanProperty BROKEN = BooleanProperty.create("broken");

	public OutfallBarsBlock(Properties properties) {
		super(Block.box(7, 0, 0, 9, 16, 16), properties);
		registerDefaultState(defaultBlockState().setValue(BROKEN, false));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(BROKEN) ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(BROKEN);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new PlaceSoundBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return PlaceSoundBlockEntity.ticker(level, type);
	}
}
