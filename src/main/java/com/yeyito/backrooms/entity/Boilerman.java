package com.yeyito.backrooms.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.Level2Items;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Boiler;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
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
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's mythical creature (design/creatures/boilerman/): a hunched giant of riveted boiler plate rooted in the
 * firebox of one boiler in the world, its flue running back into the fire. Asleep it is slumped over its knuckles and
 * passes for more of the boiler; the only sign of it is a heartbeat under that boiler's rumble, from its direction,
 * that the rest of Level 2's boilers don't have.
 *
 * <p>One idea: it breathes the boiler at you. A survival player who comes within {@link #WAKE} blocks in its sight
 * wakes it ({@link #WAKING} ticks, the metal groaning). Then over and over: it turns to them and draws the boiler's
 * breath ({@link #INHALE} ticks, the flue swelling, the aim locking for the last {@link #LOCK}); breathes a cone of
 * steam and fire ({@link #BREATH} ticks, {@link #CONE} degrees either side, {@link #RANGE} blocks: burns to the head,
 * torso and arms every half second through {@link Level2Pressure#scald}, and the lungs unless a steam mask is worn),
 * turning only slowly after them; then sags, spent ({@link #SPENT} ticks), when it
 * takes double damage. The drum behind it and the room's walls stop the breath: there is always a way out of it. It
 * never moves. Nobody near for {@link #SETTLE} ticks and it slumps back to sleep, mending in the fire.
 *
 * <p>Once per world: the first time anyone comes down into Level 2 a boiler is picked from the seed
 * {@link #SITE_MIN}-{@link #SITE_MAX} blocks from where they came down ({@link Data}); it is put in that boiler's
 * room whenever a player comes near and taken out when they leave, and once killed it never comes back. Killed by a
 * player it drops its heart.
 */
public class Boilerman extends Monster {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Boilerman.class, EntityDataSerializers.BYTE);
	/** Asleep in the fire; heaving itself up; awake and watching; drawing breath; breathing; spent. */
	public static final byte SLEEP = 0, WAKING = 1, AWAKE = 2, INHALING = 3, BREATHING = 4, SPENT_STATE = 5;

	/** A survival player this close in its sight wakes it. */
	public static final double WAKE = 16;
	/** Ticks of waking, watching before the next breath, inhaling (aim locked for the last LOCK), breathing, spent. */
	public static final int WAKING_TICKS = 50, WATCH = 30, INHALE = 30, LOCK = 8, BREATH = 40, SPENT = 50;
	/** Ticks with nobody within {@link #KEEP} before it goes back to sleep. */
	public static final int SETTLE = 200;
	public static final double KEEP = 28;
	/** The breath: half-angle in degrees, reach in blocks, burn a hit and ticks between hits. */
	public static final double CONE = 25, RANGE = 15;
	public static final float BURN = 3.0F;
	public static final int BURN_EVERY = 10;
	/** Lung lost to each burn breathed in (of 100): about 20 a breath. */
	public static final float LUNG_SCALD = 5;
	/** Degrees a tick it turns after its quarry: watching, inhaling (until the lock), breathing. */
	static final float TURN_WATCH = 8, TURN_INHALE = 10, TURN_BREATH = 0.8F;

	public static final SoundEvent HEARTBEAT = sound("heartbeat");
	public static final SoundEvent WAKE_SOUND = sound("wake");
	public static final SoundEvent INHALE_SOUND = sound("inhale");
	public static final SoundEvent BREATH_SOUND = sound("breath");
	public static final SoundEvent SPENT_SOUND = sound("spent");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");
	/** Its heart, ridden through a line (BoilermansHeartItem). */
	public static final SoundEvent RUSH = sound("rush");

	public final AnimationState sleepAnimationState = new AnimationState();
	public final AnimationState wakeAnimationState = new AnimationState();
	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState inhaleAnimationState = new AnimationState();
	public final AnimationState breathAnimationState = new AnimationState();
	public final AnimationState spentAnimationState = new AnimationState();

	private int timer, alone;
	private @Nullable ServerPlayer quarry;
	/** Whether it is the world's one (placed at the site), so its death ends it for good. */
	private boolean site;
	/** For the Codex: drawn awake, its port and heart lit. */
	public boolean codexPose;
	/** For the tests: wakes, breaths, burns landed. */
	public int wakes, breaths, burns;

	public Boilerman(EntityType<? extends Boilerman> type, Level level) {
		super(type, level);
		this.xpReward = 60;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 150.0)
				.add(Attributes.ARMOR, 8.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.boilerman." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, SLEEP);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		if (state() != s) this.entityData.set(STATE, s);
	}

	/** Ticks left in the current state's timer. */
	public int timerLeft() {
		return timer;
	}

	public @Nullable ServerPlayer quarry() {
		return quarry;
	}

	// ---- rooted ----

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity entity) {}

	@Override
	protected void playStepSound(BlockPos pos, BlockState blockState) {}

	/** Not kept with the chunk: the site puts it back whenever someone comes near (see {@link #tickSite}). */
	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return distSqr > 128 * 128;
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
		if (timer > 0) timer--;
		if (quarry != null && (!quarry.isAlive() || quarry.isSpectator() || quarry.isCreative() || quarry.level() != level
				|| quarry.distanceTo(this) > KEEP)) quarry = null;
		switch (state()) {
			case SLEEP -> {
				if (this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) this.heal(1.0F);
				ServerPlayer p = wakes(level);
				if (p != null) {
					quarry = p;
					wakes++;
					timer = WAKING_TICKS;
					setState(WAKING);
					this.playSound(WAKE_SOUND, 2.5F, 1.0F);
				}
			}
			case WAKING -> {
				if (quarry != null) turnTo(quarry, 3);
				if (timer == 0) {
					timer = WATCH;
					setState(AWAKE);
				}
			}
			case AWAKE -> {
				if (quarry == null) quarry = nearest(level);
				if (quarry == null) {
					if (++alone > SETTLE) {
						alone = 0;
						setState(SLEEP);
					}
					return;
				}
				alone = 0;
				turnTo(quarry, TURN_WATCH);
				if (timer == 0 && this.hasLineOfSight(quarry)) {
					timer = INHALE;
					setState(INHALING);
					this.playSound(INHALE_SOUND, 2.5F, 0.95F + this.random.nextFloat() * 0.1F);
				}
			}
			case INHALING -> {
				if (quarry != null && timer > LOCK) turnTo(quarry, TURN_INHALE);
				if (timer % 4 == 0) {
					Vec3 m = mouth();
					level.sendParticles(ParticleTypes.SMOKE, m.x, m.y, m.z, 3, 0.3, 0.2, 0.3, 0.01);
				}
				if (timer == 0) {
					timer = BREATH;
					breaths++;
					setState(BREATHING);
					this.playSound(BREATH_SOUND, 3.0F, 0.95F + this.random.nextFloat() * 0.1F);
				}
			}
			case BREATHING -> {
				if (quarry != null) turnTo(quarry, TURN_BREATH);
				breathe(level, BREATH - timer);
				if (timer == 0) {
					timer = SPENT;
					setState(SPENT_STATE);
					this.playSound(SPENT_SOUND, 2.0F, 1.0F);
				}
			}
			case SPENT_STATE -> {
				if (timer == 0) {
					timer = WATCH;
					setState(AWAKE);
				}
			}
			default -> setState(SLEEP);
		}
	}

	/** A survival player within {@link #WAKE} that it can see, or null. */
	private @Nullable ServerPlayer wakes(ServerLevel level) {
		if (this.tickCount % 5 != 0) return null;
		for (ServerPlayer p : level.players()) {
			if (!awakener(p) || p.distanceTo(this) > WAKE || !this.hasLineOfSight(p)) continue;
			return p;
		}
		return null;
	}

	private static boolean awakener(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative();
	}

	private @Nullable ServerPlayer nearest(ServerLevel level) {
		ServerPlayer best = null;
		double bd = KEEP;
		for (ServerPlayer p : level.players()) {
			if (!awakener(p)) continue;
			double d = p.distanceTo(this);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return best;
	}

	/** Turns its whole body toward P by at most {@code max} degrees. */
	private void turnTo(Entity p, float max) {
		float want = (float) (Mth.atan2(p.getZ() - this.getZ(), p.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
		float yaw = Mth.approachDegrees(this.getYRot(), want, max);
		face(yaw);
		this.getLookControl().setLookAt(p.getX(), p.getEyeY(), p.getZ(), 30.0F, 30.0F);
	}

	private void face(float yaw) {
		this.setYRot(yaw);
		this.yBodyRot = yaw;
		this.yHeadRot = yaw;
		this.yRotO = yaw;
	}

	/** Where the breath comes from: the port in its head. */
	public Vec3 mouth() {
		Vec3 f = Vec3.directionFromRotation(0, this.getYRot());
		return this.position().add(f.scale(1.1)).add(0, 2.7, 0);
	}

	/** Whether P is in the breath now: within the cone and reach, and nothing solid between. */
	public boolean inBreath(Player p) {
		Vec3 m = mouth();
		Vec3 to = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(m);
		double flat = Math.sqrt(to.x * to.x + to.z * to.z);
		if (to.length() > RANGE) return false;
		if (flat > 0.5) {
			Vec3 f = Vec3.directionFromRotation(0, this.getYRot());
			double cos = (f.x * to.x + f.z * to.z) / flat;
			if (cos < Math.cos(Math.toRadians(CONE))) return false;
		}
		return this.hasLineOfSight(p);
	}

	private void breathe(ServerLevel level, int t) {
		Vec3 m = mouth();
		RandomSource r = this.random;
		float yaw = this.getYRot();
		for (int i = 0; i < 6; i++) {
			float a = yaw + (float) ((r.nextDouble() - 0.5) * CONE * 1.6);
			float pitch = 18 + (float) ((r.nextDouble() - 0.5) * 24);
			Vec3 d = Vec3.directionFromRotation(pitch, a);
			level.sendParticles(i % 3 == 0 ? ParticleTypes.FLAME : i % 3 == 1 ? ParticleTypes.CLOUD : ParticleTypes.WHITE_SMOKE,
					m.x, m.y, m.z, 0, d.x, d.y, d.z, 0.7 + r.nextDouble() * 0.5);
		}
		if (t % BURN_EVERY != 4) return;
		DamageSource source = Level2Pressure.steam(level);
		for (ServerPlayer p : level.getPlayers(p -> awakener(p) && p.distanceTo(this) <= RANGE + 2)) {
			if (!inBreath(p)) continue;
			burns++;
			Level2Pressure.scald(level, p, source, BURN);
			// breathed in, it scalds the lungs: what kills, a few breaths in (burns alone only weep). A steam mask keeps it out.
			if (p.isAlive() && Health.active(p) && !p.getItemBySlot(EquipmentSlot.HEAD).is(Level2Items.STEAM_MASK)) {
				Health.damageOrgan(Health.body(p), Body.LUNGS, LUNG_SCALD, Health.BURNED);
				Health.sync(p);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (state() == SPENT_STATE) damage *= 2;
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && this.isAlive() && source.getEntity() instanceof ServerPlayer p && awakener(p)) {
			quarry = p;
			if (state() == SLEEP) {
				wakes++;
				timer = WAKING_TICKS;
				setState(WAKING);
				this.playSound(WAKE_SOUND, 2.5F, 1.0F);
			}
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (site && this.level() instanceof ServerLevel level) Data.get(level).done(level);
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
	protected float getSoundVolume() {
		return 2.0F;
	}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte s = state();
			this.sleepAnimationState.animateWhen(s == SLEEP && !codexPose, this.tickCount);
			this.idleAnimationState.animateWhen(s == AWAKE || codexPose, this.tickCount);
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor)) {
			byte s = state();
			if (s == WAKING) this.wakeAnimationState.start(this.tickCount);
			else this.wakeAnimationState.stop();
			if (s == INHALING) this.inhaleAnimationState.start(this.tickCount);
			else this.inhaleAnimationState.stop();
			if (s == BREATHING) this.breathAnimationState.start(this.tickCount);
			else this.breathAnimationState.stop();
			if (s == SPENT_STATE) this.spentAnimationState.start(this.tickCount);
			else this.spentAnimationState.stop();
		}
		super.onSyncedDataUpdated(accessor);
	}

	/** Its pose for the Codex: awake, port and heart lit. */
	public void showInCodex() {
		codexPose = true;
		this.idleAnimationState.start(0);
	}

	// ---- the site: one boiler per world ----

	/** How far from where the first player came down into Level 2 its boiler is (blocks, horizontally). */
	public static final double SITE_MIN = 450, SITE_MAX = 900;
	/** It is put in its room when a player is this close to the boiler; its heartbeat carries this far. */
	public static final double PLACE = 96, HEART_RANGE = 200;
	/** Ticks between heartbeats while it sleeps (between the boiler's rumbles), and while it is awake. */
	public static final int HEART_SLOW = 60, HEART_FAST = 20;
	/** Where it stands in the boiler room, canonical sector-local: in front of the firebox, the cage at its feet. */
	public static final double STAND_X = 58.5, STAND_Z = 64.5;

	/** The world's one Boilerman: where its boiler is, and whether it has been killed. */
	public static final class Data extends SavedData {
		/** 0 no boiler picked yet; 1 picked (sector sx, sz); 2 killed. */
		int stage, sx, sz;

		public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("stage").forGetter(d -> d.stage),
				Codec.INT.fieldOf("sector_x").forGetter(d -> d.sx),
				Codec.INT.fieldOf("sector_z").forGetter(d -> d.sz)).apply(i, Data::new));
		public static final SavedDataType<Data> TYPE = new SavedDataType<>(
				Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "boilerman"), Data::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

		public Data() {
			this(0, 0, 0);
		}

		private Data(int stage, int sx, int sz) {
			this.stage = stage;
			this.sx = sx;
			this.sz = sz;
		}

		public static Data get(ServerLevel level) {
			return level.getDataStorage().computeIfAbsent(TYPE);
		}

		public int stage() {
			return stage;
		}

		/** Its boiler's sector, or null if none is picked yet or it is dead. */
		public Level2Layout.@Nullable Sector sector(Level2Layout layout) {
			return stage == 1 ? layout.sector(sx, sz) : null;
		}

		/** Picks its boiler {@link #SITE_MIN}-{@link #SITE_MAX} blocks from (x, z) in a direction from the seed. */
		public void pick(ServerLevel level, Level2Layout layout, double x, double z) {
			RandomSource r = RandomSource.create(level.getSeed() ^ 0xB011E2L);
			double a = r.nextDouble() * Math.PI * 2, d = SITE_MIN + r.nextDouble() * (SITE_MAX - SITE_MIN);
			Level2Layout.Sector s = layout.sectorAt(Mth.floor(x + Math.cos(a) * d), Mth.floor(z + Math.sin(a) * d));
			// the boiler room is the sector's middle: keep it in the ring too
			int[] c = s.boilerCentre();
			double cd = Math.hypot(c[0] - x, c[1] - z);
			if (cd < SITE_MIN) s = layout.sectorAt(Mth.floor(x + Math.cos(a) * (d + 128)), Mth.floor(z + Math.sin(a) * (d + 128)));
			sx = s.sx;
			sz = s.sz;
			stage = 1;
			setDirty();
		}

		/** For the tests: puts its boiler in sector (sx, sz) and brings it back to life. */
		public void set(int sx, int sz) {
			this.sx = sx;
			this.sz = sz;
			this.stage = 1;
			setDirty();
		}

		void done(ServerLevel level) {
			stage = 2;
			setDirty();
		}
	}

	public static void registerSpawns() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension().equals(Level2.LEVEL)) tickSite(level);
		});
	}

	/** Where it stands in sector S's boiler room (world), facing the door. */
	public static Vec3 stand(Level2Layout.Sector s) {
		int[] a = Level2Boiler.toWorld(s, (int) Math.floor(STAND_X), (int) Math.floor(STAND_Z));
		return new Vec3(a[0] + 0.5, Level2Layout.FLOOR_Y + 1, a[1] + 0.5);
	}

	/** The yaw facing the boiler room's door from where it stands. */
	public static float doorYaw(Level2Layout.Sector s) {
		Vec3 at = stand(s);
		int[] door = Level2Boiler.toWorld(s, Level2Layout.BOILER_MIN, Level2Layout.BOILER_MID);
		return (float) (Mth.atan2(door[1] + 0.5 - at.z, door[0] + 0.5 - at.x) * Mth.RAD_TO_DEG) - 90.0F;
	}

	/** Puts it in sector S's boiler room, asleep, facing the door (the site, or a test). */
	public static @Nullable Boilerman place(ServerLevel level, Level2Layout.Sector s, boolean site) {
		Boilerman b = BackroomsEntities.BOILERMAN.create(level, EntitySpawnReason.EVENT);
		if (b == null) return null;
		Vec3 at = stand(s);
		float yaw = doorYaw(s);
		b.snapTo(at.x, at.y, at.z, yaw, 0);
		b.face(yaw);
		b.site = site;
		level.addFreshEntity(b);
		return b;
	}

	private static void tickSite(ServerLevel level) {
		long time = level.getGameTime();
		Level2Layout layout = Level2Pressure.layout(level);
		if (layout == null || level.players().isEmpty()) return;
		Data data = Data.get(level);
		if (data.stage == 0) {
			ServerPlayer first = level.players().getFirst();
			BlockPos a = first.getAttached(Level2Spawner.ARRIVAL);
			data.pick(level, layout, a != null ? a.getX() + 0.5 : first.getX(), a != null ? a.getZ() + 0.5 : first.getZ());
		}
		Level2Layout.Sector s = data.sector(layout);
		if (s == null) return;
		int[] c = s.boilerCentre();
		Vec3 at = stand(s);
		Boilerman alive = null;
		if (level.isLoaded(BlockPos.containing(at))) {
			for (Boilerman b : level.getEntitiesOfClass(Boilerman.class, new AABB(at, at).inflate(24))) if (b.isAlive()) alive = b;
		}
		if (time % 20 == 0 && alive == null && level.getDifficulty() != Difficulty.PEACEFUL) {
			BlockPos pos = BlockPos.containing(at);
			boolean near = false;
			for (ServerPlayer p : level.players()) near |= !p.isSpectator() && Math.hypot(p.getX() - c[0], p.getZ() - c[1]) <= PLACE;
			if (near && level.isPositionEntityTicking(pos)) place(level, s, true);
		}
		boolean awake = alive != null && alive.state() != SLEEP;
		for (ServerPlayer p : level.players()) {
			int period = awake ? HEART_FAST : HEART_SLOW;
			if ((time + HEART_SLOW / 2 + p.getId()) % period != 0) continue;
			heartbeat(level, p, c, awake);
		}
	}

	/** One heartbeat to P from the boiler's direction, louder the closer (like the boiler's rumble, under it). */
	private static void heartbeat(ServerLevel level, ServerPlayer p, int[] c, boolean awake) {
		Vec3 to = new Vec3(c[0] + 0.5 - p.getX(), 0, c[1] + 0.5 - p.getZ());
		double d = to.length();
		if (d > HEART_RANGE) return;
		Vec3 at = d < 6 ? p.position() : p.position().add(to.normalize().scale(Math.min(d, 8)));
		float volume = (float) (0.08 + 0.92 * Math.pow(1 - d / HEART_RANGE, 1.8));
		p.connection.send(new ClientboundSoundPacket(level.registryAccess().lookupOrThrow(Registries.SOUND_EVENT).wrapAsHolder(HEARTBEAT),
				SoundSource.HOSTILE, at.x, p.getEyeY(), at.z, volume, awake ? 1.15F : 1.0F, p.getRandom().nextLong()));
	}
}
