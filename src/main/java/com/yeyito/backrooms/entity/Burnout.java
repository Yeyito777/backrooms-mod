package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's creature (design/creatures/burnout/): a thin figure wound in black cable whose head is one of the
 * warehouse's lamps, dead. It lives in the dark and light kills it.
 *
 * <p>It never steps where the light is above {@link Vitals#DARK_LIGHT} (its pathfinding treats lit cells as walls),
 * so it stalks a player through the dark and stops at the edge of any light, watching. If a player stays in the light
 * for {@link #GIVE_UP} ticks it wanders off. Within reach it winds up ({@link #WINDUP} ticks: arms up, the bulb
 * flares, a rising electrical whine), then whips its wire hands down; stepping back out of reach makes it miss. Light
 * at least {@link #BURN_AT} on its body (a district's lamps coming on, a flashlight's pool, a held torch) burns it
 * out: it convulses for {@link #BURN} ticks and dies. Throwing a district's breaker kills every Burnout in it, one
 * after another as the lamps sweep outward.
 */
public class Burnout extends Monster {
	/** 0 nothing, 1 winding up (bulb flared), 2 burning out. */
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Burnout.class, EntityDataSerializers.BYTE);
	public static final byte CALM = 0, WINDING = 1, BURNING = 2;

	/** Light (block or sky, as the player's DARK moodle reads it) at or above which its body burns. */
	public static final int BURN_AT = Vitals.DARK_LIGHT + 2;
	/** Ticks from the wind-up sound to the strike. */
	public static final int WINDUP = 16;
	/** Ticks after a strike before the next wind-up. */
	static final int STRIKE_COOLDOWN = 40;
	/** Ticks it convulses in the light before it dies. */
	public static final int BURN = 30;
	/** Ticks it waits at the edge of the light for a player standing in it before it gives up and wanders off. */
	public static final int GIVE_UP = 600;
	/** How close the target must be for a wind-up, and still be when it strikes. */
	public static final double REACH = 2.4;
	static final byte STRIKE_EVENT = 4;

	public static final SoundEvent CRACKLE = sound("crackle");
	public static final SoundEvent STEP = sound("step");
	public static final SoundEvent WINDUP_SOUND = sound("windup");
	public static final SoundEvent STRIKE = sound("strike");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent BURN_SOUND = sound("burn");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState windupAnimationState = new AnimationState();
	public final AnimationState strikeAnimationState = new AnimationState();
	public final AnimationState burnAnimationState = new AnimationState();

	private int windup;
	private int cooldown;
	private int burning;
	private int repathIn;
	private int stepIn;
	/** Ticks its target has spent standing in the light out of its reach. */
	private int waited;
	/** Ticks left ignoring players after giving up on one. */
	private int sulk;
	/** For the QA: wind-ups started, strikes landed, and Burnouts burned out (all of them). */
	public int windups, strikes;
	public static int burnedOut;

	public Burnout(EntityType<? extends Burnout> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 0.28 walks about 4.2 blocks a second: a walking player keeps level with it, a sprinting one gets away.
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.burnout." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, CALM);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		this.entityData.set(STATE, s);
	}

	// ---- light ----

	/** Light at a cell the way the player's DARK moodle reads it. */
	public static int light(Level level, BlockPos p) {
		return level.getMaxLocalRawBrightness(p);
	}

	/**
	 * Whether it may stand in floor cell C: all three cells of its body no brighter than the dark. Burning starts at
	 * {@link #BURN_AT}, two above that, so standing at the very edge of a pool of light never burns it.
	 */
	public static boolean dark(Level level, BlockPos c) {
		for (int dy = 0; dy <= 2; dy++) if (light(level, c.above(dy)) > Vitals.DARK_LIGHT) return false;
		return true;
	}

	/** The brightest light on its body: feet, chest, head, and the cells round its chest (a beam's pool lands there). */
	public int exposure() {
		Level level = this.level();
		BlockPos feet = this.blockPosition();
		int best = 0;
		for (int dy = 0; dy <= 2; dy++) best = Math.max(best, light(level, feet.above(dy)));
		BlockPos chest = feet.above();
		for (Direction d : Direction.Plane.HORIZONTAL) best = Math.max(best, light(level, chest.relative(d)) - 1);
		return best;
	}

	/** Pathfinding that treats lit cells as walls: it walks only the dark, and stops where the light begins. */
	static final class DarkNodeEvaluator extends WalkNodeEvaluator {
		@Override
		public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
			if (!dark(mob.level(), new BlockPos(x, y, z))) return PathType.BLOCKED;
			return super.getPathTypeOfMob(context, x, y, z, mob);
		}
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new GroundPathNavigation(this, level) {
			@Override
			protected PathFinder createPathFinder(int maxVisitedNodes) {
				this.nodeEvaluator = new DarkNodeEvaluator();
				this.nodeEvaluator.setCanPassDoors(true);
				return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
			}
		};
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (burning > 0) {
			this.getNavigation().stop();
			this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
			if (--burning == 0) {
				burnedOut++;
				this.kill(level);
			}
			return;
		}
		if (exposure() >= BURN_AT) {
			burnOut();
			return;
		}
		if (cooldown > 0) cooldown--;
		if (sulk > 0) sulk--;
		drag();
		Player target = sulk > 0 ? null : target(level);
		this.setTarget(target);
		if (target == null) {
			stopWinding();
			waited = 0;
			wander(level);
			return;
		}
		if (windup > 0) {
			this.getNavigation().stop();
			this.getLookControl().setLookAt(target, 30.0F, 30.0F);
			if (--windup == 0) {
				stopWinding();
				cooldown = STRIKE_COOLDOWN;
				level.broadcastEntityEvent(this, STRIKE_EVENT);
				this.playSound(STRIKE, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
				if (this.distanceTo(target) <= REACH + 0.3 && this.hasLineOfSight(target) && this.doHurtTarget(level, target)) strikes++;
			}
			return;
		}
		if (cooldown == 0 && this.distanceTo(target) <= REACH && this.hasLineOfSight(target)) {
			windup = WINDUP;
			windups++;
			setState(WINDING);
			this.getNavigation().stop();
			this.playSound(WINDUP_SOUND, 1.0F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		boolean targetLit = light(level, target.blockPosition()) > Vitals.DARK_LIGHT
				|| light(level, BlockPos.containing(target.getEyePosition())) > Vitals.DARK_LIGHT;
		if (targetLit && this.getNavigation().isDone()) {
			// at the edge of the light: stand and watch, and in time give up
			this.getLookControl().setLookAt(target, 10.0F, 10.0F);
			if (++waited > GIVE_UP) {
				waited = 0;
				sulk = 1200;
				this.setTarget(null);
				leave(level, target);
				return;
			}
		} else if (!targetLit) {
			waited = 0;
		}
		if (--repathIn <= 0) {
			this.getNavigation().moveTo(target, 1.0);
			repathIn = 10;
		}
	}

	private void burnOut() {
		burning = BURN;
		windup = 0;
		setState(BURNING);
		this.getNavigation().stop();
		this.playSound(BURN_SOUND, 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
	}

	private void stopWinding() {
		windup = 0;
		if (state() == WINDING) setState(CALM);
	}

	/** Its wire hands burn where they rake: the torso or an arm. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BURN, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
	}

	/** The nearest survival player in follow range, or null. */
	private @Nullable Player target(ServerLevel level) {
		double range = this.getAttributeValue(Attributes.FOLLOW_RANGE);
		Player best = null;
		double bestD = range * range;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || !this.canAttack(p)) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	/** Cable dragging over concrete while it walks. */
	private void drag() {
		if (stepIn > 0) stepIn--;
		Vec3 v = this.getDeltaMovement();
		if (stepIn == 0 && v.x * v.x + v.z * v.z > 0.0025) {
			this.playSound(STEP, 0.5F, 0.85F + this.random.nextFloat() * 0.3F);
			stepIn = 12 + this.random.nextInt(6);
		}
	}

	/** Nobody to hunt: now and then drift to another dark spot nearby. */
	private void wander(ServerLevel level) {
		if (!this.getNavigation().isDone() || this.random.nextInt(160) != 0) return;
		BlockPos here = this.blockPosition();
		for (int i = 0; i < 8; i++) {
			BlockPos c = here.offset(this.random.nextInt(17) - 8, 0, this.random.nextInt(17) - 8);
			if (standable(level, c) && dark(level, c)) {
				this.getNavigation().moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0.7);
				return;
			}
		}
	}

	/** Gives up on a player who stays in the light: walks off into the dark, away from them. */
	private void leave(ServerLevel level, Player from) {
		Vec3 away = this.position().subtract(from.position()).multiply(1, 0, 1);
		if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
		away = away.normalize();
		for (int r = 20; r >= 8; r -= 4) {
			BlockPos c = BlockPos.containing(this.getX() + away.x * r, this.getY(), this.getZ() + away.z * r);
			if (standable(level, c) && dark(level, c)) {
				this.getNavigation().moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0.8);
				return;
			}
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == STRIKE_EVENT) {
			this.windupAnimationState.stop();
			this.strikeAnimationState.start(this.tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	// ---- sounds ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return state() == CALM ? CRACKLE : null;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 100;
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
			this.idleAnimationState.animateWhen(!this.walkAnimation.isMoving() && state() == CALM && !this.strikeAnimationState.isStarted(),
					this.tickCount);
			if (this.strikeAnimationState.isStarted() && this.strikeAnimationState.getTimeInMillis(this.tickCount) > 600) this.strikeAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor)) {
			byte s = state();
			if (s == WINDING) this.windupAnimationState.start(this.tickCount);
			else this.windupAnimationState.stop();
			if (s == BURNING) {
				this.strikeAnimationState.stop();
				this.burnAnimationState.start(this.tickCount);
			}
		}
		super.onSyncedDataUpdated(accessor);
	}

	// ---- natural spawning ----

	/** Solid floor and three clear blocks over it. */
	public static boolean standable(Level level, BlockPos c) {
		if (!level.getBlockState(c.below()).isFaceSturdy(level, c.below(), Direction.UP)) return false;
		for (int i = 0; i < 3; i++) {
			BlockPos p = c.above(i);
			if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getFluidState(p).isEmpty()) return false;
		}
		return true;
	}

	/**
	 * Whether the player would see a Burnout standing in cell C: it is inside their view (about 110 degrees across) and
	 * there is a clear line from their eyes to its feet, middle or head. The warehouse is open, so out of sight
	 * mostly means behind them.
	 */
	public static boolean seen(Player player, BlockPos c) {
		Vec3 eye = player.getEyePosition();
		Vec3 dir = new Vec3(c.getX() + 0.5 - eye.x, 0, c.getZ() + 0.5 - eye.z);
		Vec3 look = player.getLookAngle().multiply(1, 0, 1);
		if (dir.lengthSqr() > 0.01 && look.lengthSqr() > 0.01 && dir.normalize().dot(look.normalize()) < 0.55) return false;
		for (double h : new double[] {0.3, 1.3, 2.3}) {
			Vec3 to = new Vec3(c.getX() + 0.5, c.getY() + h, c.getZ() + 0.5);
			if (player.level().clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
		}
		return false;
	}

	/** Every {@link #PERIOD} ticks per player in Level 1, maybe one, while fewer than {@link #CAP} are within 64 blocks. */
	static final int PERIOD = 400, CAP = 2;

	static void registerSpawns() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!level.dimension().equals(Level1.LEVEL) || !level.getGameRules().get(GameRules.SPAWN_MOBS)
					|| !level.getGameRules().get(GameRules.SPAWN_MONSTERS) || level.getDifficulty() == Difficulty.PEACEFUL) return;
			long time = level.getGameTime();
			for (ServerPlayer p : level.players()) {
				if (p.isSpectator() || (time + p.getId() * 13L) % PERIOD != 0) continue;
				if (level.getEntities(BackroomsEntities.BURNOUT, p.getBoundingBox().inflate(64), e -> true).size() >= CAP) continue;
				if (level.getRandom().nextFloat() < 0.5F) spawnNear(level, p, level.getRandom());
			}
		});
	}

	/** Places one on a dark floor cell 18-34 blocks from the player, out of their sight; null if no spot was found. */
	public static @Nullable Burnout spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		int y = Level1Layout.FLOOR_Y + 1;
		for (int i = 0; i < 48; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 18 + random.nextDouble() * 16;
			BlockPos c = BlockPos.containing(player.getX() + Math.cos(a) * r, y, player.getZ() + Math.sin(a) * r);
			if (!level.hasChunkAt(c) || !standable(level, c) || light(level, c) > 2 || light(level, c.above(2)) > 2 || seen(player, c)) continue;
			Burnout b = BackroomsEntities.BURNOUT.create(level, EntitySpawnReason.NATURAL);
			if (b == null) return null;
			b.setPos(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
			b.setYRot(random.nextFloat() * 360);
			if (!level.noCollision(b)) continue;
			b.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
			level.addFreshEntity(b);
			return b;
		}
		return null;
	}
}
