package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Places;
import com.yeyito.backrooms.world.Level1Power;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The sector's master panel in a control room (world/Level1Landmarks CONTROL_ROOM): a grey cabinet with sixteen
 * district lamps and one big handle. Its lamps glow ({@link #LIT}) while the control room's own district has power;
 * then one throw ({@link #THROWN}) lights every district of the sector and wakes the express lift under the office
 * ({@link Level1Places#throwPanel}). Dead, the handle only clunks.
 */
public class MasterPanelBlock extends MountedBlock {
	public static final BooleanProperty LIT = BooleanProperty.create("lit");
	public static final BooleanProperty THROWN = BooleanProperty.create("thrown");

	public MasterPanelBlock(Properties properties) {
		super(Block.box(0, 0, 10, 16, 16, 16), properties);
		registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(THROWN, false));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server) || server.dimension() != Level1.LEVEL) return InteractionResult.SUCCESS;
		if (state.getValue(THROWN)) {
			server.playSound(null, pos, Level1Blocks.BREAKER_DEAD, SoundSource.BLOCKS, 0.6F, 0.8F);
			return InteractionResult.SUCCESS;
		}
		if (!Level1Power.get(server).powered(server, pos.getX(), pos.getZ())) {
			server.playSound(null, pos, Level1PlaceBlocks.PANEL_DEAD, SoundSource.BLOCKS, 1.0F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		server.setBlock(pos, state.setValue(THROWN, true).setValue(LIT, true), Block.UPDATE_ALL);
		server.playSound(null, pos, Level1PlaceBlocks.PANEL_THROW, SoundSource.BLOCKS, 1.6F, 1.0F);
		Level1Places.throwPanel(server, pos);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LIT, THROWN);
	}
}
