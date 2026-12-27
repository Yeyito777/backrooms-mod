package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's mythical one (design/creatures/shipment/): once per world, sealed in a rust-red container in the container
 * yard far out. Something in it knocks when you walk past ({@link ShipmentData}). Snap the seal and the doors swing
 * open on a figure about your height wrapped head to foot in stretch film and strapping, a shipping label on its chest,
 * standing at the far end. It stays packed a few seconds, or until you come close; then it tears free.
 *
 * <p>From then on it is for you (its consignee). It shuffles after you, legs wrapped together, slower than you walk;
 * it ignores light and never stops. Get far enough away, or out of its sight long enough, and it is redelivered: a
 * heavy thud of something set down somewhere behind you, out of sight, {@link #DELIVER_MIN}-{@link #DELIVER_MAX} blocks
 * off, at most once every {@link #REDELIVER_GAP} ticks. In reach both its arms go up over its head ({@link #WINDUP}
 * ticks: step back) and come down. It is heavy and hard to kill; killed, it leaves the Waybill.
 */
public class Shipment extends Monster {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Shipment.class, EntityDataSerializers.BYTE);
	/** Packed in its container; tearing free; coming for its consignee; arms up; no one to deliver to (standing). */
	public static final byte PACKED = 0, WAKING = 1, DELIVERING = 2, WINDING = 3, WAITING = 4;

	/** Packed, it wakes when someone comes this close in sight, or this many ticks after its doors open. */
	public static final double WAKE_NEAR = 6;
	public static final int WAKE_AFTER = 160;
	/** Ticks it takes tearing free. */
	public static final int TEAR = 32;
	/** Ticks the arms are up before they come down. */
	public static final int WINDUP = 24;
	static final int STRIKE_COOLDOWN = 50;
	public static final double REACH = 2.4;
	/** Redelivered when its consignee is further than this, or further than {@link #LOST_NEAR} and out of its sight for {@link #LOST}. */
	public static final double FAR = 56, LOST_NEAR = 20;
	public static final int LOST = 200;
	/** At most one redelivery this often (ticks). */
	public static final int REDELIVER_GAP = 600;
	/** Redelivered this far from its consignee (blocks), out of their sight. */
	public static final double DELIVER_MIN = 24, DELIVER_MAX = 34;
	/** With no consignee about, it takes for its own anyone this close. */
	static final double READDRESS = 24;
	static final byte STRIKE_EVENT = 4;

	public static final SoundEvent KNOCK = sound("knock");
	public static final SoundEvent SHIFT = sound("shift");
	public static final SoundEvent SEAL_TUG = sound("seal_tug");
	public static final SoundEvent SEAL_SNAP = sound("seal_snap");
	public static final SoundEvent DOORS = sound("doors");
	public static final SoundEvent TEAR_SOUND = sound("tear");
	public static final SoundEvent STEP = sound("step");
	public static final SoundEvent CRINKLE = sound("crinkle");
	public static final SoundEvent WINDUP_SOUND = sound("windup");
	public static final SoundEvent STRIKE = sound("strike");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");
	public static final SoundEvent DELIVERED = sound("delivered");

	public final AnimationState boundAnimationState = new AnimationState();
	public final AnimationState wakeAnimationState = new AnimationState();
	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState windupAnimationState = new AnimationState();
	public final AnimationState strikeAnimationState = new AnimationState();

	private @Nullable UUID consignee;
	/** The world's one (ShipmentData keeps it); a spawn egg's is not. */
	private boolean tracked;
	private int timer, windup, cooldown, unseen, stepIn, crinkleIn, repathIn;
	private long nextRedeliver;
	private @Nullable Vec3 lastPos;
	/** For the QA: tore free, wind-ups, strikes landed, redeliveries. */
	public int woke, windups, strikes, redeliveries;

	public Shipment(EntityType<? extends Shipment> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 0.25: about 2.6 blocks a second, a shuffle: a walking player (4.3) pulls away from it
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 140.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.FOLLOW_RANGE, 64.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.shipment." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, DELIVERING);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		if (state() != s) this.entityData.set(STATE, s);
	}

	public @Nullable UUID consignee() {
		return consignee;
	}

	/** Packed in its container, addressed to {@code to} (the world's one, as its doors open). */
	void pack(UUID to) {
		consignee = to;
		tracked = true;
		timer = 0;
		setState(PACKED);
	}

	/** Whether {@code p} can be delivered to: about, alive, playing. */
	static boolean consignable(Player p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative();
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (tracked && !ShipmentData.get(level).current(this)) {
			this.discard();   // a stale copy: it has been redelivered since this one was saved
			return;
		}
		if (cooldown > 0) cooldown--;
		switch (state()) {
			case PACKED -> packed(level);
			case WAKING -> {
				this.getNavigation().stop();
				if (--timer <= 0) setState(DELIVERING);
			}
			case WINDING -> {
				this.getNavigation().stop();
				Player q = quarry(level);
				if (q != null) look(q);
				if (--windup <= 0) {
					cooldown = STRIKE_COOLDOWN;
					setState(DELIVERING);
					level.broadcastEntityEvent(this, STRIKE_EVENT);
					this.playSound(STRIKE, 1.3F, 0.9F + this.random.nextFloat() * 0.15F);
					if (q != null && this.distanceTo(q) <= REACH + 0.4 && this.hasLineOfSight(q) && this.doHurtTarget(level, q)) strikes++;
				}
			}
			case WAITING -> {
				this.getNavigation().stop();
				if (this.tickCount % 20 == 0 && quarry(level) != null) setState(DELIVERING);
			}
			default -> deliver(level);
		}
		if (state() != PACKED) noise();
	}

	/** Packed: still. It wakes after a while, or when someone comes close where it can see them. */
	private void packed(ServerLevel level) {
		this.getNavigation().stop();
		this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
		timer++;
		boolean near = false;
		if (this.tickCount % 5 == 0) {
			for (ServerPlayer p : level.players()) {
				if (consignable(p) && this.distanceTo(p) <= WAKE_NEAR && this.hasLineOfSight(p)) {
					near = true;
					break;
				}
			}
		}
		if (near || timer >= WAKE_AFTER) wake();
	}

	/** It tears free of its straps. */
	public void wake() {
		if (state() != PACKED) return;
		timer = TEAR;
		woke++;
		setState(WAKING);
		this.playSound(TEAR_SOUND, 1.6F, 0.95F + this.random.nextFloat() * 0.1F);
	}

	/** The consignee if they are here to deliver to; failing them, anyone near (it is re-addressed to them). */
	private @Nullable Player quarry(ServerLevel level) {
		Player q = consignee == null ? null : level.getPlayerByUUID(consignee);
		if (q != null && q.level() == level && consignable(q) && this.canAttack(q)) return q;
		Player best = null;
		for (ServerPlayer p : level.players()) {
			if (!consignable(p) || !this.canAttack(p) || this.distanceTo(p) > READDRESS) continue;
			if (best == null || this.distanceToSqr(p) < this.distanceToSqr(best)) best = p;
		}
		if (best != null) {
			consignee = best.getUUID();
			if (tracked) ShipmentData.get(level).consignee(consignee);
		}
		return best;
	}

	/** After its consignee: shuffling at them; in reach, the arms go up; too far or lost, redelivered. */
	private void deliver(ServerLevel level) {
		Player q = quarry(level);
		this.setTarget(q);
		if (q == null) {
			setState(WAITING);
			return;
		}
		look(q);
		double d = this.distanceTo(q);
		unseen = this.hasLineOfSight(q) ? 0 : unseen + 1;
		if ((d > FAR || (unseen > LOST && d > LOST_NEAR)) && level.getGameTime() >= redeliverAt(level) && q instanceof ServerPlayer sp) {
			redeliver(level, sp);
			return;
		}
		if (cooldown == 0 && d <= REACH && this.hasLineOfSight(q)) {
			windup = WINDUP;
			windups++;
			setState(WINDING);
			this.getNavigation().stop();
			this.playSound(WINDUP_SOUND, 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		if (--repathIn <= 0 || this.getNavigation().isDone()) {
			this.getNavigation().moveTo(q, 1.0);
			repathIn = 10;
		}
	}

	private long redeliverAt(ServerLevel level) {
		return tracked ? ShipmentData.get(level).nextRedeliver() : nextRedeliver;
	}

	/** Picked up and set down again near its consignee, out of their sight; the thud of it is heard. */
	private void redeliver(ServerLevel level, ServerPlayer to) {
		long next = level.getGameTime() + REDELIVER_GAP;
		BlockPos at = spot(level, to, this.random);
		if (at == null) next = level.getGameTime() + 100;   // nowhere to put it: try again soon
		else {
			this.getNavigation().stop();
			this.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			faceToward(to);
			unseen = 0;
			redeliveries++;
			level.playSound(null, at, DELIVERED, SoundSource.HOSTILE, 3.0F, 0.9F + this.random.nextFloat() * 0.15F);
		}
		if (tracked) ShipmentData.get(level).nextRedeliver(next);
		else nextRedeliver = next;
	}

	private void faceToward(Entity e) {
		float yaw = (float) (Mth.atan2(e.getZ() - this.getZ(), e.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
		this.setYHeadRot(yaw);
	}

	/**
	 * Somewhere to set it down near {@code p}: open floor {@link #DELIVER_MIN}-{@link #DELIVER_MAX} blocks off, out of
	 * their sight, behind them if it can be. Null if no spot is found.
	 */
	static @Nullable BlockPos spot(ServerLevel level, ServerPlayer p, RandomSource random) {
		float look = p.getYRot() * Mth.DEG_TO_RAD;
		for (int i = 0; i < 64; i++) {
			// the first half of the tries behind them (a half circle centred on their back), then anywhere
			double a = i < 32 ? look + Math.PI / 2 + (random.nextDouble() - 0.5) * Math.PI : random.nextDouble() * Math.PI * 2;
			double r = DELIVER_MIN + random.nextDouble() * (DELIVER_MAX - DELIVER_MIN);
			// a yaw of 0 faces +z; the direction it faces is (-sin, cos)
			int x = Mth.floor(p.getX() - Math.sin(a) * r), z = Mth.floor(p.getZ() + Math.cos(a) * r);
			BlockPos c = NightWatchman.floor(level, x, z);
			if (c == null || Math.abs(c.getY() - p.getBlockY()) > 4 || Burnout.seen(p, c)) continue;
			if (!level.noCollision(BackroomsEntities.SHIPMENT.getSpawnAABB(c.getX() + 0.5, c.getY(), c.getZ() + 0.5))) continue;
			return c;
		}
		return null;
	}

	/** The world's Shipment redelivered near {@code p} after it was left behind unloaded (ShipmentData); null if no spot. */
	static @Nullable Shipment deliverNear(ServerLevel level, ServerPlayer p, RandomSource random, float health) {
		BlockPos at = spot(level, p, random);
		if (at == null) return null;
		Shipment s = BackroomsEntities.SHIPMENT.create(level, EntitySpawnReason.EVENT);
		if (s == null) return null;
		s.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		s.faceToward(p);
		s.consignee = p.getUUID();
		s.tracked = true;
		s.setState(DELIVERING);
		if (health > 0) s.setHealth(Math.min(health, s.getMaxHealth()));
		level.addFreshEntity(s);
		s.redeliveries++;
		level.playSound(null, at, DELIVERED, SoundSource.HOSTILE, 3.0F, 0.9F + random.nextFloat() * 0.15F);
		return s;
	}

	private void look(Player p) {
		this.getLookControl().setLookAt(p.getX(), p.getEyeY() - 0.3, p.getZ(), 20.0F, 30.0F);
	}

	/** Its wrapped feet dragging on the concrete, and the film crackling as it moves. */
	private void noise() {
		if (stepIn > 0) stepIn--;
		if (crinkleIn > 0) crinkleIn--;
		Vec3 v = this.position();
		boolean moving = lastPos != null && v.distanceToSqr(lastPos) > 0.03 * 0.03;
		lastPos = v;
		if (!moving) return;
		if (stepIn == 0) {
			this.playSound(STEP, 1.2F, 0.85F + this.random.nextFloat() * 0.2F);
			stepIn = 13;
		}
		if (crinkleIn == 0) {
			this.playSound(CRINKLE, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
			crinkleIn = 30 + this.random.nextInt(40);
		}
	}

	/** Both arms come down on the head, the shoulders or the chest. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.HEAD, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && this.isAlive()) {
			if (state() == PACKED) wake();
			// World data may be saved before the entity is unloaded, including on server shutdown.
			if (tracked) ShipmentData.get(level).rememberHealth(this);
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		if (!this.level().isClientSide() && tracked && this.level() instanceof ServerLevel level) {
			ShipmentData d = ShipmentData.get(level);
			if (d.current(this)) d.delivered();
		}
		super.die(source);
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		if (reason == RemovalReason.UNLOADED_TO_CHUNK && tracked && this.level() instanceof ServerLevel level) ShipmentData.get(level).rememberHealth(this);
		super.onRemoval(reason);
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return state() != PACKED && super.isPushable();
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

	// ---- save ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putByte("shipment_state", state());
		output.putBoolean("tracked", tracked);
		output.putInt("timer", timer);
		output.putLong("next_redeliver", nextRedeliver);
		if (consignee != null) output.store("consignee", UUIDUtil.CODEC, consignee);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		byte s = input.getByteOr("shipment_state", DELIVERING);
		setState(s == WINDING || s == WAKING ? DELIVERING : s);
		tracked = input.getBooleanOr("tracked", false);
		timer = input.getIntOr("timer", 0);
		nextRedeliver = input.getLongOr("next_redeliver", 0L);
		consignee = input.read("consignee", UUIDUtil.CODEC).orElse(null);
	}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte s = state();
			this.boundAnimationState.animateWhen(s == PACKED, this.tickCount);
			this.idleAnimationState.animateWhen((s == DELIVERING || s == WAITING) && !this.walkAnimation.isMoving()
					&& !this.strikeAnimationState.isStarted(), this.tickCount);
			if (this.strikeAnimationState.isStarted() && this.strikeAnimationState.getTimeInMillis(this.tickCount) > 700) this.strikeAnimationState.stop();
			if (this.wakeAnimationState.isStarted() && this.wakeAnimationState.getTimeInMillis(this.tickCount) > 1600) this.wakeAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor)) {
			byte s = state();
			if (s == WAKING) this.wakeAnimationState.start(this.tickCount);
			if (s == WINDING) this.windupAnimationState.start(this.tickCount);
			else this.windupAnimationState.stop();
		}
		super.onSyncedDataUpdated(accessor);
	}

	/** Its pose for the Codex: packed, upright, arms strapped to its sides. */
	public void showInCodex() {
		this.boundAnimationState.start(0);
	}

	/** Packs a spawn-egg / QA one (not the world's): it stands packed until it wakes. */
	public void packLoose(@Nullable UUID to) {
		consignee = to;
		tracked = false;
		timer = 0;
		setState(PACKED);
	}
}
