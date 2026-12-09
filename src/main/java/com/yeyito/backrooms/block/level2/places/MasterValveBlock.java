package com.yeyito.backrooms.block.level2.places;

import com.yeyito.backrooms.block.level1.MountedBlock;
import com.yeyito.backrooms.world.Level2Places;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The overseer's master valve: a big red wheel on a header where the sector's red, yellow and blue lines meet. It turns
 * by hand; turned open it sets every line of the sector live, and the boiler room opens ({@link Level2Places#turnMaster}).
 * It stays open.
 */
public class MasterValveBlock extends MountedBlock {
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

	public MasterValveBlock(Properties properties) {
		super(net.minecraft.world.phys.shapes.Shapes.or(Block.box(0, 5, 10, 16, 11, 16), Block.box(1, 1, 1, 15, 15, 4)), properties);
		registerDefaultState(defaultBlockState().setValue(OPEN, false));
	}

	/** Client: the valve was near enough to animate (KnownExits checks it's in plain sight). */
	public static java.util.function.Consumer<BlockPos> seen = pos -> {};

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
		seen.accept(pos);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) Level2Places.turnMaster(server, pos, state);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(OPEN);
	}
}
