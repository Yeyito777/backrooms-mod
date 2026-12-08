package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Long pale arms hanging through a missing ceiling tile; it never walks (design/creatures/dangler/).
 *
 * <p>It is a small state machine on the server whose phase is synced to the client, where each phase starts its
 * animation: {@code lower} -> {@code idle} (sway) until a player comes within {@link #TRIGGER} blocks of the hole
 * -> {@code reach} (pulls back, lurches, hits at {@link #HIT_TICK}) -> {@code retract_grab} -> hidden. Hurt or stared
 * at for long it plays {@code retract} instead. Hidden it is invisible and has no hitbox; after a cooldown it lowers
 * again, but only while no player is looking at the hole. Only the sequences in NOTES.md are ever played.
 */
public class Dangler extends Monster {
	public enum Phase { LOWER, IDLE, REACH, RETRACT_GRAB, RETRACT, HIDDEN }

	/** Animation lengths in ticks (cube's dangler.json). */
	static final int LOWER_TICKS = 30, IDLE_LOOP = 80, REACH_TICKS = 20, RETRACT_TICKS = 24;
	/** The claws close here in the reach (0.75 s): the hit lands now or not at all. */
	static final int HIT_TICK = 15;
	/** A player within this many blocks of the hole, horizontally, on the floor under it, sets off the reach. */
	public static final double TRIGGER = 1.5;
	/** At the hit the claws are about 2 blocks out in front, at shoulder height: anyone this close is caught. */
	static final double HIT_RANGE = 2.5;
	/** Staring up at the hole this long makes it pull back up (at the end of a sway, or at once after STARE_FORCE). */
	static final int STARE_TICKS = 50, STARE_FORCE = 120;
	/** Ticks hidden before it may lower again. */
	static final int COOLDOWN_MIN = 400, COOLDOWN_MAX = 800;

	private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(Dangler.class, EntityDataSerializers.BYTE);

	public static final SoundEvent CREAK = sound("creak");
	public static final SoundEvent REACH = sound("reach");
	public static final SoundEvent GRAB = sound("grab");
	public static final SoundEvent RETRACT = sound("retract");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState reachAnimationState = new AnimationState();
	public final AnimationState retractGrabAnimationState = new AnimationState();
	public final AnimationState retractAnimationState = new AnimationState();
	public final AnimationState lowerAnimationState = new AnimationState();

	private int phaseTicks;
	private int cooldown;
	private int stare;
	private @Nullable Vec3 anchor;
	private @Nullable Player target;

	public Dangler(EntityType<? extends Dangler> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.dangler." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 16.0);
	}

	// ---- phase ----

	public Phase phase() {
		return Phase.values()[this.entityData.get(PHASE)];
	}

	public boolean hidden() {
		return phase() == Phase.HIDDEN;
	}

	private void setPhase(Phase phase) {
		this.entityData.set(PHASE, (byte) phase.ordinal());
		this.phaseTicks = 0;
		if (phase == Phase.HIDDEN) this.cooldown = COOLDOWN_MIN + this.random.nextInt(COOLDOWN_MAX - COOLDOWN_MIN + 1);
		if (phase == Phase.RETRACT || phase == Phase.RETRACT_GRAB) fromHole(RETRACT, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
		if (phase == Phase.REACH) fromHole(REACH, 1.0F, 0.95F + this.random.nextFloat() * 0.1F);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, (byte) Phase.IDLE.ordinal());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (PHASE.equals(accessor) && this.level().isClientSide()) startAnimation(phase());
	}

	/** Client: the phase's animation, with every other one stopped (only one plays at a time). Hidden keeps the held retract. */
	private void startAnimation(Phase phase) {
		if (phase == Phase.HIDDEN) return;
		AnimationState next = switch (phase) {
			case LOWER -> lowerAnimationState;
			case REACH -> reachAnimationState;
			case RETRACT_GRAB -> retractGrabAnimationState;
			case RETRACT -> retractAnimationState;
			default -> idleAnimationState;
		};
		for (AnimationState s : new AnimationState[] {idleAnimationState, reachAnimationState, retractGrabAnimationState, retractAnimationState, lowerAnimationState})
			if (s != next) s.stop();
		next.start(this.tickCount);
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
		hangFromCeiling();
		setPhase(Phase.LOWER);
		return super.finalizeSpawn(level, difficulty, reason, groupData);
	}

	/**
	 * Lifts it so its top sits just under the first ceiling above (within 6 blocks), as it does under a missing tile
	 * in a 4-block Level 0 room; from an egg or a command its arms then hang from the ceiling, not from mid-air.
	 */
	private void hangFromCeiling() {
		BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
		for (int i = 0; i < 6; i++) {
			pos.move(0, 1, 0);
			if (!this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty()) {
				double y = pos.getY() - this.getBbHeight() - 0.1;
				if (y >= this.getY() - 0.01 && this.level().noCollision(this.getType().getSpawnAABB(this.getX(), y, this.getZ()))) this.setPos(this.getX(), y, this.getZ());
				return;
			}
		}
	}

	// ---- fixed in place ----

	@Override
	protected BodyRotationControl createBodyControl() {
		// It turns only when it reaches: body and head follow the yaw the server sets.
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				Dangler.this.yBodyRot = Dangler.this.getYRot();
				Dangler.this.yHeadRot = Dangler.this.getYRot();
			}
		};
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(double x, double y, double z) {}

	@Override
	protected void doPush(Entity entity) {}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return !hidden() && super.isPickable();
	}

	@Override
	public boolean canBeHitByProjectile() {
		return !hidden() && super.canBeHitByProjectile();
	}

	@Override
	public boolean isInvisible() {
		return hidden() || super.isInvisible();
	}

	// ---- behaviour ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			if (!hidden() && !idleAnimationState.isStarted() && !reachAnimationState.isStarted() && !retractGrabAnimationState.isStarted()
					&& !retractAnimationState.isStarted() && !lowerAnimationState.isStarted()) startAnimation(phase());
			return;
		}
		if (anchor == null) {
			hangFromCeiling(); // summoned with NBT, finalizeSpawn never ran
			anchor = this.position();
		}
		this.setDeltaMovement(Vec3.ZERO);
		if (this.position().distanceToSqr(anchor) > 1.0E-4) this.setPos(anchor);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.isDeadOrDying()) return;
		phaseTicks++;
		switch (phase()) {
			case LOWER -> {
				if (phaseTicks >= LOWER_TICKS) {
					Player p = victim(level);
					if (p != null) reach(p);
					else setPhase(Phase.IDLE);
				}
			}
			case IDLE -> idle(level);
			case REACH -> reaching(level);
			case RETRACT_GRAB, RETRACT -> {
				if (phaseTicks >= RETRACT_TICKS) setPhase(Phase.HIDDEN);
			}
			case HIDDEN -> {
				if (cooldown > 0) cooldown--;
				else if (!watched(level)) setPhase(Phase.LOWER);
			}
		}
	}

	private void idle(ServerLevel level) {
		Player p = victim(level);
		if (p != null) {
			// NOTES: starting reach mid-sway jumps the pose by up to 8 degrees, which hardly shows; waiting for the end
			// of the sway (up to 4 s) would let anyone walk through, so it reaches at once.
			reach(p);
			return;
		}
		if (staredAt(level)) stare++;
		else stare = Math.max(0, stare - 2);
		boolean loopEnd = phaseTicks % IDLE_LOOP == 0;
		if (stare >= STARE_FORCE || (stare >= STARE_TICKS && loopEnd)) {
			stare = 0;
			setPhase(Phase.RETRACT);
		}
	}

	private void reach(Player p) {
		target = p;
		face(p, 360.0F);
		setPhase(Phase.REACH);
	}

	private void reaching(ServerLevel level) {
		// Pulls back for 0.25 s, then lurches: it keeps turning after its target until the claws start to close.
		if (target != null && phaseTicks < 11) face(target, 25.0F);
		if (phaseTicks == HIT_TICK) {
			Player caught = null;
			double best = Double.MAX_VALUE;
			for (Player p : level.players()) {
				if (!targetable(p)) continue;
				double d = horizontal(p);
				if (d <= HIT_RANGE && d < best && underneath(p)) {
					best = d;
					caught = p;
				}
			}
			if (caught != null && this.doHurtTarget(level, caught)) {
				this.playSound(GRAB, 1.0F, 0.95F + this.random.nextFloat() * 0.1F);
			}
		}
		if (phaseTicks >= REACH_TICKS) {
			target = null;
			setPhase(Phase.RETRACT_GRAB);
		}
	}

	/** The claws close on the arms or the head from above: blunt, a grab that can wrench an arm out of its socket. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM, BodyPart.HEAD);
	}

	@Override
	protected void playAttackSound() {}

	/** A player it would reach for now: in survival or adventure, on the floor below, within TRIGGER of the hole, in plain view of it. */
	private @Nullable Player victim(ServerLevel level) {
		Player best = null;
		double bestD = Double.MAX_VALUE;
		for (Player p : level.players()) {
			if (!targetable(p) || !underneath(p)) continue;
			double d = horizontal(p);
			if (d <= TRIGGER + p.getBbWidth() / 2 && d < bestD && this.hasLineOfSight(p)) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	private boolean targetable(Player p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && p.level() == this.level();
	}

	private boolean underneath(Player p) {
		return p.getY() > this.getY() - 1.5 && p.getY() < this.getY() + 2.0;
	}

	private double horizontal(Entity e) {
		double dx = e.getX() - this.getX(), dz = e.getZ() - this.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	private void face(Entity e, float maxStep) {
		float yaw = (float) (Mth.atan2(e.getZ() - this.getZ(), e.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
		float next = Mth.approachDegrees(this.getYRot(), yaw, maxStep);
		this.setYRot(next);
		this.setYHeadRot(next);
		this.yBodyRot = next;
	}

	/** Just under the middle of the hole: what a player looks at to see it. */
	public Vec3 hole() {
		return new Vec3(this.getX(), this.getY() + this.getBbHeight() + 0.05, this.getZ());
	}

	private boolean sees(Player p, Vec3 point, double minDot) {
		Vec3 eye = p.getEyePosition();
		Vec3 to = point.subtract(eye);
		double dist = to.length();
		if (dist > 48.0 || dist < 1.0E-3) return false;
		if (p.getViewVector(1.0F).normalize().dot(to.scale(1.0 / dist)) < minDot) return false;
		return this.level().clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	/** Some player has the hole in view (within 60 degrees of where they look, nothing in between). */
	private boolean watched(ServerLevel level) {
		Vec3 hole = hole();
		for (Player p : level.players()) if (!p.isSpectator() && sees(p, hole, 0.5)) return true;
		return false;
	}

	/** Some player looks up right into the hole from close by (within 5 blocks, at least 20 degrees up). */
	private boolean staredAt(ServerLevel level) {
		Vec3 hole = hole();
		for (Player p : level.players()) {
			if (p.isSpectator() || p.getXRot() > -20.0F || horizontal(p) > 5.0) continue;
			if (sees(p, hole, 0.97)) return true;
		}
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// Hidden up in the plenum nothing reaches it, except what bypasses invulnerability (/kill, the void).
		if (hidden() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		boolean hurt = super.hurtServer(level, source, damage);
		Phase phase = phase();
		if (hurt && this.isAlive() && (phase == Phase.IDLE || phase == Phase.LOWER)) setPhase(Phase.RETRACT);
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		// It dies hauling itself back up, not keeling over: the renderer skips the death tilt.
		Phase phase = phase();
		if (!this.level().isClientSide() && phase != Phase.RETRACT && phase != Phase.RETRACT_GRAB && phase != Phase.HIDDEN) {
			this.entityData.set(PHASE, (byte) (phase == Phase.REACH ? Phase.RETRACT_GRAB : Phase.RETRACT).ordinal());
		}
	}

	// ---- sounds ----

	/** Plays from up in the hole (the body), where the grid creaks and the arms come from. */
	private void fromHole(SoundEvent sound, float volume, float pitch) {
		if (!this.isSilent()) this.level().playSound(null, this.getX(), this.getY() + this.getBbHeight(), this.getZ(), sound, this.getSoundSource(), volume, pitch);
	}

	@Override
	public void playAmbientSound() {
		SoundEvent s = getAmbientSound();
		if (s != null) fromHole(s, getSoundVolume(), getVoicePitch());
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return phase() == Phase.IDLE ? CREAK : null;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 360;
	}

	@Override
	protected float getSoundVolume() {
		return 0.8F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return DEATH;
	}

	// ---- save ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("hidden", hidden());
		output.putInt("cooldown", cooldown);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getBooleanOr("hidden", false)) {
			setPhase(Phase.HIDDEN);
			cooldown = input.getIntOr("cooldown", cooldown);
		}
	}

	// ---- natural spawning ----

	private static @Nullable Level0Props props;

	/** Level 0's props for this world (missing tiles are a pure function of the seed, like the rest of the layout). */
	static Level0Props props(long seed) {
		Level0Props p = props;
		if (p == null || p.layout().seed() != seed) props = p = new Level0Props(new Level0Layout(seed));
		return p;
	}

	/** Missing tiles generated within the square of radius r around (x, z): {x, z} each. */
	public static List<int[]> holes(long seed, int x, int z, int r) {
		Level0Props p = props(seed);
		List<int[]> out = new ArrayList<>();
		for (int i = x - r; i <= x + r; i++) for (int j = z - r; j <= z + r; j++) if (p.missingTile(i, j)) out.add(new int[] {i, j});
		return out;
	}

	/**
	 * Danglers come and go under the missing tiles world generation leaves in the ceiling. A rule here rather than
	 * placement at chunk generation: it respects difficulty and the spawn gamerules like every other creature, refills
	 * a hole whose Dangler was killed or despawned, and puts a new one in hidden, so it only ever appears by lowering
	 * out of the ceiling while nobody is looking.
	 */
	static void registerSpawns() {
		Level0Spawner.register(new Level0Spawner.Rule() {
			public EntityType<?> type() { return BackroomsEntities.DANGLER; }
			public int cap() { return 2; }
			public int period() { return 200; }
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				return spawnNear(level, player, random);
			}
		});
	}

	private static boolean spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		List<int[]> holes = holes(level.getSeed(), player.getBlockX(), player.getBlockZ(), 40);
		Collections.shuffle(holes, new java.util.Random(random.nextLong()));
		Level0Layout layout = props(level.getSeed()).layout();
		for (int[] h : holes) {
			BlockPos tile = new BlockPos(h[0], layout.ceilingY(h[0], h[1]), h[1]);
			double x = h[0] + 0.5, z = h[1] + 0.5, y = layout.floorY(h[0], h[1]) + 1;
			if (!level.isLoaded(tile) || !level.getBlockState(tile).is(Level0Barriers.MISSING_CEILING_TILE)) continue;
			boolean near = false;
			for (Player p : level.players()) if (Math.abs(p.getX() - x) < 10 && Math.abs(p.getZ() - z) < 10) near = true;
			if (near) continue;
			if (!level.getEntities(BackroomsEntities.DANGLER, new AABB(tile).inflate(1, 4, 1), e -> true).isEmpty()) continue;
			if (!level.noCollision(BackroomsEntities.DANGLER.getSpawnAABB(x, y, z))) continue;
			Dangler d = BackroomsEntities.DANGLER.create(level, EntitySpawnReason.NATURAL);
			if (d == null) return false;
			d.snapTo(x, y, z, random.nextFloat() * 360.0F, 0.0F);
			d.finalizeSpawn(level, level.getCurrentDifficultyAt(tile), EntitySpawnReason.NATURAL, null);
			d.setPos(x, y, z);
			d.setPhase(Phase.HIDDEN);
			d.cooldown = 20 + random.nextInt(100);
			level.addFreshEntity(d);
			return true;
		}
		return false;
	}
}
