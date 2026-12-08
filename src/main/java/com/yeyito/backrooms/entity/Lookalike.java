package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.Optional;
import java.util.UUID;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Someone at the far end of the hall wearing your skin (design/creatures/lookalike/). It is your reflection without a
 * mirror: while you watch it, it stands where a mirror between you would put you (step aside and it steps aside, stop
 * and it stops, turn and it turns, crouch, swing), drawn mirror-image in the skin of the player it copies.
 *
 * <p>An encounter is a run of sightings. Each starts with it standing, unseen, at the end of a long sightline from you
 * (behind you or to the side, so you find it when you turn), and costs a little sanity when you notice it. Walk toward
 * it and the mirror breaks: it turns away, steps out of sight and is gone, and the next sighting is farther off.
 * Look away and leave it and the next one is nearer ({@link #BANDS}). After four ignored sightings it is behind you:
 * its footsteps follow yours, a little faster, and stop when you stop. Turn round and it is caught, close, mirroring you
 * again. Let it reach you unseen and, after a breath at your ear ({@link #WINDUP} ticks), its hands close over your
 * eyes: a bruise, blindness for two seconds and a large loss of sanity, and it is gone. Whatever you do to it, it does
 * to you: a hit on it gives you half the damage back as its own blow.
 */
public class Lookalike extends Monster {
	public enum Phase { AWAY, POSTED, MIRROR, LEAVING, BEHIND, GRAB }

	private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(Lookalike.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> CROUCH = SynchedEntityData.defineId(Lookalike.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> OWNER =
			SynchedEntityData.defineId(Lookalike.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);

	/** Sighting distances {min, max} by stage: each ignored sighting moves it a band nearer; stage 4 is behind you. */
	public static final double[][] BANDS = {{26, 36}, {19, 26}, {13, 19}, {8, 13}};
	public static final int BEHIND_STAGE = BANDS.length;
	/** Where it starts following you, blocks behind. */
	static final double BEHIND_MIN = 9, BEHIND_MAX = 14;
	/** Noticed: within this cone (isLookingAtMe: dot > 1 - x, about 49° off the crosshair) with a clear line. */
	static final double NOTICE_CONE = 0.35;
	/** On screen: the wider cone it counts as watched in once noticed (about 66°, past a 16:9 screen at fov 90). */
	static final double WATCH_CONE = 0.6;
	/** It breaks the mirror when the gap closes under this share of the gap it was noticed at (and never under 5). */
	static final double BREAK_SHARE = 0.6, BREAK_MIN = 5;
	/** Ticks unseen before a watched sighting ends (it goes when you look away for this long). */
	static final int LOOK_AWAY = 30;
	/** Ticks between sightings: 30-70 s. */
	static final int GAP_MIN = 600, GAP_MAX = 1400;
	/** A posted sighting nobody notices goes after this long (counts as ignored). */
	static final int POST_TIMEOUT = 1200;
	/** A watched sighting with no one coming closer ends after this long (staring doesn't move it either way). */
	static final int STARE_TIMEOUT = 600;
	/** How long it follows behind before the encounter ends by itself. */
	static final int BEHIND_TIMEOUT = 4800;
	/** An encounter ends after this many sightings, or this many ticks (15 min). */
	static final int MAX_SIGHTINGS = 8, MAX_TICKS = 18000;
	/** From the breath at your ear to its hands over your eyes. */
	public static final int WINDUP = 20;
	/** Sanity lost: noticing it, catching it behind you, its hands over your eyes. */
	public static final float SANITY_SIGHTING = 0.05F, SANITY_CAUGHT = 0.08F, SANITY_GRAB = 0.2F;
	/** Its blow back, as a share of the damage you gave it. */
	public static final float MIRROR_SHARE = 0.5F;
	/** Behind you it walks this much faster than you do, so walking on lets it catch up. */
	static final double FOLLOW_GAIN = 1.25;

	private static final byte EVENT_SWING = 90, EVENT_GRAB = 91;

	public static final SoundEvent STEP = sound("step");
	public static final SoundEvent BREATH = sound("breath");
	public static final SoundEvent GRAB = sound("grab");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState crouchAnimationState = new AnimationState();
	public final AnimationState swingAnimationState = new AnimationState();
	public final AnimationState grabAnimationState = new AnimationState();

	private int stage;
	private int phaseTicks;
	private int nextIn;
	private int episodeTicks;
	private int unseen;
	private int windup;
	private int stepIn;
	private boolean caughtOnce;
	private int behindTicks;
	/** Client: the tick it last came back from away (it isn't drawn for a moment while its new position arrives). */
	private int shownAt = -100;
	/** The mirror: a point on it and its normal (from the player toward the Lookalike), set when the sighting starts. */
	private double mx, mz, nx, nz;
	private double gap0;
	private @Nullable Object lastSwing;
	private @Nullable Vec3 lastOwnerPos;
	private @Nullable BlockPos hide;
	/** Read by the QA: sightings noticed, sightings broken by approach, ignored, grabs, blows given back. */
	public int sightings, broken, ignored, grabs, blows, steps;

	/** QA: sets the stage (0-3 a sighting band, 4 behind) and places the next sighting on the next tick. */
	public void qaNext(int stage) {
		this.stage = stage;
		if (!away()) setPhase(Phase.AWAY);
		nextIn = 1;
	}

	public Lookalike(EntityType<? extends Lookalike> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.lookControl = new LookControl(this) {
			@Override
			public void tick() {
				if (!posed()) super.tick();
			}
		};
	}

	/** While it stands for a sighting, mirrors or grabs, its body and head are set exactly, every tick. */
	private boolean posed() {
		Phase p = phase();
		return p == Phase.POSTED || p == Phase.MIRROR || p == Phase.GRAB || p == Phase.AWAY;
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				// posed, its body faces exactly where its yaw says (the body angle isn't synced, so the client copies it too)
				if (!posed()) super.clientTick();
				else Lookalike.this.setYBodyRot(Lookalike.this.getYRot());
			}
		};
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 16.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.lookalike." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(PHASE, (byte) Phase.POSTED.ordinal());
		entityData.define(CROUCH, false);
		entityData.define(OWNER, Optional.empty());
	}

	public Phase phase() {
		return Phase.values()[this.entityData.get(PHASE)];
	}

	private void setPhase(Phase p) {
		this.entityData.set(PHASE, (byte) p.ordinal());
		phaseTicks = 0;
		unseen = 0;
	}

	/** Gone between sightings: not drawn, not solid, not hittable. */
	public boolean away() {
		return phase() == Phase.AWAY;
	}

	public int stage() {
		return stage;
	}

	/** The player it copies (whose skin it wears), or null. */
	public @Nullable UUID ownerId() {
		return this.entityData.get(OWNER).map(EntityReference::getUUID).orElse(null);
	}

	public void setOwner(Player p) {
		this.entityData.set(OWNER, Optional.of(EntityReference.of((LivingEntity) p)));
	}

	private @Nullable ServerPlayer owner(ServerLevel level) {
		UUID id = ownerId();
		return id == null ? null : level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p && p.level() == level ? p : null;
	}

	public boolean isCrouchingLikeOwner() {
		return this.entityData.get(CROUCH);
	}

	// ---- no ordinary mob life ----

	@Override
	public boolean isPickable() {
		return !away() && super.isPickable();
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(double xa, double ya, double za) {}

	@Override
	protected void pushEntities() {
		if (!away()) super.pushEntities();
	}

	@Override
	public boolean isNoGravity() {
		return away() || super.isNoGravity();
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public void checkDespawn() {}

	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		return away() || super.isInvulnerableTo(level, source);
	}

	// ---- the encounter ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (ownerId() == null && level.getNearestPlayer(this, 64) instanceof ServerPlayer near) {
			// from a spawn egg or /summon: it copies the nearest player
			setOwner(near);
		}
		ServerPlayer p = owner(level);
		episodeTicks++;
		phaseTicks++;
		if (p == null || !p.isAlive() || p.isSpectator() || p.distanceToSqr(this) > 128 * 128) {
			// its player is gone (left the level, died, a spectator): so is it
			this.discard();
			return;
		}
		this.setTarget(p);
		Vec3 ownerPos = p.position();
		Vec3 ownerMove = lastOwnerPos == null ? Vec3.ZERO : ownerPos.subtract(lastOwnerPos);
		lastOwnerPos = ownerPos;
		switch (phase()) {
			case AWAY -> away(level, p);
			case POSTED -> posted(level, p);
			case MIRROR -> mirror(level, p);
			case LEAVING -> leaving(level, p);
			case BEHIND -> behind(level, p, ownerMove);
			case GRAB -> grab(level, p);
		}
	}

	/**
	 * Between sightings: not drawn, not solid, not hittable, parked on its player so it stays loaded and ticking with
	 * them (Level 0's floor is the bottom of the world: under it the client stops ticking it).
	 */
	private void away(ServerLevel level, ServerPlayer p) {
		this.setDeltaMovement(Vec3.ZERO);
		this.getNavigation().stop();
		if (sightings >= MAX_SIGHTINGS || episodeTicks > MAX_TICKS) {
			this.discard();
			return;
		}
		this.setPos(p.getX(), p.getY(), p.getZ());
		if (--nextIn > 0) return;
		boolean placed = stage >= BEHIND_STAGE ? placeBehind(level, p) : post(level, p, stage);
		if (!placed) nextIn = 20;
	}

	/** Goes away between sightings; IGNORED says whether this sighting moves it a band nearer. */
	private void vanish(int stageChange) {
		stage = Mth.clamp(stage + stageChange, 0, BEHIND_STAGE);
		setPhase(Phase.AWAY);
		this.entityData.set(CROUCH, false);
		this.getNavigation().stop();
		hide = null;
		nextIn = GAP_MIN + this.random.nextInt(GAP_MAX - GAP_MIN + 1);
	}

	/** Standing at the end of the sightline, waiting to be noticed. */
	private void posted(ServerLevel level, ServerPlayer p) {
		face(this, yawTo(p.getX() - this.getX(), p.getZ() - this.getZ()), 0);
		if (sees(p, NOTICE_CONE)) {
			sightings++;
			Vitals.setSanity(p, Vitals.sanity(p) - SANITY_SIGHTING);
			startMirror(p);
			return;
		}
		if (phaseTicks > POST_TIMEOUT && !sees(p, WATCH_CONE)) {
			ignored++;
			vanish(+1);
		}
	}

	private void startMirror(ServerPlayer p) {
		double dx = this.getX() - p.getX(), dz = this.getZ() - p.getZ();
		double len = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
		nx = dx / len;
		nz = dz / len;
		mx = (this.getX() + p.getX()) / 2;
		mz = (this.getZ() + p.getZ()) / 2;
		gap0 = len;
		lastSwing = p.getCurrentSwing();
		setPhase(Phase.MIRROR);
	}

	/** Where a mirror between you would put you: the player's position reflected across the plane. */
	public Vec3 reflected(Vec3 pos) {
		double d = (pos.x - mx) * nx + (pos.z - mz) * nz;
		return new Vec3(pos.x - 2 * d * nx, this.getY(), pos.z - 2 * d * nz);
	}

	/** The player's yaw reflected across the plane. */
	float reflectedYaw(float yaw) {
		double r = yaw * Mth.DEG_TO_RAD;
		double dx = -Math.sin(r), dz = Math.cos(r);
		double d = dx * nx + dz * nz;
		return yawTo(dx - 2 * d * nx, dz - 2 * d * nz);
	}

	/** Watched: copies the player in mirror image. Comes closer as you come closer, then breaks and leaves. */
	private void mirror(ServerLevel level, ServerPlayer p) {
		Vec3 want = reflected(p.position());
		double dx = want.x - this.getX(), dz = want.z - this.getZ();
		double step = Math.sqrt(dx * dx + dz * dz), max = 0.45;
		if (step > max) {
			dx *= max / step;
			dz *= max / step;
		}
		if (step > 0.01) this.move(MoverType.SELF, new Vec3(dx, 0, dz));
		this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
		float body = reflectedYaw(p.yBodyRot), head = reflectedYaw(p.getYHeadRot());
		this.setYRot(body);
		this.setYBodyRot(body);
		this.setYHeadRot(head);
		this.setXRot(p.getXRot());
		this.entityData.set(CROUCH, p.isCrouching());
		Object swing = p.getCurrentSwing();
		if (swing != null && swing != lastSwing) level.broadcastEntityEvent(this, EVENT_SWING);
		lastSwing = swing;

		double gap = Math.sqrt(this.distanceToSqr(p.getX(), this.getY(), p.getZ()));
		if (!sees(p, WATCH_CONE)) {
			if (++unseen >= LOOK_AWAY) {
				if (stage >= BEHIND_STAGE) {
					setPhase(Phase.BEHIND);
					this.entityData.set(CROUCH, false);
				} else {
					ignored++;
					vanish(+1);
				}
			}
			return;
		}
		unseen = 0;
		if (stage < BEHIND_STAGE && gap < Math.max(BREAK_MIN, gap0 * BREAK_SHARE)) {
			broken++;
			leave(level, p, -1);
		} else if (stage < BEHIND_STAGE && phaseTicks > STARE_TIMEOUT) {
			leave(level, p, 0);
		}
	}

	private int leaveChange;

	/** The mirror breaks: it turns its back and walks out of sight. */
	private void leave(ServerLevel level, ServerPlayer p, int stageChange) {
		leaveChange = stageChange;
		this.entityData.set(CROUCH, false);
		hide = hideCell(level, p);
		setPhase(Phase.LEAVING);
		if (hide != null) this.getNavigation().moveTo(hide.getX() + 0.5, hide.getY(), hide.getZ() + 0.5, 0.85);
	}

	private void leaving(ServerLevel level, ServerPlayer p) {
		boolean inSight = sees(p, WATCH_CONE);
		if (!inSight || !seen(p, this.blockPosition())) {
			if (++unseen >= 4) vanish(leaveChange);
			return;
		}
		unseen = 0;
		if (hide == null || this.getNavigation().isDone()) {
			// nowhere to step behind (or got there and it can still be seen): walk on, away from the player
			if (phaseTicks % 20 == 1) {
				hide = hideCell(level, p);
				if (hide != null) this.getNavigation().moveTo(hide.getX() + 0.5, hide.getY(), hide.getZ() + 0.5, 0.85);
				else {
					Vec3 away = this.position().add(this.position().subtract(p.position()).normalize().scale(6));
					this.getNavigation().moveTo(away.x, away.y, away.z, 0.85);
				}
			}
		}
		if (phaseTicks > 400 && !sees(p, NOTICE_CONE)) vanish(leaveChange);
	}

	/** A floor cell within 10 blocks the player can't see, nearest first, that it can walk to. */
	private @Nullable BlockPos hideCell(ServerLevel level, ServerPlayer p) {
		BlockPos here = this.blockPosition();
		for (int r = 1; r <= 10; r++) {
			BlockPos best = null;
			double bestD = Double.MAX_VALUE;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					BlockPos c = here.offset(dx, 0, dz);
					if (!standable(level, c) || !deepCover(level, p, c)) continue;
					// never toward the player
					double toward = (c.getX() + 0.5 - this.getX()) * (p.getX() - this.getX()) + (c.getZ() + 0.5 - this.getZ()) * (p.getZ() - this.getZ());
					if (toward > 0 && p.distanceToSqr(Vec3.atBottomCenterOf(c)) < p.distanceToSqr(this)) continue;
					double d = dx * dx + dz * dz;
					if (d < bestD) {
						Path path = this.getNavigation().createPath(c, 0);
						if (path != null && path.canReach()) {
							best = c;
							bestD = d;
						}
					}
				}
			}
			if (best != null) return best;
		}
		return null;
	}

	/** Out of the player's sight, and so is every cell beside it: a step past the corner, not on its edge. */
	static boolean deepCover(Level level, Player p, BlockPos c) {
		if (seen(p, c)) return false;
		for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			BlockPos n = c.relative(d);
			if (standable(level, n) && seen(p, n)) return false;
		}
		return true;
	}

	/** Following in step behind the player: moves when they move, a little faster; still when they stand still. */
	private void behind(ServerLevel level, ServerPlayer p, Vec3 ownerMove) {
		if (sees(p, WATCH_CONE)) {
			if (!caughtOnce) {
				caughtOnce = true;
				Vitals.setSanity(p, Vitals.sanity(p) - SANITY_CAUGHT);
			}
			this.getNavigation().stop();
			startMirror(p);
			return;
		}
		if (++behindTicks > BEHIND_TIMEOUT) {
			this.discard();
			return;
		}
		double gap = Math.sqrt(this.distanceToSqr(p));
		if (gap < 1.7 && this.hasLineOfSight(p)) {
			this.getNavigation().stop();
			windup = WINDUP;
			setPhase(Phase.GRAB);
			this.playSound(BREATH, 0.8F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		double speed = Math.sqrt(ownerMove.x * ownerMove.x + ownerMove.z * ownerMove.z);
		if (speed < 0.03) {
			this.getNavigation().stop();
			this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
			return;
		}
		if (straightTo(p)) {
			// a clear walk to the player: step straight at them, exactly FOLLOW_GAIN times their pace
			this.getNavigation().stop();
			double dx = p.getX() - this.getX(), dz = p.getZ() - this.getZ(), len = Math.sqrt(dx * dx + dz * dz);
			double step = Math.min(speed * FOLLOW_GAIN, len - 1.0);
			if (step > 0) this.move(MoverType.SELF, new Vec3(dx / len * step, 0, dz / len * step));
			this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
			float yaw = yawTo(dx, dz);
			this.setYRot(yaw);
			this.setYBodyRot(yaw);
			this.setYHeadRot(yaw);
		} else {
			// round corners: walk the path. MOVEMENT_SPEED 0.3 walks about 4.4 blocks/s at modifier 1
			double modifier = Mth.clamp(speed * 20 * FOLLOW_GAIN / 4.4, 0.3, 1.6);
			if (phaseTicks % 5 == 0 || this.getNavigation().isDone()) this.getNavigation().moveTo(p, modifier);
			else this.getNavigation().setSpeedModifier(modifier);
		}
		if (--stepIn <= 0) {
			this.playSound(STEP, 0.55F, 0.9F + this.random.nextFloat() * 0.2F);
			steps++;
			stepIn = (int) Mth.clamp(0.5 / Math.max(0.05, speed * FOLLOW_GAIN), 5, 12);
		}
	}

	/** Whether it can walk straight at the player: clear lines at its knees and chest, the same floor level. */
	private boolean straightTo(Player p) {
		if (Math.abs(p.getY() - this.getY()) > 0.6) return false;
		for (double h : new double[] {0.4, 1.4}) {
			for (double side : new double[] {-0.28, 0.28}) {
				double dx = p.getX() - this.getX(), dz = p.getZ() - this.getZ(), len = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
				double ox = -dz / len * side, oz = dx / len * side;
				Vec3 from = new Vec3(this.getX() + ox, this.getY() + h, this.getZ() + oz), to = new Vec3(p.getX() + ox, p.getY() + h, p.getZ() + oz);
				if (this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) return false;
			}
		}
		return true;
	}

	/** The breath at your ear, then its hands over your eyes; a look round in time catches it instead. */
	private void grab(ServerLevel level, ServerPlayer p) {
		this.getNavigation().stop();
		face(this, yawTo(p.getX() - this.getX(), p.getZ() - this.getZ()), 0);
		if (windup > 0) {
			if (sees(p, WATCH_CONE)) {
				if (!caughtOnce) {
					caughtOnce = true;
					Vitals.setSanity(p, Vitals.sanity(p) - SANITY_CAUGHT);
				}
				windup = 0;
				startMirror(p);
				return;
			}
			if (--windup == 0) {
				level.broadcastEntityEvent(this, EVENT_GRAB);
				if (this.distanceToSqr(p) < 3.2 * 3.2 && this.doHurtTarget(level, p)) {
					grabs++;
					p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, false));
					Vitals.setSanity(p, Vitals.sanity(p) - SANITY_GRAB);
					this.playSound(GRAB, 1.0F, 1.0F);
				}
			}
			return;
		}
		// it holds on a moment, then it is gone: the encounter is over
		if (phaseTicks > WINDUP + 30) this.discard();
	}

	/** Its hands grip your shoulders from behind: a bruise to the torso or an arm. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
	}

	/** Whatever you do to it, it does to you: half the damage back, as its own blow, at the same moment. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof ServerPlayer attacker && !attacker.isCreative()) {
			float back = Math.max(1.0F, amount * MIRROR_SHARE);
			level.broadcastEntityEvent(this, EVENT_SWING);
			boolean hit = Damage.aimed(() -> attacker.hurtServer(level, this.damageSources().mobAttack(this), back),
					Damage.Kind.BLUNT, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
			if (hit) blows++;
		}
		if (hurt && this.isAlive() && stage < BEHIND_STAGE && source.getEntity() instanceof ServerPlayer p
				&& (phase() == Phase.MIRROR || phase() == Phase.POSTED)) {
			broken++;
			leave(level, p, -1);
		}
		return hurt;
	}

	// ---- placing a sighting ----

	/** Stands it, unseen, at the end of a sightline STAGE's band away; false if no spot was found this time. */
	boolean post(ServerLevel level, ServerPlayer p, int stage) {
		BlockPos c = findPost(level, p, BANDS[stage][0], BANDS[stage][1], this.random);
		if (c == null) return false;
		this.setPos(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
		face(this, yawTo(p.getX() - this.getX(), p.getZ() - this.getZ()), 0);
		this.setDeltaMovement(Vec3.ZERO);
		setPhase(Phase.POSTED);
		return true;
	}

	/** Places it behind the player, out of view, to follow them; false if no spot was found this time. */
	boolean placeBehind(ServerLevel level, ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		for (int i = 0; i < 64; i++) {
			double a = Math.atan2(-look.z, -look.x) + (this.random.nextDouble() - 0.5) * 1.6;
			double r = BEHIND_MIN + this.random.nextDouble() * (BEHIND_MAX - BEHIND_MIN);
			BlockPos c = floorNear(level, BlockPos.containing(p.getX() + Math.cos(a) * r, p.getY(), p.getZ() + Math.sin(a) * r));
			if (c == null || !level.hasChunkAt(c) || onScreen(p, c) || !walkable(level, c, p.blockPosition(), 600)) continue;
			this.setPos(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
			face(this, yawTo(p.getX() - this.getX(), p.getZ() - this.getZ()), 0);
			this.setDeltaMovement(Vec3.ZERO);
			setPhase(Phase.BEHIND);
			stepIn = 0;
			return true;
		}
		return false;
	}

	/** C, or the cell over or under it, where a figure can stand; null if none. */
	static @Nullable BlockPos floorNear(Level level, BlockPos c) {
		if (standable(level, c)) return c;
		if (standable(level, c.above())) return c.above();
		if (standable(level, c.below())) return c.below();
		return null;
	}

	/**
	 * A floor cell MIN-MAX blocks from the player, lit, in their line of sight (head and chest clear) but off their
	 * screen (more than about 70° from where they look), with somewhere out of their sight within a few blocks of it to
	 * step behind. It casts sightlines in random directions off the screen and takes a spot along one that runs past
	 * MIN. Null if 64 sightlines find none.
	 */
	public static @Nullable BlockPos findPost(ServerLevel level, Player p, double min, double max, RandomSource random) {
		Vec3 eye = p.getEyePosition();
		float look = p.getYHeadRot() * Mth.DEG_TO_RAD;
		for (int i = 0; i < 64; i++) {
			// directions more than 75° from the look, either side or behind
			double a = look + Mth.HALF_PI + (75 + random.nextDouble() * 210) * Mth.DEG_TO_RAD;
			double dx = Math.cos(a), dz = Math.sin(a);
			Vec3 far = eye.add(dx * max, 0, dz * max);
			HitResult hit = level.clip(new ClipContext(eye, far, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
			double reach = hit.getType() == HitResult.Type.MISS ? max : hit.getLocation().distanceTo(eye) - 0.8;
			if (reach < min) continue;
			double r = min + random.nextDouble() * (reach - min);
			BlockPos c = floorNear(level, BlockPos.containing(p.getX() + dx * r, p.getY(), p.getZ() + dz * r));
			if (c == null || !level.hasChunkAt(c) || onScreen(p, c)) continue;
			if (!clear(p, c, 1.0) || !clear(p, c, 1.6)) continue;
			if (level.getBrightness(LightLayer.BLOCK, c.above()) < 6) continue;
			if (!cornerNear(level, p, c)) continue;
			return c;
		}
		return null;
	}

	/** Whether a walk over standable cells leads from A to within two blocks of B, looking at no more than LIMIT cells. */
	static boolean walkable(Level level, BlockPos a, BlockPos b, int limit) {
		java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<>();
		java.util.HashSet<BlockPos> seen = new java.util.HashSet<>();
		open.add(a);
		seen.add(a);
		while (!open.isEmpty() && seen.size() < limit) {
			BlockPos c = open.poll();
			if (Math.abs(c.getX() - b.getX()) + Math.abs(c.getZ() - b.getZ()) <= 2 && Math.abs(c.getY() - b.getY()) <= 1) return true;
			for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos n = c.relative(d).above(dy);
					if (seen.contains(n) || !standable(level, n)) continue;
					seen.add(n);
					open.add(n);
					break;
				}
			}
		}
		return false;
	}

	private static boolean cornerNear(ServerLevel level, Player p, BlockPos c) {
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (Math.abs(dx) + Math.abs(dz) > 4) continue;
				BlockPos h = c.offset(dx, 0, dz);
				if (standable(level, h) && !seen(p, h)) return true;
			}
		}
		return false;
	}

	/** Whether cell C is within the player's view (about 70° off where they look), regardless of walls. */
	static boolean onScreen(Player p, BlockPos c) {
		Vec3 to = new Vec3(c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5).subtract(p.getEyePosition());
		return to.normalize().dot(p.getLookAngle()) > 0.34;
	}

	/** A clear line from the player's eyes to height H above cell C's floor. */
	static boolean clear(Player p, BlockPos c, double h) {
		Vec3 to = new Vec3(c.getX() + 0.5, c.getY() + h, c.getZ() + 0.5);
		return p.level().clip(new ClipContext(p.getEyePosition(), to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	/** Whether the player could see any of a figure standing in cell C (feet, middle or head). */
	public static boolean seen(Player p, BlockPos c) {
		return clear(p, c, 0.3) || clear(p, c, 1.0) || clear(p, c, 1.7);
	}

	/** The player is looking at it: within CONE (isLookingAtMe's tolerance) with a clear line to its feet, middle or head. */
	public boolean sees(Player p, double cone) {
		return this.isLookingAtMe(p, cone, false, true, this.getEyeY(), this.getY() + 0.4, this.getY() + 1.0);
	}

	/** Solid floor and two clear blocks over it, no water. */
	public static boolean standable(Level level, BlockPos c) {
		if (!level.getBlockState(c.below()).isFaceSturdy(level, c.below(), net.minecraft.core.Direction.UP)) return false;
		for (int i = 0; i < 2; i++) {
			BlockPos q = c.above(i);
			if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty() || !level.getFluidState(q).isEmpty()) return false;
		}
		return true;
	}

	static float yawTo(double dx, double dz) {
		return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
	}

	static void face(Lookalike l, float yaw, float pitch) {
		l.setYRot(yaw);
		l.yRotO = yaw;
		l.setYBodyRot(yaw);
		l.yBodyRotO = yaw;
		l.setYHeadRot(yaw);
		l.yHeadRotO = yaw;
		l.setXRot(pitch);
	}

	// ---- saving ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("stage", stage);
		output.putInt("sightings", sightings);
		output.putInt("episode", episodeTicks);
		output.putBoolean("caught", caughtOnce);
		EntityReference.store(this.entityData.get(OWNER).orElse(null), output, "owner");
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		stage = input.getIntOr("stage", 0);
		sightings = input.getIntOr("sightings", 0);
		episodeTicks = input.getIntOr("episode", 0);
		caughtOnce = input.getBooleanOr("caught", false);
		EntityReference<LivingEntity> owner = EntityReference.read(input, "owner");
		this.entityData.set(OWNER, Optional.ofNullable(owner));
		// a reload of a saved one puts it between sightings (the next is placed fresh); /summon stands where it is put
		if (input.getInt("stage").isPresent()) {
			setPhase(Phase.AWAY);
			nextIn = GAP_MIN;
		}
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

	/** Its own steps are played by {@link #behind} (in step with yours); elsewhere it walks silently. */
	@Override
	protected void playStepSound(BlockPos pos, BlockState blockState) {}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			boolean crouch = isCrouchingLikeOwner();
			this.crouchAnimationState.animateWhen(crouch, this.tickCount);
			this.idleAnimationState.animateWhen(!crouch && !this.walkAnimation.isMoving() && phase() != Phase.GRAB, this.tickCount);
			if (phase() != Phase.GRAB) this.grabAnimationState.stop();
		}
	}

	/** Whether the client should draw it: not while away, nor in the ticks its jump to a new spot takes to arrive. */
	public boolean drawn() {
		return !away() && this.tickCount - shownAt > 5;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (PHASE.equals(accessor) && this.level().isClientSide() && !away() && lastPhase == Phase.AWAY) shownAt = this.tickCount;
		if (PHASE.equals(accessor)) lastPhase = phase();
		super.onSyncedDataUpdated(accessor);
	}

	private Phase lastPhase = Phase.AWAY;

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_SWING) this.swingAnimationState.start(this.tickCount);
		else if (id == EVENT_GRAB) this.grabAnimationState.start(this.tickCount);
		else super.handleEntityEvent(id);
	}

	// ---- natural spawning ----

	/**
	 * Per player, every {@link #PERIOD} ticks: a {@link #CHANCE} roll while they stand in a DEAD or OLD region, which
	 * starts an encounter (its first sighting comes once a long lit sightline does). DEAD and OLD are 31% of Level 0
	 * within 300 blocks of the spawn and 39% within 800 (measured in LookalikeQa), so about 0.35 of a run's time:
	 * 60 rolls an hour x 0.05 x 0.35 = about 1 encounter an hour of Level 0 play (3 an hour spent only in those regions).
	 */
	public static final int PERIOD = 1200;
	public static final float CHANCE = 0.05F;

	static void registerSpawns() {
		Level0Spawner.register(new Level0Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.LOOKALIKE;
			}

			@Override
			public int cap() {
				return 1;
			}

			@Override
			public int period() {
				return PERIOD;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				return random.nextFloat() < CHANCE && spawnFor(level, player, random) != null;
			}
		});
	}

	/** Whether a player standing here may start an encounter: survival, in Level 0's DEAD or OLD regions. */
	public static boolean quietHere(ServerLevel level, Player player) {
		if (!level.dimension().equals(Level0.LEVEL) || player.isCreative() || player.isSpectator()) return false;
		Level0Layout.Region r = new Level0Layout(level.getSeed()).region(player.getBlockX(), player.getBlockZ());
		return r == Level0Layout.Region.DEAD || r == Level0Layout.Region.OLD;
	}

	/**
	 * Starts an encounter for the player: it comes in away (parked on them, unseen), and stands for its first
	 * sighting (the far band) as soon as the player's surroundings give a long enough lit sightline. Null if the player
	 * isn't in a quiet region (or is in creative) or already has one.
	 */
	public static @Nullable Lookalike spawnFor(ServerLevel level, ServerPlayer player, RandomSource random) {
		if (!quietHere(level, player)) return null;
		for (Lookalike l : level.getEntities(BackroomsEntities.LOOKALIKE, e -> e.isAlive())) if (player.getUUID().equals(l.ownerId())) return null;
		Lookalike l = BackroomsEntities.LOOKALIKE.create(level, EntitySpawnReason.NATURAL);
		if (l == null) return null;
		l.setPos(player.getX(), player.getY(), player.getZ());
		l.finalizeSpawn(level, level.getCurrentDifficultyAt(player.blockPosition()), EntitySpawnReason.NATURAL, null);
		l.setOwner(player);
		l.setPhase(Phase.AWAY);
		l.nextIn = 1;
		level.addFreshEntity(l);
		return l;
	}
}
