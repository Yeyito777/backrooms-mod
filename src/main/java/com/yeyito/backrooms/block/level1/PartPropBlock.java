package com.yeyito.backrooms.block.level1;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * One cell of a prop bigger than a block (a dead forklift, a scissor lift), {@link #PART} saying which; the generator
 * places the parts together (Level1Details). Shapes are given facing north, one per part. {@code use}: a sound it makes
 * when used (the forklift's horn), or none.
 */
public class PartPropBlock extends HorizontalDirectionalBlock {
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
	private final List<Map<Direction, VoxelShape>> shapes = new ArrayList<>();
	private final @Nullable SoundEvent use;

	public PartPropBlock(Properties properties, @Nullable SoundEvent use, VoxelShape... north) {
		super(properties);
		this.use = use;
		for (VoxelShape s : north) shapes.add(Shapes.rotateHorizontal(s));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (use == null) return InteractionResult.PASS;
		if (level instanceof ServerLevel server) server.playSound(null, pos, use, SoundSource.BLOCKS, 1.5F, 1.0F);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int p = Math.min(state.getValue(PART), shapes.size() - 1);
		return shapes.get(p).get(state.getValue(FACING));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}
}
