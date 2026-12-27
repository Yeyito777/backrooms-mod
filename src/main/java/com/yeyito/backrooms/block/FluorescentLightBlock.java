package com.yeyito.backrooms.block;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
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
 *
 * <p>Tubes wear out ({@link #TUBE}): a worn one may die for good at the end of a flicker (more often where Level 0
 * is decayed), and some fixtures are already dead when the level is made. A spare fluorescent tube used on a dead
 * or flickering fixture (right click it from below) puts in a new tube: lit and steady from then on.
 */
public class FluorescentLightBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** Switches left in the current flicker; 0 when steady (or, unlit, waiting to strike again). */
	public static final IntegerProperty FLICKER = IntegerProperty.create("flicker", 0, 5);
	/** The tube in it: the original worn one (flickers, may die), dead (dark for good), or a new one (steady). */
	public static final EnumProperty<Tube> TUBE = EnumProperty.create("tube", Tube.class);

	public enum Tube implements StringRepresentable {
		WORN("worn"), DEAD("dead"), NEW("new");

		private final String name;

		Tube(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	private static final Identifier FLICKER_ID = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "block.fluorescent_light.flicker");
	public static final SoundEvent FLICKER_SOUND = Registry.register(BuiltInRegistries.SOUND_EVENT, FLICKER_ID,
			SoundEvent.createVariableRangeEvent(FLICKER_ID));

	/** Chance per random tick (about once a minute per light at the default tick speed) of starting a flicker. */
	private static final float CHANCE = 1 / 80F;
	private static final float CHANCE_DECAYED = 1 / 14F;
	/** The few lights still working in a dead region stutter constantly. */
	private static final float CHANCE_DEAD = 1 / 4F;
	/** Chance a flicker is the tube's last. */
	private static final float DIE = 1 / 60F;
	private static final float DIE_DECAYED = 1 / 25F;
	/** Share of fixtures generated dead, and in decayed parts of Level 0; none this close to the spawn. */
	private static final double DEAD = 0.05, DEAD_DECAYED = 0.2;
	private static final int SPAWN_CLEAR = 24;

	private static Level0Layout layout;

	public FluorescentLightBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LIT, true).setValue(FLICKER, 0).setValue(TUBE, Tube.WORN));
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
		return state.getValue(LIT) && state.getValue(FLICKER) == 0 && state.getValue(TUBE) == Tube.WORN;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (random.nextFloat() >= chance(level, pos)) return;
		if (random.nextFloat() < (worn(level, pos) ? DIE_DECAYED : DIE)) die(level, pos, state, random);
		else flicker(level, pos, state, random);
	}

	/** A last flicker: it stutters like any other, then the strike never comes and the tube is dead for good. */
	public static void die(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		int switches = 2 + 2 * random.nextInt(2);   // even: ends dark
		level.setBlock(pos, state.setValue(LIT, false).setValue(FLICKER, switches).setValue(TUBE, Tube.DEAD), Block.UPDATE_CLIENTS);
		level.playSound(null, pos, FLICKER_SOUND, SoundSource.BLOCKS, 1.0F, 0.8F + random.nextFloat() * 0.1F);
		level.scheduleTick(pos, state.getBlock(), 1 + random.nextInt(4));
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
		Tube tube = state.getValue(TUBE);
		if (tube == Tube.NEW || (tube == Tube.DEAD && left == 0)) return;   // a dying tube's last flicker ends dark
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
		if (left - 1 > 0 || (!next.getValue(LIT) && tube == Tube.WORN)) level.scheduleTick(pos, this, delay);
	}

	private static float chance(ServerLevel level, BlockPos pos) {
		if (level.dimension() == Level0.LEVEL && layout(level).weight(Level0Layout.Region.DEAD, pos.getX(), pos.getZ()) > 0.5) return CHANCE_DEAD;
		return worn(level, pos) ? CHANCE_DECAYED : CHANCE;
	}

	private static Level0Layout layout(ServerLevel level) {
		Level0Layout l = layout;
		if (l == null || l.seed() != level.getSeed()) layout = l = new Level0Layout(level.getSeed());
		return l;
	}

	/** Where Level 0 is decayed, in a dead region or a patch of dark is near: lights flicker and die more. */
	private static boolean worn(ServerLevel level, BlockPos pos) {
		return level.dimension() == Level0.LEVEL && worn(layout(level), pos.getX(), pos.getZ());
	}

	private static boolean worn(Level0Layout l, int x, int z) {
		return l.decay(x, z) > 0.7 || l.weight(Level0Layout.Region.DEAD, x, z) > 0.5
				|| l.dark(x + 6, z) || l.dark(x - 6, z) || l.dark(x, z + 6) || l.dark(x, z - 6);
	}

	private static long spawnSeed = Long.MIN_VALUE;
	private static int[] spawn;

	/**
	 * The fixture Level 0 generates at a light column: worn and lit, or (a few, more where it's decayed; none near the
	 * spawn) dead. Decided by the seed and column alone.
	 */
	public static BlockState generated(Level0Layout l, int x, int z) {
		BlockState lit = BackroomsBlocks.FLUORESCENT_LIGHT.defaultBlockState().setValue(AXIS, Direction.Axis.X);
		long h = l.seed() * 0x9E3779B97F4A7C15L + x * 0xC2B2AE3D27D4EB4FL + z * 0x165667B19E3779F9L + 0x6c69676874L;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		double u = (h >>> 11) * 0x1.0p-53;
		if (u >= (worn(l, x, z) ? DEAD_DECAYED : DEAD)) return lit;
		int[] s;
		synchronized (FluorescentLightBlock.class) {
			if (spawn == null || spawnSeed != l.seed()) {
				spawn = Level0.spawnColumn(l.seed());
				spawnSeed = l.seed();
			}
			s = spawn;
		}
		if (Math.abs(x - s[0]) <= SPAWN_CLEAR && Math.abs(z - s[1]) <= SPAWN_CLEAR) return lit;
		return lit.setValue(LIT, false).setValue(TUBE, Tube.DEAD);
	}

	/** A new tube: into a dead or flickering fixture (not a steady one), from below. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(com.yeyito.backrooms.item.BackroomsItems.FLUORESCENT_TUBE)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		Tube tube = state.getValue(TUBE);
		boolean failing = tube == Tube.DEAD || (tube == Tube.WORN && (!state.getValue(LIT) || state.getValue(FLICKER) > 0));
		if (!failing) return InteractionResult.PASS;
		if (!level.isClientSide()) {
			level.setBlock(pos, state.setValue(TUBE, Tube.NEW).setValue(LIT, true).setValue(FLICKER, 0), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, com.yeyito.backrooms.item.Lights.TUBE_FIT, SoundSource.BLOCKS, 1.0F, 1.0F);
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, LIT, FLICKER, TUBE);
	}
}
