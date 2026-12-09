package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.ValveWheelBlock;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.ArrayList;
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
import net.minecraft.sounds.SoundSource;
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
 * Level 2's rare creature (design/creatures/stoker/): a soot-black thing in a scorched apron and an iron furnace mask
 * that keeps the steam lines the way they were. It comes along a line the player has turned (live or dead, against
 * how the sector started), rapping the pipe overhead with its long valve key as it walks ({@link #TAP_EVERY}); it
 * walks and raps only unwatched: a player who looks down the tunnel at it ({@link #WATCHED}) finds it standing silent
 * in the dark, the slit of its mask turned their way, and it goes on once they look away. At
 * the wheel it forces the valve back ({@link #TURN_TICKS}: a long squeal, then the line steps back through
 * {@link Level2Pressure#setLive}). Then the next line it finds changed, and when none is left it walks off.
 *
 * <p>It never starts a fight. A player standing at the wheel ({@link #GUARD}) stops it: it stands and waits, and gives
 * that line up after {@link #WAIT_MAX}. A chained wheel ({@link ValveWheelBlock#CHAINED}) it rattles and gives up. It
 * won't turn a line dead while someone is in that line's stash room (the door would shut on them). Struck, it turns
 * on whoever hit it for a while: it heaves the key up overhead ({@link #WINDUP}, time to step back) and brings it down
 * (blunt, 5). Killed, it drops the valve chain (loot_table/entities/stoker).
 */
public class Stoker extends Monster {
	public static final byte WALKING = 0, WAITING = 1, TURNING = 2, SWINGING = 3, LEAVING = 4;
	private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(Stoker.class, EntityDataSerializers.BYTE);

	/** Ticks between raps on the pipe while it walks a line. */
	public static final int TAP_EVERY = 26;
	/** On its way along a line, a player this close who has it in view stops it: it stands silent until they look away. */
	public static final double WATCHED = 24;
	/** A player within this many blocks of the wheel keeps it off the wheel. */
	public static final double GUARD = 4.0;
	/** Ticks it waits at a guarded (or occupied) wheel before it gives the line up. */
	public static final int WAIT_MAX = 300;
	/** Ticks the turn takes, from its hands on the key to the line changing. */
	public static final int TURN_TICKS = 50;
	/** Ticks from the heave (the key going up) to the blow, the reach of the blow, and the rest after it. */
	public static final int WINDUP = 15, COOLDOWN = 30;
	public static final double REACH = 2.6;
	/** Ticks it stays after whoever struck it, and how far it follows them. */
	public static final int ANGER = 200;
	public static final double CHASE = 10;
	/** Ticks a chained wheel is rattled before it gives up. */
	static final int RATTLE = 40;

	public static final SoundEvent TAP = sound("tap");
	public static final SoundEvent TURN = sound("turn");
	public static final SoundEvent BREATH = sound("breath");
	public static final SoundEvent HEAVE = sound("heave");
	public static final SoundEvent SWING = sound("swing");
	public static final SoundEvent STEP = sound("step");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");
	static final byte TAP_EVENT = 102;

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState tapAnimationState = new AnimationState();
	public final AnimationState turnAnimationState = new AnimationState();
	public final AnimationState swingAnimationState = new AnimationState();

	/** Its sector (set when it spawns, or from where it stands) and the line it is after (-1: none yet). */
	private int sx, sz, line = -1;
	private boolean placed;
	/** Lines it has given up on (a bit each): guarded, chained, or out of its reach. */
	private int gaveUp;
	/** The route node it is walking to (-1: work it out from where it stands). */
	private int nextNode = -1;
	private int tapIn = TAP_EVERY, waited, turned, windup, cooldown, repathIn, stuckFor, leftFor;
	private @Nullable Player angryAt;
	private int angryUntil;
	/** For the QA: valves turned back, lines given up while guarded, chained wheels rattled, blows landed, raps. */
	public int turnedBack, guardedOff, rattled, blows, taps, watched;

	public Stoker(EntityType<? extends Stoker> type, Level level) {
		super(type, level);
		this.xpReward = 12;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.2)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ATTACK_KNOCKBACK, 0.6)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.add(Attributes.FOLLOW_RANGE, 96.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.stoker." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(MODE, WALKING);
	}

	public byte mode() {
		return this.entityData.get(MODE);
	}

	private void setMode(byte m) {
		if (mode() != m) this.entityData.set(MODE, m);
	}

	/** The line it is after, or -1. */
	public int line() {
		return line;
	}

	/** For the QA and the spawn rule: put it to work on line {@code l} of sector {@code s}. */
	public void assign(Level2Layout.Sector s, int l) {
		sx = s.sx;
		sz = s.sz;
		placed = true;
		line = l;
		nextNode = -1;
		gaveUp &= ~(1 << l);
		waited = turned = 0;
		setMode(WALKING);
	}

	private Level2Layout.@Nullable Sector sector(ServerLevel level) {
		Level2Layout layout = Level2Pressure.layout(level);
		if (layout == null) return null;
		if (!placed) {
			Level2Layout.Sector s = layout.sectorAt(this.getBlockX(), this.getBlockZ());
			sx = s.sx;
			sz = s.sz;
			placed = true;
		}
		return layout.sector(sx, sz);
	}

	/** Whether line {@code l} is not as the sector started: what it is here to put right. */
	public static boolean changed(ServerLevel level, Level2Layout.Sector s, int l) {
		return Level2Pressure.get(level).live(s, l) != s.lines[l].startsLive;
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (cooldown > 0) cooldown--;
		Level2Layout.Sector s = sector(level);
		if (s == null) return;
		if (mode() == SWINGING) {
			swing(level);
			return;
		}
		if (angry(level)) {
			fight(level);
			return;
		}
		if (mode() == LEAVING) {
			leave(level, s);
			return;
		}
		if (line < 0 || !changed(level, s, line) || (gaveUp >> line & 1) != 0) {
			line = next(level, s);
			nextNode = -1;
			waited = turned = 0;
			if (line < 0) {
				setMode(LEAVING);
				leftFor = 0;
				return;
			}
		}
		BlockPos stand = standAt(level, s, line);
		if (this.position().distanceToSqr(Vec3.atBottomCenterOf(stand)) > 1.1 * 1.1) {
			walk(level, s, stand);
			return;
		}
		atWheel(level, s);
	}

	/** Along the line's pipe toward its wheel, node by node, rapping the pipe overhead as it goes. */
	private void walk(ServerLevel level, Level2Layout.Sector s, BlockPos stand) {
		turned = 0;
		Player watcher = watcher(level);
		if (watcher != null) {
			// looked at down the tunnel it goes quiet and stands, facing whoever is looking, until they look away
			setMode(WAITING);
			this.getNavigation().stop();
			this.getLookControl().setLookAt(watcher, 30, 30);
			tapIn = Math.max(tapIn, 10);
			watched++;
			return;
		}
		setMode(WALKING);
		int[][] route = Level2Layout.route(s, line);
		if (nextNode < 0 || nextNode >= route.length) nextNode = nearest(route);
		// on to the next node once at this one; off the route (pushed, or come from elsewhere) back to the nearest
		double d = Math.hypot(route[nextNode][0] + 0.5 - this.getX(), route[nextNode][1] + 0.5 - this.getZ());
		if (d < 1.5 && nextNode < route.length - 1) {
			nextNode++;
			repathIn = 0;
		}
		Vec3 to = nextNode == route.length - 1 ? Vec3.atBottomCenterOf(stand) : new Vec3(route[nextNode][0] + 0.5, Level2Spawner.floorY(level, route[nextNode][0], route[nextNode][1]), route[nextNode][1] + 0.5);
		if (nextNode == route.length - 1 && this.position().distanceTo(to) < 3.5) {
			// the last steps in the valve room, straight to its spot (the pathfinder balks at the cell by the standpipe)
			this.getNavigation().stop();
			this.getMoveControl().setWantedPosition(to.x, to.y, to.z, 0.7);
			stuckFor = 0;
		} else if (--repathIn <= 0 || this.getNavigation().isDone()) {
			boolean ok = this.getNavigation().moveTo(to.x, to.y, to.z, 0.85);
			repathIn = 20;
			// no way there (a shut door, a different tunnel network): after a while, let the line be
			if (!ok && (stuckFor += 20) > 200) giveUp();
			else if (ok) stuckFor = 0;
		}
		if (--tapIn <= 0) {
			tapIn = TAP_EVERY;
			tap(level);
		}
	}

	/** A survival player within {@link #WATCHED} blocks who has it in view (Burnout.seen), or null. */
	private @Nullable Player watcher(ServerLevel level) {
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || p.distanceTo(this) > WATCHED) continue;
			if (Burnout.seen(p, this.blockPosition())) return p;
		}
		return null;
	}

	/** One rap of the key on the pipe overhead: the tell, heard down the tunnel. */
	private void tap(ServerLevel level) {
		level.broadcastEntityEvent(this, TAP_EVENT);
		level.playSound(null, this.getX(), this.getY() + 2.2, this.getZ(), TAP, SoundSource.HOSTILE, 2.5F, 0.92F + this.random.nextFloat() * 0.16F);
		taps++;
	}

	/** At the wheel: wait while someone guards it, rattle it if chained, else force it round and set the line back. */
	private void atWheel(ServerLevel level, Level2Layout.Sector s) {
		this.getNavigation().stop();
		BlockPos wheel = Level2Pressure.wheel(s, line);
		Player guard = guard(level, s, line);
		if (guard != null) {
			setMode(WAITING);
			turned = 0;
			this.getLookControl().setLookAt(guard, 30, 30);
			if (++waited >= WAIT_MAX) {
				guardedOff++;
				giveUp();
			}
			return;
		}
		face(wheel);
		if (Level2Pressure.chained(level, s, line)) {
			setMode(TURNING);
			if (turned % 12 == 0) ValveWheelBlock.rattle(level, wheel);
			if (turned == 0) rattled++;
			if (++turned >= RATTLE) giveUp();
			return;
		}
		setMode(TURNING);
		if (turned == 0) level.playSound(null, wheel, TURN, SoundSource.HOSTILE, 3.0F, 0.95F + this.random.nextFloat() * 0.1F);
		if (++turned < TURN_TICKS) return;
		Level2Pressure.setLive(level, s, line, s.lines[line].startsLive);
		level.playSound(null, wheel, Level2Blocks.VALVE_TURN, SoundSource.BLOCKS, 1.4F, s.lines[line].startsLive ? 0.9F : 0.75F);
		turnedBack++;
		line = -1;
		turned = 0;
		setMode(WALKING);
	}

	private void giveUp() {
		if (line >= 0) gaveUp |= 1 << line;
		line = -1;
		waited = turned = stuckFor = 0;
		setMode(WALKING);
	}

	/**
	 * A survival player within {@link #GUARD} of the wheel, or, when turning the line dead would drop its stash door,
	 * anyone in or at that stash room (the door must never shut on someone); null when the wheel is free.
	 */
	private @Nullable Player guard(ServerLevel level, Level2Layout.Sector s, int l) {
		Vec3 wheel = Vec3.atCenterOf(Level2Pressure.wheel(s, l));
		boolean shuts = !s.lines[l].startsLive;
		Player best = null;
		double bestD = Double.MAX_VALUE;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
			double d = p.position().distanceTo(wheel);
			boolean inStash = false;
			if (shuts) {
				for (Level2Layout.Door door : s.doors) {
					if (door.line() == l && Math.hypot(p.getX() - door.x() - 0.5, p.getZ() - door.z() - 0.5) < 6.5) inStash = true;
				}
			}
			if ((d < GUARD || inStash) && d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	/** The next line it would set right: changed, not given up, the one whose wheel is nearest. -1 for none. */
	private int next(ServerLevel level, Level2Layout.Sector s) {
		int best = -1;
		double bestD = Double.MAX_VALUE;
		for (int l = 0; l < 3; l++) {
			if ((gaveUp >> l & 1) != 0 || !changed(level, s, l)) continue;
			BlockPos w = Level2Pressure.wheel(s, l);
			double d = this.distanceToSqr(Vec3.atCenterOf(w));
			if (d < bestD) {
				best = l;
				bestD = d;
			}
		}
		return best;
	}

	/** Where it stands to work a line's wheel: on the floor one cell out in front of the wheel. */
	public static BlockPos standAt(ServerLevel level, Level2Layout.Sector s, int l) {
		Level2Layout.Line line = s.lines[l];
		int[][] step = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
		int[] f = step[line.valveFacing];
		return new BlockPos(line.valveX + f[0], Level2Spawner.floorY(level, line.valveX + f[0], line.valveZ + f[1]), line.valveZ + f[1]);
	}

	private int nearest(int[][] route) {
		int best = 0;
		double bestD = Double.MAX_VALUE;
		for (int k = 0; k < route.length; k++) {
			double d = Math.hypot(route[k][0] + 0.5 - this.getX(), route[k][1] + 0.5 - this.getZ());
			// ties go to the node further along, so it never walks back to one it has passed
			if (d <= bestD + 0.01) {
				best = k;
				bestD = Math.min(d, bestD);
			}
		}
		return best;
	}

	private void face(BlockPos pos) {
		double dx = pos.getX() + 0.5 - this.getX(), dz = pos.getZ() + 0.5 - this.getZ();
		float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90;
		this.setYRot(yaw);
		this.yBodyRot = yaw;
		this.yHeadRot = yaw;
	}

	// ---- when struck ----

	private boolean angry(ServerLevel level) {
		if (angryAt == null) return false;
		if (!angryAt.isAlive() || angryAt.isSpectator() || angryAt.isCreative() || this.tickCount > angryUntil
				|| angryAt.level() != level || this.distanceTo(angryAt) > CHASE) {
			angryAt = null;
			return false;
		}
		return true;
	}

	/** Toward whoever struck it, at a walk; within reach, the heave and the blow. */
	private void fight(ServerLevel level) {
		Player p = angryAt;
		if (p == null) return;
		setMode(WALKING);
		turned = 0;
		this.getLookControl().setLookAt(p, 30, 30);
		if (this.distanceTo(p) <= REACH && cooldown == 0 && this.hasLineOfSight(p)) {
			this.getNavigation().stop();
			windup = WINDUP;
			setMode(SWINGING);
			this.playSound(HEAVE, 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		if (--repathIn <= 0 || this.getNavigation().isDone()) {
			this.getNavigation().moveTo(p, 0.95);
			repathIn = 10;
		}
	}

	private void swing(ServerLevel level) {
		this.getNavigation().stop();
		Player p = angryAt;
		if (p != null) this.getLookControl().setLookAt(p, 30, 30);
		if (--windup > 0) return;
		this.playSound(SWING, 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
		if (p != null && p.isAlive() && this.distanceTo(p) <= REACH + 0.3 && this.hasLineOfSight(p) && this.doHurtTarget(level, p)) blows++;
		cooldown = COOLDOWN;
		setMode(WALKING);
	}

	/** The key comes down overhand: blunt, on the head, chest or an arm. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.HEAD, BodyPart.TORSO, BodyPart.LEFT_ARM,
				BodyPart.RIGHT_ARM);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.isAlive() && source.getEntity() instanceof Player p && !p.isCreative()) {
			angryAt = p;
			angryUntil = this.tickCount + ANGER;
			if (mode() == TURNING || mode() == WAITING) {
				// knocked off the wheel: the turn is lost, it starts again later
				turned = 0;
				setMode(WALKING);
			}
		}
		return hurt;
	}

	// ---- leaving ----

	/** Nothing left to set right: back along its line toward the boiler, and gone once far from everyone and unseen. */
	private void leave(ServerLevel level, Level2Layout.Sector s) {
		Player near = null;
		double nd = Double.MAX_VALUE;
		boolean seen = false;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) continue;
			double d = p.distanceTo(this);
			if (d < nd) {
				nd = d;
				near = p;
			}
			if (Burnout.seen(p, this.blockPosition())) seen = true;
		}
		leftFor++;
		if (near == null || nd > 40 && !seen || leftFor > 2400 && nd > 20 && !seen) {
			this.discard();
			return;
		}
		// a line someone turned while it was leaving: back to work
		if (this.tickCount % 40 == 0 && next(level, s) >= 0) {
			setMode(WALKING);
			return;
		}
		if (--repathIn <= 0 || this.getNavigation().isDone()) {
			int l = Math.max(0, line);
			for (int i = 0; i < 3; i++) if (changed(level, s, i)) l = i;
			int[][] route = Level2Layout.route(s, l < 0 ? 0 : l);
			// the route node farthest from the nearest player, a few nodes at most from here
			int k = nearest(route), best = k;
			double bestD = -1;
			for (int j = Math.max(0, k - 3); j <= Math.min(route.length - 1, k + 3); j++) {
				double d = Math.hypot(route[j][0] - near.getX(), route[j][1] - near.getZ());
				if (d > bestD) {
					bestD = d;
					best = j;
				}
			}
			this.getNavigation().moveTo(route[best][0] + 0.5, Level2Spawner.floorY(level, route[best][0], route[best][1]), route[best][1] + 0.5, 0.85);
			repathIn = 40;
		}
	}

	// ---- natural spawning ----

	/** A try a minute per player in Level 2 at 1 in {@link #CHANCE}, while no Stoker is within 128 blocks of them. */
	public static final int PERIOD = 1200, CHANCE = 20;

	static void registerSpawns() {
		Level2Spawner.register(RULE);
	}

	public static final Level2Spawner.Rule RULE = new Level2Spawner.Rule() {
		@Override
		public EntityType<?> type() {
			return BackroomsEntities.STOKER;
		}

		@Override
		public int cap() {
			return 1;
		}

		@Override
		public int radius() {
			return 128;
		}

		@Override
		public int period() {
			return PERIOD;
		}

		@Override
		public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
			return random.nextInt(CHANCE) == 0 && spawnFor(level, player, random) != null;
		}
	};

	/**
	 * Places one on the route of a line in the player's sector that the player has turned (not as the sector started,
	 * not chained), at a node 20-64 blocks from them and out of everyone's sight, while no Stoker is within 128 blocks
	 * and the boiler isn't open yet (all three full). Null when there is nothing to put right or nowhere to stand.
	 */
	public static @Nullable Stoker spawnFor(ServerLevel level, ServerPlayer player, RandomSource random) {
		if (player.isCreative() || player.isSpectator() || level.dimension() != Level2.LEVEL) return null;
		Level2Layout layout = Level2Pressure.layout(level);
		if (layout == null) return null;
		if (!level.getEntities(BackroomsEntities.STOKER, player.getBoundingBox().inflate(128), e -> true).isEmpty()) return null;
		Level2Layout.Sector s = layout.sectorAt(player.getBlockX(), player.getBlockZ());
		if (Level2Pressure.get(level).full(s)) return null;
		List<Integer> lines = new ArrayList<>();
		for (int l = 0; l < 3; l++) if (changed(level, s, l) && !Level2Pressure.chained(level, s, l)) lines.add(l);
		if (lines.isEmpty()) return null;
		int l = lines.get(random.nextInt(lines.size()));
		List<BlockPos> spots = new ArrayList<>();
		for (int[] n : Level2Layout.route(s, l)) {
			BlockPos at = new BlockPos(n[0], Level2Spawner.floorY(level, n[0], n[1]), n[1]);
			double d = Math.hypot(n[0] + 0.5 - player.getX(), n[1] + 0.5 - player.getZ());
			if (d < 20 || d > 64 || !level.isLoaded(at)) continue;
			boolean seen = false;
			for (ServerPlayer p : level.players()) if (Burnout.seen(p, at)) seen = true;
			if (!seen) spots.add(at);
		}
		if (spots.isEmpty()) return null;
		BlockPos at = spots.get(random.nextInt(spots.size()));
		Stoker st = BackroomsEntities.STOKER.create(level, EntitySpawnReason.NATURAL);
		if (st == null) return null;
		st.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		if (!level.noCollision(st)) return null;
		st.assign(s, l);
		st.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(st);
		return st;
	}

	// ---- sounds ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return mode() == SWINGING ? null : BREATH;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 160;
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
	protected void playStepSound(BlockPos pos, BlockState blockState) {
		this.playSound(STEP, 0.6F, 0.9F + this.random.nextFloat() * 0.15F);
	}

	// ---- saving ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Placed", placed);
		output.putInt("SectorX", sx);
		output.putInt("SectorZ", sz);
		output.putInt("Line", line);
		output.putInt("GaveUp", gaveUp);
		output.putBoolean("Leaving", mode() == LEAVING);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		placed = input.getBooleanOr("Placed", false);
		sx = input.getIntOr("SectorX", 0);
		sz = input.getIntOr("SectorZ", 0);
		line = input.getIntOr("Line", -1);
		gaveUp = input.getIntOr("GaveUp", 0);
		if (input.getBooleanOr("Leaving", false)) setMode(LEAVING);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	// ---- client animation ----

	@Override
	public void handleEntityEvent(byte id) {
		if (id == TAP_EVENT) this.tapAnimationState.start(this.tickCount);
		else super.handleEntityEvent(id);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte m = mode();
			this.turnAnimationState.animateWhen(m == TURNING, this.tickCount);
			this.idleAnimationState.animateWhen(!this.walkAnimation.isMoving() && m != TURNING && m != SWINGING, this.tickCount);
			if (this.tapAnimationState.isStarted() && this.tapAnimationState.getTimeInMillis(this.tickCount) > 600) this.tapAnimationState.stop();
			if (this.swingAnimationState.isStarted() && this.swingAnimationState.getTimeInMillis(this.tickCount) > 1000) this.swingAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (MODE.equals(accessor) && mode() == SWINGING && this.level().isClientSide()) this.swingAnimationState.start(this.tickCount);
		super.onSyncedDataUpdated(accessor);
	}
}
