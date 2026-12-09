package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.SteamPipeBlock;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's common creature (design/creatures/lagger/): a fat pale slug that hangs upside down under the warm steam
 * lines, its skin the colour of the canvas lagging on the service mains. It lives only on a live line: it creeps along
 * under the pipe, stops for long spells, draws its horns in when someone walks under it. When its line goes cold (a
 * valve shut, pressure under {@link Level2Pressure#LEAK_PRESSURE}) it peels off and drops to the floor with a wet slap,
 * then crawls off into the dark and is gone. So a pipe with laggers on it is a live pipe, and a tunnel full of them
 * dropping means someone just shut its line. Harmless.
 */
public class Lagger extends PathfinderMob {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Lagger.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> CREEPING = SynchedEntityData.defineId(Lagger.class, EntityDataSerializers.BOOLEAN);
	public static final byte CLING = 0, LETTING_GO = 1, FALLEN = 2;
	/** Entity event: a player passed under it, it flinches. */
	private static final byte FLINCH_EVENT = 70;

	/** Blocks per tick it creeps along a pipe (about a quarter block a second). */
	public static final double CREEP = 0.0125;
	/** Ticks of the let-go animation before it drops. */
	static final int PEEL = 16;
	/** A player whose eyes come this near makes it flinch. */
	public static final double FLINCH_NEAR = 1.8;
	/** The model's sole is this far over the entity's origin (5 px). */
	public static final double SOLE = 5 / 16.0;

	public static final SoundEvent SQUELCH = sound("squelch");
	public static final SoundEvent PEEL_SOUND = sound("peel");
	public static final SoundEvent PLOP = sound("plop");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState clingAnimationState = new AnimationState();
	public final AnimationState flinchAnimationState = new AnimationState();
	public final AnimationState letGoAnimationState = new AnimationState();

	/** The pipe cell it is under, and the one it is creeping to (null when still). */
	private @Nullable BlockPos cell, next;
	private @Nullable BlockPos cameFrom;
	private int stateTicks, restTicks, creepTicks, flinchCooldown, landed;
	private boolean wasOnGround;
	/** For the QA: times it let go of a cold pipe, and flinched. */
	public int letGos, flinches;

	public Lagger(EntityType<? extends Lagger> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.12)
				.add(Attributes.FOLLOW_RANGE, 16.0);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.lagger." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STATE, CLING);
		builder.define(CREEPING, false);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	public boolean clinging() {
		return state() == CLING;
	}

	public boolean fallen() {
		return state() == FALLEN;
	}

	public boolean creeping() {
		return this.entityData.get(CREEPING);
	}

	private void setState(byte s) {
		this.entityData.set(STATE, s);
		this.stateTicks = 0;
		boolean onPipe = s != FALLEN;
		this.setNoGravity(onPipe);
		this.noPhysics = onPipe;
		this.entityData.set(CREEPING, false);
	}

	// ---- pipes ----

	/** The steam pipe blocks a lagger can hang from: the small and large line pipes. */
	public static boolean pipe(BlockState st) {
		return st.is(Level2Blocks.STEAM_PIPE) || st.is(Level2Blocks.LARGE_STEAM_PIPE);
	}

	/** Whether the pipe at P is a live line's with its pressure up (warm), in Level 2. */
	public static boolean warm(Level level, BlockPos p) {
		BlockState st = level.getBlockState(p);
		if (!pipe(st)) return false;
		LineColour colour = st.getValue(LineColour.PROPERTY);
		if (colour == LineColour.GREY || !(level instanceof ServerLevel sl)) return false;
		Level2Layout layout = Level2Pressure.layout(sl);
		if (layout == null) return false;
		Level2Layout.Sector s = layout.sectorAt(p.getX(), p.getZ());
		Level2Pressure pressure = Level2Pressure.get(sl);
		for (int l = 0; l < 3; l++) {
			if (s.lines[l].colour == colour.ordinal()) return pressure.pressure(s, l) >= Level2Pressure.LEAK_PRESSURE;
		}
		return false;
	}

	/** Where a lagger hangs under the pipe at P: its sole against the pipe's underside. */
	public static Vec3 hang(Level level, BlockPos p) {
		BlockState st = level.getBlockState(p);
		double radius = st.is(Level2Blocks.LARGE_STEAM_PIPE) ? 5 : 3;
		return new Vec3(p.getX() + 0.5, p.getY() + (8 - radius) / 16.0 - SOLE, p.getZ() + 0.5);
	}

	/** The line pipe in column (x, z) between the floor and the ceiling, or null. */
	public static @Nullable BlockPos pipeIn(Level level, int x, int z) {
		for (int y = Level2Layout.FLOOR_Y + 2; y <= Level2Layout.FLOOR_Y + 9; y++) {
			BlockPos p = new BlockPos(x, y, z);
			if (pipe(level.getBlockState(p))) return p;
		}
		return null;
	}

	/** The pipe cells joined to P along the horizontal that a lagger may creep on (warm, same colour). */
	private List<BlockPos> ways(Level level, BlockPos p) {
		List<BlockPos> out = new ArrayList<>();
		BlockState st = level.getBlockState(p);
		if (!pipe(st)) return out;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (!st.getValue(SteamPipeBlock.SIDES.get(d))) continue;
			BlockPos n = p.relative(d);
			BlockState ns = level.getBlockState(n);
			if (pipe(ns) && ns.getValue(LineColour.PROPERTY) == st.getValue(LineColour.PROPERTY) && warm(level, n)) out.add(n);
		}
		return out;
	}

	// ---- behaviour ----

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				Lagger.this.yBodyRot = Lagger.this.getYRot();
				Lagger.this.yHeadRot = Lagger.this.getYRot();
			}
		};
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		stateTicks++;
		if (flinchCooldown > 0) flinchCooldown--;
		switch (state()) {
			case CLING -> cling(level);
			case LETTING_GO -> {
				if (stateTicks >= PEEL) drop();
			}
			default -> crawlOff(level);
		}
	}

	private void cling(ServerLevel level) {
		if (cell == null) cell = BlockPos.containing(this.getX(), this.getY() + SOLE + 0.1, this.getZ());
		if ((this.tickCount + this.getId()) % 10 == 0 && !warm(level, cell)) {
			letGo(level);
			return;
		}
		// someone walks under it: horns in, a squelch, still for a while
		if (flinchCooldown == 0 && (this.tickCount + this.getId()) % 4 == 0) {
			for (ServerPlayer p : level.players()) {
				if (p.isSpectator() || !p.isAlive()) continue;
				if (p.getEyePosition().distanceToSqr(this.position()) < FLINCH_NEAR * FLINCH_NEAR) {
					flinch(level);
					break;
				}
			}
		}
		if (next == null) {
			if (restTicks > 0) {
				restTicks--;
				return;
			}
			List<BlockPos> ways = ways(level, cell);
			if (ways.size() > 1 && cameFrom != null) ways.remove(cameFrom);
			if (ways.isEmpty()) {
				restTicks = 60 + this.random.nextInt(100);
				cameFrom = null;
				return;
			}
			next = ways.get(this.random.nextInt(ways.size()));
			if (creepTicks <= 0) creepTicks = 40 + this.random.nextInt(120);
			this.entityData.set(CREEPING, true);
		}
		Vec3 to = hang(level, next);
		Vec3 d = to.subtract(this.position());
		double len = d.length();
		if (len > 1e-4) this.setYRot((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F);
		this.setYBodyRot(this.getYRot());
		this.setYHeadRot(this.getYRot());
		if (len <= CREEP) {
			this.setPos(to);
			cameFrom = cell;
			cell = next;
			next = null;
			creepTicks -= (int) (1 / CREEP);
			if (creepTicks <= 0) {
				this.entityData.set(CREEPING, false);
				restTicks = 80 + this.random.nextInt(240);
			}
			return;
		}
		this.setPos(this.position().add(d.scale(CREEP / len)));
		creepTicks--;
	}

	private void flinch(ServerLevel level) {
		flinches++;
		flinchCooldown = 80;
		restTicks = Math.max(restTicks, 60);
		level.broadcastEntityEvent(this, FLINCH_EVENT);
		this.playSound(SQUELCH, 0.5F, 1.2F + this.random.nextFloat() * 0.2F);
	}

	/** Its pipe has gone cold: it peels off, then drops. */
	public void letGo(ServerLevel level) {
		if (!clinging()) return;
		letGos++;
		next = null;
		setState(LETTING_GO);
		this.setNoGravity(true);
		this.noPhysics = true;
		this.playSound(PEEL_SOUND, 0.7F, 0.9F + this.random.nextFloat() * 0.2F);
	}

	private void drop() {
		setState(FALLEN);
		landed = 0;
		wasOnGround = false;
		this.setDeltaMovement(0, -0.05, 0);
	}

	/** On the floor: lies a moment, then crawls away from people into the dark and goes once nobody sees it. */
	private void crawlOff(ServerLevel level) {
		boolean ground = this.onGround();
		if (ground && !wasOnGround && landed == 0) {
			this.playSound(PLOP, 0.8F, 0.8F + this.random.nextFloat() * 0.2F);
			landed = 1;
		}
		wasOnGround = ground;
		if (!ground) return;
		landed++;
		if (landed < 30) {
			this.getNavigation().stop();
			return;
		}
		boolean watched = seenByAnyone(level, this.position());
		Player near = level.getNearestPlayer(this, 10);
		if (!watched && near == null || landed > 2400) {
			this.discard();
			return;
		}
		if (this.getNavigation().isDone() && landed % 20 == 0) {
			Vec3 from = near != null ? near.position() : this.position().add(this.random.nextDouble() - 0.5, 0, this.random.nextDouble() - 0.5);
			Vec3 away = this.position().subtract(from).multiply(1, 0, 1);
			if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
			away = away.normalize().yRot((float) ((this.random.nextDouble() - 0.5) * 1.2));
			Vec3 to = this.position().add(away.scale(6 + this.random.nextDouble() * 6));
			this.getNavigation().moveTo(to.x, this.getY(), to.z, 1.0);
		}
		this.entityData.set(CREEPING, !this.getNavigation().isDone());
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.isAlive() && clinging()) {
			letGos++;
			drop();
		}
		return hurt;
	}

	@Override
	public boolean isPushable() {
		return fallen() && super.isPushable();
	}

	@Override
	public void push(double x, double y, double z) {
		if (fallen()) super.push(x, y, z);
	}

	@Override
	protected void doPush(Entity entity) {
		if (fallen()) super.doPush(entity);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putByte("LaggerState", state() == LETTING_GO ? FALLEN : state());
	}

	@Override
	public void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		byte s = input.getByteOr("LaggerState", CLING);
		if (s != CLING) setState(FALLEN);
	}

	// ---- sounds ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return clinging() ? SQUELCH : null;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	@Override
	protected float getSoundVolume() {
		return 0.4F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState blockState) {}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.clingAnimationState.animateWhen(clinging() && !creeping(), this.tickCount);
			if (this.flinchAnimationState.isStarted() && this.flinchAnimationState.getTimeInMillis(this.tickCount) > 1600) this.flinchAnimationState.stop();
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == FLINCH_EVENT) this.flinchAnimationState.start(this.tickCount);
		else super.handleEntityEvent(id);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor) && this.level().isClientSide()) {
			if (state() == LETTING_GO) this.letGoAnimationState.start(this.tickCount);
			else this.letGoAnimationState.stop();
			if (state() != CLING) this.flinchAnimationState.stop();
		}
		super.onSyncedDataUpdated(accessor);
	}

	// ---- natural spawning ----

	/** Whether a player would see the point: in their view and a clear line to it. */
	public static boolean seen(Player player, Vec3 at) {
		Vec3 eye = player.getEyePosition();
		Vec3 dir = at.subtract(eye);
		Vec3 look = player.getLookAngle();
		if (dir.lengthSqr() > 0.01 && dir.normalize().dot(look) < 0.5) return false;
		return player.level().clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	static boolean seenByAnyone(ServerLevel level, Vec3 at) {
		for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(at) < 48 * 48 && seen(p, at)) return true;
		return false;
	}

	/** A try every PERIOD ticks per player while fewer than CAP are within 64 blocks: 1-3 on a live line's pipe. */
	public static final int PERIOD = 100, CAP = 12;
	/** They go on pipe this far from the player (horizontal). */
	public static final int NEAR = 12, FAR = 40;

	static void registerSpawns() {
		Level2Spawner.register(new Level2Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.LAGGER;
			}

			@Override
			public int cap() {
				return CAP;
			}

			@Override
			public int period() {
				return PERIOD;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				return !spawnNear(level, player, random).isEmpty();
			}
		});
	}

	/**
	 * Places 1-3 on a warm stretch of a live line in the player's sector, NEAR-FAR blocks off and out of their sight;
	 * the ones placed (empty when no line there is live or no stretch fits).
	 */
	public static List<Lagger> spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		List<Lagger> out = new ArrayList<>();
		if (!level.dimension().equals(Level2.LEVEL)) return out;
		Level2Layout layout = Level2Pressure.layout(level);
		if (layout == null) return out;
		Level2Layout.Sector s = layout.sectorAt(player.getBlockX(), player.getBlockZ());
		Level2Pressure pressure = Level2Pressure.get(level);
		List<int[][]> live = new ArrayList<>();
		for (int l = 0; l < 3; l++) if (pressure.pressure(s, l) >= Level2Pressure.LEAK_PRESSURE) live.add(Level2Layout.route(s, l));
		if (live.isEmpty()) return out;
		for (int i = 0; i < 24 && out.isEmpty(); i++) {
			int[][] route = live.get(random.nextInt(live.size()));
			if (route.length < 2) continue;
			int k = random.nextInt(route.length - 1);
			double t = random.nextDouble();
			int x = Mth.floor(Mth.lerp(t, route[k][0], route[k + 1][0])), z = Mth.floor(Mth.lerp(t, route[k][1], route[k + 1][1]));
			double dx = x + 0.5 - player.getX(), dz = z + 0.5 - player.getZ(), d2 = dx * dx + dz * dz;
			if (d2 < NEAR * NEAR || d2 > FAR * FAR) continue;
			if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
			BlockPos p = pipeIn(level, x, z);
			if (p == null || !warm(level, p) || seen(player, hang(level, p))) continue;
			Lagger first = place(level, p, random);
			if (first == null) continue;
			out.add(first);
			// a few more along the same pipe, a block or more apart
			int more = random.nextInt(3);
			BlockPos at = p;
			for (int m = 0; m < more; m++) {
				for (int step = 0; step < 1 + random.nextInt(3); step++) {
					List<BlockPos> ways = first.ways(level, at);
					if (ways.isEmpty()) break;
					at = ways.get(random.nextInt(ways.size()));
				}
				if (at.equals(p) || seen(player, hang(level, at))) continue;
				BlockPos here = at;
				if (out.stream().anyMatch(o -> o.blockPosition().closerThan(here, 1.0))) continue;
				Lagger more1 = place(level, at, random);
				if (more1 != null) out.add(more1);
			}
		}
		return out;
	}

	/** One clinging under the pipe at P, lying along it; null if that isn't a warm pipe. */
	public static @Nullable Lagger place(ServerLevel level, BlockPos p, RandomSource random) {
		if (!warm(level, p)) return null;
		Lagger g = BackroomsEntities.LAGGER.create(level, EntitySpawnReason.NATURAL);
		if (g == null) return null;
		BlockState st = level.getBlockState(p);
		boolean alongX = st.getValue(SteamPipeBlock.SIDES.get(Direction.EAST)) || st.getValue(SteamPipeBlock.SIDES.get(Direction.WEST));
		float yaw = (alongX ? 90 : 0) + (random.nextBoolean() ? 180 : 0);
		Vec3 at = hang(level, p);
		g.snapTo(at.x, at.y, at.z, yaw, 0);
		g.setYHeadRot(yaw);
		g.setYBodyRot(yaw);
		g.cell = p;
		g.restTicks = random.nextInt(200);
		g.finalizeSpawn(level, level.getCurrentDifficultyAt(p), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(g);
		return g;
	}
}
