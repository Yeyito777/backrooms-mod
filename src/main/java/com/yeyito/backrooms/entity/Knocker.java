package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A scalded eel that lives inside Level 2's live steam lines (design/creatures/knocker/).
 *
 * <p>In the pipe ({@link Phase#PIPE}) it is unseen and untouchable. It slides along its line's ceiling pipe after the
 * nearest player, knocking on the iron as it goes (faster when it travels, dust shaken down at each knock), and waits at
 * the cracked joint nearest them. When a player stands within {@link #TRIGGER} of an unpatched joint it is at, it
 * squeezes out ({@code lunge}): a hiss, its head out and rearing for most of a second, then a strike at {@link #HIT_TICK}
 * that bites anyone still within {@link #HIT_RANGE} in front of the joint. Then it pulls back in ({@code retract}).
 * A dead line holds it still and silent; a patched joint is shut to it; a hit before the strike sends it back in.
 */
public class Knocker extends Monster {
	public enum Phase { PIPE, LUNGE, RETRACT }

	/** Animation lengths in ticks (cube's knocker.json). */
	static final int LUNGE_TICKS = 26, RETRACT_TICKS = 12;
	/** The jaws snap shut here (1.05 s): after the hiss at 0 and the head out and rearing from 0.3 s. */
	public static final int HIT_TICK = 21;
	/** A player this close (horizontally) to an unpatched joint it is at brings it out. */
	public static final double TRIGGER = 2.5;
	/** The strike reaches about 1.7 blocks out along the pipe at head height: anyone touching that is bitten. */
	static final double HIT_RANGE = 2.0;
	/** Blocks per tick along the pipe: a walking player (0.22) outpaces it; it gets ahead of no one. */
	public static final double SPEED = 0.15;
	/** Ticks in the pipe after a lunge before it may come out again. */
	static final int COOLDOWN = 70;

	private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(Knocker.class, EntityDataSerializers.BYTE);

	public static final SoundEvent KNOCK = sound("knock");
	public static final SoundEvent EMERGE = sound("emerge");
	public static final SoundEvent BITE = sound("bite");
	public static final SoundEvent RETRACT = sound("retract");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState lungeAnimationState = new AnimationState();
	public final AnimationState retractAnimationState = new AnimationState();

	/** Its line: sector, line index, and how far along the line's route it is (blocks from the inlet). */
	private int sx, sz, line = -1;
	private double along;
	private int phaseTicks, cooldown, knockIn, lonely;
	private int jointX, jointZ;
	/** Knocks so far (the QA counts them). */
	public int knocks;
	/** A client-only copy drawn in the Codex: out of the pipe, held in its strike. */
	private boolean shown;

	public Knocker(EntityType<? extends Knocker> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.knocker." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	// ---- phase ----

	public Phase phase() {
		return Phase.values()[this.entityData.get(PHASE)];
	}

	public boolean inPipe() {
		return phase() == Phase.PIPE;
	}

	private void setPhase(Phase phase) {
		this.entityData.set(PHASE, (byte) phase.ordinal());
		this.phaseTicks = 0;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, (byte) Phase.PIPE.ordinal());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (PHASE.equals(accessor) && this.level().isClientSide()) startAnimation(phase());
	}

	private void startAnimation(Phase phase) {
		lungeAnimationState.stop();
		retractAnimationState.stop();
		if (phase == Phase.LUNGE) lungeAnimationState.start(this.tickCount);
		else if (phase == Phase.RETRACT) retractAnimationState.start(this.tickCount);
	}

	// ---- in the pipe: no body ----

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				Knocker.this.yBodyRot = Knocker.this.getYRot();
				Knocker.this.yHeadRot = Knocker.this.getYRot();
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
		return !inPipe() && super.isPickable();
	}

	@Override
	public boolean canBeHitByProjectile() {
		return !inPipe() && super.canBeHitByProjectile();
	}

	@Override
	public boolean isInvisible() {
		return inPipe() && !shown || super.isInvisible();
	}

	/** For the Codex's picture: out of its joint, held at the end of a strike. */
	public void showInCodex() {
		shown = true;
		lungeAnimationState.start(0);
	}

	// ---- its line ----

	private Level2Layout.@Nullable Sector sector(ServerLevel level) {
		Level2Layout l = Level2Pressure.layout(level);
		return l == null ? null : l.sector(sx, sz);
	}

	/** Puts it in a line, {@code along} blocks out from the inlet. */
	public void setLine(Level2Layout.Sector s, int line, double along) {
		this.sx = s.sx;
		this.sz = s.sz;
		this.line = line;
		this.along = along;
		place(s);
	}

	public int line() {
		return line;
	}

	public double along() {
		return along;
	}

	/** The point {@code a} blocks along a route (clamped to its ends), world {x, z} at block centres. */
	public static double[] point(int[][] route, double a) {
		if (a <= 0) return new double[] {route[0][0] + 0.5, route[0][1] + 0.5};
		for (int k = 0; k + 1 < route.length; k++) {
			double len = Math.abs(route[k + 1][0] - route[k][0]) + Math.abs(route[k + 1][1] - route[k][1]);
			if (a <= len) {
				double t = a / len;
				return new double[] {route[k][0] + (route[k + 1][0] - route[k][0]) * t + 0.5, route[k][1] + (route[k + 1][1] - route[k][1]) * t + 0.5};
			}
			a -= len;
		}
		int[] e = route[route.length - 1];
		return new double[] {e[0] + 0.5, e[1] + 0.5};
	}

	public static double length(int[][] route) {
		double total = 0;
		for (int k = 0; k + 1 < route.length; k++) total += Math.abs(route[k + 1][0] - route[k][0]) + Math.abs(route[k + 1][1] - route[k][1]);
		return total;
	}

	/** How far along the route the point nearest (x, z) is; {@code dist[0]} gets the distance to it. */
	public static double project(int[][] route, double x, double z, double @Nullable [] dist) {
		double best = Double.MAX_VALUE, bestA = 0, base = 0;
		for (int k = 0; k + 1 < route.length; k++) {
			double ax = route[k][0] + 0.5, az = route[k][1] + 0.5, bx = route[k + 1][0] + 0.5, bz = route[k + 1][1] + 0.5;
			double len = Math.abs(bx - ax) + Math.abs(bz - az);
			double t = len == 0 ? 0 : Mth.clamp(((x - ax) * (bx - ax) + (z - az) * (bz - az)) / (len * len), 0, 1);
			double px = ax + (bx - ax) * t, pz = az + (bz - az) * t;
			double d = (x - px) * (x - px) + (z - pz) * (z - pz);
			if (d < best) {
				best = d;
				bestA = base + t * len;
			}
			base += len;
		}
		if (dist != null) dist[0] = Math.sqrt(best);
		return bestA;
	}

	private void place(Level2Layout.Sector s) {
		double[] p = point(Level2Layout.route(s, line), along);
		this.setPos(p[0], Level2Layout.FLOOR_Y + 1, p[1]);
	}

	// ---- behaviour ----

	@Override
	public void tick() {
		super.tick();
		this.setDeltaMovement(Vec3.ZERO);
		if (this.level().isClientSide() && !inPipe() && !lungeAnimationState.isStarted() && !retractAnimationState.isStarted()) startAnimation(phase());
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.isDeadOrDying()) return;
		Level2Layout.Sector s = sector(level);
		if (s == null || line < 0 && !adopt(level)) {
			this.discard(); // nowhere but Level 2's lines to live in
			return;
		}
		s = sector(level);
		phaseTicks++;
		switch (phase()) {
			case PIPE -> inPipe(level, s);
			case LUNGE -> lunging(level, s);
			case RETRACT -> {
				if (phaseTicks >= RETRACT_TICKS) {
					setPhase(Phase.PIPE);
					cooldown = COOLDOWN + this.random.nextInt(30);
					place(s);
				}
			}
		}
	}

	/** Summoned or hatched with no line: takes the nearest line of the sector it is in. */
	private boolean adopt(ServerLevel level) {
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return false;
		Level2Layout.Sector s = l.sectorAt(this.getBlockX(), this.getBlockZ());
		double best = Double.MAX_VALUE;
		int bestLine = -1;
		double bestAlong = 0;
		for (int i = 0; i < 3; i++) {
			double[] d = new double[1];
			double a = project(Level2Layout.route(s, i), this.getX(), this.getZ(), d);
			if (d[0] < best) {
				best = d[0];
				bestLine = i;
				bestAlong = a;
			}
		}
		if (bestLine < 0) return false;
		setLine(s, bestLine, bestAlong);
		return true;
	}

	private void inPipe(ServerLevel level, Level2Layout.Sector s) {
		int[][] route = Level2Layout.route(s, line);
		boolean live = Level2Pressure.get(level).live(s, line);
		if (cooldown > 0) cooldown--;
		Player target = nearest(level, 48.0);
		lonely = target == null ? lonely + 1 : 0;
		if (lonely > 400) {
			this.discard(); // nobody left near its line
			return;
		}
		if (!live) return; // a dead line holds it: no steam to move in, not a sound
		double goal = along;
		if (target != null) {
			goal = project(route, target.getX(), target.getZ(), null);
			// it waits at the open joint nearest where they are
			double bestJ = 5.0;
			for (Level2Layout.Leak leak : s.leaks) {
				if (leak.line() != line || !open(level, leak)) continue;
				double ja = project(route, leak.x() + 0.5, leak.z() + 0.5, null);
				if (Math.abs(ja - goal) < bestJ) {
					bestJ = Math.abs(ja - goal);
					goal = ja;
				}
			}
		}
		double step = Mth.clamp(goal - along, -SPEED, SPEED);
		boolean moving = Math.abs(goal - along) > 0.5;
		along = Mth.clamp(along + step, 0, length(route));
		place(s);
		if (--knockIn <= 0) {
			knock(level);
			knockIn = moving ? 11 + this.random.nextInt(8) : target != null ? 28 + this.random.nextInt(24) : 70 + this.random.nextInt(40);
		}
		if (cooldown > 0 || target == null) return;
		for (Level2Layout.Leak leak : s.leaks) {
			if (leak.line() != line || !open(level, leak)) continue;
			double ja = project(route, leak.x() + 0.5, leak.z() + 0.5, null);
			if (Math.abs(ja - along) > 1.5) continue;
			Player p = victim(level, leak, TRIGGER, false);
			if (p != null) {
				lunge(level, leak, p);
				return;
			}
		}
	}

	/** A joint it can get out of: cracked, not patched (unloaded counts as open). */
	private boolean open(ServerLevel level, Level2Layout.Leak leak) {
		BlockPos pos = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
		if (!level.isLoaded(pos)) return true;
		BlockState state = level.getBlockState(pos);
		return state.is(Level2Blocks.CRACKED_JOINT) && !state.getValue(CrackedJointBlock.PATCHED);
	}

	private void knock(ServerLevel level) {
		knocks++;
		double y = Level2Layout.PIPE_Y + 0.5;
		if (!this.isSilent()) level.playSound(null, this.getX(), y, this.getZ(), KNOCK, this.getSoundSource(), 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Level2Blocks.TUNNEL_CEILING.defaultBlockState()),
				this.getX(), y - 0.25, this.getZ(), 4, 0.15, 0.02, 0.15, 0.0);
	}

	private void lunge(ServerLevel level, Level2Layout.Leak leak, Player p) {
		jointX = leak.x();
		jointZ = leak.z();
		this.setPos(jointX + 0.5, Level2Layout.FLOOR_Y + 1, jointZ + 0.5);
		face(leak, p);
		setPhase(Phase.LUNGE);
		fromJoint(level, EMERGE, 1.0F);
	}

	/** It comes out along the pipe's axis, toward the side the player is on. */
	private void face(Level2Layout.Leak leak, Player p) {
		double dx = leak.alongX() ? Math.signum(p.getX() - (leak.x() + 0.5)) : 0, dz = leak.alongX() ? 0 : Math.signum(p.getZ() - (leak.z() + 0.5));
		if (dx == 0 && dz == 0) {
			if (leak.alongX()) dx = 1;
			else dz = 1;
		}
		float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
		this.setYRot(yaw);
		this.setYHeadRot(yaw);
		this.yBodyRot = yaw;
	}

	private void lunging(ServerLevel level, Level2Layout.Sector s) {
		this.setPos(jointX + 0.5, Level2Layout.FLOOR_Y + 1, jointZ + 0.5);
		if (phaseTicks == HIT_TICK) {
			Level2Layout.Leak leak = Level2Pressure.layout(level).leak(jointX, jointZ);
			Player caught = leak == null ? null : victim(level, leak, HIT_RANGE, true);
			fromJoint(level, BITE, 1.0F);
			if (caught != null) this.doHurtTarget(level, caught);
		}
		if (phaseTicks >= LUNGE_TICKS) retract(level);
	}

	private void retract(ServerLevel level) {
		Level2Layout.Sector s = sector(level);
		if (s != null) along = project(Level2Layout.route(s, line), jointX + 0.5, jointZ + 0.5, null);
		setPhase(Phase.RETRACT);
		fromJoint(level, RETRACT, 1.0F);
	}

	/** The jaws close on the head or the chest: a bite. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BITE, BodyPart.HEAD, BodyPart.TORSO);
	}

	@Override
	protected void playAttackSound() {}

	/**
	 * The nearest targetable player within {@code range} (horizontally) of the joint, on the tunnel floor, in sight of
	 * it; with {@code inFront}, only on the side it came out facing.
	 */
	private @Nullable Player victim(ServerLevel level, Level2Layout.Leak leak, double range, boolean inFront) {
		Vec3 joint = new Vec3(leak.x() + 0.5, Level2Layout.PIPE_Y + 0.1, leak.z() + 0.5); // just under the pipe
		Vec3 ahead = Vec3.directionFromRotation(0, this.getYRot());
		Player best = null;
		double bestD = Double.MAX_VALUE;
		for (Player p : level.players()) {
			if (!targetable(p)) continue;
			if (p.getY() < Level2Layout.FLOOR_Y + 0.5 || p.getY() > Level2Layout.FLOOR_Y + 2.5) continue;
			double dx = p.getX() - joint.x, dz = p.getZ() - joint.z;
			double d = Math.sqrt(dx * dx + dz * dz);
			if (d > range + p.getBbWidth() / 2 || d >= bestD) continue;
			if (inFront && dx * ahead.x + dz * ahead.z < -0.4) continue;
			Vec3 eye = p.getEyePosition();
			if (level.clip(new ClipContext(joint, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
			best = p;
			bestD = d;
		}
		return best;
	}

	private @Nullable Player nearest(ServerLevel level, double range) {
		Player best = null;
		double bestD = range * range;
		for (Player p : level.players()) {
			if (!targetable(p)) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	private boolean targetable(Player p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && p.level() == this.level();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// In the pipe nothing reaches it, except what bypasses invulnerability (/kill, the void).
		if (inPipe() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && this.isAlive() && phase() == Phase.LUNGE && phaseTicks < HIT_TICK) retract(level); // struck first: it flinches back in
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		// It dies slithering back into the pipe: the renderer skips the death tilt.
		if (!this.level().isClientSide() && phase() == Phase.LUNGE) this.entityData.set(PHASE, (byte) Phase.RETRACT.ordinal());
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return true;
	}

	// ---- sounds ----

	private void fromJoint(ServerLevel level, SoundEvent sound, float volume) {
		if (!this.isSilent()) level.playSound(null, jointX + 0.5, Level2Layout.PIPE_Y + 0.5, jointZ + 0.5, sound, this.getSoundSource(), volume,
				0.92F + this.random.nextFloat() * 0.16F);
	}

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

	// ---- save ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("sector_x", sx);
		output.putInt("sector_z", sz);
		output.putInt("line", line);
		output.putDouble("along", along);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		sx = input.getIntOr("sector_x", 0);
		sz = input.getIntOr("sector_z", 0);
		line = input.getIntOr("line", -1);
		along = input.getDoubleOr("along", 0);
	}

	// ---- natural spawning ----

	/** Ticks a player must have spent in Level 2 before one comes for them. */
	public static final int GRACE = 600;
	private static final Map<UUID, long[]> SEEN = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(Knocker::spawnTick);
	}

	private static void spawnTick(ServerLevel level) {
		if (!level.dimension().equals(Level2.LEVEL)) return;
		long time = level.getGameTime();
		for (ServerPlayer player : level.players()) {
			long[] seen = SEEN.computeIfAbsent(player.getUUID(), u -> new long[] {time, time});
			if (time - seen[1] > 100) seen[0] = time; // away and back: a fresh arrival
			seen[1] = time;
			if ((time + player.getId() * 13L) % 100 != 0 || time - seen[0] < GRACE || player.isSpectator()) continue;
			if (!level.getGameRules().get(GameRules.SPAWN_MOBS) || !level.getGameRules().get(GameRules.SPAWN_MONSTERS)
					|| level.getDifficulty() == Difficulty.PEACEFUL) continue;
			spawnFor(level, player, level.getRandom());
		}
	}

	/**
	 * One Knocker per player's stretch of tunnel: if none is within 128 blocks, one starts in a live line of the
	 * player's sector that still has an open joint, at least 20 blocks along the pipe from them, at the far end.
	 */
	public static @Nullable Knocker spawnFor(ServerLevel level, ServerPlayer player, RandomSource random) {
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return null;
		if (!level.getEntities(BackroomsEntities.KNOCKER, player.getBoundingBox().inflate(128), e -> true).isEmpty()) return null;
		Level2Layout.Sector s = l.sectorAt(player.getBlockX(), player.getBlockZ());
		Level2Pressure pressure = Level2Pressure.get(level);
		List<Integer> lines = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			if (!pressure.live(s, i)) continue;
			for (Level2Layout.Leak leak : s.leaks) {
				if (leak.line() != i) continue;
				BlockPos pos = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
				BlockState st = level.isLoaded(pos) ? level.getBlockState(pos) : null;
				if (st == null || st.is(Level2Blocks.CRACKED_JOINT) && !st.getValue(CrackedJointBlock.PATCHED)) {
					lines.add(i);
					break;
				}
			}
		}
		if (lines.isEmpty()) return null;
		int line = lines.get(random.nextInt(lines.size()));
		int[][] route = Level2Layout.route(s, line);
		double here = project(route, player.getX(), player.getZ(), null), len = length(route);
		double start = here > len / 2 ? 0 : len;
		if (Math.abs(start - here) < 20) return null;
		Knocker k = BackroomsEntities.KNOCKER.create(level, EntitySpawnReason.NATURAL);
		if (k == null) return null;
		k.setLine(s, line, start);
		k.knockIn = 20 + random.nextInt(40);
		level.addFreshEntity(k);
		return k;
	}

	/** For the QA: in a box around a point. */
	public static List<Knocker> near(ServerLevel level, Vec3 at, double r) {
		return level.getEntities(BackroomsEntities.KNOCKER, new AABB(at, at).inflate(r), e -> true);
	}
}
