package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Level1Items;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A district's breaker box (Level 1's verb). It takes {@link #NEED} fuses (the unused sockets are plated over): use a
 * fuse on it to seat one, then use it with an empty hand to throw the handle, and the district's lamps come on in a
 * sweep from the box. Throwing it short of fuses only clacks. Sneak-use throws the handle back off (the district goes
 * dark), and sneak-use again pulls a fuse out, so power can be carried on to the next district.
 *
 * <p>Level 1's items work here: a master fuse ({@link #MASTER}) fills every socket on its own; jumper cables
 * ({@link #JUMPED}) clipped onto a dark box power its district off a lit neighbour for as long as that one has power
 * (sneak-use takes them back); a multimeter reads the box without touching it (beeps for each fuse missing, a buzz if
 * it's faulty). A {@link #FAULTY} box spits sparks, and working it bare-handed shocks the arm (it still works) unless
 * work gloves are in the other hand.
 */
public class BreakerBoxBlock extends MountedBlock {
	public static final IntegerProperty FUSES = IntegerProperty.create("fuses", 0, 3);
	public static final IntegerProperty NEED = IntegerProperty.create("need", 1, 3);
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	public static final BooleanProperty MASTER = BooleanProperty.create("master");
	public static final BooleanProperty FAULTY = BooleanProperty.create("faulty");
	public static final BooleanProperty JUMPED = BooleanProperty.create("jumped");
	/** Damage a faulty box's shock does to the arm. */
	/** A faulty box's bite: a burn on the hand that touched it (Damage.Kind.BURN), not lightning's stopped heart. */
	public static final ResourceKey<DamageType> SHOCK_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
			Identifier.fromNamespaceAndPath(com.yeyito.backrooms.Backrooms.MOD_ID, "shock"));
	public static final float SHOCK = 2.0F;
	public static final float SHOCK_CHANCE = 0.6F;

	public BreakerBoxBlock(Properties properties) {
		super(Block.box(1, 1, 8, 15, 15, 16), properties);
		registerDefaultState(defaultBlockState().setValue(FUSES, 0).setValue(NEED, 1).setValue(POWERED, false)
				.setValue(MASTER, false).setValue(FAULTY, false).setValue(JUMPED, false));
	}

	/** Every socket filled: enough fuses, or the master fuse. */
	public static boolean full(BlockState s) {
		return s.getValue(MASTER) || s.getValue(FUSES) >= s.getValue(NEED);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (stack.is(Level1Items.MULTIMETER)) {
			if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) read(server, pos, state, sp);
			return InteractionResult.SUCCESS;
		}
		boolean fuse = stack.is(BackroomsItems.FUSE), master = stack.is(Level1Items.MASTER_FUSE), cables = stack.is(Level1Items.JUMPER_CABLES);
		if (!fuse && !master && !cables) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (cables) {
			if (state.getValue(JUMPED)) return InteractionResult.TRY_WITH_EMPTY_HAND;
			if (level instanceof ServerLevel server) {
				shock(server, pos, state, player, hand);
				clip(server, pos, state, player, stack);
			}
			return InteractionResult.SUCCESS;
		}
		if (state.getValue(POWERED) || state.getValue(MASTER) || (fuse && full(state))) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel server) {
			shock(server, pos, state, player, hand);
			stack.consume(1, player);
			BlockState next;
			if (master) {
				// the master fuse takes the whole row: any loose fuses come back out
				for (int i = 0; i < state.getValue(FUSES); i++) give(player, new ItemStack(BackroomsItems.FUSE));
				next = state.setValue(FUSES, 0).setValue(MASTER, true);
			} else {
				next = state.setValue(FUSES, state.getValue(FUSES) + 1);
			}
			server.setBlock(pos, next, Block.UPDATE_ALL);
			sound(server, pos, Level1Blocks.FUSE_IN, 1.0F, master ? 0.8F : 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * Sneak-use: take jumper cables back, else throw it off, else pull a fuse. With something in either hand it comes
	 * through Level1Things' UseBlockCallback (vanilla never lets that sneak reach the block).
	 */
	public static void sneak(ServerLevel server, BlockPos pos, BlockState state, Player player) {
		if (state.getValue(JUMPED)) {
			unclip(server, pos, state);
			give(player, new ItemStack(Level1Items.JUMPER_CABLES));
		} else if (state.getValue(POWERED)) {
			turn(server, pos, state, false);
		} else {
			ItemStack out = pull(server, pos);
			if (!out.isEmpty()) give(player, out);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		boolean on = state.getValue(POWERED);
		shock(server, pos, state, player, InteractionHand.MAIN_HAND);
		if (player.isSecondaryUseActive()) {
			sneak(server, pos, state, player);
			return InteractionResult.SUCCESS;
		}
		if (on) return InteractionResult.SUCCESS;
		if (!full(state)) {
			sound(server, pos, Level1Blocks.BREAKER_DEAD, 1.0F, 1.0F);
			Vec3 c = Vec3.atCenterOf(pos);
			server.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 3, 0.2, 0.2, 0.2, 0.05);
			return InteractionResult.SUCCESS;
		}
		turn(server, pos, state, true);
		return InteractionResult.SUCCESS;
	}

	/**
	 * Takes one fuse out of the box at {@code pos} (the master fuse if that's what's in it), throwing the handle off
	 * first if it's on: what a player's sneak-use does and what a creature stealing fuses calls. EMPTY when empty.
	 */
	public static ItemStack pull(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreakerBoxBlock)) return ItemStack.EMPTY;
		if (state.getValue(POWERED)) {
			turn(level, pos, state, false);
			state = level.getBlockState(pos);
		}
		ItemStack out;
		if (state.getValue(MASTER)) {
			state = state.setValue(MASTER, false);
			out = new ItemStack(Level1Items.MASTER_FUSE);
		} else if (state.getValue(FUSES) > 0) {
			state = state.setValue(FUSES, state.getValue(FUSES) - 1);
			out = new ItemStack(BackroomsItems.FUSE);
		} else {
			return ItemStack.EMPTY;
		}
		level.setBlock(pos, state, Block.UPDATE_ALL);
		sound(level, pos, Level1Blocks.FUSE_OUT, 1.0F, 1.0F);
		return out;
	}

	/** Throws the handle on or off and sets the district's power (when this box is in Level 1). */
	public static void turn(ServerLevel level, BlockPos pos, BlockState state, boolean on) {
		level.setBlock(pos, state.setValue(POWERED, on), Block.UPDATE_ALL);
		sound(level, pos, on ? Level1Blocks.BREAKER_ON : Level1Blocks.BREAKER_OFF, 1.2F, 1.0F);
		if (level.dimension() == Level1.LEVEL) {
			Level1Power.get(level).set(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), on, pos);
		}
	}

	// ---- jumper cables ----

	/** Clips the cables on if a neighbouring district has power of its own (or a generator's); else a dead fizzle. */
	private static void clip(ServerLevel level, BlockPos pos, BlockState state, Player player, ItemStack cables) {
		Long source = level.dimension() == Level1.LEVEL ? litNeighbour(level, pos) : null;
		Vec3 c = Vec3.atCenterOf(pos);
		if (source == null) {
			sound(level, pos, Level1Blocks.BREAKER_DEAD, 1.0F, 1.3F);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0.02);
			return;
		}
		cables.consume(1, player);
		level.setBlock(pos, state.setValue(JUMPED, true), Block.UPDATE_ALL);
		sound(level, pos, Level1Things.CABLES_CLAMP, 1.0F, 1.0F);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 10, 0.25, 0.25, 0.25, 0.15);
		Level1Power.get(level).jump(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), source, pos);
	}

	private static void unclip(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(JUMPED, false), Block.UPDATE_ALL);
		sound(level, pos, Level1Things.CABLES_CLAMP, 0.8F, 0.8F);
		if (level.dimension() == Level1.LEVEL) {
			Level1Power.get(level).jump(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), null, pos);
		}
	}

	/** A neighbouring district (four sides) with power not itself borrowed over cables, as a district key; or null. */
	public static Long litNeighbour(ServerLevel level, BlockPos pos) {
		Level1Layout l = Level1.layout(level);
		Level1Power power = Level1Power.get(level);
		int dx = Level1Layout.district(pos.getX()), dz = Level1Layout.district(pos.getZ());
		int[][] n = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] d : n) {
			int nx = dx + d[0], nz = dz + d[1];
			if (power.jumpedFrom(nx, nz) == null && power.powered(l, nx, nz)) return Level1Layout.key(nx, nz);
		}
		return null;
	}

	// ---- faults and the multimeter ----

	/**
	 * A faulty box bites whoever touches it bare-handed more often than not ({@link #SHOCK_CHANCE}): a shock to the arm
	 * and a jolt back; the job still gets done. Work gloves in either hand take it instead (and wear). Returns true if
	 * they were shocked.
	 */
	public static boolean shock(ServerLevel level, BlockPos pos, BlockState state, Player player, InteractionHand hand) {
		if (!state.getValue(FAULTY)) return false;
		Vec3 c = Vec3.atCenterOf(pos);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, 0.2, 0.2, 0.2, 0.1);
		for (InteractionHand h : InteractionHand.values()) {
			ItemStack g = player.getItemInHand(h);
			if (g.is(Level1Items.WORK_GLOVES)) {
				g.hurtAndBreak(1, player, h == InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND
						: net.minecraft.world.entity.EquipmentSlot.OFFHAND);
				return false;
			}
		}
		if (player.isCreative() || player.isSpectator() || level.getRandom().nextFloat() >= SHOCK_CHANCE) return false;
		BodyPart arm = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT)
				? BodyPart.RIGHT_ARM : BodyPart.LEFT_ARM;
		DamageSource shock = new DamageSource(level.damageSources().damageTypes.getOrThrow(SHOCK_DAMAGE));
		if (!Damage.aimed(() -> player.hurtServer(level, shock, SHOCK), Damage.Kind.BURN, arm)) return false;
		Vec3 away = player.position().subtract(c).multiply(1, 0, 1).normalize().scale(0.5);
		player.push(away.x, 0.15, away.z);
		player.needsSync = true;
		sound(level, pos, Level1Things.BREAKER_SHOCK, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		return true;
	}

	/** The multimeter's reading: a beep per missing fuse (one long beep when the row is full), a buzz if faulty. */
	private static void read(ServerLevel level, BlockPos pos, BlockState s, ServerPlayer player) {
		int missing = full(s) ? 0 : s.getValue(NEED) - s.getValue(FUSES);
		boolean live = level.dimension() == Level1.LEVEL
				? Level1Power.get(level).powered(level, pos.getX(), pos.getZ()) : s.getValue(POWERED);
		for (int i = 0; i < Math.max(1, missing); i++) {
			Level1Things.later(i * 5, () -> level.playSound(null, pos, Level1Items.MULTIMETER_BEEP, SoundSource.PLAYERS, 0.6F, missing == 0 ? 0.7F : 1.2F));
		}
		if (s.getValue(FAULTY)) level.playSound(null, pos, Level1Items.MULTIMETER_BUZZ, SoundSource.PLAYERS, 0.7F, 1.0F);
		int have = s.getValue(MASTER) ? s.getValue(NEED) : s.getValue(FUSES);
		player.sendOverlayMessage(Component.translatable("item.backrooms.multimeter.reading", have, s.getValue(NEED),
				Component.translatable(live ? "item.backrooms.multimeter.live" : "item.backrooms.multimeter.dead"),
				s.getValue(FAULTY) ? Component.translatable("item.backrooms.multimeter.faulty") : Component.empty()));
	}

	private static void give(Player player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}

	private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(POWERED) && random.nextInt(50) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, Level1Blocks.BREAKER_HUM, SoundSource.BLOCKS,
					0.35F, 0.9F + random.nextFloat() * 0.2F, false);
		}
		if (state.getValue(FAULTY) && random.nextInt(14) == 0) {
			// a fault: a spit of sparks from the cabinet's seam and a crackle, now and then
			Direction f = state.getValue(FACING);
			double x = pos.getX() + 0.5 + f.getStepX() * 0.15 + (random.nextDouble() - 0.5) * 0.6;
			double z = pos.getZ() + 0.5 + f.getStepZ() * 0.15 + (random.nextDouble() - 0.5) * 0.6;
			double y = pos.getY() + 0.3 + random.nextDouble() * 0.5;
			for (int i = 0; i < 3 + random.nextInt(4); i++) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, f.getStepX() * 0.1 + (random.nextDouble() - 0.5) * 0.1,
						random.nextDouble() * 0.05, f.getStepZ() * 0.1 + (random.nextDouble() - 0.5) * 0.1);
			}
			level.playLocalSound(x, y, z, Level1Things.BREAKER_CRACKLE, SoundSource.BLOCKS, 0.5F, 0.8F + random.nextFloat() * 0.4F, false);
		}
	}

	public static Direction facing(BlockState state) {
		return state.getValue(FACING);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FUSES, NEED, POWERED, MASTER, FAULTY, JUMPED);
	}
}
