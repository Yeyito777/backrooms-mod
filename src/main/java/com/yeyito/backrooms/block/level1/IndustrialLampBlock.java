package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Power;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pendant warehouse lamp hanging on a chain. In Level 1 it follows its district's power: a scheduled tick makes it
 * match {@link Level1Power} (lighting with a ballast strike), which is how a breaker's power sweeps across a district.
 */
public class IndustrialLampBlock extends Block {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final VoxelShape SHAPE = Block.box(1, 6, 1, 15, 16, 15);

	public IndustrialLampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, true));
	}

	public static int light(BlockState state) {
		return state.getValue(LIT) ? 15 : 0;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.dimension() != Level1.LEVEL) return;
		boolean want = Level1Power.get(level).powered(level, pos.getX(), pos.getZ());
		if (want == state.getValue(LIT)) return;
		level.setBlock(pos, state.setValue(LIT, want), Block.UPDATE_CLIENTS);
		if (want && random.nextInt(3) == 0) {
			level.playSound(null, pos, Level1Blocks.LAMP_STRIKE, SoundSource.BLOCKS, 0.7F, 0.9F + random.nextFloat() * 0.2F);
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}
}
