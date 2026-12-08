package com.yeyito.backrooms.block;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A recessed ceiling troffer; its tubes run along {@link #AXIS}. Now and then the ballast stutters: the tubes go out
 * and back on a few times over a second, sometimes staying dark for a moment before they strike again.
 *
 * <p>A lit, steady light is randomly ticking and starts a flicker with a small chance per random tick (much higher
 * where Level 0 is decayed or near a patch whose lights are already out, and all the time in a dead region). The flicker itself runs on scheduled ticks:
 * {@link #FLICKER} counts the switches still to come, so nothing ticks between flickers.
 */
public class FluorescentLightBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** Switches left in the current flicker; 0 when steady (or, unlit, waiting to strike again). */
	public static final IntegerProperty FLICKER = IntegerProperty.create("flicker", 0, 5);

	private static final Identifier FLICKER_ID = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "block.fluorescent_light.flicker");
	public static final SoundEvent FLICKER_SOUND = Registry.register(BuiltInRegistries.SOUND_EVENT, FLICKER_ID,
			SoundEvent.createVariableRangeEvent(FLICKER_ID));

	/** Chance per random tick (about once a minute per light at the default tick speed) of starting a flicker. */
	private static final float CHANCE = 1 / 80F;
	private static final float CHANCE_DECAYED = 1 / 14F;
	/** The few lights still working in a dead region stutter constantly. */
	private static final float CHANCE_DEAD = 1 / 4F;

	private static Level0Layout layout;

	public FluorescentLightBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LIT, true).setValue(FLICKER, 0));
	}

	/** Light given off: full while lit, none while the tubes are out. */
	public static int light(BlockState state) {
		return state.getValue(LIT) ? 15 : 0;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(LIT) && state.getValue(FLICKER) == 0;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (random.nextFloat() < chance(level, pos)) flicker(level, pos, state, random);
	}

	/** Starts a flicker now: the tubes cut out, then switch 1 to 5 more times; an even count ends dark for a moment. */
	public static void flicker(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		boolean dropout = random.nextFloat() < 0.3F;
		int switches = dropout ? 2 + 2 * random.nextInt(2) : 1 + 2 * random.nextInt(3);
		level.setBlock(pos, state.setValue(LIT, false).setValue(FLICKER, switches), Block.UPDATE_CLIENTS);
		level.playSound(null, pos, FLICKER_SOUND, SoundSource.BLOCKS, 1.0F, 0.9F + random.nextFloat() * 0.2F);
		level.scheduleTick(pos, state.getBlock(), 1 + random.nextInt(4));
	}

	/** Puts the light out for {@code ticks} before it strikes again (the QA's way to see it dark). */
	public static void blackout(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
		level.setBlock(pos, state.setValue(LIT, false).setValue(FLICKER, 0), Block.UPDATE_CLIENTS);
		level.scheduleTick(pos, state.getBlock(), ticks);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int left = state.getValue(FLICKER);
		boolean lit = state.getValue(LIT);
		if (left == 0) {
			if (!lit) {
				// the strike after a dropout
				level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_CLIENTS);
				level.playSound(null, pos, FLICKER_SOUND, SoundSource.BLOCKS, 0.8F, 0.95F + random.nextFloat() * 0.15F);
			}
			return;
		}
		BlockState next = state.setValue(LIT, !lit).setValue(FLICKER, left - 1);
		level.setBlock(pos, next, Block.UPDATE_CLIENTS);
		int delay;
		if (left - 1 == 0 && lit) {
			delay = 20 + random.nextInt(60); // ends dark: out for one to four seconds
		} else {
			delay = lit ? 1 + random.nextInt(4) : 2 + random.nextInt(6); // dark blips are short, lit ones a little longer
		}
		if (left - 1 > 0 || !next.getValue(LIT)) level.scheduleTick(pos, this, delay);
	}

	private static float chance(ServerLevel level, BlockPos pos) {
		if (level.dimension() != Level0.LEVEL) return CHANCE;
		Level0Layout l = layout;
		if (l == null || l.seed() != level.getSeed()) layout = l = new Level0Layout(level.getSeed());
		int x = pos.getX(), z = pos.getZ();
		if (l.weight(Level0Layout.Region.DEAD, x, z) > 0.5) return CHANCE_DEAD;
		boolean worn = l.decay(x, z) > 0.7 || l.dark(x + 6, z) || l.dark(x - 6, z) || l.dark(x, z + 6) || l.dark(x, z - 6);
		return worn ? CHANCE_DECAYED : CHANCE;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, LIT, FLICKER);
	}
}
