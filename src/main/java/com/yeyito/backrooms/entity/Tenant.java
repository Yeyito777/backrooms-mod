package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level0Layout;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.JumpControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wallpaper that stood up: a 2.7-block stalker that moves only while no one is looking (design/creatures/tenant/).
 *
 * <p>Every tick the server asks whether any player is looking at it (a 66° view cone plus line of sight, the
 * Creaking's test). While watched it is frozen: no path, no turning, no pushes, no knockback. When the watcher is
 * behind it and close, it looks back over the shoulder on their side ({@code turn_head} / {@code turn_head_left})
 * and holds that until it is unseen again. Unwatched, it hops from wall to wall toward its target, choosing spots
 * the player can't see, and stands flat against each one facing the wall for a moment; within {@link #CLOSE}
 * blocks it comes straight at them. Adjacent and unwatched, it winds up (a tearing-paper sound, {@link #WINDUP}
 * ticks) and strikes; a look during the wind-up freezes it and cancels the strike.
 */
public class Tenant extends Monster {
	private static final EntityDataAccessor<Boolean> WATCHED = SynchedEntityData.defineId(Tenant.class, EntityDataSerializers.BOOLEAN);
	/** 0 no turn, 1 over its right shoulder (turn_head), 2 over its left (turn_head_left). */
	private static final EntityDataAccessor<Byte> TURN = SynchedEntityData.defineId(Tenant.class, EntityDataSerializers.BYTE);

	/** Players farther than this can't freeze it (the fog closes at 72). */
	static final double WATCH_RANGE = 64.0;
	/** isLookingAtMe cone: dot > 1 - 0.6, about 66° from the crosshair, past a 16:9 screen's edges at fov 90. */
	static final double CONE = 0.6;
	/** Within this many blocks of its target it stops hopping between walls and comes straight on. */
	static final double CLOSE = 7.0;
	/** Ticks from the wind-up sound to the hit: the time a player has to turn round. */
	public static final int WINDUP = 14;
	/** Ticks after a strike before it can wind up again. */
	static final int STRIKE_COOLDOWN = 30;
	/** Only looks back over its shoulder at watchers this close. */
	static final double TURN_RANGE = 16.0;

	public static final SoundEvent MOVE = sound("move");
	public static final SoundEvent WINDUP_SOUND = sound("windup");
	public static final SoundEvent STRIKE = sound("strike");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState turnHeadAnimationState = new AnimationState();
	public final AnimationState turnHeadLeftAnimationState = new AnimationState();

	private int windup;
	private int cooldown;
	private int moveSoundIn;
	private int repathIn;
	/** The floor cell it is heading for or standing on, against a wall on side {@link #postWall}. */
	private @Nullable BlockPos post;
	private @Nullable Direction postWall;
	/** Ticks left standing at the post before it picks the next one; -1 while still walking there. */
	private int rest = -1;
	/** Wind-ups started and strikes landed (read by the QA). */
	public int windups, strikes;

	public Tenant(EntityType<? extends Tenant> type, Level level) {
		super(type, level);
		this.moveControl = new MoveControl<>(this) {
			@Override
			public void tick() {
				if (!Tenant.this.isWatched()) super.tick();
			}
		};
		this.lookControl = new LookControl(this) {
			@Override
			public void tick() {
				if (!Tenant.this.isWatched()) super.tick();
			}
		};
		this.jumpControl = new JumpControl(this) {
			@Override
			public void tick() {
				if (!Tenant.this.isWatched()) super.tick();
				else Tenant.this.setJumping(false);
			}
		};
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 0.34 walks about 5.1 blocks a second: faster than a player walking (4.3), slower than sprinting (5.6).
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.tenant." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(WATCHED, false);
		entityData.define(TURN, (byte) 0);
	}

	public boolean isWatched() {
		return this.entityData.get(WATCHED);
	}

	/** 0 none, 1 looking back over its right shoulder, 2 over its left. */
	public int turn() {
		return this.entityData.get(TURN);
	}

	public @Nullable BlockPos post() {
		return rest >= 0 ? post : null;
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				if (!Tenant.this.isWatched()) super.clientTick();
			}
		};
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new GroundPathNavigation(this, level) {
			@Override
			public void tick() {
				if (!Tenant.this.isWatched()) super.tick();
			}
		};
	}

	// ---- watched / frozen ----

	@Override
	public void aiStep() {
		if (this.level() instanceof ServerLevel level) {
			ServerPlayer watcher = watcher(level);
			boolean watched = watcher != null;
			if (watched != isWatched()) {
				this.entityData.set(WATCHED, watched);
				if (watched) {
					this.stopInPlace();
					this.windup = 0;
					this.entityData.set(TURN, turnFor(watcher));
				} else {
					this.entityData.set(TURN, (byte) 0);
				}
			}
		}
		super.aiStep();
	}

	/** The nearest player looking at it, or null. Any player counts (creative too); only survival ones are hunted. */
	private @Nullable ServerPlayer watcher(ServerLevel level) {
		ServerPlayer best = null;
		double bestD = WATCH_RANGE * WATCH_RANGE;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive()) continue;
			double d = p.distanceToSqr(this);
			if (d > bestD) continue;
			if (this.isLookingAtMe(p, CONE, false, true, this.getEyeY(), this.getY() + 0.5, (this.getEyeY() + this.getY()) / 2.0)) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	/** Which shoulder to look back over at a new watcher: none unless they stand behind it and close. */
	private byte turnFor(ServerPlayer p) {
		double dx = p.getX() - this.getX(), dz = p.getZ() - this.getZ();
		double len = Math.sqrt(dx * dx + dz * dz);
		if (len < 0.01 || len > TURN_RANGE) return 0;
		float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
		double facing = (-Mth.sin(yaw) * dx + Mth.cos(yaw) * dz) / len;
		if (facing > -0.15) return 0;
		// its right hand points to (-cos yaw, -sin yaw): facing south (yaw 0) that is west
		double right = -Mth.cos(yaw) * dx - Mth.sin(yaw) * dz;
		return (byte) (right >= 0 ? 1 : 2);
	}

	@Override
	public boolean isPushable() {
		return super.isPushable() && !isWatched();
	}

	@Override
	public void push(double xa, double ya, double za) {
		if (!isWatched()) super.push(xa, ya, za);
	}

	@Override
	public void knockback(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect) {
		if (!isWatched()) super.knockback(power, xd, zd, source, damage, comesFromEffect);
	}

	// ---- unwatched: stalk, close in, strike ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (cooldown > 0) cooldown--;
		if (isWatched()) return;
		Player target = target(level);
		this.setTarget(target);
		rustle();
		if (target == null) {
			windup = 0;
			if (post == null || rest < 0) settle(level);
			return;
		}
		if (windup > 0) {
			this.getNavigation().stop();
			this.getLookControl().setLookAt(target, 30.0F, 30.0F);
			if (--windup == 0) {
				cooldown = STRIKE_COOLDOWN;
				if (this.isWithinMeleeAttackRange(target) && this.hasLineOfSight(target) && this.doHurtTarget(level, target)) {
					strikes++;
					this.playSound(STRIKE, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
				}
			}
			return;
		}
		if (cooldown == 0 && this.isWithinMeleeAttackRange(target) && this.hasLineOfSight(target)) {
			windup = WINDUP;
			windups++;
			post = null;
			this.getNavigation().stop();
			this.playSound(WINDUP_SOUND, 0.9F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		if (this.distanceTo(target) < CLOSE || cooldown > 0) {
			post = null;
			rest = -1;
			if (--repathIn <= 0 || this.getNavigation().isDone()) {
				this.getNavigation().moveTo(target, 1.0);
				repathIn = 5;
			}
			return;
		}
		creep(level, target);
	}

	/** Its long fingers rake the back of whoever turned away: a cut to the torso or an arm. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.CUT, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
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

	/** Soft papery steps while it moves: one every 8-14 ticks, faint. */
	private void rustle() {
		if (moveSoundIn > 0) moveSoundIn--;
		Vec3 v = this.getDeltaMovement();
		if (moveSoundIn == 0 && v.x * v.x + v.z * v.z > 0.0025) {
			this.playSound(MOVE, 0.45F, 0.85F + this.random.nextFloat() * 0.3F);
			moveSoundIn = 8 + this.random.nextInt(7);
		}
	}

	/** Far off: hop to a wall spot nearer the target, out of its sight, and stand flat there a moment. */
	private void creep(ServerLevel level, Player target) {
		if (post != null) {
			if (rest < 0) {
				Vec3 flush = flushPoint(post, postWall);
				if (horizontalDistanceSqr(flush) < 0.8 * 0.8) {
					standAt(post, postWall);
					rest = 8 + this.random.nextInt(18);
				} else if (this.getNavigation().isDone()) {
					if (--repathIn <= 0) {
						post = null;
					} else {
						this.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
					}
				}
				return;
			}
			if (--rest > 0) return;
			post = null;
			rest = -1;
		}
		double now = this.distanceTo(target);
		BlockPos best = null;
		Direction bestWall = null;
		double bestScore = Double.MAX_VALUE;
		BlockPos here = this.blockPosition();
		for (int dx = -8; dx <= 8; dx++) {
			for (int dz = -8; dz <= 8; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos c = here.offset(dx, dy, dz);
					Direction wall = wallBeside(level, c);
					if (wall == null || !standable(level, c)) continue;
					double d = Math.sqrt(target.distanceToSqr(c.getX() + 0.5, c.getY(), c.getZ() + 0.5));
					if (d > now - 2.0 || d < 2.5) continue;
					double score = d + (seen(target, c) ? 6.0 : 0.0) + this.random.nextDouble() * 1.5;
					if (score < bestScore) {
						bestScore = score;
						best = c;
						bestWall = wall;
					}
				}
			}
		}
		if (best != null) {
			Path path = this.getNavigation().createPath(best, 0);
			if (path != null && path.canReach()) {
				post = best;
				postWall = bestWall;
				rest = -1;
				repathIn = 3;
				this.getNavigation().moveTo(path, 1.0);
				return;
			}
		}
		// no wall spot gets it closer: come straight on
		this.getNavigation().moveTo(target, 1.0);
	}

	/** No one to hunt: if it isn't standing on a wall already, go to the nearest one. */
	private void settle(ServerLevel level) {
		if (post != null && rest < 0) {
			creepTo(level);
			return;
		}
		BlockPos here = this.blockPosition();
		Direction wall = wallBeside(level, here);
		if (wall != null) {
			standAt(here, wall);
			post = here;
			postWall = wall;
			rest = Integer.MAX_VALUE;
			return;
		}
		for (int r = 1; r <= 6; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					BlockPos c = here.offset(dx, 0, dz);
					Direction w = wallBeside(level, c);
					if (w != null && standable(level, c)) {
						post = c;
						postWall = w;
						rest = -1;
						repathIn = 3;
						this.getNavigation().moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 1.0);
						return;
					}
				}
			}
		}
	}

	private void creepTo(ServerLevel level) {
		if (horizontalDistanceSqr(flushPoint(post, postWall)) < 0.8 * 0.8) {
			standAt(post, postWall);
			rest = Integer.MAX_VALUE;
		} else if (this.getNavigation().isDone() && --repathIn <= 0) {
			post = null;
		} else if (this.getNavigation().isDone()) {
			this.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
		}
	}

	private double horizontalDistanceSqr(Vec3 p) {
		double dx = p.x - this.getX(), dz = p.z - this.getZ();
		return dx * dx + dz * dz;
	}

	/** Steps the last few hundredths in (no one is watching) and turns its face to the wall. */
	private void standAt(BlockPos cell, Direction wall) {
		Vec3 p = flushPoint(cell, wall);
		this.getNavigation().stop();
		this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
		if (this.level().noCollision(this, this.getBoundingBox().move(p.x - this.getX(), 0, p.z - this.getZ()))) this.setPos(p.x, this.getY(), p.z);
		face(this, wall);
	}

	static void face(Tenant t, Direction wall) {
		float yaw = wall.toYRot();
		t.setYRot(yaw);
		t.yRotO = yaw;
		t.setYBodyRot(yaw);
		t.yBodyRotO = yaw;
		t.setYHeadRot(yaw);
		t.yHeadRotO = yaw;
		t.setXRot(0);
	}

	/** Where it stands in CELL to be flush with the wall on side WALL: hitbox edge 0.02 from the wallpaper. */
	public static Vec3 flushPoint(BlockPos cell, Direction wall) {
		double off = 0.5 - 0.3 - 0.02;
		return new Vec3(cell.getX() + 0.5 + wall.getStepX() * off, cell.getY(), cell.getZ() + 0.5 + wall.getStepZ() * off);
	}

	/** A side of floor cell C where a full wall stands at least two blocks high, or null; random among several. */
	public static @Nullable Direction wallBeside(Level level, BlockPos c) {
		Direction found = null;
		int n = 0;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos w = c.relative(d);
			if (full(level, w) && full(level, w.above()) && full(level, w.above(2))) {
				n++;
				if (found == null || level.getRandom().nextInt(n) == 0) found = d;
			}
		}
		return found;
	}

	private static boolean full(Level level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		return s.isCollisionShapeFullBlock(level, p);
	}

	/** Solid floor and three clear blocks over it. */
	public static boolean standable(Level level, BlockPos c) {
		if (!level.getBlockState(c.below()).isFaceSturdy(level, c.below(), Direction.UP)) return false;
		for (int i = 0; i < 3; i++) {
			BlockPos p = c.above(i);
			if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getFluidState(p).isEmpty()) return false;
		}
		return true;
	}

	/** Whether the player has a clear line from their eyes to a Tenant standing in cell C (feet, middle or head). */
	public static boolean seen(Player player, BlockPos c) {
		Vec3 eye = player.getEyePosition();
		for (double h : new double[] {0.3, 1.4, 2.45}) {
			Vec3 to = new Vec3(c.getX() + 0.5, c.getY() + h, c.getZ() + 0.5);
			if (player.level().clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
		}
		return false;
	}

	// ---- sounds ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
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
			this.idleAnimationState.animateWhen(!this.walkAnimation.isMoving() && turn() == 0, this.tickCount);
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (TURN.equals(accessor)) {
			int t = turn();
			if (t == 1) this.turnHeadAnimationState.start(this.tickCount);
			else this.turnHeadAnimationState.stop();
			if (t == 2) this.turnHeadLeftAnimationState.start(this.tickCount);
			else this.turnHeadLeftAnimationState.stop();
		}
		super.onSyncedDataUpdated(accessor);
	}

	// ---- natural spawning ----

	/** One at a time near a player, now and then: against a wall 14-26 blocks off, out of their sight, face to the wall. */
	static void registerSpawns() {
		Level0Spawner.register(new Level0Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.TENANT;
			}

			@Override
			public int cap() {
				return 1;
			}

			@Override
			public int period() {
				return 1200;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				return random.nextFloat() < 0.35F && spawnNear(level, player, random) != null;
			}
		});
	}

	/** Places one against a wall 14-26 blocks from the player where they can't see it; null if no spot was found. */
	public static @Nullable Tenant spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		Level0Layout layout = new Level0Layout(level.getSeed());
		for (int i = 0; i < 48; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 14 + random.nextDouble() * 12;
			int x = Mth.floor(player.getX() + Math.cos(a) * r), z = Mth.floor(player.getZ() + Math.sin(a) * r);
			BlockPos c = new BlockPos(x, layout.floorY(x, z) + 1, z);
			if (!level.hasChunkAt(c)) continue;
			Direction wall = wallBeside(level, c);
			if (wall == null || !standable(level, c) || seen(player, c)) continue;
			// snapped to the block grid and flush to the wall, the spot can drift out of 14-26: keep to it
			Vec3 p = flushPoint(c, wall);
			double d = Math.sqrt(player.distanceToSqr(p));
			if (d < 14 || d > 26) continue;
			Tenant t = BackroomsEntities.TENANT.create(level, EntitySpawnReason.NATURAL);
			if (t == null) return null;
			t.setPos(p.x, p.y, p.z);
			face(t, wall);
			if (!level.noCollision(t)) continue;
			t.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
			t.post = c;
			t.postWall = wall;
			t.rest = 0;
			level.addFreshEntity(t);
			return t;
		}
		return null;
	}
}
