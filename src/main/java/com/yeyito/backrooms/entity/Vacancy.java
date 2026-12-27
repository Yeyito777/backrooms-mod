package com.yeyito.backrooms.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Vacancy: a Level 0 room that is alive (design/creatures/vacancy/). This entity is its heart, set in one of the
 * room's walls; the room is the rest of it.
 *
 * <p>LURE: it takes a plain room ({@link VacancyRoom}) and dresses it a little too well: every light lit and steady,
 * tiles whole, carpet dry, wallpaper clean. The heart is hidden. When a player walks in (two blocks past any
 * doorway), SEALED: the doorways grow shut, bottom up, and the heart shows: a blister in the wallpaper, split down
 * the middle, beating. The walls breathe (the client draws a skin over them that swells in and out, every
 * {@link #BREATH} ticks), and on each out-breath one wall slides in a block, round the room in turn, while the lights
 * go out one by one. Each blow to the heart makes the room flinch: a wall on its way stops and the next breath waits.
 * Kill the heart and the room dies: it sags, the walls draw back ring by ring and the doorways open (and it leaves its
 * heart). Let it close to two blocks by two and SQUEEZE: three crushing squeezes in the dark, it swallows everything
 * you carry (not what you wear), and spits you out as the room relaxes. It comes for each player once per world,
 * only far out in Level 0 ({@link #FAR}).
 */
public class Vacancy extends Mob {
	public enum Phase { LURE, SEALED, SQUEEZE, DEAD }

	private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> X0 = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> Z0 = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> X1 = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> Z1 = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FLOOR = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> HEART_SIDE = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.BYTE);
	/** The wall sliding in (a side, see {@link #INWARD}), or -1. */
	private static final EntityDataAccessor<Byte> MOVING = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.BYTE);
	/** Game time of the next slide (the breath is drawn from it), and of the current slide's start. */
	private static final EntityDataAccessor<Integer> NEXT_AT = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MOVE_AT = SynchedEntityData.defineId(Vacancy.class, EntityDataSerializers.INT);

	/** Only this far (blocks) from Level 0's spawn. */
	public static final double FAR = 400.0;
	/** Chance per try (one try a minute per player, from {@link Level0Spawner}): see Codex.CREATURE_RARITY for the rate. */
	public static final float CHANCE = 1.0F / 200.0F;
	public static final int PERIOD = 1200;
	/** Ticks of one breath; a wall slides in at the end of each. */
	public static final int BREATH = 80;
	/** Ticks a wall takes to slide one block in. */
	public static final int SLIDE = 30;
	/** Ticks from the seal to the first slide. */
	public static final int GRACE = 120;
	/** Ticks of a racing heart before the first squeeze, and between squeezes. */
	public static final int SQUEEZE_WARN = 60, SQUEEZE_GAP = 25;
	public static final int SQUEEZES = 3;
	/** Damage per squeeze on normal (mob damage: scaled for easy and hard). */
	public static final float SQUEEZE_DAMAGE = 6.0F;
	/** A blow to the heart puts off the next slide until at least this many ticks later. */
	public static final int FLINCH = 60;
	/** Two blocks past any doorway counts as inside. */
	static final double DEPTH = 2.0;
	/** A lure with nobody within this many blocks for {@link #LURE_IDLE} ticks undresses and goes. */
	static final double LURE_RANGE = 96.0;
	static final int LURE_IDLE = 2400;

	static final byte BEAT_EVENT = 100, FLINCH_EVENT = 101;
	/** Sides: 0 north (z0), 1 south (z1), 2 west (x0), 3 east (x1); the way each moves in. */
	public static final int[][] INWARD = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
	private static final int[] ORDER = {0, 3, 1, 2};

	public static final SoundEvent SEAL = sound("seal");
	public static final SoundEvent BEAT = sound("beat");
	public static final SoundEvent INHALE = sound("inhale");
	public static final SoundEvent EXHALE = sound("exhale");
	public static final SoundEvent CLOSE = sound("close");
	public static final SoundEvent SQUEEZE = sound("squeeze");
	public static final SoundEvent SWALLOW = sound("swallow");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState beatAnimationState = new AnimationState();
	public final AnimationState flinchAnimationState = new AnimationState();
	public final AnimationState dieAnimationState = new AnimationState();

	/** A block as it was before the room changed it; batch 0 the dressing, 1 the seal, 2+ each wall step. */
	record Change(BlockPos pos, BlockState state, int batch) {
		static final Codec<Change> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Change::pos),
				BlockState.CODEC.fieldOf("state").forGetter(Change::state),
				Codec.INT.fieldOf("batch").forGetter(Change::batch)).apply(i, Change::new));
	}

	private final Map<BlockPos, Change> originals = new LinkedHashMap<>();
	private final List<BlockPos> lights = new ArrayList<>();
	private final List<BlockPos> openings = new ArrayList<>();
	private final Set<UUID> victims = new HashSet<>();
	private int batch;
	private long nextAt;
	private int steps, totalSteps, sealGrow = -1, squeezes, beatIn, emptyFor, idleFor, cursor;
	private boolean claimed, handedOff;
	/** A client-side copy drawn in the Codex: the heart alone, no room. */
	private boolean codex;
	/** Where the heart sits (on its wall's face). */
	private @Nullable Vec3 anchor;
	/** Counters the QA reads. */
	public int seals, stepsDone, flinches, squeezed, swallowed;

	public Vacancy(EntityType<? extends Vacancy> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 1.0);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.vacancy." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(PHASE, (byte) Phase.LURE.ordinal());
		b.define(X0, 0);
		b.define(Z0, 0);
		b.define(X1, 0);
		b.define(Z1, 0);
		b.define(FLOOR, 0);
		b.define(HEART_SIDE, (byte) 0);
		b.define(MOVING, (byte) -1);
		b.define(NEXT_AT, 0);
		b.define(MOVE_AT, 0);
	}

	// ---- reads (both sides) ----

	public Phase phase() {
		return Phase.values()[this.entityData.get(PHASE)];
	}

	private void setPhase(Phase p) {
		this.entityData.set(PHASE, (byte) p.ordinal());
	}

	/** Still dressed up and waiting: hidden, can't be hurt, doesn't count as seen. */
	public boolean lurking() {
		return phase() == Phase.LURE;
	}

	/** The room's current interior {x0, z0, x1, z1} (inclusive) and its floor block's y. */
	public int[] bounds() {
		return new int[] {entityData.get(X0), entityData.get(Z0), entityData.get(X1), entityData.get(Z1)};
	}

	public int floorY() {
		return entityData.get(FLOOR);
	}

	public int heartSide() {
		return entityData.get(HEART_SIDE);
	}

	public int moving() {
		return entityData.get(MOVING);
	}

	public int moveAt() {
		return entityData.get(MOVE_AT);
	}

	public int nextAt() {
		return entityData.get(NEXT_AT);
	}

	/** How far through the breath the room is at game time {@code t}: 0 just after a slide, 1 at the next. */
	public float breath(float t) {
		float x = 1.0F - (nextAt() - t) / BREATH;
		return Mth.clamp(x, 0.0F, 1.0F);
	}

	public int steps() {
		return steps;
	}

	public int totalSteps() {
		return totalSteps;
	}

	public List<BlockPos> lights() {
		return List.copyOf(lights);
	}

	public int changed() {
		return originals.size();
	}

	public @Nullable Vec3 anchor() {
		return anchor;
	}

	// ---- it is a room: it doesn't move, isn't pushed, isn't hurt by the wall it lives in ----

	@Override
	public boolean isInvisible() {
		return (lurking() && !codex) || super.isInvisible();
	}

	/** For the Codex portrait: shown, without its room. */
	public void showInCodex() {
		codex = true;
	}

	public boolean inCodex() {
		return codex;
	}

	@Override
	public boolean isPickable() {
		Phase p = phase();
		return (p == Phase.SEALED || p == Phase.SQUEEZE) && super.isPickable();
	}

	@Override
	public boolean canBeHitByProjectile() {
		return isPickable();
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
	public void knockback(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect) {}

	@Override
	public boolean isInWall() {
		return false;
	}

	/** Lit by the room in front of its wall, not the inside of the wall its centre sits on. */
	@Override
	public Vec3 getLightProbePosition(float partialTicks) {
		int[] in = INWARD[heartSide()];
		return this.getPosition(partialTicks).add(in[0] * 0.6, 1.0, in[1] * 0.6);
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public void checkDespawn() {}

	@Override
	protected void tickDeath() {
		// Long enough for the die animation (1.6 s) before it goes and the room draws back.
		this.deathTime++;
		if (this.deathTime >= 34 && !this.level().isClientSide() && !this.isRemoved()) this.remove(RemovalReason.KILLED);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == BEAT_EVENT) beatAnimationState.start(this.tickCount);
		else if (id == FLINCH_EVENT) flinchAnimationState.start(this.tickCount);
		else super.handleEntityEvent(id);
	}

	// ---- placing ----

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
		SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
		// From an egg or /summon: take the room it was put in, if that room qualifies (else it goes on its first tick).
		if (reason != EntitySpawnReason.NATURAL && level.getLevel() instanceof ServerLevel sl && sl.dimension().equals(Level0.LEVEL)) {
			VacancyRoom room = VacancyRoom.at(sl, layout(sl), this.getBlockX(), this.getBlockZ());
			if (room != null) claim(sl, room, sl.getRandom());
		}
		return data;
	}

	/** Takes {@code room}: the heart goes in one of its walls, and the room is dressed. */
	public void claim(ServerLevel level, VacancyRoom room, RandomSource random) {
		entityData.set(X0, room.x0());
		entityData.set(Z0, room.z0());
		entityData.set(X1, room.x1());
		entityData.set(Z1, room.z1());
		entityData.set(FLOOR, room.floor());
		lights.clear();
		lights.addAll(room.lights());
		openings.clear();
		openings.addAll(room.openings());
		// The heart: the middle of the longest wall with no doorway (or the one with fewest).
		int best = -1, bestScore = Integer.MIN_VALUE;
		for (int s = 0; s < 4; s++) {
			int len = s < 2 ? room.width() : room.depth();
			int doors = 0;
			for (BlockPos o : openings) if (onSide(o, s, room.x0(), room.z0(), room.x1(), room.z1())) doors++;
			int score = -doors * 100 + len * 4 + random.nextInt(4);
			if (score > bestScore) {
				bestScore = score;
				best = s;
			}
		}
		entityData.set(HEART_SIDE, (byte) best);
		int along = best < 2 ? (room.x0() + room.x1()) / 2 : (room.z0() + room.z1()) / 2;
		anchor = heartAt(best, along, room.x0(), room.z0(), room.x1(), room.z1(), room.floor());
		this.snapTo(anchor.x, anchor.y, anchor.z, yawFor(best), 0.0F);
		dress(level, room);
		setPhase(Phase.LURE);
		claimed = true;
	}

	private static boolean onSide(BlockPos o, int s, int x0, int z0, int x1, int z1) {
		return switch (s) {
			case 0 -> o.getZ() == z0 - 1 && o.getX() >= x0 && o.getX() <= x1;
			case 1 -> o.getZ() == z1 + 1 && o.getX() >= x0 && o.getX() <= x1;
			case 2 -> o.getX() == x0 - 1 && o.getZ() >= z0 && o.getZ() <= z1;
			default -> o.getX() == x1 + 1 && o.getZ() >= z0 && o.getZ() <= z1;
		};
	}

	/** The heart's position on side {@code s}'s face at column {@code along}: its centre on the face, feet half a block up. */
	private static Vec3 heartAt(int s, int along, int x0, int z0, int x1, int z1, int floor) {
		double y = floor + 1.5;
		return switch (s) {
			case 0 -> new Vec3(along + 0.5, y, z0);
			case 1 -> new Vec3(along + 0.5, y, z1 + 1);
			case 2 -> new Vec3(x0, y, along + 0.5);
			default -> new Vec3(x1 + 1, y, along + 0.5);
		};
	}

	/** Facing out of its wall into the room. */
	private static float yawFor(int s) {
		return switch (s) {
			case 0 -> 0.0F;
			case 1 -> 180.0F;
			case 2 -> -90.0F;
			default -> 90.0F;
		};
	}

	private void change(ServerLevel level, BlockPos pos, BlockState to, int batchNo) {
		BlockState from = level.getBlockState(pos);
		if (from == to) return;
		originals.putIfAbsent(pos.immutable(), new Change(pos.immutable(), from, batchNo));
		level.setBlock(pos, to, VacancyRoom.UPDATE);
	}

	/** Lights lit and steady, tiles whole, carpet dry, the wallpaper round it clean. */
	private void dress(ServerLevel level, VacancyRoom room) {
		int f = room.floor();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int i = room.x0(); i <= room.x1(); i++) {
			for (int j = room.z0(); j <= room.z1(); j++) {
				for (int y : new int[] {f, f + VacancyRoom.HEIGHT + 1}) {
					BlockState d = VacancyRoom.dressed(level.getBlockState(p.set(i, y, j)), f, y);
					if (d != null) change(level, p, d, 0);
				}
			}
		}
		for (int[] c : VacancyRoom.ring(room.x0(), room.z0(), room.x1(), room.z1())) {
			for (int y = f + 1; y <= f + VacancyRoom.HEIGHT; y++) {
				BlockState d = VacancyRoom.dressed(level.getBlockState(p.set(c[0], y, c[1])), f, y);
				if (d != null) change(level, p, d, 0);
			}
		}
	}

	// ---- ticking ----

	@Override
	public void tick() {
		this.noPhysics = true;
		this.setDeltaMovement(Vec3.ZERO);
		super.tick();
		if (anchor != null && !this.isDeadOrDying()) this.setPos(anchor.x, anchor.y, anchor.z);
		float yaw = yawFor(heartSide());
		this.setYRot(yaw);
		this.yBodyRot = yaw;
		this.yHeadRot = yaw;
		if (this.level().isClientSide()) {
			if (this.isDeadOrDying()) {
				beatAnimationState.stop();
				dieAnimationState.startIfStopped(this.tickCount);
			}
			return;
		}
		ServerLevel level = (ServerLevel) this.level();
		if (!claimed) {
			// Summoned somewhere that isn't a room it can take.
			this.discard();
			return;
		}
		if (this.isDeadOrDying()) return;
		switch (phase()) {
			case LURE -> lure(level);
			case SEALED -> sealed(level);
			case SQUEEZE -> squeeze(level);
			default -> {}
		}
	}

	/** Survival players in the room (inside its current walls, between floor and ceiling). */
	public List<ServerPlayer> inside(ServerLevel level) {
		int[] b = bounds();
		int f = floorY();
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
			if (p.getX() >= b[0] && p.getX() < b[2] + 1 && p.getZ() >= b[1] && p.getZ() < b[3] + 1 && p.getY() > f && p.getY() < f + VacancyRoom.HEIGHT + 1) out.add(p);
		}
		return out;
	}

	private void lure(ServerLevel level) {
		if (this.tickCount % 5 != 0) return;
		boolean near = false;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) continue;
			if (p.distanceToSqr(this) < LURE_RANGE * LURE_RANGE) near = true;
		}
		idleFor = near ? 0 : idleFor + 5;
		if (idleFor >= LURE_IDLE) {
			// Nobody came: it undresses and goes (another may come for them later).
			restore(level, 0, 0);
			this.discard();
			return;
		}
		for (ServerPlayer p : inside(level)) {
			boolean deep = true;
			for (BlockPos o : openings) {
				double dx = p.getX() - (o.getX() + 0.5), dz = p.getZ() - (o.getZ() + 0.5);
				if (dx * dx + dz * dz < DEPTH * DEPTH) deep = false;
			}
			if (deep) {
				seal(level);
				return;
			}
		}
	}

	/** Shuts the room behind whoever walked in. */
	public void seal(ServerLevel level) {
		if (phase() != Phase.LURE) return;
		setPhase(Phase.SEALED);
		seals++;
		batch = 1;
		sealGrow = 0;
		long now = level.getGameTime();
		setNextAt(now + GRACE);
		int[] b = bounds();
		totalSteps = Math.max(0, b[2] - b[0] + 1 - 2) + Math.max(0, b[3] - b[1] + 1 - 2);
		steps = 0;
		victims.clear();
		VacancyData data = VacancyData.get(level);
		for (ServerPlayer p : inside(level)) {
			victims.add(p.getUUID());
			data.meet(p.getUUID());
		}
		for (BlockPos o : openings) level.playSound(null, o.getX() + 0.5, floorY() + 2.0, o.getZ() + 0.5, SEAL, SoundSource.HOSTILE, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		beatIn = 10;
	}

	private void setNextAt(long t) {
		nextAt = t;
		entityData.set(NEXT_AT, (int) t);
	}

	/** Ticks between heartbeats: a resting beat at first, racing as the room closes. */
	private int beatInterval() {
		if (phase() == Phase.SQUEEZE) return 8;
		float k = totalSteps == 0 ? 1.0F : (float) steps / totalSteps;
		return Math.round(Mth.lerp(k, 22.0F, 10.0F));
	}

	private void heartbeat(ServerLevel level) {
		if (--beatIn > 0) return;
		beatIn = beatInterval();
		level.broadcastEntityEvent(this, BEAT_EVENT);
		level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), BEAT, SoundSource.HOSTILE, phase() == Phase.SQUEEZE ? 1.4F : 1.0F, 1.0F);
	}

	/** Nobody left inside for 5 s (died, left the level, logged out): the room lets go, nobody gets anything. */
	private boolean deserted(ServerLevel level) {
		emptyFor = inside(level).isEmpty() ? emptyFor + 1 : 0;
		if (emptyFor < 100) return false;
		restore(level, 0, 3);
		handedOff = true;
		this.discard();
		return true;
	}

	private void sealed(ServerLevel level) {
		if (deserted(level)) return;
		heartbeat(level);
		long now = level.getGameTime();
		int f = floorY();
		// The doorways grow shut, a layer every 4 ticks from the carpet up.
		if (sealGrow >= 0 && sealGrow < VacancyRoom.HEIGHT && this.tickCount % 4 == 0) {
			int y = f + 1 + sealGrow;
			for (BlockPos o : openings) {
				BlockPos at = new BlockPos(o.getX(), y, o.getZ());
				shove(level, new AABB(at), outward(o));
				change(level, at, VacancyRoom.wallAt(f, y), 1);
			}
			if (++sealGrow == VacancyRoom.HEIGHT) sealGrow = -1;
		}
		Vec3 mid = center();
		if (now == nextAt - BREATH && now > 0) level.playSound(null, mid.x, mid.y, mid.z, INHALE, SoundSource.HOSTILE, 1.0F, 1.0F);
		if (now == nextAt - BREATH / 2) level.playSound(null, mid.x, mid.y, mid.z, EXHALE, SoundSource.HOSTILE, 1.0F, 1.0F);
		int side = moving();
		if (side < 0 && now >= nextAt) {
			int next = nextSide();
			if (next < 0) {
				setPhase(Phase.SQUEEZE);
				setNextAt(now + SQUEEZE_WARN);
				squeezes = 0;
				for (BlockPos l : lights) darken(level, l);
				return;
			}
			entityData.set(MOVING, (byte) next);
			entityData.set(MOVE_AT, (int) now);
			level.playSound(null, mid.x, mid.y, mid.z, CLOSE, SoundSource.HOSTILE, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		} else if (side >= 0 && now >= moveAt() + SLIDE) {
			step(level, side);
			entityData.set(MOVING, (byte) -1);
			setNextAt(moveAt() + BREATH);
		}
	}

	private Vec3 center() {
		int[] b = bounds();
		return new Vec3((b[0] + b[2] + 1) / 2.0, floorY() + 2.5, (b[1] + b[3] + 1) / 2.0);
	}

	/** The next wall that can still come in (round the room: north, east, south, west), or -1 at two by two. */
	private int nextSide() {
		int[] b = bounds();
		for (int k = 0; k < 4; k++) {
			int s = ORDER[(cursor + k) % 4];
			int span = s < 2 ? b[3] - b[1] + 1 : b[2] - b[0] + 1;
			if (span > 2) {
				cursor = (cursor + k + 1) % 4;
				return s;
			}
		}
		return -1;
	}

	/** Side {@code s} comes in a block: its row becomes wall, whoever stands there is pushed in. */
	private void step(ServerLevel level, int s) {
		int[] b = bounds();
		int f = floorY();
		int[] in = INWARD[s];
		int fixed = switch (s) { case 0 -> b[1]; case 1 -> b[3]; case 2 -> b[0]; default -> b[2]; };
		int lo = s < 2 ? b[0] : b[1], hi = s < 2 ? b[2] : b[3];
		batch++;
		AABB row = s < 2 ? new AABB(lo, f + 1, fixed, hi + 1, f + 1 + VacancyRoom.HEIGHT, fixed + 1)
				: new AABB(fixed, f + 1, lo, fixed + 1, f + 1 + VacancyRoom.HEIGHT, hi + 1);
		shove(level, row, in);
		for (int a = lo; a <= hi; a++) {
			for (int y = f + 1; y <= f + VacancyRoom.HEIGHT; y++) {
				BlockPos at = s < 2 ? new BlockPos(a, y, fixed) : new BlockPos(fixed, y, a);
				change(level, at, VacancyRoom.wallAt(f, y), batch);
			}
		}
		switch (s) {
			case 0 -> entityData.set(Z0, b[1] + 1);
			case 1 -> entityData.set(Z1, b[3] - 1);
			case 2 -> entityData.set(X0, b[0] + 1);
			default -> entityData.set(X1, b[2] - 1);
		}
		steps++;
		stepsDone++;
		placeHeart();
		// The lights go out in step with the walls: the last one as the room reaches two by two.
		int lit = 0;
		for (BlockPos l : lights) if (litAt(level, l)) lit++;
		int want = totalSteps == 0 ? 0 : (int) Math.ceil(lights.size() * (double) (totalSteps - steps) / totalSteps);
		for (BlockPos l : lights) {
			if (lit <= want) break;
			if (litAt(level, l)) {
				darken(level, l);
				lit--;
			}
		}
	}

	private static boolean litAt(ServerLevel level, BlockPos l) {
		BlockState s = level.getBlockState(l);
		return s.is(BackroomsBlocks.FLUORESCENT_LIGHT) && s.getValue(FluorescentLightBlock.LIT);
	}

	private void darken(ServerLevel level, BlockPos l) {
		BlockState s = level.getBlockState(l);
		if (!s.is(BackroomsBlocks.FLUORESCENT_LIGHT) || !s.getValue(FluorescentLightBlock.LIT)) return;
		change(level, l, VacancyRoom.dark(s), 0);
		level.playSound(null, l, FluorescentLightBlock.FLICKER_SOUND, SoundSource.BLOCKS, 0.8F, 0.7F);
	}

	/** Keeps the heart on its wall's face, within the room as the other walls come in. */
	private void placeHeart() {
		int[] b = bounds();
		int s = heartSide();
		if (anchor == null) return;
		int along = s < 2 ? Mth.floor(anchor.x) : Mth.floor(anchor.z);
		along = s < 2 ? Mth.clamp(along, b[0], b[2]) : Mth.clamp(along, b[1], b[3]);
		anchor = heartAt(s, along, b[0], b[1], b[2], b[3], floorY());
		this.setPos(anchor.x, anchor.y, anchor.z);
	}

	/** Moves whatever stands in {@code box} one block along {@code dir} (out of a doorway as it shuts, in from a wall). */
	private void shove(ServerLevel level, AABB box, int[] dir) {
		for (Entity e : level.getEntitiesOfClass(Entity.class, box.deflate(0.01), e -> e != this && !e.isSpectator()
				&& (e instanceof LivingEntity || e instanceof ItemEntity))) {
			double x = e.getX() + dir[0], z = e.getZ() + dir[1];
			if (e instanceof ServerPlayer p) p.teleportTo(x, e.getY(), z);
			else e.setPos(x, e.getY(), z);
		}
	}

	/** Out of the room, through a doorway column. */
	private int[] outward(BlockPos o) {
		int[] b = bounds();
		if (o.getZ() < b[1]) return new int[] {0, -1};
		if (o.getZ() > b[3]) return new int[] {0, 1};
		if (o.getX() < b[0]) return new int[] {-1, 0};
		return new int[] {1, 0};
	}

	private void squeeze(ServerLevel level) {
		if (deserted(level)) return;
		heartbeat(level);
		long now = level.getGameTime();
		if (now < nextAt) return;
		squeezes++;
		squeezed++;
		Vec3 mid = center();
		level.playSound(null, mid.x, mid.y, mid.z, SQUEEZE, SoundSource.HOSTILE, 1.2F, 0.9F + squeezes * 0.05F);
		for (ServerPlayer p : inside(level)) {
			DamageSource src = this.damageSources().mobAttack(this);
			Damage.aimed(() -> p.hurtServer(level, src, SQUEEZE_DAMAGE), Damage.Kind.BLUNT, BodyPart.TORSO, BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM);
		}
		if (squeezes < SQUEEZES) {
			setNextAt(now + SQUEEZE_GAP);
			return;
		}
		// It keeps everything you carry, then lets you go.
		level.playSound(null, mid.x, mid.y, mid.z, SWALLOW, SoundSource.HOSTILE, 1.2F, 1.0F);
		for (ServerPlayer p : inside(level)) {
			Inventory inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				if (i >= Inventory.INVENTORY_SIZE && i != Inventory.SLOT_OFFHAND) continue;
				if (!inv.getItem(i).isEmpty()) {
					swallowed += inv.getItem(i).getCount();
					inv.setItem(i, ItemStack.EMPTY);
				}
			}
		}
		restore(level, 10, 3);
		handedOff = true;
		this.discard();
	}

	// ---- hurt, death, letting go ----

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		Phase p = phase();
		boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		if (!bypass && (p == Phase.LURE || p == Phase.DEAD || source.getEntity() == null)) return false;
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && this.isAlive()) {
			flinches++;
			level.broadcastEntityEvent(this, FLINCH_EVENT);
			// The room flinches: a wall on its way in stops, and the next breath waits.
			if (moving() >= 0) entityData.set(MOVING, (byte) -1);
			long now = level.getGameTime();
			if (nextAt < now + FLINCH) setNextAt(now + FLINCH);
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel level && !handedOff) {
			setPhase(Phase.DEAD);
			entityData.set(MOVING, (byte) -1);
			// It sags, then the walls draw back ring by ring (the last to come in goes first) and the doorways open.
			restore(level, 30, 3);
			handedOff = true;
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (this.level() instanceof ServerLevel level && reason.shouldDestroy() && !handedOff && claimed) {
			restore(level, 0, 0);
			handedOff = true;
		}
		super.remove(reason);
	}

	/** Hands every changed block back to VacancyData: the newest batch first, {@code per} ticks apart, after {@code delay}. */
	private void restore(ServerLevel level, int delay, int per) {
		long now = level.getGameTime();
		VacancyData data = VacancyData.get(level);
		int top = 0;
		for (Change c : originals.values()) top = Math.max(top, c.batch());
		for (Change c : originals.values()) data.schedule(c.pos(), c.state(), now + delay + (long) (top - c.batch()) * per, false);
		originals.clear();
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
	public SoundSource getSoundSource() {
		return SoundSource.HOSTILE;
	}

	// ---- save ----

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("claimed", claimed);
		out.putInt("phase", phase().ordinal());
		out.putIntArray("bounds", bounds());
		out.putInt("floor", floorY());
		out.putInt("heart_side", heartSide());
		out.store("originals", Change.CODEC.listOf(), new ArrayList<>(originals.values()));
		out.store("lights", BlockPos.CODEC.listOf(), new ArrayList<>(lights));
		out.store("openings", BlockPos.CODEC.listOf(), new ArrayList<>(openings));
		out.store("victims", UUIDUtil.CODEC.listOf(), new ArrayList<>(victims));
		out.putLong("next_in", nextAt - this.level().getGameTime());
		out.putInt("steps", steps);
		out.putInt("total_steps", totalSteps);
		out.putInt("batch", batch);
		out.putInt("squeezes", squeezes);
		out.putInt("cursor", cursor);
		out.putInt("seal_grow", sealGrow);
		if (anchor != null) out.store("anchor", Vec3.CODEC, anchor);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		claimed = in.getBooleanOr("claimed", false);
		setPhase(Phase.values()[Mth.clamp(in.getIntOr("phase", 0), 0, Phase.values().length - 1)]);
		int[] b = in.getIntArray("bounds").orElse(new int[4]);
		if (b.length == 4) {
			entityData.set(X0, b[0]);
			entityData.set(Z0, b[1]);
			entityData.set(X1, b[2]);
			entityData.set(Z1, b[3]);
		}
		entityData.set(FLOOR, in.getIntOr("floor", 0));
		entityData.set(HEART_SIDE, (byte) in.getIntOr("heart_side", 0));
		originals.clear();
		for (Change c : in.read("originals", Change.CODEC.listOf()).orElse(List.of())) originals.put(c.pos(), c);
		lights.clear();
		lights.addAll(in.read("lights", BlockPos.CODEC.listOf()).orElse(List.of()));
		openings.clear();
		openings.addAll(in.read("openings", BlockPos.CODEC.listOf()).orElse(List.of()));
		victims.clear();
		victims.addAll(in.read("victims", UUIDUtil.CODEC.listOf()).orElse(List.of()));
		setNextAt(this.level().getGameTime() + in.getLongOr("next_in", GRACE));
		steps = in.getIntOr("steps", 0);
		totalSteps = in.getIntOr("total_steps", 0);
		batch = in.getIntOr("batch", 0);
		squeezes = in.getIntOr("squeezes", 0);
		cursor = in.getIntOr("cursor", 0);
		sealGrow = in.getIntOr("seal_grow", -1);
		anchor = in.read("anchor", Vec3.CODEC).orElse(null);
	}

	// ---- natural spawning ----

	private static long spawnSeed = Long.MIN_VALUE;
	private static int[] spawnColumn;

	static Level0Layout layout(ServerLevel level) {
		return Dangler.props(level.getSeed()).layout();
	}

	/** Level 0's spawn column for this world (cached: finding it scans the layout). */
	static int[] spawnColumn(ServerLevel level) {
		if (spawnColumn == null || spawnSeed != level.getSeed()) {
			spawnColumn = Level0.spawnColumn(level.getSeed());
			spawnSeed = level.getSeed();
		}
		return spawnColumn;
	}

	/** Horizontal distance from Level 0's spawn. */
	public static double fromSpawn(ServerLevel level, double x, double z) {
		int[] s = spawnColumn(level);
		return Math.sqrt((x - s[0] - 0.5) * (x - s[0] - 0.5) + (z - s[1] - 0.5) * (z - s[1] - 0.5));
	}

	/**
	 * One try a minute per player ({@link #PERIOD}), {@link #CHANCE} of going on, then a search for a room that
	 * qualifies ahead of them: see Codex.CREATURE_RARITY for what that comes to.
	 */
	static void registerSpawns() {
		Level0Spawner.register(new Level0Spawner.Rule() {
			public EntityType<?> type() { return BackroomsEntities.VACANCY; }
			public int cap() { return 1; }
			public int period() { return PERIOD; }
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				if (random.nextFloat() >= CHANCE) return false;
				return place(level, player, random) != null;
			}
		});
	}

	/** Why {@link #place} turned a player down, or null when it can try (QA). */
	public static @Nullable String refused(ServerLevel level, ServerPlayer player) {
		if (player.isSpectator() || player.isCreative()) return "not in survival";
		if (fromSpawn(level, player.getX(), player.getZ()) < FAR) return "too near the spawn";
		if (VacancyData.get(level).met(player.getUUID())) return "already met";
		if (!level.getEntities(BackroomsEntities.VACANCY, player.getBoundingBox().inflate(160), e -> true).isEmpty()) return "one is already out";
		return null;
	}

	/**
	 * Looks for a room it can take 16-40 blocks ahead of the player (within 70° of where they face), out of their sight
	 * so the dressing never happens in view, and takes the first. Null when the player is turned down or no room nearby
	 * qualifies.
	 */
	public static @Nullable Vacancy place(ServerLevel level, ServerPlayer player, RandomSource random) {
		if (refused(level, player) != null) return null;
		Level0Layout l = layout(level);
		Vec3 eye = player.getEyePosition();
		float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		for (int i = 0; i < 40; i++) {
			float a = yaw + (random.nextFloat() * 2.0F - 1.0F) * 70.0F * Mth.DEG_TO_RAD;
			double d = 16.0 + random.nextDouble() * 24.0;
			int x = Mth.floor(player.getX() - Mth.sin(a) * d), z = Mth.floor(player.getZ() + Mth.cos(a) * d);
			VacancyRoom room = VacancyRoom.at(level, l, x, z);
			if (room == null || room.inside(player.getX(), player.getZ())) continue;
			double cx = (room.x0() + room.x1() + 1) / 2.0, cz = (room.z0() + room.z1() + 1) / 2.0;
			if (Math.hypot(cx - player.getX(), cz - player.getZ()) < 12.0) continue;
			if (seen(level, player, eye, room)) continue;
			Vacancy v = BackroomsEntities.VACANCY.create(level, EntitySpawnReason.NATURAL);
			if (v == null) return null;
			v.claim(level, room, random);
			level.addFreshEntity(v);
			return v;
		}
		return null;
	}

	/** Whether the player has a line of sight to any of the room's ceiling lights or its middle. */
	private static boolean seen(ServerLevel level, Player player, Vec3 eye, VacancyRoom room) {
		List<Vec3> marks = new ArrayList<>();
		marks.add(new Vec3((room.x0() + room.x1() + 1) / 2.0, room.floor() + 2.5, (room.z0() + room.z1() + 1) / 2.0));
		for (BlockPos p : room.lights()) marks.add(new Vec3(p.getX() + 0.5, p.getY() - 0.05, p.getZ() + 0.5));
		for (Vec3 m : marks) {
			HitResult hit = level.clip(new ClipContext(eye, m, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(m) < 0.6) return true;
		}
		return false;
	}
}
