package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Visits;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's common creature (design/creatures/stowaway/): a small pale thing that lives in a cardboard box, like a
 * hermit crab, and nests in the dark beside pallet stacks and box heaps. Nested it is one more box with two dull eyes
 * in the gap under its flap. Light on it (a flashlight's pool, a torch, the district's lamps coming on), a player
 * coming close, or a hit makes it jump up on six legs and scuttle off into the dark, and every nested one near it
 * goes too, a beat apart. It settles again in the dark, by another heap if it finds one. Harmless.
 *
 * <p>They nest only in dark districts nobody has walked yet ({@link Level1Visits}), so eyes in the boxes mean new
 * ground. A district whose lamps come on empties: they run, and with no dark left to run to, they leave.
 */
public class Stowaway extends PathfinderMob {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Stowaway.class, EntityDataSerializers.BYTE);
	public static final byte NESTED = 0, RUNNING = 1;

	/** Light on its box that sends it running: one above the dark (a flashlight's pool, a torch, lamps). */
	public static final int STARTLE_LIGHT = Vitals.DARK_LIGHT + 1;
	/** A player this near (eyes to box) sends it running; half that when they sneak. */
	public static final double STARTLE_NEAR = 3.5;
	/** Nested ones this near one that bolts bolt too. */
	public static final double SPREAD = 6.0;
	/** It nests again only where the light is this or less. */
	public static final int NEST_LIGHT = 3;
	/** Ticks of the rise before it runs (the rise animation), and of settling down. */
	static final int RISE = 6, SETTLE = 8;

	public static final SoundEvent RUSTLE = sound("rustle");
	public static final SoundEvent STARTLE = sound("startle");
	public static final SoundEvent SCUTTLE = sound("scuttle");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState nestAnimationState = new AnimationState();
	public final AnimationState riseAnimationState = new AnimationState();
	public final AnimationState settleAnimationState = new AnimationState();

	/** Ticks until a nested one bolts, set when a neighbour bolts (0 = not alerted). */
	private int wake;
	private @Nullable Vec3 wakeFrom;
	private int rise;
	/** Ticks running, and flee targets tried that turned out lit. */
	private int running, litTries;
	/** No dark left nearby: it is leaving the district, and goes once nobody can see it. */
	private boolean leaving;
	private @Nullable Vec3 lastSpot;
	private @Nullable Vec3 fleeFrom;
	private int scuttleIn;
	/** For the QA: times it bolted. */
	public int bolts;

	public Stowaway(EntityType<? extends Stowaway> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 0.36: about 5.4 blocks a second, quicker than a walk, a sprinting player just catches one
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.36)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.stowaway." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, NESTED);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	public boolean nested() {
		return state() == NESTED;
	}

	// ---- light and heaps ----

	public static int light(Level level, BlockPos p) {
		return level.getMaxLocalRawBrightness(p);
	}

	/** The brightest light on its box: its cell, the one above, and round it (a beam's pool lands there), less 1. */
	public int exposure() {
		Level level = this.level();
		BlockPos c = this.blockPosition();
		int best = Math.max(light(level, c), light(level, c.above()));
		for (Direction d : Direction.Plane.HORIZONTAL) best = Math.max(best, light(level, c.relative(d)) - 1);
		return best;
	}

	/** Pallets, crates and cardboard: what they nest against (any block named for one, so new heaps count). */
	public static boolean heap(BlockState state) {
		if (state.isAir()) return false;
		String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		return path.contains("pallet") || path.contains("crate") || path.contains("cardboard");
	}

	/** A floor cell with room for one: sturdy floor, clear cell and the one above. */
	public static boolean standable(Level level, BlockPos c) {
		BlockPos below = c.below();
		if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
		for (int i = 0; i < 2; i++) {
			BlockPos p = c.above(i);
			if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getFluidState(p).isEmpty()) return false;
		}
		return true;
	}

	/** The side a heap touches floor cell C on, or null. */
	public static @Nullable Direction heapSide(Level level, BlockPos c) {
		for (Direction d : Direction.Plane.HORIZONTAL) if (heap(level.getBlockState(c.relative(d)))) return d;
		return null;
	}

	/** A nest: a dark floor cell against a heap. */
	public static boolean nestSpot(Level level, BlockPos c) {
		return standable(level, c) && light(level, c) <= NEST_LIGHT && heapSide(level, c) != null;
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (nested()) {
			this.getNavigation().stop();
			if (wake > 0) {
				if (--wake == 0) bolt(level, wakeFrom);
				return;
			}
			if ((this.tickCount + this.getId()) % 4 == 0) {
				Vec3 threat = threat(level);
				if (threat != null) bolt(level, threat);
			}
			return;
		}
		if (rise > 0) {
			rise--;
			this.getNavigation().stop();
			if (rise == 0) flee(level);
			return;
		}
		running++;
		scuttle();
		// wedged (on a crate's edge, against a heap): a hop and a new way out
		if (running % 40 == 0) {
			if (lastSpot != null && lastSpot.distanceToSqr(this.position()) < 0.09 && !this.getNavigation().isDone()) {
				this.getJumpControl().jump();
				this.getNavigation().stop();
				flee(level);
			}
			lastSpot = this.position();
		}
		if (leaving) {
			if (!seenByAnyone(level, this.blockPosition()) && nearestPlayer(level, 12) == null) {
				this.discard();
				return;
			}
			if (this.getNavigation().isDone()) flee(level);
			return;
		}
		if (this.getNavigation().isDone()) {
			if (light(level, this.blockPosition()) <= NEST_LIGHT && nearestPlayer(level, 8) == null && exposure() < STARTLE_LIGHT) settle(level);
			else flee(level);
		} else if (running > 400) {
			flee(level);
		}
	}

	/** Where whatever startles it comes from: a light on it, or a player too near; null if nothing does. */
	private @Nullable Vec3 threat(ServerLevel level) {
		if (exposure() >= STARTLE_LIGHT) {
			Player p = nearestPlayer(level, 24);
			return p != null ? p.position() : brightest(level);
		}
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive()) continue;
			double reach = p.isCrouching() ? STARTLE_NEAR / 2 : STARTLE_NEAR;
			if (p.getEyePosition().distanceToSqr(this.position()) < reach * reach) return p.position();
		}
		return null;
	}

	/** The way the light comes from: the brightest of the cells 2 blocks round it. */
	private Vec3 brightest(ServerLevel level) {
		BlockPos c = this.blockPosition();
		Vec3 best = this.position().add(1, 0, 0);
		int bestL = -1;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int l = light(level, c.relative(d, 2));
			if (l > bestL) {
				bestL = l;
				best = Vec3.atBottomCenterOf(c.relative(d, 2));
			}
		}
		return best;
	}

	private @Nullable Player nearestPlayer(ServerLevel level, double range) {
		Player best = null;
		double bestD = range * range;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive()) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	/** Jumps up and runs from {@code from}; every nested one near it follows a beat later. */
	public void bolt(ServerLevel level, @Nullable Vec3 from) {
		if (!nested()) return;
		this.entityData.set(STATE, RUNNING);
		bolts++;
		wake = 0;
		rise = RISE;
		running = 0;
		litTries = 0;
		fleeFrom = from;
		this.playSound(STARTLE, 0.8F, 0.9F + this.random.nextFloat() * 0.25F);
		for (Stowaway s : level.getEntities(BackroomsEntities.STOWAWAY, this.getBoundingBox().inflate(SPREAD), s -> s != this && s.nested() && s.wake == 0)) {
			s.wake = 2 + s.random.nextInt(9);
			s.wakeFrom = from;
		}
	}

	/** Runs to a dark spot 10-20 blocks away from what scared it, against a heap if one is there. */
	private void flee(ServerLevel level) {
		Player near = nearestPlayer(level, 16);
		Vec3 from = near != null ? near.position() : fleeFrom != null ? fleeFrom : this.position().add(this.random.nextDouble() - 0.5, 0, this.random.nextDouble() - 0.5);
		fleeFrom = from;
		Vec3 away = this.position().subtract(from).multiply(1, 0, 1);
		if (away.lengthSqr() < 0.01) away = new Vec3(this.random.nextDouble() - 0.5, 0, this.random.nextDouble() - 0.5);
		away = away.normalize();
		BlockPos dark = null, any = null;
		for (int i = 0; i < 24 && dark == null; i++) {
			double turn = (this.random.nextDouble() - 0.5) * (i < 12 ? 1.4 : 2.6);
			double r = 10 + this.random.nextDouble() * 10;
			Vec3 dir = away.yRot((float) turn);
			int x = Mth.floor(this.getX() + dir.x * r), z = Mth.floor(this.getZ() + dir.z * r);
			// Level 1's floor rises and falls by column: stand on that column's floor
			int y = level.dimension().equals(Level1.LEVEL) ? Level1Spawner.floorY(level, x, z) : this.getBlockY();
			BlockPos c = new BlockPos(x, y, z);
			if (!level.hasChunkAt(c) || !standable(level, c) || !reachable(c)) continue;
			if (any == null) any = c;
			if (light(level, c) > NEST_LIGHT) continue;
			// a heap within a step or two is better
			for (BlockPos n : BlockPos.betweenClosed(c.offset(-2, 0, -2), c.offset(2, 0, 2))) {
				if (nestSpot(level, n) && reachable(n)) {
					dark = n.immutable();
					break;
				}
			}
			if (dark == null) dark = c;
		}
		running = 0;
		if (dark == null) {
			if (++litTries >= 3) leaving = true;
			if (any != null) this.getNavigation().moveTo(any.getX() + 0.5, any.getY(), any.getZ() + 0.5, 1.0);
			return;
		}
		this.getNavigation().moveTo(dark.getX() + 0.5, dark.getY(), dark.getZ() + 0.5, 1.0);
	}

	/** For the QA: no dark left nearby, it is leaving. */
	public boolean leaving() {
		return leaving;
	}

	/** Whether it can run all the way to C (a cell behind a wall or up a ledge is no refuge). */
	private boolean reachable(BlockPos c) {
		Path path = this.getNavigation().createPath(c, 0);
		return path != null && path.canReach();
	}

	/** Folds down where it is, facing out from the heap beside it. */
	private void settle(ServerLevel level) {
		this.getNavigation().stop();
		Direction side = heapSide(level, this.blockPosition());
		if (side != null) {
			this.setYRot(side.getOpposite().toYRot());
			this.setYBodyRot(this.getYRot());
			this.setYHeadRot(this.getYRot());
		}
		this.entityData.set(STATE, NESTED);
		this.playSound(RUSTLE, 0.4F, 1.0F);
	}

	private void scuttle() {
		if (scuttleIn > 0) scuttleIn--;
		Vec3 v = this.getDeltaMovement();
		if (scuttleIn == 0 && v.x * v.x + v.z * v.z > 0.0025) {
			this.playSound(SCUTTLE, 0.35F, 0.9F + this.random.nextFloat() * 0.3F);
			scuttleIn = 5 + this.random.nextInt(3);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.isAlive()) {
			Entity by = source.getEntity();
			if (nested()) bolt(level, by != null ? by.position() : null);
			else if (by != null) {
				fleeFrom = by.position();
				flee(level);
			}
		}
		return hurt;
	}

	@Override
	public boolean isPushable() {
		return !nested() && super.isPushable();
	}

	@Override
	public void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Running", !nested());
	}

	@Override
	public void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getBooleanOr("Running", false)) this.entityData.set(STATE, RUNNING);
	}

	// ---- sounds ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return nested() ? RUSTLE : null;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 240;
	}

	@Override
	protected float getSoundVolume() {
		return 0.5F;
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
			boolean settling = this.settleAnimationState.isStarted() && this.settleAnimationState.getTimeInMillis(this.tickCount) < SETTLE * 50;
			if (this.settleAnimationState.isStarted() && !settling) this.settleAnimationState.stop();
			this.nestAnimationState.animateWhen(nested() && !settling, this.tickCount);
			if (this.riseAnimationState.isStarted() && this.riseAnimationState.getTimeInMillis(this.tickCount) > 300) this.riseAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor) && this.level().isClientSide() && this.tickCount > 1) {
			if (nested()) {
				this.riseAnimationState.stop();
				this.settleAnimationState.start(this.tickCount);
			} else {
				this.nestAnimationState.stop();
				this.settleAnimationState.stop();
				this.riseAnimationState.start(this.tickCount);
			}
		}
		super.onSyncedDataUpdated(accessor);
	}

	// ---- natural spawning ----

	/** Whether a player would see something on the floor at cell C: in their view and a clear line to it. */
	public static boolean seen(Player player, BlockPos c) {
		Vec3 eye = player.getEyePosition();
		Vec3 dir = new Vec3(c.getX() + 0.5 - eye.x, 0, c.getZ() + 0.5 - eye.z);
		Vec3 look = player.getLookAngle().multiply(1, 0, 1);
		if (dir.lengthSqr() > 0.01 && look.lengthSqr() > 0.01 && dir.normalize().dot(look.normalize()) < 0.55) return false;
		Vec3 to = new Vec3(c.getX() + 0.5, c.getY() + 0.3, c.getZ() + 0.5);
		return player.level().clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	static boolean seenByAnyone(ServerLevel level, BlockPos c) {
		for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(c)) < 48 * 48 && seen(p, c)) return true;
		return false;
	}

	/** A try every PERIOD ticks per player, while fewer than CAP are within 64 blocks: a nest of 2-4. */
	public static final int PERIOD = 200, CAP = 10;
	/** Nests go this far from the player. */
	public static final int NEAR = 20, FAR = 40;

	static void registerSpawns() {
		Level1Visits.init();
		Level1Spawner.register(new Level1Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.STOWAWAY;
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

	/** Whether a nest may go at cell C: Level 1, a dark district nobody has walked, a dark heap-side floor cell. */
	public static boolean nestGround(ServerLevel level, BlockPos c) {
		if (!level.dimension().equals(Level1.LEVEL)) return false;
		if (Level1Visits.get(level).visitedAt(c.getX(), c.getZ())) return false;
		if (Level1Power.get(level).powered(level, c.getX(), c.getZ())) return false;
		return nestSpot(level, c);
	}

	/** Places a nest of 2-4 out of the player's sight; the ones placed (empty if no spot was found). */
	public static List<Stowaway> spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		List<Stowaway> out = new ArrayList<>();
		for (int i = 0; i < 32 && out.isEmpty(); i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = NEAR + random.nextDouble() * (FAR - NEAR);
			int x = Mth.floor(player.getX() + Math.cos(a) * r), z = Mth.floor(player.getZ() + Math.sin(a) * r);
			BlockPos c = new BlockPos(x, Level1Spawner.floorY(level, x, z), z);
			// a heap is seldom right there: look round the point for one
			BlockPos found = null;
			for (BlockPos n : BlockPos.betweenClosed(c.offset(-4, 0, -4), c.offset(4, 0, 4))) {
				// The heap can be several blocks from the sampled point. Keep the nest itself in range.
				double d = player.distanceToSqr(n.getX() + 0.5, player.getY(), n.getZ() + 0.5);
				if (d < NEAR * NEAR || d > FAR * FAR) continue;
				if (level.hasChunkAt(n) && n.getY() == Level1Spawner.floorY(level, n.getX(), n.getZ()) && nestGround(level, n) && !seen(player, n)) {
					found = n.immutable();
					break;
				}
			}
			if (found == null) continue;
			int want = 2 + random.nextInt(3);
			for (BlockPos n : BlockPos.betweenClosed(found.offset(-2, 0, -2), found.offset(2, 0, 2))) {
				if (out.size() >= want) break;
				if (!nestGround(level, n) || seen(player, n)) continue;   // nestGround: a nest by a district edge stays out of the walked one
				Stowaway s = place(level, n.immutable(), random);
				if (s != null) out.add(s);
			}
			// a nest is 2 or more: one alone by a district's edge is taken back and the search goes on
			if (out.size() < 2) {
				out.forEach(Stowaway::discard);
				out.clear();
			}
		}
		return out;
	}

	/** One nested at floor cell C, facing out from its heap; null if it doesn't fit. */
	public static @Nullable Stowaway place(ServerLevel level, BlockPos c, RandomSource random) {
		Stowaway s = BackroomsEntities.STOWAWAY.create(level, EntitySpawnReason.NATURAL);
		if (s == null) return null;
		Direction side = heapSide(level, c);
		float yaw = side != null ? side.getOpposite().toYRot() + (random.nextFloat() - 0.5F) * 30 : random.nextFloat() * 360;
		s.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, Mth.wrapDegrees(yaw), 0);
		s.setYHeadRot(s.getYRot());
		s.setYBodyRot(s.getYRot());
		if (!level.noCollision(s)) return null;
		s.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(s);
		return s;
	}
}
