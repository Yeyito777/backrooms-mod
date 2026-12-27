package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's flooded sumps' uncommon creature (design/creatures/undertow/): something drowned and grown long that lies
 * face down on the floor under the waist-deep water. Nobody sees it come. Someone wades in and, after a while, bubbles
 * start breaking on the surface somewhere off in the dark with a wet sucking gurgle, and the bubbles come on toward
 * them, a little slower than wading. Close, the bubbles stop for a beat; then the shoulders come up, the hands close on
 * the shins and it pulls them flat under the water (their pose is forced to swimming, so the eyes are under and the air
 * runs down; in a sump pit they are hauled down into it).
 *
 * <p>Ways out: leave the water when the bubbles come (it never follows out of it), outwade it, or once held, struggle
 * (jump, {@link #STRUGGLE} presses) or hit it twice. It lets go after {@link #HOLD_MAX} ticks anyway, by then the
 * lungs have taken drowning damage; a held player who blacks out first drowns.
 */
public class Undertow extends Monster {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Undertow.class, EntityDataSerializers.BYTE);
	public static final byte LURK = 0, STALK = 1, GRAB = 2, HOLD = 3, RELEASE = 4;

	/** On a player it holds under: its entity id (synced, so both sides force the swimming pose). */
	public static final AttachmentType<Integer> HELD = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "held_under"), b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** It notices a wading player this near (blocks). */
	public static final double NOTICE = 16;
	/** Ticks between noticing someone and coming (the water stays still a while). */
	static final int NOTICE_MIN = 40, NOTICE_MAX = 120;
	/** Within this of a player it stops, the bubbles stop for {@link #POISE} ticks, then it grabs if they are within REACH. */
	public static final double CLOSE = 1.8, REACH = 2.3;
	static final int POISE = 12, GRAB_TICKS = 12, RELEASE_TICKS = 12;
	/** Jump presses that break its hold; hits from the held player that do. */
	public static final int STRUGGLE = 7, HITS = 2;
	/** It lets go after this long at most (20 s: air runs out at 15 s, then ~5 drowning hits take half the lungs; a whole
	 * player comes up alive and short of breath, one already hurt there drowns). */
	public static final int HOLD_MAX = 400;
	/** After letting go it keeps off this long. */
	static final int COOLDOWN = 400;

	public static final SoundEvent GURGLE = sound("gurgle");
	public static final SoundEvent GRAB_SOUND = sound("grab");
	public static final SoundEvent HAUL = sound("haul");
	public static final SoundEvent LET_GO = sound("let_go");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState lurkAnimationState = new AnimationState();
	public final AnimationState grabAnimationState = new AnimationState();
	public final AnimationState holdAnimationState = new AnimationState();
	public final AnimationState releaseAnimationState = new AnimationState();

	private @Nullable UUID target;
	private int stateTicks, noticeIn, cooldown, gurgleIn, struggles, hits;
	private boolean lastJump;
	private @Nullable Vec3 lastWet, holdAt;
	/** For tests: grabs made, holds broken by struggling or hits, holds that timed out. */
	public int grabs, broken, timedOut;
	/** A client-only copy drawn in the Codex. */
	private boolean shown;

	public Undertow(EntityType<? extends Undertow> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// under water it moves at its land speed (water efficiency 1): 0.012 a tick drifts to ~1.2 blocks a second,
		// slower than a player wading (~2)
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.MOVEMENT_SPEED, 0.012)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.ATTACK_DAMAGE, 0.0);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.undertow." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STATE, LURK);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		this.entityData.set(STATE, s);
		stateTicks = 0;
	}

	public boolean stalking() {
		return state() == STALK;
	}

	public boolean holding() {
		return state() == HOLD;
	}

	/** For tests: what it is doing. */
	public String debug() {
		return String.format("state %d ticks %d notice %d cooldown %d at %.2f %.2f %.2f wet %b ai %b path %s", state(), stateTicks, noticeIn, cooldown,
				this.getX(), this.getY(), this.getZ(), this.isInWater(), !this.isNoAi(), path == null ? "none" : path.getNextNodeIndex() + "/" + path.getNodeCount());
	}

	/** Whether a player is held under by one (both sides: the pose mixin asks). */
	public static boolean heldUnder(Player p) {
		Integer id = p.getAttached(HELD);
		if (id == null) return false;
		// After a level change the old holder can no longer find the player to release them.
		// Check at the player as well. The client may still be waiting for the holder to spawn.
		if (p.level() instanceof ServerLevel level && (!(level.getEntity(id) instanceof Undertow u)
				|| !u.holding() || u.target(level) != p)) {
			p.removeAttached(HELD);
			return false;
		}
		return true;
	}

	private boolean holds(ServerPlayer p) {
		Integer id = p.getAttached(HELD);
		return id != null && id == getId();
	}

	// ---- water ----

	public static boolean water(Level level, BlockPos p) {
		return level.getFluidState(p).is(FluidTags.WATER);
	}

	/** Whether a player is wading or swimming (their feet in water). */
	public static boolean wading(Player p) {
		return water(p.level(), p.blockPosition()) || p.isInWater();
	}

	/** A floor cell it can lie in: water in the cell, a solid floor under it. */
	public static boolean bed(Level level, BlockPos c) {
		BlockPos below = c.below();
		return water(level, c) && level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP);
	}

	// ---- behaviour ----

	@Override
	protected void registerGoals() {
		// none: no float goal, so it sinks and lies on the floor; everything else is customServerAiStep
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		stateTicks++;
		if (cooldown > 0) cooldown--;
		if (this.isInWater()) lastWet = this.position();
		switch (state()) {
			case LURK -> lurk(level);
			case STALK -> stalk(level);
			case GRAB -> grab(level);
			case HOLD -> hold(level);
			default -> {
				if (stateTicks >= RELEASE_TICKS) {
					setState(LURK);
					slinkOff(level);
				}
			}
		}
	}

	private @Nullable ServerPlayer target(ServerLevel level) {
		if (target == null) return null;
		Player p = level.getPlayerByUUID(target);
		return p instanceof ServerPlayer sp && sp.isAlive() && !sp.isSpectator() && !sp.isCreative() && sp.level() == level ? sp : null;
	}

	private @Nullable Vec3 slinkTo;

	private void lurk(ServerLevel level) {
		if (slinkTo != null) {
			steer(slinkTo, CRAWL);
			if (slinkTo.distanceToSqr(this.position().x, slinkTo.y, this.position().z) < 0.5 || cooldown == 0) slinkTo = null;
		}
		if (cooldown > 0) return;   // slinking off, or just let go
		this.getNavigation().stop();
		// now and then a single bubble where it lies: easy to miss, easy to imagine
		if (this.random.nextInt(300) == 0) level.sendParticles(ParticleTypes.BUBBLE_POP, this.getX(), surface(level) + 0.9, this.getZ(), 1, 0.2, 0, 0.2, 0.0);
		if ((this.tickCount + this.getId()) % 10 != 0) return;
		ServerPlayer near = null;
		double best = NOTICE * NOTICE;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || !wading(p)) continue;
			double d = p.distanceToSqr(this);
			if (d < best) {
				best = d;
				near = p;
			}
		}
		if (near == null) {
			noticeIn = 0;
			return;
		}
		if (noticeIn == 0) {
			noticeIn = NOTICE_MIN + this.random.nextInt(NOTICE_MAX - NOTICE_MIN);
			return;
		}
		noticeIn -= 10;
		if (noticeIn <= 0) {
			noticeIn = 0;
			target = near.getUUID();
			setState(STALK);
			gurgleIn = 0;
		}
	}

	private void stalk(ServerLevel level) {
		ServerPlayer p = target(level);
		if (p == null || !wading(p) || p.distanceToSqr(this) > (NOTICE + 8) * (NOTICE + 8)) {
			// they got out of the water, or away: it lies still again
			if (stateTicks > 20 || p == null) {
				target = null;
				setState(LURK);
				cooldown = 60;
			}
			this.getNavigation().stop();
			return;
		}
		double d = horizontal(p);
		if (d < CLOSE || poising()) {
			// close: it stops, the bubbles stop: a beat of still water
			this.getNavigation().stop();
			face(p);
			if (!poising()) poiseFrom = stateTicks;
			if (stateTicks - poiseFrom >= POISE) {
				poiseFrom = -1;
				if (d < REACH && wading(p)) {
					setState(GRAB);
					grabs++;
					this.playSound(GRAB_SOUND, 1.3F, 0.9F + this.random.nextFloat() * 0.15F);
				} else {
					stateTicks = 1;   // they stepped off: come on again
				}
			}
			return;
		}
		bubbles(level, 2);
		if (--gurgleIn <= 0) {
			this.playSound(GURGLE, 1.1F, 0.85F + this.random.nextFloat() * 0.25F);
			gurgleIn = 16 + this.random.nextInt(10);
		}
		if (!this.isInWater() && lastWet != null) {
			// never out of the water: back to the last wet spot
			steer(lastWet, CRAWL);
			return;
		}
		if (stateTicks % 10 == 1 || path == null) path = this.getNavigation().createPath(p.blockPosition(), 0);
		steer(next(p.position()), CRAWL);
	}

	private int poiseFrom = -1;
	private net.minecraft.world.level.pathfinder.@Nullable Path path;
	/** Blocks a tick it drags itself under the water (1.2 a second; a player wades at about 2). */
	public static final double CRAWL = 0.06;

	/** The next point to steer for on the current path toward {@code goal}: the first node not yet reached. */
	private Vec3 next(Vec3 goal) {
		if (path == null) return goal;
		while (!path.isDone()) {
			Vec3 n = Vec3.atBottomCenterOf(path.getNextNodePos());
			double dx = n.x - this.getX(), dz = n.z - this.getZ();
			if (dx * dx + dz * dz > 0.36) return n;
			path.advance();
		}
		return goal;
	}

	/** Drags itself toward a point along the floor, facing it; only into water (it never leaves the water). */
	private void steer(Vec3 to, double speed) {
		Vec3 d = to.subtract(this.position()).multiply(1, 0, 1);
		double len = d.length();
		if (len < 0.05) return;
		Vec3 step = d.scale(Math.min(speed, len) / len);
		BlockPos ahead = BlockPos.containing(this.getX() + step.x * 8, this.getY() + 0.2, this.getZ() + step.z * 8);
		if (!water(this.level(), ahead) && this.isInWater() && to != lastWet) return;
		this.setDeltaMovement(step.x, this.getDeltaMovement().y, step.z);
		float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
		this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 12));
		this.setYBodyRot(this.getYRot());
		this.setYHeadRot(this.getYRot());
	}

	private boolean poising() {
		return poiseFrom >= 0;
	}

	private void grab(ServerLevel level) {
		ServerPlayer p = target(level);
		if (p != null) face(p);
		if (stateTicks < GRAB_TICKS) return;
		if (p == null || horizontal(p) > REACH + 0.3 || !wading(p) || heldUnder(p)) {
			// missed: they were gone when the hands closed
			release(level, false);
			return;
		}
		p.setAttached(HELD, this.getId());
		struggles = 0;
		hits = 0;
		lastJump = p.getLastClientInput().jump();
		holdAt = holdPoint(level);
		setState(HOLD);
	}

	/** Where it pulls the held player: in front of its head on the floor, or down into a deeper sump within 3 blocks. */
	private Vec3 holdPoint(ServerLevel level) {
		Vec3 ahead = this.position().add(Vec3.directionFromRotation(0, this.getYRot()).scale(1.3));
		BlockPos at = BlockPos.containing(ahead);
		BlockPos best = null;
		for (BlockPos c : BlockPos.betweenClosed(at.offset(-3, -3, -3), at.offset(3, 0, 3))) {
			if (c.getY() >= this.getBlockY() || !bed(level, c) || !water(level, c.above())) continue;
			if (best == null || c.getY() < best.getY() || c.getY() == best.getY() && c.distSqr(at) < best.distSqr(at)) best = c.immutable();
		}
		return best != null ? Vec3.atBottomCenterOf(best) : new Vec3(ahead.x, this.getY(), ahead.z);
	}

	private void hold(ServerLevel level) {
		ServerPlayer p = target(level);
		if (p == null || !holds(p) || p.distanceToSqr(this) > 36) {
			release(level, false);
			return;
		}
		face(p);
		// the haul: pulled to the hold point and flat (the pose mixin), each tick
		Vec3 to = holdAt.subtract(p.position());
		Vec3 v = to.scale(0.35);
		if (v.length() > 0.4) v = v.normalize().scale(0.4);
		p.setDeltaMovement(v.x, Math.min(v.y, -0.02), v.z);
		p.needsSync = true;
		boolean jump = p.getLastClientInput().jump();
		if (jump && !lastJump) struggles++;
		lastJump = jump;
		if (stateTicks % 20 == 0) this.playSound(HAUL, 1.0F, 0.85F + this.random.nextFloat() * 0.2F);
		if (stateTicks % 4 == 0) level.sendParticles(ParticleTypes.BUBBLE, p.getX(), p.getEyeY(), p.getZ(), 3, 0.15, 0.1, 0.15, 0.05);
		bubbles(level, 1);
		if (struggles >= STRUGGLE || hits >= HITS) {
			broken++;
			release(level, true);
		} else if (stateTicks >= HOLD_MAX) {
			timedOut++;
			release(level, true);
		}
	}

	/** Lets go of whoever it holds, then keeps off a while. */
	public void release(ServerLevel level, boolean wasHolding) {
		ServerPlayer p = target(level);
		if (p != null && holds(p)) {
			p.removeAttached(HELD);
			p.setDeltaMovement(p.getDeltaMovement().x, 0.25, p.getDeltaMovement().z);
			p.needsSync = true;
		}
		if (wasHolding) this.playSound(LET_GO, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
		cooldown = COOLDOWN;
		setState(RELEASE);
	}

	/** After letting go: away 6-10 blocks through the water, then still again. */
	private void slinkOff(ServerLevel level) {
		ServerPlayer p = target(level);
		target = null;
		Vec3 from = p != null ? p.position() : this.position().add(1, 0, 0);
		Vec3 away = this.position().subtract(from).multiply(1, 0, 1);
		if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
		away = away.normalize();
		for (int i = 0; i < 12; i++) {
			Vec3 dir = away.yRot((float) ((this.random.nextDouble() - 0.5) * 2.0));
			Vec3 to = this.position().add(dir.scale(6 + this.random.nextDouble() * 4));
			BlockPos c = BlockPos.containing(to.x, this.getY(), to.z);
			if (bed(level, c)) {
				slinkTo = new Vec3(to.x, c.getY(), to.z);
				return;
			}
		}
	}

	/** Bubbles breaking on the surface over it (the tell). */
	private void bubbles(ServerLevel level, int n) {
		if (stateTicks % 5 != 0) return;
		double y = surface(level) + 0.9;
		level.sendParticles(ParticleTypes.BUBBLE_POP, this.getX(), y, this.getZ(), n + 1, 0.35, 0.02, 0.35, 0.01);
		level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.4, this.getZ(), n, 0.3, 0.1, 0.3, 0.06);
	}

	/** The y of the top water block over it. */
	private int surface(ServerLevel level) {
		BlockPos c = this.blockPosition();
		int top = c.getY();
		while (water(level, new BlockPos(c.getX(), top + 1, c.getZ())) && top < c.getY() + 4) top++;
		return top;
	}

	private double horizontal(Entity e) {
		double dx = e.getX() - this.getX(), dz = e.getZ() - this.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	private void face(Entity e) {
		float yaw = (float) (Mth.atan2(e.getZ() - this.getZ(), e.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
		this.setYHeadRot(yaw);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (!hurt) return false;
		Entity by = source.getEntity();
		if (holding() && by != null && by.getUUID().equals(target)) hits++;
		else if (state() == LURK && by instanceof ServerPlayer sp && wading(sp) && cooldown == 0) {
			// struck where it lay: it comes now
			target = sp.getUUID();
			setState(STALK);
		}
		return true;
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		if (this.level() instanceof ServerLevel sl) {
			ServerPlayer p = target(sl);
			if (p != null && holds(p)) p.removeAttached(HELD);
		}
		super.onRemoval(reason);
	}

	@Override
	public void die(DamageSource source) {
		if (this.level() instanceof ServerLevel sl && holding()) release(sl, true);
		super.die(source);
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return !holding() && super.removeWhenFarAway(distSqr);
	}

	@Override
	public void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Cooldown", cooldown);
	}

	@Override
	public void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		cooldown = input.getIntOr("Cooldown", 0);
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

	@Override
	protected SoundEvent getSwimSound() {
		return GURGLE;
	}

	@Override
	protected float getSoundVolume() {
		return 1.0F;
	}

	// ---- client animation ----

	/** For the Codex's picture: risen in its grab. */
	public void showInCodex() {
		shown = true;
		this.holdAnimationState.start(0);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() && !shown) {
			boolean lying = state() == LURK || state() == STALK;
			this.lurkAnimationState.animateWhen(lying && this.walkAnimation.speed() < 0.05F, this.tickCount);
			if (state() == GRAB && this.grabAnimationState.getTimeInMillis(this.tickCount) > GRAB_TICKS * 50 && !this.holdAnimationState.isStarted()) {
				this.holdAnimationState.start(this.tickCount);
			}
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor) && this.level().isClientSide()) {
			byte s = state();
			if (s == GRAB) {
				this.holdAnimationState.stop();
				this.releaseAnimationState.stop();
				this.grabAnimationState.start(this.tickCount);
			} else if (s == HOLD) {
				this.grabAnimationState.stop();
				this.holdAnimationState.startIfStopped(this.tickCount);
			} else if (s == RELEASE) {
				this.grabAnimationState.stop();
				this.holdAnimationState.stop();
				this.releaseAnimationState.start(this.tickCount);
			} else {
				this.grabAnimationState.stop();
				this.holdAnimationState.stop();
			}
		}
		super.onSyncedDataUpdated(accessor);
	}

	// ---- natural spawning ----

	/** Whether a player would see the point: in their view and a clear line to it. */
	static boolean seen(Player player, Vec3 at) {
		Vec3 eye = player.getEyePosition();
		Vec3 dir = at.subtract(eye);
		if (dir.lengthSqr() > 0.01 && dir.normalize().dot(player.getLookAngle()) < 0.5) return false;
		return player.level().clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	/**
	 * A try every PERIOD ticks per player standing in the flooded sumps, at CHANCE, while none is within 64 blocks: one
	 * lying on a water-covered floor 14-28 blocks off, out of their view.
	 */
	public static final int PERIOD = 600, CAP = 1;
	public static final float CHANCE = 0.4F;
	public static final int NEAR = 14, FAR = 28;

	static void registerSpawns() {
		Level2Spawner.register(new Level2Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.UNDERTOW;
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
			public int grace() {
				return 600;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				if (Level2Spawner.region(level, player.getBlockX(), player.getBlockZ()) != Level2Layout.Region.FLOODED_SUMPS) return false;
				if (random.nextFloat() >= CHANCE) return false;
				return spawnNear(level, player, random) != null;
			}
		});
	}

	/** One lying on a water-covered floor of the flooded sumps 14-28 blocks from the player, out of view; null if none fits. */
	public static @Nullable Undertow spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		if (!level.dimension().equals(Level2.LEVEL)) return null;
		for (int i = 0; i < 32; i++) {
			double a = random.nextDouble() * Math.PI * 2, r = NEAR + random.nextDouble() * (FAR - NEAR);
			int x = Mth.floor(player.getX() + Math.cos(a) * r), z = Mth.floor(player.getZ() + Math.sin(a) * r);
			if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
			if (Level2Spawner.region(level, x, z) != Level2Layout.Region.FLOODED_SUMPS) continue;
			BlockPos c = lowestBed(level, x, z);
			if (c == null || seen(player, Vec3.atCenterOf(c))) continue;
			Undertow u = place(level, c, random);
			if (u != null) return u;
		}
		return null;
	}

	/** The lowest water-covered floor cell in column (x, z) near the level's floor, or null. */
	public static @Nullable BlockPos lowestBed(Level level, int x, int z) {
		for (int y = Level2Layout.FLOOR_Y - 4; y <= Level2Layout.FLOOR_Y + 3; y++) {
			BlockPos c = new BlockPos(x, y, z);
			if (bed(level, c)) return c;
		}
		return null;
	}

	/** One lying at bed cell C, facing a random way; null if it doesn't fit. */
	public static @Nullable Undertow place(ServerLevel level, BlockPos c, RandomSource random) {
		Undertow u = BackroomsEntities.UNDERTOW.create(level, EntitySpawnReason.NATURAL);
		if (u == null) return null;
		float yaw = random.nextInt(4) * 90;
		u.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, yaw, 0);
		u.setYHeadRot(yaw);
		u.setYBodyRot(yaw);
		if (!level.noCollision(u)) return null;
		u.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(u);
		return u;
	}
}
