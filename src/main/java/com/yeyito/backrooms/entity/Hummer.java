package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A harmless moth that lives at the fluorescent lights (design/creatures/hummer/). Each one keeps a home light: it
 * circles it slowly ({@code fly}), now and then hovers at the tube ({@code hover}) and ticks against it, and lands on a
 * ceiling tile beside it to rest flat ({@code rest}). A player coming close (or a hit) startles it off; it flutters
 * away, then settles back at the same light or another one away from the player. When its light goes out or is
 * removed it leaves for the nearest lit one: it never sits in the dark. Never hostile.
 */
public class Hummer extends AmbientCreature {
	/** What the client animates: {@link #FLY}, {@link #HOVER} or {@link #REST}. */
	private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(Hummer.class, EntityDataSerializers.BYTE);
	public static final byte FLY = 0;
	public static final byte HOVER = 1;
	public static final byte REST = 2;

	/** A resting hummer's feet sit this far under the ceiling, so its back touches the tile (NOTES.md). */
	public static final double REST_DROP = 0.3125;
	/** At most this many share one light (counted within {@link #LIGHT_REACH} of it). */
	public static final int PER_LIGHT = 3;
	/** A hummer stays within this many blocks (horizontally) of its light while it lives there. */
	public static final double LIGHT_REACH = 2.5;
	/** Player distance (from the eyes) that startles a resting or hovering hummer; a circling one lets you nearer. */
	public static final double STARTLE_STILL = 3.0;
	public static final double STARTLE_FLYING = 2.25;
	/** How far it looks for another lit light. */
	static final int SEARCH = 16;

	public static final SoundEvent FLUTTER = sound("flutter");
	public static final SoundEvent TICK = sound("tick");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState flyAnimationState = new AnimationState();
	public final AnimationState hoverAnimationState = new AnimationState();
	public final AnimationState restAnimationState = new AnimationState();

	private enum Task { ORBIT, HOVER, LAND, REST, FLEE, SEEK }

	private @Nullable BlockPos home;
	private Task task = Task.SEEK;
	private int taskTicks;
	private double orbitAngle;
	private double orbitRadius = 1.2;
	private double orbitFeet = 0.6;
	private int orbitDir = 1;
	private @Nullable Vec3 restSpot;
	private @Nullable Vec3 fleeTarget;
	private @Nullable Vec3 fleeFrom;
	private @Nullable Vec3 seekHeading;
	private int bumpTicks;
	private int restFor;
	/** Ticks off its light's reach without getting nearer (a wall in the way): after 3 s it gives the light up. */
	private int strayTicks;
	private double strayBest = Double.MAX_VALUE;
	private int flutterIn = 20;

	public Hummer(EntityType<? extends Hummer> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.FLYING_SPEED, 0.4);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.hummer." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	// ---------------------------------------------------------------- lights

	/** A light a hummer can live at: a fluorescent fixture that is giving light. */
	public static boolean isLit(BlockGetter level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof FluorescentLightBlock && state.getLightEmission() > 0;
	}

	/** Lit lights within {@code radius} blocks across and 4 up or down of {@code at}, in loaded chunks. */
	static List<BlockPos> lightsNear(Level level, BlockPos at, int radius) {
		List<BlockPos> out = new ArrayList<>();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (!level.hasChunkAt(p.set(at.getX() + dx, at.getY(), at.getZ() + dz))) continue;
				for (int dy = -4; dy <= 4; dy++) {
					p.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
					if (isLit(level, p) && level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) out.add(p.immutable());
				}
			}
		}
		return out;
	}

	/** Hummers living at {@code light} (by their home), other than {@code except}. */
	static int residents(Level level, BlockPos light, @Nullable Hummer except) {
		AABB box = new AABB(light).inflate(LIGHT_REACH + 2, 3, LIGHT_REACH + 2);
		return level.getEntities(BackroomsEntities.HUMMER, box, h -> h != except && light.equals(h.home)).size();
	}

	public @Nullable BlockPos home() {
		return home;
	}

	public void setHome(@Nullable BlockPos light) {
		home = light;
	}

	public byte mode() {
		return entityData.get(DATA_MODE);
	}

	// ---------------------------------------------------------------- entity basics

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MODE, FLY);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {}

	@Override
	protected void pushEntities() {}

	@Override
	protected Entity.MovementEmission getMovementEmission() {
		return Entity.MovementEmission.NONE;
	}

	@Override
	protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	protected float getSoundVolume() {
		return 0.3F;
	}

	@Override
	public @Nullable SoundEvent getAmbientSound() {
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

	/** Flies like a bat: steered velocity, air drag, no gravity. */
	@Override
	public void travel(Vec3 input) {
		move(MoverType.SELF, getDeltaMovement());
		setDeltaMovement(getDeltaMovement().scale(0.91));
	}

	@Override
	public void tick() {
		super.tick();
		if (mode() == REST) {
			setDeltaMovement(Vec3.ZERO);
		}
		if (level().isClientSide()) {
			byte mode = mode();
			flyAnimationState.animateWhen(mode == FLY, tickCount);
			hoverAnimationState.animateWhen(mode == HOVER, tickCount);
			// each one's rest loop starts at its own offset, so the twitches don't sync
			if (mode == REST) restAnimationState.startIfStopped(tickCount - Math.floorMod(getId() * 37, 160));
			else restAnimationState.stop();
		}
	}

	/** Also leaves when no player is within the spawner's radius, so they live only around players. */
	@Override
	public void checkDespawn() {
		super.checkDespawn();
		if (isRemoved() || isPersistenceRequired() || requiresCustomPersistence()) return;
		if (level().getNearestPlayer(this, Level0Spawner.RADIUS) == null) discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (isInvulnerableTo(level, source)) return false;
		boolean hurt = super.hurtServer(level, source, damage);
		Entity attacker = source.getEntity();
		if (isAlive()) startle(attacker != null ? attacker.position() : position().add(random.nextGaussian(), 0, random.nextGaussian()));
		return hurt;
	}

	// ---------------------------------------------------------------- behaviour

	private void setTask(Task next) {
		task = next;
		taskTicks = 0;
		strayTicks = 0;
		strayBest = Double.MAX_VALUE;
		entityData.set(DATA_MODE, next == Task.REST ? REST : next == Task.HOVER ? HOVER : FLY);
		if (next == Task.REST) restFor = 300 + random.nextInt(600);
		if (next == Task.ORBIT) {
			orbitRadius = 0.8 + random.nextDouble() * 0.7;
			orbitFeet = 0.4 + random.nextDouble() * 0.45;
			if (random.nextInt(3) == 0) orbitDir = -orbitDir;
			if (home != null) orbitAngle = Math.atan2(getZ() - (home.getZ() + 0.5), getX() - (home.getX() + 0.5));
		}
	}

	/** Off its light, away from {@code from}. */
	void startle(Vec3 from) {
		if (task == Task.FLEE) return;
		Vec3 away = new Vec3(getX() - from.x, 0, getZ() - from.z);
		if (away.lengthSqr() < 1.0E-4) away = new Vec3(random.nextGaussian(), 0, random.nextGaussian());
		away = away.normalize().yRot((float) (random.nextGaussian() * 0.5));
		double ceiling = home != null ? home.getY() : Math.floor(getY() + 1);
		fleeTarget = new Vec3(getX() + away.x * 5, ceiling - 0.9, getZ() + away.z * 5);
		fleeFrom = from;
		setTask(Task.FLEE);
		setDeltaMovement(getDeltaMovement().add(away.x * 0.15, -0.05, away.z * 0.15));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		taskTicks++;

		// lights out: never stay at a dark fixture
		if (home != null && tickCount % 5 == 0 && !isLit(level, home)) {
			home = null;
			if (task != Task.FLEE) setTask(Task.SEEK);
		}

		// a player close by startles it (spectators don't count)
		if (task != Task.FLEE && task != Task.SEEK) {
			double range = task == Task.REST || task == Task.HOVER ? STARTLE_STILL : STARTLE_FLYING;
			Player p = level.getNearestPlayer(getX(), getY(), getZ(), range + 2, EntitySelector.NO_SPECTATORS);
			if (p != null && p.getEyePosition().distanceTo(position()) < range) startle(p.position());
		}

		switch (task) {
			case REST -> rest(level);
			case ORBIT -> orbit();
			case HOVER -> hover(level);
			case LAND -> land();
			case FLEE -> flee(level);
			case SEEK -> seek(level);
		}

		if (mode() != REST && --flutterIn <= 0) {
			playSound(FLUTTER, 0.35F, 0.9F + random.nextFloat() * 0.2F);
			flutterIn = 30 + random.nextInt(40);
		}
	}

	private void rest(ServerLevel level) {
		if (restSpot == null || home == null) {
			setTask(Task.SEEK);
			return;
		}
		setPos(restSpot);
		setDeltaMovement(Vec3.ZERO);
		BlockPos tile = BlockPos.containing(restSpot.x, restSpot.y + REST_DROP + 0.01, restSpot.z);
		if (!level.getBlockState(tile).isFaceSturdy(level, tile, Direction.DOWN) || taskTicks > restFor) {
			setDeltaMovement(0, -0.05, 0);
			setTask(Task.ORBIT);
		}
	}

	private void orbit() {
		if (home == null) {
			setTask(Task.SEEK);
			return;
		}
		double cx = home.getX() + 0.5, cz = home.getZ() + 0.5;
		orbitAngle += orbitDir * 0.07 / orbitRadius;
		double bob = Math.sin(tickCount * 0.11 + getId()) * 0.12;
		double ahead = orbitAngle + orbitDir * 0.5;
		Vec3 target = new Vec3(cx + Math.cos(ahead) * orbitRadius, home.getY() - orbitFeet - getBbHeight() * 0.5 + bob, cz + Math.sin(ahead) * orbitRadius);
		steer(target, 0.09, 0.12);
		if (horizontalCollision) orbitDir = -orbitDir;
		// leash: if it drifted off, head straight back
		double off = Math.hypot(getX() - cx, getZ() - cz);
		if (off > LIGHT_REACH) {
			steer(new Vec3(cx, target.y, cz), 0.12, 0.3);
			if (off < strayBest - 0.3) {
				strayBest = off;
				strayTicks = 0;
			} else if (++strayTicks > 60) {
				home = null;
				setTask(Task.SEEK);
				return;
			}
		} else {
			strayTicks = 0;
			strayBest = Double.MAX_VALUE;
		}
		if (taskTicks > 120 && random.nextInt(160) == 0) setTask(Task.HOVER);
		else if (taskTicks > 200 && random.nextInt(260) == 0) beginLanding();
	}

	private void hover(ServerLevel level) {
		if (home == null) {
			setTask(Task.SEEK);
			return;
		}
		double jitter = 0.12;
		double y = home.getY() - getBbHeight() - (bumpTicks > 0 ? -0.05 : 0.12);
		Vec3 target = new Vec3(home.getX() + 0.5 + Math.sin(tickCount * 0.3 + getId()) * jitter, y, home.getZ() + 0.5 + Math.cos(tickCount * 0.23) * jitter);
		steer(target, 0.05, 0.2);
		if (bumpTicks > 0) bumpTicks--;
		else if (random.nextInt(25) == 0) bumpTicks = 3;
		// the tick: its back touching the tube
		if (verticalCollision && getDeltaMovement().y >= 0 && getY() + getBbHeight() > home.getY() - 0.02 && random.nextInt(2) == 0) {
			playSound(TICK, 0.5F, 0.85F + random.nextFloat() * 0.3F);
			setDeltaMovement(getDeltaMovement().add(0, -0.06, 0));
		}
		if (taskTicks > 40 && random.nextInt(60) == 0) setTask(Task.ORBIT);
	}

	private void beginLanding() {
		if (home == null) return;
		List<BlockPos> tiles = new ArrayList<>();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) continue;
				BlockPos tile = home.offset(dx, 0, dz);
				BlockState state = level().getBlockState(tile);
				if (state.getBlock() instanceof FluorescentLightBlock || !state.isFaceSturdy(level(), tile, Direction.DOWN)) continue;
				if (!level().getBlockState(tile.below()).getCollisionShape(level(), tile.below()).isEmpty()) continue;
				tiles.add(tile);
			}
		}
		if (tiles.isEmpty()) return;
		BlockPos tile = tiles.get(random.nextInt(tiles.size()));
		Vec3 spot = new Vec3(tile.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4, tile.getY() - REST_DROP, tile.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4);
		AABB box = getDimensions(getPose()).makeBoundingBox(spot);
		if (!level().noCollision(this, box) || !level().getEntities(this, box.inflate(0.2), e -> e instanceof Hummer).isEmpty()) return;
		restSpot = spot;
		setTask(Task.LAND);
	}

	private void land() {
		if (restSpot == null || home == null) {
			setTask(Task.SEEK);
			return;
		}
		Vec3 under = restSpot.subtract(0, 0.15, 0);
		double d = position().distanceTo(restSpot);
		steer(d > 0.4 ? under : restSpot, 0.07, 0.2);
		if (d < 0.12) {
			setPos(restSpot);
			setYRot(random.nextFloat() * 360);
			yBodyRot = yHeadRot = getYRot();
			setTask(Task.REST);
		} else if (taskTicks > 140) {
			setTask(Task.ORBIT);
		}
	}

	private void flee(ServerLevel level) {
		if (fleeTarget == null) fleeTarget = position();
		steer(fleeTarget, 0.2, 0.25);
		if (horizontalCollision && taskTicks > 5) fleeTarget = position().add(random.nextGaussian() * 3, 0, random.nextGaussian() * 3);
		if (taskTicks > 35 && (taskTicks > 80 || position().distanceTo(fleeTarget) < 0.8)) {
			BlockPos next = pickLight(level, fleeFrom);
			if (next != null) {
				home = next;
				setTask(Task.ORBIT);
			} else {
				setTask(Task.SEEK);
			}
		}
	}

	private void seek(ServerLevel level) {
		if (taskTicks % 10 == 1) {
			BlockPos next = pickLight(level, null);
			if (next != null) {
				home = next;
				setTask(Task.ORBIT);
				return;
			}
		}
		// in the dark: wander along under the ceiling until a light shows up
		if (seekHeading == null || horizontalCollision || random.nextInt(60) == 0) {
			double a = random.nextDouble() * Math.PI * 2;
			seekHeading = new Vec3(Math.cos(a), 0, Math.sin(a));
		}
		double ceiling = Math.floor(getY() + getBbHeight() + 0.9);
		steer(position().add(seekHeading.scale(3)).with(Direction.Axis.Y, ceiling - 0.9), 0.12, 0.12);
	}

	/**
	 * A lit light to live at: near, with room for one more, and (after a startle) not by the player who scared it.
	 * Its own light still counts, so it may settle right back.
	 */
	private @Nullable BlockPos pickLight(ServerLevel level, @Nullable Vec3 avoid) {
		BlockPos best = null;
		double bestScore = Double.MAX_VALUE;
		for (BlockPos light : lightsNear(level, blockPosition(), SEARCH)) {
			if (residents(level, light, this) >= PER_LIGHT || !inSight(level, light)) continue;
			Vec3 c = Vec3.atBottomCenterOf(light);
			double score = c.distanceTo(position()) + random.nextDouble() * 3;
			if (avoid != null) {
				double fromPlayer = Math.hypot(c.x - avoid.x, c.z - avoid.z);
				if (fromPlayer < STARTLE_STILL + 1.5) score += 40;
			}
			if (score < bestScore) {
				bestScore = score;
				best = light;
			}
		}
		return best;
	}

	/** Whether it can fly straight to under {@code light}: it steers, it doesn't find paths round walls. */
	private boolean inSight(ServerLevel level, BlockPos light) {
		Vec3 to = new Vec3(light.getX() + 0.5, light.getY() - 0.6, light.getZ() + 0.5);
		Vec3 from = position().add(0, getBbHeight() * 0.5, 0);
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	/** Bat-like steering toward {@code target}: speed eases off near it, with a moth's flutter on top. */
	private void steer(Vec3 target, double speed, double turn) {
		Vec3 d = target.subtract(position());
		double dist = d.length();
		Vec3 want = dist < 1.0E-4 ? Vec3.ZERO : d.scale(Math.min(speed, dist * 0.25) / dist);
		Vec3 v = getDeltaMovement();
		Vec3 flutter = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.012);
		Vec3 next = v.add(want.subtract(v).scale(turn)).add(flutter);
		setDeltaMovement(next);
		if (next.horizontalDistanceSqr() > 2.5E-4) {
			float yaw = (float) (Mth.atan2(next.z, next.x) * Mth.RAD_TO_DEG) - 90.0F;
			setYRot(getYRot() + Mth.wrapDegrees(yaw - getYRot()) * 0.5F);
			yBodyRot = yHeadRot = getYRot();
		}
		zza = 0;
	}

	// ---------------------------------------------------------------- save

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("Home", BlockPos.CODEC, home);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		home = input.read("Home", BlockPos.CODEC).orElse(null);
		setTask(home != null ? Task.ORBIT : Task.SEEK);
	}

	// ---------------------------------------------------------------- spawning

	/** Puts a new hummer at {@code light}: resting on a tile beside it or circling it. */
	public static @Nullable Hummer spawnAt(ServerLevel level, BlockPos light, boolean rest, EntitySpawnReason reason) {
		Hummer h = BackroomsEntities.HUMMER.create(level, reason);
		if (h == null) return null;
		RandomSource r = level.getRandom();
		double a = r.nextDouble() * Math.PI * 2;
		h.snapTo(light.getX() + 0.5 + Math.cos(a), light.getY() - 0.95, light.getZ() + 0.5 + Math.sin(a), r.nextFloat() * 360, 0);
		if (!level.noCollision(h)) return null;
		h.home = light;
		h.setTask(Task.ORBIT);
		h.taskTicks = r.nextInt(200);
		if (rest) h.beginLanding();
		if (h.task == Task.LAND && h.restSpot != null) {
			h.snapTo(h.restSpot.x, h.restSpot.y, h.restSpot.z, r.nextFloat() * 360, 0);
			h.setTask(Task.REST);
			h.taskTicks = r.nextInt(300);
		}
		level.addFreshEntity(h);
		return h;
	}

	/**
	 * Natural spawning: a small group (1-3, never over {@link #PER_LIGHT} at one light) at a lit light 12-34 blocks
	 * across from the player, so they appear out at the edge of sight; at most {@link #CAP} within the spawner's radius.
	 */
	public static final int CAP = 6;

	static void registerSpawns() {
		Level0Spawner.register(new Level0Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.HUMMER;
			}

			@Override
			public int cap() {
				return CAP;
			}

			@Override
			public int period() {
				return 80;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				double a = random.nextDouble() * Math.PI * 2;
				double d = 14 + random.nextDouble() * 14;
				BlockPos around = BlockPos.containing(player.getX() + Math.cos(a) * d, player.getY() + 2, player.getZ() + Math.sin(a) * d);
				List<BlockPos> lights = lightsNear(level, around, 6);
				lights.removeIf(l -> {
					// across the floor, not 3D: the light is 3.5 above the feet, and 12 in 3D is only ~11.5 across
					double dist = Math.hypot(l.getX() + 0.5 - player.getX(), l.getZ() + 0.5 - player.getZ());
					return dist < 12 || dist > 34 || residents(level, l, null) > 0;
				});
				if (lights.isEmpty()) return false;
				BlockPos light = lights.get(random.nextInt(lights.size()));
				int present = level.getEntities(BackroomsEntities.HUMMER, player.getBoundingBox().inflate(Level0Spawner.RADIUS), e -> true).size();
				int group = Math.min(1 + random.nextInt(PER_LIGHT), CAP - present);
				int made = 0;
				for (int i = 0; i < group; i++) {
					if (spawnAt(level, light, random.nextInt(3) == 0, EntitySpawnReason.NATURAL) != null) made++;
				}
				return made > 0;
			}
		});
	}
}
