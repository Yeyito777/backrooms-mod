package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.world.Levels;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Level 0's way out (design/LOOP.md): a wall column worn thin, with the wallpaper peeling off it like any decayed wall.
 * People can walk into it, and doing so noclips them down into Level 1; everything else meets a wall. It warbles faintly
 * now and then; when the listener's sanity is low it bleeds crimson dust and warbles louder (the client sets
 * {@link #revealed}). BASE is the baseboard row.
 */
public class ThinWallBlock extends Block {
	public static final BooleanProperty BASE = BooleanProperty.create("base");
	/** Client: whether the local player's mind is far enough gone to see thin walls. */
	public static BooleanSupplier revealed = () -> false;
	/** Client: told about each thin wall that bled where the local player could see it (KnownExits). */
	public static java.util.function.Consumer<BlockPos> seen = pos -> {};
	private static final DustParticleOptions BLOOD = new DustParticleOptions(0x8A1A1E, 1.6F);

	public ThinWallBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BASE, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BASE);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return context instanceof EntityCollisionContext e && e.getEntity() instanceof Player p && !p.isSpectator() ? Shapes.empty() : Shapes.block();
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (entity instanceof ServerPlayer player && Levels.descend(player)) {
			level.playSound(null, pos, Level0Exits.NOCLIP, SoundSource.BLOCKS, 1.0F, 1.0F);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		boolean shown = revealed.getAsBoolean();
		if (random.nextInt(shown ? 6 : 50) == 0) {
			level.playLocalSound(pos, Level0Exits.WARBLE, SoundSource.AMBIENT, shown ? 0.9F : 0.3F, 0.8F + random.nextFloat() * 0.3F, false);
		}
		if (!shown) return;
		seen.accept(pos);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (!level.getBlockState(pos.relative(d)).isAir()) continue;
			for (int i = 0; i < 3; i++) {
			double x = pos.getX() + 0.5 + d.getStepX() * 0.52 + (d.getStepX() == 0 ? random.nextDouble() - 0.5 : 0);
			double z = pos.getZ() + 0.5 + d.getStepZ() * 0.52 + (d.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0);
			double y = pos.getY() + random.nextDouble();
			level.addParticle(BLOOD, x, y, z, d.getStepX() * 0.02, -0.01, d.getStepZ() * 0.02);
			}
		}
	}

	@Override
	protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) {
		return false;
	}
}
