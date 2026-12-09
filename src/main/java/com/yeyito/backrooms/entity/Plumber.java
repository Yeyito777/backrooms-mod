package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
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
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's legendary creature (design/creatures/plumber/): a long, stooped figure in a boiler suit that walks one of
 * a sector's three steam lines by touch, its left hand flat on the pipe overhead, a pipe wrench in its right. It has no
 * face: a pressure dial sits where one should be. Every few steps it knocks twice on the pipe with the wrench and
 * listens; cracked joints it passes on its line it wraps for good.
 *
 * <p>One idea: it hears you through its line, and when the tapping stops it has heard you. A player under its line
 * within {@link #HEAR} blocks (sprinting {@link #HEAR_SPRINT}) who isn't sneaking or standing still, or anyone at all
 * within {@link #NEAR}, is heard: it goes still with its head to the pipe ({@link #LISTEN} ticks, the needle climbing),
 * strikes the pipe once hard (a clang heard far down the tunnels), and comes along the line to where it heard them. It
 * never leaves its line: a player who steps into a tunnel without its pipe ({@link #ON_LINE}) can't be followed, and one
 * it hasn't heard for {@link #LOSE} ticks it gives up on. In reach the wrench is drawn back ({@link #WINDUP} ticks, the
 * time to step back) and swept across: blunt, to the head, torso or an arm.
 */
public class Plumber extends Monster {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Plumber.class, EntityDataSerializers.BYTE);
	/** Walking its line; knocking on the pipe; wrapping a joint; head to the pipe; the clang; coming; wrench drawn back. */
	public static final byte WALK = 0, TAP = 1, PATCH = 2, LISTENING = 3, FOUND_YOU = 4, COMING = 5, WINDING = 6;

	/** Blocks from its line's centre line that still count as under it (a 3-wide tunnel, a 5-wide node room). */
	public static final double ON_LINE = 2.7;
	/** How far down its line a wrench rung on the pipe carries to it. */
	public static final double RING = 96;
	/** It hears a player under its line walking this far off, sprinting this far; anyone at all this close. */
	public static final double HEAR = 20, HEAR_SPRINT = 28, NEAR = 3.0;
	/** Ticks with its head to the pipe before the clang; ticks of the clang. */
	public static final int LISTEN = 30, FOUND = 18;
	/** Ticks a player it is after may go unheard (or off its line) before it gives up. */
	public static final int LOSE = 100;
	/** Ticks the wrench is drawn back before it sweeps. */
	public static final int WINDUP = 18;
	static final int STRIKE_COOLDOWN = 40;
	public static final double REACH = 2.4;
	/** Ticks of a tap (two knocks, at 9 and 14) and of wrapping a joint. */
	static final int TAP_TICKS = 26, PATCH_TICKS = 48;
	/** Blocks walked between taps. */
	static final double TAP_EVERY = 5.0;
	/** Speed multipliers on MOVEMENT_SPEED walking its line and coming for someone. */
	static final double WALK_SPEED = 0.55, COME_SPEED = 1.0;
	static final byte STRIKE_EVENT = 4, TAP_EVENT = 5, PATCH_EVENT = 6;

	public static final SoundEvent TAP_SOUND = sound("tap");
	public static final SoundEvent CLANG = sound("clang");
	public static final SoundEvent STEP = sound("step");
	public static final SoundEvent SCRAPE = sound("scrape");
	public static final SoundEvent WRAP = sound("wrap");
	public static final SoundEvent WINDUP_SOUND = sound("windup");
	public static final SoundEvent STRIKE = sound("strike");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState tapAnimationState = new AnimationState();
	public final AnimationState patchAnimationState = new AnimationState();
	public final AnimationState listenAnimationState = new AnimationState();
	public final AnimationState foundAnimationState = new AnimationState();
	public final AnimationState windupAnimationState = new AnimationState();
	public final AnimationState strikeAnimationState = new AnimationState();

	/** Its line: sector, line index; how far along the route it is heading (blocks from the inlet), and which way. */
	private int sx, sz, line = -1;
	private int dir = 1;
	private double tapDist;
	private int timer, cooldown, unheard, stepIn, scrapeIn;
	private long lastClang = Long.MIN_VALUE / 2;
	private @Nullable UUID quarry;
	private double heardAt = -1;
	private Level2Layout.@Nullable Leak patching;
	/** Where each player was at the last two samples (every 4 ticks): footsteps are movement since then. */
	private final java.util.Map<UUID, Vec3[]> was = new java.util.HashMap<>();
	private @Nullable Vec3 lastPos;
	/** For the tests: taps, joints wrapped, players heard, clangs, wind-ups, blows landed. */
	public int taps, wrapped, heard, clangs, windups, strikes;

	public Plumber(EntityType<? extends Plumber> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 0.29 is about 3 blocks a second coming for you (a walking player, 4.3, pulls away); walking its line, at 0.55
		// of that, about 1.5.
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 80.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.plumber." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, WALK);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		if (state() != s) this.entityData.set(STATE, s);
	}

	public @Nullable UUID quarry() {
		return quarry;
	}

	public int line() {
		return line;
	}

	/** Puts it on a line of sector (sx, sz), facing along it toward the valve or the inlet. */
	public void setLine(Level2Layout.Sector s, int line, boolean towardValve) {
		this.sx = s.sx;
		this.sz = s.sz;
		this.line = line;
		this.dir = towardValve ? 1 : -1;
	}

	// ---- its line ----

	private @Nullable Level2Layout layout() {
		return this.level() instanceof ServerLevel l ? Level2Pressure.layout(l) : null;
	}

	private int @Nullable [][] route() {
		Level2Layout l = layout();
		if (l == null || line < 0) return null;
		return Level2Layout.route(l.sector(sx, sz), line);
	}

	/** The route's length in blocks. */
	public static double length(int[][] route) {
		double len = 0;
		for (int i = 1; i < route.length; i++) len += Math.abs(route[i][0] - route[i - 1][0]) + Math.abs(route[i][1] - route[i - 1][1]);
		return len;
	}

	/** How far along the route (blocks from its inlet end) the point nearest (x, z) is; {@code off[0]} gets the distance off it. */
	public static double project(int[][] route, double x, double z, double @Nullable [] off) {
		double best = Double.MAX_VALUE, bestAlong = 0, along = 0;
		for (int i = 1; i < route.length; i++) {
			double ax = route[i - 1][0] + 0.5, az = route[i - 1][1] + 0.5, bx = route[i][0] + 0.5, bz = route[i][1] + 0.5;
			double len = Math.abs(bx - ax) + Math.abs(bz - az);
			double t = len == 0 ? 0 : Mth.clamp(((x - ax) * (bx - ax) + (z - az) * (bz - az)) / (len * len), 0, 1);
			double px = ax + (bx - ax) * t, pz = az + (bz - az) * t;
			double d = (x - px) * (x - px) + (z - pz) * (z - pz);
			if (d < best) {
				best = d;
				bestAlong = along + t * len;
			}
			along += len;
		}
		if (off != null) off[0] = Math.sqrt(best);
		return bestAlong;
	}

	/** The point {@code along} blocks from the route's inlet end {x, z} (column centres). */
	public static double[] at(int[][] route, double along) {
		double left = Math.max(0, along);
		for (int i = 1; i < route.length; i++) {
			double ax = route[i - 1][0] + 0.5, az = route[i - 1][1] + 0.5, bx = route[i][0] + 0.5, bz = route[i][1] + 0.5;
			double len = Math.abs(bx - ax) + Math.abs(bz - az);
			if (left <= len || i == route.length - 1) {
				double t = len == 0 ? 0 : Math.min(1, left / len);
				return new double[] {ax + (bx - ax) * t, az + (bz - az) * t};
			}
			left -= len;
		}
		return new double[] {route[0][0] + 0.5, route[0][1] + 0.5};
	}

	/** Whether this player stands under its line (within {@link #ON_LINE} of the pipe's run). */
	public boolean underLine(Player p) {
		int[][] r = route();
		if (r == null) return false;
		double[] off = new double[1];
		project(r, p.getX(), p.getZ(), off);
		return off[0] <= ON_LINE;
	}

	/** Walks toward {@code target} blocks along the route: to the next corner on the way, or the target itself. */
	private boolean walkTo(int[][] r, double target, double speed) {
		double here = project(r, this.getX(), this.getZ(), null);
		if (Math.abs(target - here) < 0.6) {
			this.getMoveControl().setWantedPosition(this.getX(), this.getY(), this.getZ(), 0);
			return true;
		}
		// the next node centre between here and the target, or the target
		double along = 0, next = target;
		for (int i = 0; i < r.length; i++) {
			if (i > 0) along += Math.abs(r[i][0] - r[i - 1][0]) + Math.abs(r[i][1] - r[i - 1][1]);
			if (target > here ? along > here + 0.4 && along < target : along < here - 0.4 && along > target) {
				next = along;
				if (target > here) break;
			}
		}
		double[] p = at(r, next);
		this.getMoveControl().setWantedPosition(p[0], this.getY(), p[1], speed);
		return false;
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		remember(level);
		noise();
		if (cooldown > 0) cooldown--;
		int[][] r = route();
		if (r == null) return;
		Player q = quarry == null ? null : level.getPlayerByUUID(quarry);
		if (q != null && !hearable(q)) q = null;
		if (q == null && quarry != null && (state() == COMING || state() == WINDING)) giveUp();
		this.setTarget(state() == COMING || state() == WINDING ? q : null);

		switch (state()) {
			case TAP -> {
				hold();
				if (timer == TAP_TICKS - 9 || timer == TAP_TICKS - 14) knock(level, TAP_SOUND, 2.2F);
				if (--timer <= 0) setState(WALK);
				listenFor(level, r);
			}
			case PATCH -> {
				hold();
				if (timer == PATCH_TICKS - 8) fromPipe(level, WRAP, 1.0F);
				if (--timer <= 0) {
					if (patching != null && Level2Pressure.patch(level, new BlockPos(patching.x(), Level2Layout.PIPE_Y, patching.z()))) wrapped++;
					patching = null;
					setState(WALK);
				}
				listenFor(level, r);
			}
			case LISTENING -> {
				hold();
				if (q != null && hears(q, r)) heardAt = project(r, q.getX(), q.getZ(), null);
				if (--timer <= 0) {
					if (q == null) {
						setState(WALK);
					} else {
						timer = FOUND;
						setState(FOUND_YOU);
						if (level.getGameTime() - lastClang > 1200) {
							lastClang = level.getGameTime();
							clangs++;
							knock(level, CLANG, 5.0F);
						} else {
							timer = 1;
						}
					}
				}
			}
			case FOUND_YOU -> {
				hold();
				if (q != null) look(q);
				if (--timer <= 0) setState(q == null ? WALK : COMING);
			}
			case WINDING -> {
				hold();
				if (q != null) look(q);
				if (--timer <= 0) {
					cooldown = STRIKE_COOLDOWN;
					setState(COMING);
					level.broadcastEntityEvent(this, STRIKE_EVENT);
					this.playSound(STRIKE, 1.3F, 0.9F + this.random.nextFloat() * 0.15F);
					if (q != null && this.distanceTo(q) <= REACH + 0.4 && this.hasLineOfSight(q) && this.doHurtTarget(level, q)) strikes++;
				}
			}
			case COMING -> come(level, r, q);
			default -> walk(level, r);
		}
	}

	private void hold() {
		this.getNavigation().stop();
		this.getMoveControl().setWantedPosition(this.getX(), this.getY(), this.getZ(), 0);
	}

	/** Along its line, end to end and back, knocking every few blocks; stopping to wrap any open joint it comes to. */
	private void walk(ServerLevel level, int[][] r) {
		if (listenFor(level, r)) return;
		double len = length(r), here = project(r, this.getX(), this.getZ(), null);
		if (dir > 0 && here >= len - 0.7) dir = -1;
		else if (dir < 0 && here <= 0.7) dir = 1;
		Level2Layout.Leak leak = openJointAt(level, r, here);
		if (leak != null) {
			patching = leak;
			timer = PATCH_TICKS;
			setState(PATCH);
			level.broadcastEntityEvent(this, PATCH_EVENT);
			return;
		}
		if (tapDist >= TAP_EVERY) {
			tapDist = 0;
			taps++;
			timer = TAP_TICKS;
			setState(TAP);
			level.broadcastEntityEvent(this, TAP_EVENT);
			return;
		}
		walkTo(r, dir > 0 ? len : 0, WALK_SPEED);
		double[] ahead = at(r, here + dir * 4);
		this.getLookControl().setLookAt(ahead[0], this.getEyeY() - 0.3, ahead[1], 10.0F, 20.0F);
	}

	/** An unpatched cracked joint of its line over it (within a block along), if any. */
	private Level2Layout.@Nullable Leak openJointAt(ServerLevel level, int[][] r, double here) {
		Level2Layout l = layout();
		if (l == null) return null;
		for (Level2Layout.Leak leak : l.sector(sx, sz).leaks) {
			if (leak.line() != line) continue;
			if (Math.abs(project(r, leak.x() + 0.5, leak.z() + 0.5, null) - here) > 1.0) continue;
			if (Math.abs(leak.x() + 0.5 - this.getX()) + Math.abs(leak.z() + 0.5 - this.getZ()) > 2.0) continue;
			BlockState st = level.getBlockState(new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z()));
			if (st.is(Level2Blocks.CRACKED_JOINT) && !st.getValue(CrackedJointBlock.PATCHED)) return leak;
		}
		return null;
	}

	private boolean hearable(Player p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && p.level() == this.level() && this.canAttack(p);
	}

	/**
	 * Whether it hears this player now: anyone within {@link #NEAR}; under its line, anyone moving and not sneaking
	 * within {@link #HEAR} ({@link #HEAR_SPRINT} sprinting). The pipe carries their steps to it.
	 */
	public boolean hears(Player p, int[][] r) {
		if (!hearable(p)) return false;
		double d = this.distanceTo(p);
		if (d <= NEAR) return true;
		if (p.isShiftKeyDown() || d > HEAR_SPRINT) return false;
		if (!moving(p)) return false;
		if (d > (p.isSprinting() ? HEAR_SPRINT : HEAR)) return false;
		double[] off = new double[1];
		project(r, p.getX(), p.getZ(), off);
		return off[0] <= ON_LINE;
	}

	/** Whether this player has moved a step's worth since the sample before last (4-8 ticks ago). */
	private boolean moving(Player p) {
		Vec3[] w = was.get(p.getUUID());
		if (w == null || w[0] == null) return false;
		Vec3 now = p.position();
		return (now.x - w[0].x) * (now.x - w[0].x) + (now.z - w[0].z) * (now.z - w[0].z) > 0.15 * 0.15;
	}

	/** Samples where everyone near is every 4 ticks, keeping the one before too, for {@link #moving}. */
	private void remember(ServerLevel level) {
		if (this.tickCount % 4 != 0) return;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) > 40 * 40) {
				was.remove(p.getUUID());
				continue;
			}
			Vec3[] w = was.computeIfAbsent(p.getUUID(), u -> new Vec3[2]);
			w[0] = w[1];
			w[1] = p.position();
		}
	}

	/** Anyone it hears: the tapping stops, its head goes to the pipe, the needle climbs. */
	private boolean listenFor(ServerLevel level, int[][] r) {
		if (this.tickCount % 2 != 0) return false;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) > HEAR_SPRINT * HEAR_SPRINT || !hears(p, r)) continue;
			quarry = p.getUUID();
			heardAt = project(r, p.getX(), p.getZ(), null);
			unheard = 0;
			heard++;
			timer = LISTEN;
			setState(LISTENING);
			return true;
		}
		return false;
	}

	/** After someone along its line: to where it last heard them, the wrench in reach. */
	private void come(ServerLevel level, int[][] r, @Nullable Player q) {
		if (q == null) {
			giveUp();
			return;
		}
		double[] off = new double[1];
		double along = project(r, q.getX(), q.getZ(), off);
		boolean onLine = off[0] <= ON_LINE;
		if (onLine && (hears(q, r) || this.distanceTo(q) <= 6 && this.hasLineOfSight(q))) {
			heardAt = along;
			unheard = 0;
		} else if (++unheard > LOSE) {
			giveUp();
			return;
		}
		look(q);
		if (cooldown == 0 && onLine && this.distanceTo(q) <= REACH && this.hasLineOfSight(q)) {
			timer = WINDUP;
			windups++;
			setState(WINDING);
			hold();
			this.playSound(WINDUP_SOUND, 1.1F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		walkTo(r, heardAt, COME_SPEED);
	}

	private void giveUp() {
		quarry = null;
		heardAt = -1;
		unheard = 0;
		setState(WALK);
	}

	private void look(Player p) {
		this.getLookControl().setLookAt(p.getX(), p.getEyeY() - 0.4, p.getZ(), 30.0F, 30.0F);
	}

	/** A sound from the pipe over its head. */
	private void fromPipe(ServerLevel level, SoundEvent sound, float volume) {
		if (!this.isSilent()) level.playSound(null, this.getX(), Level2Layout.PIPE_Y + 0.5, this.getZ(), sound, this.getSoundSource(), volume,
				0.95F + this.random.nextFloat() * 0.1F);
	}

	/** The wrench on the iron: heard down the tunnels (volume over 1 carries 16 blocks a unit). */
	private void knock(ServerLevel level, SoundEvent sound, float volume) {
		fromPipe(level, sound, volume);
	}

	/** Its boots, slow and heavy, and the wrench's jaw dragging on the concrete now and then. */
	private void noise() {
		if (stepIn > 0) stepIn--;
		if (scrapeIn > 0) scrapeIn--;
		Vec3 v = this.position();
		boolean moving = lastPos != null && v.distanceToSqr(lastPos) > 0.02 * 0.02;
		if (moving && state() == WALK) tapDist += Math.sqrt(v.distanceToSqr(lastPos.x, v.y, lastPos.z));
		lastPos = v;
		if (!moving) return;
		if (stepIn == 0) {
			this.playSound(STEP, 1.2F, 0.85F + this.random.nextFloat() * 0.2F);
			stepIn = state() == COMING ? 9 : 16;
		}
		if (scrapeIn == 0 && state() == WALK) {
			this.playSound(SCRAPE, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
			scrapeIn = 60 + this.random.nextInt(60);
		}
	}

	/** The wrench sweeps across at the head, the shoulders or an arm. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.HEAD, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof ServerPlayer p && !p.isCreative() && this.isAlive() && quarry == null) {
			int[][] r = route();
			quarry = p.getUUID();
			heardAt = r == null ? -1 : project(r, p.getX(), p.getZ(), null);
			unheard = 0;
			heard++;
			timer = 6;
			setState(LISTENING);
		}
		return hurt;
	}

	/**
	 * A wrench rang on line {@code line} of sector {@code s} at {@code p}: a Plumber walking that line (anywhere along
	 * it, within {@link #RING} blocks) hears it through the pipe as plainly as a footstep under it, and comes. The
	 * Plumber's own wrench rings its line like this every turn, which is the price of turning a line from anywhere.
	 */
	public static void ring(ServerLevel level, Level2Layout.Sector s, int line, ServerPlayer p) {
		if (p.isCreative() || p.isSpectator()) return;
		for (Plumber pl : level.getEntitiesOfClass(Plumber.class, p.getBoundingBox().inflate(RING))) {
			if (pl.line != line || pl.sx != s.sx || pl.sz != s.sz || pl.quarry != null || !pl.isAlive()) continue;
			int[][] r = pl.route();
			if (r == null) continue;
			pl.quarry = p.getUUID();
			pl.heardAt = project(r, p.getX(), p.getZ(), null);
			pl.unheard = 0;
			pl.heard++;
			pl.timer = LISTEN;
			pl.setState(LISTENING);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return distSqr > 128 * 128;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == STRIKE_EVENT) {
			this.windupAnimationState.stop();
			this.strikeAnimationState.start(this.tickCount);
		} else if (id == TAP_EVENT) {
			this.tapAnimationState.start(this.tickCount);
		} else if (id == PATCH_EVENT) {
			this.patchAnimationState.start(this.tickCount);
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
		output.putInt("sector_x", sx);
		output.putInt("sector_z", sz);
		output.putInt("line", line);
		output.putInt("dir", dir);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		sx = input.getIntOr("sector_x", 0);
		sz = input.getIntOr("sector_z", 0);
		line = input.getIntOr("line", -1);
		dir = input.getIntOr("dir", 1) >= 0 ? 1 : -1;
	}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte s = state();
			this.idleAnimationState.animateWhen(!this.walkAnimation.isMoving() && (s == WALK || s == COMING) && !this.strikeAnimationState.isStarted(),
					this.tickCount);
			if (this.strikeAnimationState.isStarted() && this.strikeAnimationState.getTimeInMillis(this.tickCount) > 600) this.strikeAnimationState.stop();
			if (this.tapAnimationState.isStarted() && (s != TAP || this.tapAnimationState.getTimeInMillis(this.tickCount) > 1300)) this.tapAnimationState.stop();
			if (this.patchAnimationState.isStarted() && (s != PATCH || this.patchAnimationState.getTimeInMillis(this.tickCount) > 2400)) this.patchAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor)) {
			byte s = state();
			if (s == LISTENING) this.listenAnimationState.start(this.tickCount);
			else this.listenAnimationState.stop();
			if (s == FOUND_YOU) this.foundAnimationState.start(this.tickCount);
			else this.foundAnimationState.stop();
			if (s == WINDING) this.windupAnimationState.start(this.tickCount);
			else this.windupAnimationState.stop();
		}
		super.onSyncedDataUpdated(accessor);
	}

	/** Its pose for the Codex: hand up on the pipe, standing. */
	public void showInCodex() {
		this.idleAnimationState.start(0);
	}

	// ---- natural spawning ----

	/** Only this far from where the player came down into Level 2 (horizontally). */
	public static final double FROM_ARRIVAL = 200;
	/** A try per player a minute; the chance a try places one. */
	public static final int PERIOD = 1200;
	public static final float CHANCE = 1.0F / 200;

	/** Whether the rule may place one for this player: far enough out, and none in the level already. */
	public static boolean mayPlace(ServerLevel level, ServerPlayer player) {
		if (Level2Spawner.fromArrival(player) < FROM_ARRIVAL) return false;
		return level.getEntities(EntityTypeTest.forClass(Plumber.class), Entity::isAlive).isEmpty();
	}

	static void registerSpawns() {
		Level2Spawner.register(new Level2Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.PLUMBER;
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
			public int radius() {
				return 128;
			}

			@Override
			public double fromArrival() {
				return FROM_ARRIVAL;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				return random.nextFloat() < CHANCE && mayPlace(level, player) && spawnNear(level, player, random) != null;
			}
		});
	}

	/**
	 * Places one on a line of the player's sector, under its pipe, 32-60 blocks from the player and out of their sight,
	 * walking toward them along the line (so its tapping comes to them first); null if no spot was found.
	 */
	public static @Nullable Plumber spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return null;
		Level2Layout.Sector s = l.sectorAt(player.getBlockX(), player.getBlockZ());
		int first = random.nextInt(3);
		for (int k = 0; k < 3; k++) {
			int line = (first + k) % 3;
			int[][] r = Level2Layout.route(s, line);
			double len = length(r), here = project(r, player.getX(), player.getZ(), null);
			for (int tries = 0; tries < 12; tries++) {
				double along = random.nextDouble() * len;
				double[] p = at(r, along);
				double d = Math.hypot(p[0] - player.getX(), p[1] - player.getZ());
				if (d < 32 || d > 60) continue;
				int x = Mth.floor(p[0]), z = Mth.floor(p[1]);
				BlockPos c = new BlockPos(x, Level2Spawner.floorY(level, x, z), z);
				if (!level.hasChunkAt(c) || Burnout.seen(player, c)) continue;
				Plumber pl = BackroomsEntities.PLUMBER.create(level, EntitySpawnReason.NATURAL);
				if (pl == null) return null;
				pl.setPos(p[0], c.getY(), p[1]);
				if (!level.noCollision(pl)) continue;
				pl.setLine(s, line, here > along);
				pl.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
				level.addFreshEntity(pl);
				return pl;
			}
		}
		return null;
	}
}
