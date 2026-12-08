package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level0Layout;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * A soaked patch of carpet that gets up on six pale legs (design/creatures/sop/NOTES.md).
 *
 * <p>The server runs one state machine and syncs it as {@link #DATA_STATE} plus the game time the state began
 * ({@link #DATA_SINCE}); the client starts the matching animation from those, so both sides agree on where in an
 * animation the Sop is. Transitions only happen where the animations join without a jump: {@code rise} starts at the
 * end of a {@code dormant} cycle (4 s), {@code flatten} and the stop of {@code crawl} at the end of a crawl cycle
 * (0.5 s); standing still holds the last frame of {@code rise}, which is crawl's first frame.
 */
public class Sop extends Monster {
	public static final byte DORMANT = 0, RISING = 1, STANDING = 2, CRAWLING = 3, FLATTENING = 4;

	/** Animation lengths in ticks (NOTES "Animations"). */
	public static final int DORMANT_LOOP = 80, RISE = 30, CRAWL_LOOP = 10, FLATTEN = 12;
	/** Hitbox switches, ticks into rise / flatten (NOTES "When to switch"). */
	public static final int RISE_TALL_AT = 6, FLATTEN_LOW_AT = 10;

	/** A player this close (and in sight) wakes it. */
	public static final double WAKE_RANGE = 4.0;
	/** Once woken it rises at the next dormant cycle end, unless the player has gone this far. */
	static final double WAKE_KEEP_RANGE = 10.0;
	/** Out of sight this long, or farther than GIVE_UP_RANGE, and it lies back down. */
	public static final int LOSE_AFTER = 80;
	static final double GIVE_UP_RANGE = 16.0;
	static final double REACQUIRE_RANGE = 8.0;

	public static final EntityDimensions DORMANT_SIZE = EntityDimensions.scalable(1.5F, 0.25F).withEyeHeight(0.15F);
	public static final EntityDimensions RISEN_SIZE = EntityDimensions.scalable(1.25F, 1.1F).withEyeHeight(0.8F);

	public static final SoundEvent RISE_SOUND = sound("rise");
	public static final SoundEvent STEP_SOUND = sound("step");
	public static final SoundEvent BITE_SOUND = sound("bite");
	public static final SoundEvent HURT_SOUND = sound("hurt");
	public static final SoundEvent DEATH_SOUND = sound("death");

	private static final EntityDataAccessor<Integer> DATA_SINCE = SynchedEntityData.defineId(Sop.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(Sop.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> DATA_TALL = SynchedEntityData.defineId(Sop.class, EntityDataSerializers.BOOLEAN);

	public final AnimationState dormantAnimationState = new AnimationState();
	public final AnimationState riseAnimationState = new AnimationState();
	public final AnimationState crawlAnimationState = new AnimationState();
	public final AnimationState flattenAnimationState = new AnimationState();

	/** Client: lying on soaked carpet, so the renderer draws its top as wet carpet (chosen each time it lies down). */
	public boolean soakedLook;

	/** Server: the player that woke it (rises at the next dormant cycle end while set). */
	private @Nullable Player waker;
	/** Server: last tick the target was in sight. */
	private int lastSeen;
	/** Server: lost the player; stops, squares up to the grid and flattens. */
	private boolean settling;

	public Sop(EntityType<? extends Sop> type, Level level) {
		super(type, level);
		this.xpReward = 5;
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.sop." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.32)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, GIVE_UP_RANGE)
				.add(Attributes.STEP_HEIGHT, 0.6);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(DATA_SINCE, 0);
		data.define(DATA_STATE, DORMANT);
		data.define(DATA_TALL, false);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true) {
			@Override
			public boolean canUse() {
				return ((Sop) this.mob).hunting() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return ((Sop) this.mob).hunting() && super.canContinueToUse();
			}
		});
	}

	// ---- state ----

	public byte state() {
		return this.entityData.get(DATA_STATE);
	}

	/** Game time the current state began (both sides). */
	public int since() {
		return this.entityData.get(DATA_SINCE);
	}

	public boolean isTall() {
		return this.entityData.get(DATA_TALL);
	}

	public boolean isRisen() {
		byte s = state();
		return s == STANDING || s == CRAWLING;
	}

	/** Up, with a target, and not settling: the chase goal runs. */
	boolean hunting() {
		return isRisen() && !settling && getTarget() != null;
	}

	public boolean isSettling() {
		return settling;
	}

	private int now() {
		return (int) level().getGameTime();
	}

	private int elapsed() {
		return now() - since();
	}

	private void setState(byte state) {
		this.entityData.set(DATA_SINCE, now());
		this.entityData.set(DATA_STATE, state);
	}

	private void setTall(boolean tall) {
		if (isTall() != tall) {
			this.entityData.set(DATA_TALL, tall);
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		return isTall() ? RISEN_SIZE : DORMANT_SIZE;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_TALL.equals(accessor)) refreshDimensions();
		if (DATA_STATE.equals(accessor) && level().isClientSide()) startAnimation();
	}

	/** Client: plays the animation for the synced state, started back at the tick the state began. */
	private void startAnimation() {
		int start = this.tickCount - Math.max(0, elapsed());
		dormantAnimationState.stop();
		riseAnimationState.stop();
		crawlAnimationState.stop();
		flattenAnimationState.stop();
		switch (state()) {
			case DORMANT -> {
				dormantAnimationState.start(start);
				soakedLook = onSoakedCarpet();
			}
			case RISING -> riseAnimationState.start(start);
			// standing holds rise's last frame (= crawl's first)
			case STANDING -> riseAnimationState.start(this.tickCount - RISE);
			case CRAWLING -> crawlAnimationState.start(start);
			case FLATTENING -> flattenAnimationState.start(start);
			default -> {}
		}
	}

	/** At least 3 of the 4 floor blocks under its corners are wet carpet. */
	public boolean onSoakedCarpet() {
		int n = 0;
		for (int i = 0; i < 4; i++) {
			BlockPos p = BlockPos.containing(getX() + ((i & 1) == 0 ? -0.5 : 0.5), getY() - 0.5, getZ() + ((i & 2) == 0 ? -0.5 : 0.5));
			if (level().getBlockState(p).is(BackroomsBlocks.WET_CARPET)) n++;
		}
		return n >= 3;
	}

	// ---- server behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		int t = elapsed();
		switch (state()) {
			case DORMANT -> tickDormant(level, t);
			case RISING -> {
				if (t >= RISE_TALL_AT) setTall(true);
				if (t >= RISE) {
					lastSeen = this.tickCount;
					setState(STANDING);
				}
			}
			case STANDING, CRAWLING -> tickRisen(level, t);
			case FLATTENING -> {
				if (t >= FLATTEN_LOW_AT) setTall(false);
				if (t >= FLATTEN) {
					setTarget(null);
					waker = null;
					settling = false;
					setState(DORMANT);
				}
			}
			default -> {}
		}
	}

	private void tickDormant(ServerLevel level, int t) {
		getNavigation().stop();
		setTall(false);
		if (waker != null && (!waker.isAlive() || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(waker)
				|| waker.level() != level || distanceTo(waker) > WAKE_KEEP_RANGE)) waker = null;
		if (waker == null) {
			Player near = level.getNearestPlayer(getX(), getY(), getZ(), WAKE_RANGE, p -> EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(p)
					&& Math.abs(p.getY() - getY()) < 2.5 && hasLineOfSight(p));
			if (near != null) waker = near;
		}
		// rise only where dormant's cycle ends, so the swell hands over to rise without a jump
		if (waker != null && t > 0 && t % DORMANT_LOOP == 0) {
			setTarget(waker);
			lastSeen = this.tickCount;
			playSound(RISE_SOUND, 1.0F, 0.95F + this.random.nextFloat() * 0.1F);
			setState(RISING);
		}
	}

	private void tickRisen(ServerLevel level, int t) {
		LivingEntity target = getTarget();
		if (target != null && (!target.isAlive() || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(target) || target.level() != level)) {
			setTarget(target = null);
		}
		if (target == null) {
			Player p = level.getNearestPlayer(getX(), getY(), getZ(), REACQUIRE_RANGE, q -> EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(q) && hasLineOfSight(q));
			if (p != null && !settling) setTarget(target = p);
		}
		if (target != null && getSensing().hasLineOfSight(target)) lastSeen = this.tickCount;
		if (!settling && (target == null || this.tickCount - lastSeen > LOSE_AFTER || distanceTo(target) > GIVE_UP_RANGE)) {
			settling = true;
			setTarget(null);
		}
		if (settling) {
			getNavigation().stop();
			// square up to the block grid so the patch lies along it
			float goal = Math.round(getYRot() / 90.0F) * 90.0F;
			float yaw = Mth.approachDegrees(getYRot(), goal, 12.0F);
			setYRot(yaw);
			this.yBodyRot = yaw;
			this.yHeadRot = yaw;
		}
		boolean moving = getNavigation().isInProgress() || getDeltaMovement().horizontalDistanceSqr() > 1.0E-4;
		if (state() == STANDING) {
			if (moving) setState(CRAWLING);
			else if (settling && Mth.degreesDifferenceAbs(getYRot(), Math.round(getYRot() / 90.0F) * 90.0F) < 0.5F) {
				setState(FLATTENING);
			}
		} else if (t > 0 && t % CRAWL_LOOP == 0 && !moving) {
			// crawl's cycle end is the standing pose
			setState(STANDING);
		}
	}

	@Override
	public void tick() {
		super.tick();
		// a Sop first seen lying down gets no state update (dormant is the default), so start its loop here
		if (level().isClientSide() && !dormantAnimationState.isStarted() && !riseAnimationState.isStarted()
				&& !crawlAnimationState.isStarted() && !flattenAnimationState.isStarted()) startAnimation();
		if (!isRisen()) {
			// lying or getting up/down: it does not turn or slide
			setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
			if (state() == DORMANT || state() == RISING) {
				// lying on the block grid
				float yaw = Math.round(getYRot() / 90.0F) * 90.0F;
				setYRot(yaw);
				this.yRotO = yaw;
				this.yBodyRot = yaw;
				this.yBodyRotO = yaw;
				this.yHeadRot = yaw;
				this.yHeadRotO = yaw;
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof Player p && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(p)) {
			if (state() == DORMANT) waker = p;
			else if (isRisen()) {
				settling = false;
				setTarget(p);
				lastSeen = this.tickCount;
			}
		}
		return hurt;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		// it bites low: the hit lands on a leg, as a bite
		boolean hit = Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BITE, BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG);
		if (hit) playSound(BITE_SOUND, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
		return hit;
	}

	@Override
	public void knockback(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect) {
		if (isRisen()) super.knockback(power, xd, zd, source, damage, comesFromEffect);
	}

	@Override
	public boolean isPushable() {
		return isRisen() && super.isPushable();
	}

	@Override
	protected void pushEntities() {
		if (isRisen()) super.pushEntities();
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return state() == DORMANT && super.removeWhenFarAway(distSqr);
	}

	// ---- sounds: silent while it lies there ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return HURT_SOUND;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return DEATH_SOUND;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState block) {
		if (isRisen()) playSound(STEP_SOUND, 0.35F, 0.9F + this.random.nextFloat() * 0.2F);
	}

	// ---- save ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		// it saves lying down or up; mid-animation states come back as their end
		byte s = state();
		output.putByte("SopState", s == RISING || isRisen() ? STANDING : DORMANT);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		byte s = input.getByteOr("SopState", DORMANT);
		this.entityData.set(DATA_STATE, s == STANDING ? STANDING : DORMANT);
		this.entityData.set(DATA_TALL, s == STANDING);
		refreshDimensions();
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
		// the patch lines up with the carpet's block grid
		float yaw = Math.round(getYRot() / 90.0F) * 90.0F;
		setYRot(yaw);
		this.yBodyRot = yaw;
		this.yHeadRot = yaw;
		this.entityData.set(DATA_SINCE, (int) level.getLevel().getGameTime());
		return super.finalizeSpawn(level, difficulty, reason, group);
	}

	// ---- natural spawning ----

	/** One rare try every 20 s per player: up to 2 near a player, dormant on a 2 x 2 of soaked carpet, out of reach. */
	static void registerSpawns() {
		Level0Spawner.register(new Level0Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.SOP;
			}

			@Override
			public int cap() {
				return 2;
			}

			@Override
			public int period() {
				return 400;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				if (random.nextFloat() > 0.5F) return false;
				for (int attempt = 0; attempt < 6; attempt++) {
					double angle = random.nextDouble() * Math.PI * 2;
					double dist = 14 + random.nextDouble() * 30;
					int cx = Mth.floor(player.getX() + Math.cos(angle) * dist);
					int cz = Mth.floor(player.getZ() + Math.sin(angle) * dist);
					BlockPos spot = findSoakedSpot(level, cx, cz, 6);
					if (spot == null) continue;
					return spawnDormant(level, spot, random.nextInt(4) * 90.0F, EntitySpawnReason.NATURAL) != null;
				}
				return false;
			}
		});
	}

	/**
	 * A corner (x, z) within {@code radius} of (cx, cz) whose four floor blocks around it are all wet carpet with
	 * room above, so a dormant Sop centred on it lies wholly on the soaked patch; null if there is none.
	 */
	public static @Nullable BlockPos findSoakedSpot(ServerLevel level, int cx, int cz, int radius) {
		Level0Layout layout = new Level0Layout(level.getSeed());
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int x = cx + dx, z = cz + dz;
				int y = layout.floorY(x, z);
				if (!level.hasChunkAt(new BlockPos(x, y, z)) || !level.hasChunkAt(new BlockPos(x - 1, y, z - 1))) continue;
				if (!soaked(level, x, y, z) || !soaked(level, x - 1, y, z) || !soaked(level, x, y, z - 1) || !soaked(level, x - 1, y, z - 1)) continue;
				double d = dx * dx + dz * dz;
				if (d < bestD) {
					AABB box = DORMANT_SIZE.makeBoundingBox(x, y + 1, z);
					if (!level.noCollision(box)) continue;
					bestD = d;
					best = new BlockPos(x, y + 1, z);
				}
			}
		}
		return best;
	}

	private static boolean soaked(ServerLevel level, int x, int y, int z) {
		return level.getBlockState(new BlockPos(x, y, z)).is(BackroomsBlocks.WET_CARPET)
				&& level.getBlockState(new BlockPos(x, y + 1, z)).isAir();
	}

	/** Places a dormant Sop centred on the block corner {@code at} (as {@link #findSoakedSpot} gives). */
	public static @Nullable Sop spawnDormant(ServerLevel level, BlockPos at, float yaw, EntitySpawnReason reason) {
		Sop sop = BackroomsEntities.SOP.create(level, reason);
		if (sop == null) return null;
		sop.snapTo(at.getX(), at.getY(), at.getZ(), yaw, 0.0F);
		sop.finalizeSpawn(level, level.getCurrentDifficultyAt(at), reason, null);
		level.addFreshEntity(sop);
		return sop;
	}
}
