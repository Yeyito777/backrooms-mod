package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.world.Level1Layout;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.Difficulty;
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
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's legendary creature (design/creatures/night_watchman/): a tall hooded watchman walking a round of the
 * breaker boxes with a bull's-eye lantern held out in front of it. The lantern is real light ({@link Lights#carry}): a
 * glow round it and a beam where it looks, so in the dark districts you see it coming a long way off.
 *
 * <p>One idea: its light finding you is the danger. On its round it ignores everything; when the beam falls on a player
 * (in the beam's cone within {@link #BEAM_RANGE}, with a clear line, or anyone right beside it) it stops, lifts the
 * lantern at them and blows its whistle ({@link #FOUND} ticks): the dark's things come to the whistle (Burnouts nearby
 * head for the spot, and one or two more come out of the dark), and so does it, at a walk, keeping the beam on you.
 * Out of its beam for {@link #LOSE} ticks (behind a rack, a pillar, a wall) it has lost you: it goes to where it last
 * saw you, sweeps the lantern round for a while, and goes back to its round. In reach it raises the truncheon
 * ({@link #WINDUP} ticks, the time to step back) and brings it down.
 */
public class NightWatchman extends Monster {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(NightWatchman.class, EntityDataSerializers.BYTE);
	/** On its round; at a station turning the key; lantern up and whistling; coming for you; looking for you; truncheon up. */
	public static final byte ROUND = 0, CLOCKING = 1, FOUND_YOU = 2, COMING = 3, SEARCHING = 4, WINDING = 5;

	/** The beam reaches this far, and finds players this far down it. */
	public static final double BEAM_RANGE = 22;
	/** Half-angle of the beam's cone, as a cosine (about 18 degrees). */
	static final double CONE = 0.95;
	/** Anyone this close it finds whichever way it faces (its glow is on them). */
	public static final double NEAR = 3.0;
	/** Light of the glow round the lantern and of the beam's pool. */
	public static final int GLOW_LEVEL = 12, BEAM_LEVEL = 13;
	/** Ticks it stands with the lantern up, whistling, when it finds someone. */
	public static final int FOUND = 32;
	/** Ticks a player it is after must stay out of its beam before it has lost them. */
	public static final int LOSE = 50;
	/** Ticks it sweeps the lantern round where it lost someone. */
	public static final int SEARCH = 240;
	/** Ticks it stands at a station. */
	static final int CLOCK = 48;
	/** Ticks the truncheon is up before it comes down. */
	public static final int WINDUP = 16;
	static final int STRIKE_COOLDOWN = 40;
	public static final double REACH = 2.5;
	/** Ticks between whistles: found again soon after, it just comes. */
	static final int WHISTLE_GAP = 1200;
	/** How far the whistle calls the dark's things from (blocks round the player found). */
	public static final double CALL = 48;
	/** Speed multipliers on MOVEMENT_SPEED: on its round, coming for someone or to where it lost them. */
	static final double ROUND_SPEED = 0.67, COME_SPEED = 1.0;
	static final byte STRIKE_EVENT = 4, CLOCK_EVENT = 5;

	public static final SoundEvent STEP = sound("step");
	public static final SoundEvent CREAK = sound("creak");
	public static final SoundEvent WHISTLE = sound("whistle");
	public static final SoundEvent CLOCK_SOUND = sound("clock");
	public static final SoundEvent WINDUP_SOUND = sound("windup");
	public static final SoundEvent STRIKE = sound("strike");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState sweepAnimationState = new AnimationState();
	public final AnimationState foundAnimationState = new AnimationState();
	public final AnimationState clockAnimationState = new AnimationState();
	public final AnimationState windupAnimationState = new AnimationState();
	public final AnimationState strikeAnimationState = new AnimationState();

	/** Its round: the breaker-box pillars of a 2 x 2 block of districts, as district keys, walked in order. */
	private final List<Long> stations = new ArrayList<>();
	private int station;
	private int timer, windup, cooldown, unseen, stepIn, creakIn, repathIn, stuck;
	private long lastWhistle = Long.MIN_VALUE / 2;
	private @Nullable UUID quarry;
	private @Nullable Vec3 lastSeen, lastPos;
	private final Object light = new Object();
	/** For the QA: players found, whistles, Burnouts called, stations clocked, wind-ups, strikes landed. */
	public int found, whistles, called, clocked, windups, strikes;

	public NightWatchman(EntityType<? extends NightWatchman> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 0.32 is about 3.3 blocks a second coming for you (a walking player, 4.3, pulls away); on its round, at 0.67
		// of that (a mob's pace goes with the square), it walks about 1.5-2.
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 90.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.MOVEMENT_SPEED, 0.32)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.FOLLOW_RANGE, 64.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.night_watchman." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, ROUND);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		if (state() != s) this.entityData.set(STATE, s);
	}

	/** The player it is after, if any (QA). */
	public @Nullable UUID quarry() {
		return quarry;
	}

	public List<Long> stations() {
		return List.copyOf(stations);
	}

	public int station() {
		return station;
	}

	/** Sets its round: the 2 x 2 districts with (dx, dz) at one corner, starting at the nearest station. */
	public void setRound(int dx, int dz) {
		stations.clear();
		stations.add(Level1Layout.key(dx, dz));
		stations.add(Level1Layout.key(dx + 1, dz));
		stations.add(Level1Layout.key(dx + 1, dz + 1));
		stations.add(Level1Layout.key(dx, dz + 1));
		station = 0;
		double best = Double.MAX_VALUE;
		for (int i = 0; i < stations.size(); i++) {
			BlockPos p = pillar(stations.get(i));
			double d = p.distToCenterSqr(this.position());
			if (d < best) {
				best = d;
				station = i;
			}
		}
	}

	// ---- the lantern ----

	/** Where the lantern hangs: out in front of it at chest height. */
	public Vec3 lanternPos() {
		float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
		return this.position().add(-Mth.sin(yaw) * 0.7, 1.35, Mth.cos(yaw) * 0.7);
	}

	/** Which way the beam points: where its head looks. */
	public Vec3 beamDir() {
		return Vec3.directionFromRotation(Math.max(this.getXRot(), 8.0F), this.getYHeadRot());
	}

	/** Keeps the lantern's light where the lantern is: a glow round it, a pool where the beam lands. */
	private void shine(ServerLevel level) {
		Vec3 at = lanternPos();
		BlockPos glow = BlockPos.containing(at);
		if (!Lights.canLight(level, glow)) glow = BlockPos.containing(this.getEyePosition());
		if (!Lights.canLight(level, glow)) glow = null;
		Lights.carry(light, level, glow, GLOW_LEVEL, beamCell(level, at, beamDir()), BEAM_LEVEL);
	}

	/** The air cell where a beam from {@code from} along {@code dir} lands, within {@link #BEAM_RANGE}. */
	private @Nullable BlockPos beamCell(ServerLevel level, Vec3 from, Vec3 dir) {
		Vec3 end = from.add(dir.scale(BEAM_RANGE));
		HitResult hit = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 p = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation().subtract(dir.scale(0.3));
		for (int i = 0; i < 6; i++) {
			BlockPos cell = BlockPos.containing(p);
			if (Lights.canLight(level, cell)) return cell.distToCenterSqr(from) < 9 ? null : cell;
			p = p.subtract(dir.scale(0.5));
			if (p.distanceToSqr(from) < 4) break;
		}
		return null;
	}

	/** Whether its light is on this player now: down the beam's cone, or right beside it; a clear line either way. */
	public boolean lights(Player p) {
		Vec3 from = lanternPos();
		Vec3 to = p.getEyePosition().add(0, -0.4, 0);
		Vec3 d = to.subtract(from);
		double dist = d.length();
		boolean near = this.distanceTo(p) <= NEAR;
		if (!near && (dist > BEAM_RANGE || d.normalize().dot(beamDir()) < CONE)) return false;
		return clear(from, p.getEyePosition()) || clear(from, p.position().add(0, 0.6, 0));
	}

	private boolean clear(Vec3 from, Vec3 to) {
		return this.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	/** Whether it can still see this player (any light): a clear line from its eyes, within the beam's reach. */
	private boolean sees(Player p) {
		return this.distanceTo(p) <= BEAM_RANGE + 4 && (clear(this.getEyePosition(), p.getEyePosition()) || clear(this.getEyePosition(), p.position().add(0, 0.6, 0)));
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		shine(level);
		noise();
		if (cooldown > 0) cooldown--;
		Player q = quarry == null ? null : level.getPlayerByUUID(quarry);
		if (q != null && (!q.isAlive() || q.isSpectator() || q.isCreative() || q.level() != level || !this.canAttack(q))) q = null;
		if (q == null && quarry != null && state() != SEARCHING) lose();
		this.setTarget(q);

		switch (state()) {
			case FOUND_YOU -> {
				this.getNavigation().stop();
				if (q != null) look(q);
				if (timer == FOUND - 8 && q != null && level.getGameTime() - lastWhistle >= WHISTLE_GAP) whistle(level, q);
				if (--timer <= 0) setState(COMING);
			}
			case WINDING -> {
				this.getNavigation().stop();
				if (q != null) look(q);
				if (--windup <= 0) {
					cooldown = STRIKE_COOLDOWN;
					setState(COMING);
					level.broadcastEntityEvent(this, STRIKE_EVENT);
					this.playSound(STRIKE, 1.2F, 0.9F + this.random.nextFloat() * 0.15F);
					if (q != null && this.distanceTo(q) <= REACH + 0.4 && this.hasLineOfSight(q) && this.doHurtTarget(level, q)) strikes++;
				}
			}
			case COMING -> come(level, q);
			case SEARCHING -> search(level);
			case CLOCKING -> {
				this.getNavigation().stop();
				if (timer == CLOCK - 16) this.playSound(CLOCK_SOUND, 1.5F, 0.95F + this.random.nextFloat() * 0.1F);
				if (--timer <= 0) {
					clocked++;
					station = (station + 1) % Math.max(1, stations.size());
					setState(ROUND);
				}
				spot(level);
			}
			default -> round(level);
		}
	}

	/** Anyone its light falls on: it stops, the lantern comes up, and (if it hasn't lately) the whistle. */
	private boolean spot(ServerLevel level) {
		if (this.tickCount % 2 != 0) return false;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || !this.canAttack(p)) continue;
			if (p.distanceToSqr(this) > (BEAM_RANGE + 2) * (BEAM_RANGE + 2) || !lights(p)) continue;
			find(p);
			return true;
		}
		return false;
	}

	private void find(Player p) {
		quarry = p.getUUID();
		lastSeen = p.position();
		unseen = 0;
		found++;
		timer = FOUND;
		setState(FOUND_YOU);
		this.getNavigation().stop();
		look(p);
	}

	/** The whistle: heard far off, and the dark's things come to it. */
	private void whistle(ServerLevel level, Player p) {
		lastWhistle = level.getGameTime();
		whistles++;
		this.playSound(WHISTLE, 6.0F, 0.97F + this.random.nextFloat() * 0.06F);
		called += call(level, p);
	}

	/**
	 * Calls the dark's things to {@code p}: Burnouts within {@link #CALL} blocks head for where the player stands, and
	 * while fewer than three are about, one or two more come out of the dark round them. Returns how many came.
	 */
	public static int call(ServerLevel level, Player p) {
		int n = 0;
		var near = level.getEntities(EntityTypeTest.forClass(Burnout.class), p.getBoundingBox().inflate(CALL), Entity::isAlive);
		for (Burnout b : near) {
			b.getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), 1.0);
			n++;
		}
		boolean spawns = level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().get(GameRules.SPAWN_MOBS)
				&& level.getGameRules().get(GameRules.SPAWN_MONSTERS);
		if (spawns && p instanceof ServerPlayer sp) {
			for (int i = near.size(); i < Math.min(3, near.size() + 2); i++) {
				Burnout b = Burnout.spawnNear(level, sp, level.getRandom());
				if (b == null) break;
				b.getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), 1.0);
				n++;
			}
		}
		return n;
	}

	/** After someone: the beam held on them, walking at them; in reach, the truncheon. Out of its sight too long: lost. */
	private void come(ServerLevel level, @Nullable Player q) {
		if (q == null) {
			lose();
			return;
		}
		look(q);
		if (sees(q) && lights(q)) {
			unseen = 0;
			lastSeen = q.position();
		} else if (++unseen > LOSE || this.distanceTo(q) > BEAM_RANGE + 16) {
			lose();
			return;
		}
		if (cooldown == 0 && this.distanceTo(q) <= REACH && this.hasLineOfSight(q)) {
			windup = WINDUP;
			windups++;
			setState(WINDING);
			this.getNavigation().stop();
			this.playSound(WINDUP_SOUND, 1.1F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		if (--repathIn <= 0) {
			Vec3 to = unseen == 0 ? q.position() : lastSeen;
			if (to != null) this.getNavigation().moveTo(to.x, to.y, to.z, COME_SPEED);
			repathIn = 8;
		}
	}

	/** Lost them: to where it last saw them, then a slow sweep of the lantern round, then back to its round. */
	private void lose() {
		this.setTarget(null);
		timer = SEARCH;
		setState(SEARCHING);
		if (lastSeen != null) this.getNavigation().moveTo(lastSeen.x, lastSeen.y, lastSeen.z, COME_SPEED);
	}

	private void search(ServerLevel level) {
		if (spot(level)) return;
		if (!this.getNavigation().isDone() && lastSeen != null && this.position().distanceToSqr(lastSeen) > 2.5 * 2.5) return;
		this.getNavigation().stop();
		// the sweep: the lantern swings slowly left and right
		float base = this.yBodyRot;
		float swing = Mth.sin(timer * 0.05F) * 60.0F;
		this.setYHeadRot(base + swing);
		this.getLookControl().setLookAt(this.getX() - Mth.sin((base + swing) * Mth.DEG_TO_RAD) * 8, this.getEyeY() - 1.2,
				this.getZ() + Mth.cos((base + swing) * Mth.DEG_TO_RAD) * 8);
		if (--timer <= 0) {
			quarry = null;
			lastSeen = null;
			setState(ROUND);
		}
	}

	/** On its round: walk to the next station, its beam swinging a little across the way ahead. */
	private void round(ServerLevel level) {
		if (spot(level)) return;
		if (stations.isEmpty()) setRound(Level1Layout.district(this.getBlockX()), Level1Layout.district(this.getBlockZ()));
		BlockPos goal = stand(level, stations.get(station));
		if (goal == null || goal.distToCenterSqr(this.position().add(0, 0.5, 0)) < 2.5 * 2.5) {
			// at the box: it stops, holds the lantern up to it, turns its key
			timer = CLOCK;
			setState(CLOCKING);
			level.broadcastEntityEvent(this, CLOCK_EVENT);
			BlockPos pil = pillar(stations.get(station));
			this.getLookControl().setLookAt(pil.getX() + 1, pil.getY() + 1.5, pil.getZ() + 1);
			return;
		}
		// the beam: ahead, swinging slowly a little either side, tipped down at the floor
		float swing = Mth.sin(this.tickCount * 0.035F) * 25.0F;
		float yaw = this.yBodyRot + swing;
		this.getLookControl().setLookAt(this.getX() - Mth.sin(yaw * Mth.DEG_TO_RAD) * 10, this.getEyeY() - 2.0,
				this.getZ() + Mth.cos(yaw * Mth.DEG_TO_RAD) * 10, 6.0F, 20.0F);
		if (--repathIn <= 0 || this.getNavigation().isDone()) {
			repathIn = 40;
			if (!this.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, ROUND_SPEED)) {
				// too far or no way through in one go: a leg of the way, toward it
				Vec3 dir = Vec3.atCenterOf(goal).subtract(this.position()).multiply(1, 0, 1);
				if (dir.lengthSqr() > 0.01) dir = dir.normalize();
				boolean moved = false;
				for (int r = 16; r >= 6 && !moved; r -= 5) {
					for (int k = 0; k < 4 && !moved; k++) {
						double a = (this.random.nextDouble() - 0.5) * 1.2;
						Vec3 d = dir.yRot((float) a);
						int x = Mth.floor(this.getX() + d.x * r), z = Mth.floor(this.getZ() + d.z * r);
						BlockPos c = floor(level, x, z);
						if (c != null) moved = this.getNavigation().moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, ROUND_SPEED);
					}
				}
				if (!moved && ++stuck > 3) {
					stuck = 0;
					station = (station + 1) % stations.size();   // no way there: on to the next
				}
			} else {
				stuck = 0;
			}
		}
	}

	private void look(Player p) {
		this.getLookControl().setLookAt(p.getX(), p.getEyeY() - 0.5, p.getZ(), 30.0F, 30.0F);
	}

	/** The breaker pillar of a station: its 2 x 2 column's corner, at the district's floor. */
	private BlockPos pillar(long key) {
		int[] m = Level1Layout.middlePillar(Level1Layout.keyX(key), Level1Layout.keyZ(key));
		return new BlockPos(m[0], Level1Spawner.floorY((ServerLevel) this.level(), m[0], m[1]), m[1]);
	}

	/** A floor cell to stand at by a station's pillar, on the side nearest it; null if none is loaded. */
	private @Nullable BlockPos stand(ServerLevel level, long key) {
		BlockPos p = pillar(key);
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		int[][] sides = {{-2, 0}, {-2, 1}, {3, 0}, {3, 1}, {0, -2}, {1, -2}, {0, 3}, {1, 3}};
		for (int[] s : sides) {
			BlockPos c = floor(level, p.getX() + s[0], p.getZ() + s[1]);
			if (c == null) continue;
			double d = c.distToCenterSqr(this.position());
			if (d < bestD) {
				best = c;
				bestD = d;
			}
		}
		return best;
	}

	/** The standing cell of column (x, z) if it is loaded and open: one over the floor, three clear blocks. */
	static @Nullable BlockPos floor(ServerLevel level, int x, int z) {
		BlockPos c = new BlockPos(x, Level1Spawner.floorY(level, x, z), z);
		if (!level.hasChunkAt(c) || !Burnout.standable(level, c)) return null;
		return c;
	}

	/** Its boots on the concrete, slow and heavy, and the lantern creaking on its bail. */
	private void noise() {
		if (stepIn > 0) stepIn--;
		if (creakIn > 0) creakIn--;
		Vec3 v = this.position();
		boolean moving = lastPos != null && v.distanceToSqr(lastPos) > 0.03 * 0.03;
		lastPos = v;
		if (!moving) return;
		if (stepIn == 0) {
			this.playSound(STEP, 1.4F, 0.85F + this.random.nextFloat() * 0.2F);
			stepIn = state() == COMING ? 10 : 22;
		}
		if (creakIn == 0) {
			this.playSound(CREAK, 2.5F, 0.9F + this.random.nextFloat() * 0.2F);
			creakIn = 50 + this.random.nextInt(50);
		}
	}

	/** The truncheon comes down on the head, the shoulders or an arm. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.HEAD, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof ServerPlayer p && !p.isCreative() && this.isAlive()) {
			if (state() == ROUND || state() == CLOCKING || state() == SEARCHING) find(p);
			else quarry = p.getUUID();
		}
		return hurt;
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		// Chunk unload goes straight through setRemoved, bypassing remove.
		if (level() instanceof ServerLevel) Lights.putOut(light);
		super.onRemoval(reason);
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		// rare: it doesn't vanish when you turn back toward the light you just saw; only well out of sight of it
		return distSqr > 128 * 128;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == STRIKE_EVENT) {
			this.windupAnimationState.stop();
			this.strikeAnimationState.start(this.tickCount);
		} else if (id == CLOCK_EVENT) {
			this.clockAnimationState.start(this.tickCount);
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
		output.putInt("station", station);
		ValueOutput.TypedOutputList<Long> list = output.list("stations", com.mojang.serialization.Codec.LONG);
		for (long k : stations) list.add(k);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		stations.clear();
		input.list("stations", com.mojang.serialization.Codec.LONG).ifPresent(l -> l.forEach(stations::add));
		station = stations.isEmpty() ? 0 : Math.floorMod(input.getIntOr("station", 0), stations.size());
	}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte s = state();
			this.idleAnimationState.animateWhen(!this.walkAnimation.isMoving() && (s == ROUND || s == COMING) && !this.strikeAnimationState.isStarted(),
					this.tickCount);
			this.sweepAnimationState.animateWhen(s == SEARCHING && !this.walkAnimation.isMoving(), this.tickCount);
			if (this.strikeAnimationState.isStarted() && this.strikeAnimationState.getTimeInMillis(this.tickCount) > 600) this.strikeAnimationState.stop();
			if (this.clockAnimationState.isStarted() && (s != CLOCKING || this.clockAnimationState.getTimeInMillis(this.tickCount) > 2400)) this.clockAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor)) {
			byte s = state();
			if (s == FOUND_YOU) this.foundAnimationState.start(this.tickCount);
			else this.foundAnimationState.stop();
			if (s == WINDING) this.windupAnimationState.start(this.tickCount);
			else this.windupAnimationState.stop();
		}
		super.onSyncedDataUpdated(accessor);
	}

	/** Its pose for the Codex: standing with the lantern out. */
	public void showInCodex() {
		this.idleAnimationState.start(0);
	}

	// ---- natural spawning ----

	/** Only this far from where the player came down into Level 1 (horizontally). */
	public static final double FROM_ARRIVAL = 200;
	/** A try per player a minute; the chance a try places one. */
	public static final int PERIOD = 1200;
	public static final float CHANCE = 1.0F / 200;

	/** Whether the rule may place one for this player: far enough out, and none in the level already. */
	public static boolean mayPlace(ServerLevel level, ServerPlayer player) {
		if (Level1Spawner.fromArrival(player) < FROM_ARRIVAL) return false;
		return level.getEntities(EntityTypeTest.forClass(NightWatchman.class), Entity::isAlive).isEmpty();
	}

	static void registerSpawns() {
		Level1Spawner.register(new Level1Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.NIGHT_WATCHMAN;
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
	 * Places one on open floor 36-56 blocks from the player, out of their sight, on a round of the 2 x 2 districts
	 * round the player's own (so its round passes near them and they see its light); null if no spot was found.
	 */
	public static @Nullable NightWatchman spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		for (int i = 0; i < 64; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 36 + random.nextDouble() * 20;
			int x = Mth.floor(player.getX() + Math.cos(a) * r), z = Mth.floor(player.getZ() + Math.sin(a) * r);
			BlockPos c = floor(level, x, z);
			if (c == null || Burnout.seen(player, c)) continue;
			NightWatchman w = BackroomsEntities.NIGHT_WATCHMAN.create(level, EntitySpawnReason.NATURAL);
			if (w == null) return null;
			w.setPos(x + 0.5, c.getY(), z + 0.5);
			float yaw = random.nextFloat() * 360;
			w.setYRot(yaw);
			w.setYBodyRot(yaw);
			w.setYHeadRot(yaw);
			if (!level.noCollision(w)) continue;
			// the 2 x 2 block of districts holding both the player and the spot, as near as it goes
			int pdx = Level1Layout.district(player.getBlockX()), pdz = Level1Layout.district(player.getBlockZ());
			int wdx = Level1Layout.district(x), wdz = Level1Layout.district(z);
			int dx = Math.min(pdx, wdx), dz = Math.min(pdz, wdz);
			if (pdx == wdx && Level1Layout.local(player.getBlockX()) < Level1Layout.DISTRICT / 2) dx--;
			if (pdz == wdz && Level1Layout.local(player.getBlockZ()) < Level1Layout.DISTRICT / 2) dz--;
			w.setRound(dx, dz);
			w.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
			level.addFreshEntity(w);
			return w;
		}
		return null;
	}
}
