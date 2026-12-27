package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.IndustrialLampBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's epic creature (design/creatures/linesman/): a thing that lives on the warehouse's power cables, hanging
 * upside down from the ceiling by four climbing gaffs, a spine of porcelain insulators and a glass bell for a head.
 *
 * <p>It comes to a lit district a player is in, a hum running ahead of it through the cables, and crawls across the
 * ceiling along the lamp line nearest them. Each row of lamps it crosses pops, one after another out from its line,
 * so the dark comes across the district toward the player a row at a time ({@link #POPPING}). At the far side it
 * trips the district's breaker. Then it hunts the dark district from the ceiling for {@link #HUNT} ticks ({@link
 * #HUNTING}): over a player it lowers itself on its limbs with a rising buzz ({@link #LOWER} ticks) and discharges
 * through its leads; a player who keeps moving is never under it when it does. Then it leaves along the cables.
 *
 * <p>The way to beat it is the verb: power. While it is in the district, the district's power coming back on (the
 * breaker thrown back on, or thrown off and on while it is still popping) runs the current through it: it locks up,
 * convulses, lets go and falls ({@link #FRYING}), and dies on the floor, dropping its reward to whoever threw the
 * breaker. Weapons hurt it too, when it lowers itself into reach.
 */
public class Linesman extends Monster {
	public static final byte APPROACH = 0, POPPING = 1, HUNTING = 2, LOWERING = 3, LEAVING = 4, FRYING = 5, FALLING = 6;
	private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(Linesman.class, EntityDataSerializers.BYTE);

	/** Blocks a tick along the ceiling: about 2 blocks/s crossing a district (a row of lamps every 3 s), 2.4 hunting. */
	public static final double CRAWL = 0.1, HUNT_SPEED = 0.12;
	/** Ticks it hunts a dark district before it leaves. */
	public static final int HUNT = 800;
	/** Ticks of the buzz and lowering before a discharge; how close (horizontally) a player must still be. */
	public static final int LOWER = 22;
	public static final double ZAP_REACH = 1.8;
	/** Ticks it convulses on the line before it lets go. */
	public static final int FRY = 30;
	/** The entity's height: it hangs with the top of its box at the ceiling. */
	public static final float HEIGHT = 3.0F;

	public static final SoundEvent HUM = sound("hum");
	public static final SoundEvent POP = sound("pop");
	public static final SoundEvent CRAWL_SOUND = sound("crawl");
	public static final SoundEvent BUZZ = sound("buzz");
	public static final SoundEvent ZAP = sound("zap");
	public static final SoundEvent FRY_SOUND = sound("fry");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");
	static final byte ZAP_EVENT = 4;

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState lowerAnimationState = new AnimationState();
	public final AnimationState dischargeAnimationState = new AnimationState();
	public final AnimationState fryAnimationState = new AnimationState();

	/** The district it works and the lamp line it crosses it on: axis 0 = along x (at z = line), 1 = along z. */
	private int dx, dz, axis, dir, line;
	/** The last lamp row it popped (a coordinate along its axis), so each row pops once. */
	private int lastRow = Integer.MIN_VALUE;
	private int timer, lowerIn, cooldown, crawlIn, humIn;
	private boolean wasPowered = true;
	private @Nullable UUID thrower;
	/** For the QA: lamps popped, zaps fired and landed; how many have fried (all of them). */
	public int popped, zaps, hits;
	public static int fried;

	public Linesman(EntityType<? extends Linesman> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
		this.xpReward = 30;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 60.0)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.linesman." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(MODE, APPROACH);
	}

	public byte mode() {
		return this.entityData.get(MODE);
	}

	private void setMode(byte m) {
		if (mode() != m) this.entityData.set(MODE, m);
	}

	/** Whether it is up on the cables (not frying loose or fallen). */
	public boolean onLine() {
		byte m = mode();
		return m != FRYING && m != FALLING;
	}

	/**
	 * Sets it on a pass across district (dx, dz): along {@code axis} (0 = x, 1 = z) in direction {@code dir} (+1/-1) on
	 * the lamp line at {@code line} (a z for axis 0, an x for axis 1). It starts outside the district and crawls in.
	 */
	public void pass(int dx, int dz, int axis, int dir, int line) {
		this.dx = dx;
		this.dz = dz;
		this.axis = axis;
		this.dir = dir;
		this.line = line;
		this.lastRow = Integer.MIN_VALUE;
		setMode(APPROACH);
	}

	public int district() {
		return dx;
	}

	// ---- behaviour ----

	@Override
	public void tick() {
		// on the cables it is placed, not moved: no physics, no gravity; loose (falling) it is an ordinary body
		boolean loose = mode() == FALLING;
		this.noPhysics = !loose;
		this.setNoGravity(!loose);
		super.tick();
		if (this.level().isClientSide()) {
			byte m = mode();
			this.idleAnimationState.animateWhen(m == HUNTING && !this.walkAnimation.isMoving(), this.tickCount);
			if (this.dischargeAnimationState.isStarted() && this.dischargeAnimationState.getTimeInMillis(this.tickCount) > 500) this.dischargeAnimationState.stop();
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (cooldown > 0) cooldown--;
		byte m = mode();
		if (m == FALLING) {
			if (this.onGround() || ++timer > 80) die(level);
			return;
		}
		if (m == FRYING) {
			fry(level);
			return;
		}
		// the current coming back while it is on the district's lines
		boolean powered = Level1Power.get(level).powered(Level1.layout(level), dx, dz);
		boolean inDistrict = Level1Layout.district(this.getBlockX()) == dx && Level1Layout.district(this.getBlockZ()) == dz;
		if (powered && !wasPowered && inDistrict && m != LEAVING) {
			startFry(level);
			wasPowered = true;
			return;
		}
		wasPowered = powered;
		hum(level);

		switch (m) {
			case APPROACH, POPPING -> cross(level, powered);
			case HUNTING -> hunt(level);
			case LOWERING -> lower(level);
			default -> leave(level);
		}
	}

	/** Along its line across the district; every lamp row it reaches pops; at the far side the breaker trips. */
	private void cross(ServerLevel level, boolean powered) {
		Vec3 step = axis == 0 ? new Vec3(dir * CRAWL, 0, 0) : new Vec3(0, 0, dir * CRAWL);
		crawl(level, this.position().add(step));
		int along = axis == 0 ? Mth.floor(this.getX()) : Mth.floor(this.getZ());
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		int start = axis == 0 ? x0 : z0;
		int local = along - start;
		if (local >= 0 && local < Level1Layout.DISTRICT) {
			if (mode() == APPROACH) setMode(POPPING);
			// a lamp row lies every 6 blocks at local 3, 9, ...: pop it as it passes over
			if (Math.floorMod(local, 6) == 3 && along != lastRow) {
				lastRow = along;
				if (powered) popRow(level, along);
			}
		} else if (mode() == POPPING) {
			// out the far side: the district is dead
			trip(level);
			setMode(HUNTING);
			timer = HUNT;
		}
		if (!powered && mode() == POPPING) {
			// someone threw the breaker off under it: nothing left to pop; it hunts
			setMode(HUNTING);
			timer = HUNT;
		}
	}

	/** Pops every lit lamp of a row: the one under it first, then outward along the row, a tick per lamp. */
	private void popRow(ServerLevel level, int row) {
		Level1Layout l = Level1.layout(level);
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		for (int i = 3; i < Level1Layout.DISTRICT; i += 6) {
			int x = axis == 0 ? row : x0 + i, z = axis == 0 ? z0 + i : row;
			if (!l.lamp(x, z)) continue;
			int across = axis == 0 ? z : x;
			int delay = 1 + Math.abs(across - line) / 6 * 2;
			BlockPos p = new BlockPos(x, l.lampY(x, z), z);
			POPS.computeIfAbsent(level, k -> new HashMap<>()).put(p.asLong(), level.getGameTime() + delay);
		}
	}

	/** Lamps waiting to pop: position -> game time. */
	private static final Map<ServerLevel, Map<Long, Long>> POPS = new HashMap<>();

	static void tickPops(ServerLevel level) {
		Map<Long, Long> m = POPS.get(level);
		if (m == null || m.isEmpty()) return;
		long now = level.getGameTime();
		m.entrySet().removeIf(e -> {
			if (e.getValue() > now) return false;
			BlockPos p = BlockPos.of(e.getKey());
			if (!level.isLoaded(p)) return true;
			BlockState s = level.getBlockState(p);
			if (s.is(Level1Blocks.INDUSTRIAL_LAMP) && s.getValue(IndustrialLampBlock.LIT)) {
				level.setBlock(p, s.setValue(IndustrialLampBlock.LIT, false), Block.UPDATE_CLIENTS);
				level.playSound(null, p, POP, SoundSource.HOSTILE, 2.0F, 0.85F + level.getRandom().nextFloat() * 0.3F);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5, 8, 0.25, 0.1, 0.25, 0.2);
				for (Linesman ln : level.getEntities(BackroomsEntities.LINESMAN, x -> true)) ln.popped++;
			}
			return true;
		});
	}

	/** The district's breaker clunks off (its fuses stay in: throw it back on and the current comes back). */
	private void trip(ServerLevel level) {
		BlockPos box = Hauler.boxOf(level, dx, dz);
		if (box != null) {
			BlockState s = level.getBlockState(box);
			if (s.getBlock() instanceof BreakerBoxBlock && s.getValue(BreakerBoxBlock.POWERED)) {
				BreakerBoxBlock.turn(level, box, s, false);
				level.playSound(null, box, Level1Blocks.BREAKER_OFF, SoundSource.HOSTILE, 3.0F, 0.8F);
				wasPowered = false;
				return;
			}
		}
		Level1Power.get(level).set(level, dx, dz, false, this.blockPosition());
		wasPowered = false;
	}

	/** Follows the nearest player in the district along the ceiling; over them, it lowers itself. */
	private void hunt(ServerLevel level) {
		if (--timer <= 0) {
			setMode(LEAVING);
			return;
		}
		Player p = prey(level);
		if (p == null) {
			if (timer > 200) timer = 200;
			return;
		}
		Vec3 to = new Vec3(p.getX() - this.getX(), 0, p.getZ() - this.getZ());
		double d = to.length();
		if (d > 0.3) crawl(level, this.position().add(to.scale(Math.min(HUNT_SPEED, d) / d)));
		if (d < 1.2 && cooldown == 0) {
			setMode(LOWERING);
			lowerIn = LOWER;
			this.playSound(BUZZ, 1.6F, 1.0F);
		}
	}

	/** The buzz and the lowering; then the leads discharge into whoever is still under it. */
	private void lower(ServerLevel level) {
		if (--lowerIn > 0) return;
		zaps++;
		level.broadcastEntityEvent(this, ZAP_EVENT);
		this.playSound(ZAP, 1.8F, 0.9F + this.random.nextFloat() * 0.2F);
		Vec3 c = this.position();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 20, 0.3, 0.5, 0.3, 0.3);
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
			double h = Math.hypot(p.getX() - c.x, p.getZ() - c.z);
			if (h <= ZAP_REACH && p.getY() < c.y + 1 && c.y - p.getEyeY() < 6 && this.doHurtTarget(level, p)) hits++;
		}
		cooldown = 60;
		setMode(HUNTING);
	}

	/** Off along its line and out of the district; gone once far from every player. */
	private void leave(ServerLevel level) {
		Vec3 step = axis == 0 ? new Vec3(dir * CRAWL * 1.3, 0, 0) : new Vec3(0, 0, dir * CRAWL * 1.3);
		crawl(level, this.position().add(step));
		Player near = level.getNearestPlayer(this, 160);
		if (near == null || near.distanceTo(this) > 48) this.discard();
	}

	/** Moves along the ceiling to {@code to} (its box's top at the ceiling of that column), facing the way it goes. */
	private void crawl(ServerLevel level, Vec3 to) {
		Level1Layout l = Level1.layout(level);
		int x = Mth.floor(to.x), z = Mth.floor(to.z);
		double y = l.ceilingY(x, z) - HEIGHT;
		Vec3 d = to.subtract(this.position());
		if (d.horizontalDistanceSqr() > 1.0E-6) {
			float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
			this.setYRot(yaw);
			this.yBodyRot = yaw;
			this.yHeadRot = yaw;
		}
		this.setPos(to.x, y, to.z);
		if (--crawlIn <= 0 && d.horizontalDistanceSqr() > 1.0E-4) {
			this.playSound(CRAWL_SOUND, 0.7F, 0.9F + this.random.nextFloat() * 0.2F);
			crawlIn = 10;
		}
	}

	/** The hum in the cables, ahead of it and while it hunts: its long-range tell. */
	private void hum(ServerLevel level) {
		if (--humIn > 0) return;
		humIn = 50;
		level.playSound(null, this.getX(), this.getY() + 1, this.getZ(), HUM, SoundSource.HOSTILE, 3.0F, 1.0F);
	}

	private @Nullable Player prey(ServerLevel level) {
		Player best = null;
		double bestD = Double.MAX_VALUE;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
			if (Level1Layout.district(p.getBlockX()) != dx || Level1Layout.district(p.getBlockZ()) != dz) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	// ---- frying ----

	private void startFry(ServerLevel level) {
		setMode(FRYING);
		timer = FRY;
		this.playSound(FRY_SOUND, 2.0F, 1.0F);
		// whoever is nearest the box threw it: the kill (and its drop) is theirs
		BlockPos box = Hauler.boxOf(level, dx, dz);
		Player p = box == null ? level.getNearestPlayer(this, 64) : level.getNearestPlayer(box.getX() + 0.5, box.getY(), box.getZ() + 0.5, 64, false);
		thrower = p == null ? null : p.getUUID();
	}

	private void fry(ServerLevel level) {
		Vec3 c = this.position();
		if (this.tickCount % 3 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1.5, c.z, 6, 0.4, 0.8, 0.4, 0.2);
		if (--timer > 0) return;
		setMode(FALLING);
		timer = 0;
		this.noPhysics = false;
		this.setNoGravity(false);
		this.setDeltaMovement(0, -0.1, 0);
	}

	private void die(ServerLevel level) {
		fried++;
		Player p = thrower == null ? null : level.getPlayerByUUID(thrower);
		DamageSource src = p != null ? level.damageSources().playerAttack(p) : level.damageSources().lightningBolt();
		this.setHealth(1.0F);
		this.hurtServer(level, src, 1000.0F);
		if (this.isAlive()) this.kill(level);
	}

	/** The discharge: a burn through the head or torso. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BURN, BodyPart.HEAD, BodyPart.TORSO);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		// it lives in the current: lightning and its own kind don't touch it; falling to its death is handled in die()
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return false;
		return super.hurtServer(level, source, amount);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == ZAP_EVENT) {
			this.lowerAnimationState.stop();
			this.dischargeAnimationState.start(this.tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (MODE.equals(accessor) && this.level().isClientSide()) {
			byte m = mode();
			if (m == LOWERING) this.lowerAnimationState.start(this.tickCount);
			else this.lowerAnimationState.stop();
			if (m == FRYING) this.fryAnimationState.start(this.tickCount);
		}
		super.onSyncedDataUpdated(accessor);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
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

	// ---- saving ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putIntArray("Pass", new int[] {dx, dz, axis, dir, line, lastRow, timer});
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		input.getIntArray("Pass").ifPresent(a -> {
			if (a.length < 7) return;
			dx = a[0];
			dz = a[1];
			axis = a[2];
			dir = a[3];
			line = a[4];
			lastRow = a[5];
			timer = a[6];
		});
	}

	// ---- natural spawning ----

	/**
	 * A try a minute per player at 1 in {@link #CHANCE}, while they stand in a lit district (not a landing or lift): light
	 * draws it. A sighting comes every REST + CHANCE / (share of time in such districts) minutes: see LinesmanTests.odds.
	 */
	public static final int PERIOD = 1200, CHANCE = 6;
	/** Minutes after one is met before the next can come for the same player. */
	public static final int REST = 30;
	private static final Map<UUID, Long> LAST = new HashMap<>();

	/**
	 * Starts a pass across the lit district the player stands in: on the lamp line nearest them, from the far side
	 * (12 blocks outside the district, so it crawls in). Null if the district is dark, a landing's or a lift's, or a parking deck.
	 */
	public static @Nullable Linesman spawnFor(ServerLevel level, ServerPlayer player, RandomSource random) {
		if (player.isCreative() || player.isSpectator() || level.dimension() != Level1.LEVEL) return null;
		Level1Layout l = Level1.layout(level);
		int px = player.getBlockX(), pz = player.getBlockZ();
		int dx = Level1Layout.district(px), dz = Level1Layout.district(pz);
		if (l.landing(dx, dz) || l.lift(dx, dz) || !Level1Power.get(level).powered(l, dx, dz)) return null;
		// parking decks' 5-high ceilings would hang its 3 blocks at head height
		if (l.shape(dx, dz) == Level1Layout.Shape.DECK) return null;
		int axis = random.nextInt(2);
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		int alongP = axis == 0 ? px - x0 : pz - z0;
		int dir = alongP < Level1Layout.DISTRICT / 2 ? -1 : 1;      // start on the far side, crawl toward the player
		int acrossP = axis == 0 ? pz - z0 : px - x0;
		int lineLocal = Mth.clamp(Math.round((acrossP - 3) / 6.0F) * 6 + 3, 3, Level1Layout.DISTRICT - 3);
		int line = (axis == 0 ? z0 : x0) + lineLocal;
		int startAlong = dir < 0 ? (axis == 0 ? x0 : z0) + Level1Layout.DISTRICT + 12 : (axis == 0 ? x0 : z0) - 12;
		double sx = axis == 0 ? startAlong + 0.5 : line + 0.5, sz = axis == 0 ? line + 0.5 : startAlong + 0.5;
		BlockPos at = BlockPos.containing(sx, 0, sz);
		if (!level.isLoaded(at)) return null;
		Linesman ln = BackroomsEntities.LINESMAN.create(level, EntitySpawnReason.NATURAL);
		if (ln == null) return null;
		ln.setPos(sx, l.ceilingY(at.getX(), at.getZ()) - HEIGHT, sz);
		ln.pass(dx, dz, axis, dir, line);
		ln.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(ln);
		return ln;
	}

	public static final Level1Spawner.Rule RULE = new Level1Spawner.Rule() {
		@Override
		public EntityType<?> type() {
			return BackroomsEntities.LINESMAN;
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
			Long last = LAST.get(player.getUUID());
			if (last != null && level.getGameTime() - last < REST * 1200L) return false;
			if (!level.getEntities(BackroomsEntities.LINESMAN, e -> true).isEmpty()) return false;
			if (random.nextInt(CHANCE) != 0) return false;
			Linesman ln = spawnFor(level, player, random);
			if (ln != null) LAST.put(player.getUUID(), level.getGameTime());
			return ln != null;
		}
	};

	static void registerSpawns() {
		Level1Spawner.register(RULE);
		ServerLevelEvents.UNLOAD.register((server, level) -> {
			// Even an empty lamp queue holds the integrated server. The sighting times use its clock too.
			POPS.remove(level);
			if (level.dimension() == Level1.LEVEL) LAST.clear();
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() == Level1.LEVEL) tickPops(level);
		});
	}
}
