package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 0's legendary creature (design/creatures/custodian/): a night janitor far too tall for the building, pushing
 * a mop bucket down the halls on a route of its own. You hear it first: the bucket's wheels squeak a long way off.
 *
 * <p>It cleans. Dropped items it passes go into its bucket ({@link #bucket}, spilled again when it dies), and soaked
 * carpet it rolls over is dry behind it. It ignores players, except for blood: a bleeding player leaves a trail
 * ({@link Trail}, a spot every couple of blocks while blood drips), and when it smells one within {@link #SMELL}
 * blocks it stops, lifts its head ({@link #NOTICE}), and follows the trail with its mop, swabbing up each spot,
 * toward whoever left it. Once it can see the bleeder close by, it comes straight on; in reach it raises the mop
 * ({@link #WINDUP} ticks) and brings it down. A player who stops bleeding is clean again: it mops up what is left of
 * the trail and goes back to its route. Hitting it makes you a mess to it too, for a while ({@link #GRUDGE}).
 */
public class Custodian extends Monster {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Custodian.class, EntityDataSerializers.BYTE);
	/** Pushing the bucket on its route; lifting its head at a smell; following a blood trail with the mop; mop raised. */
	public static final byte ROUTE = 0, NOTICING = 1, FOLLOWING = 2, WINDING = 3;

	/** Blood within this many blocks (horizontally, and within 4 up or down) turns it from its route. */
	public static final double SMELL = 20.0;
	/** A bleeder it can see within this many blocks: it stops following the trail and comes straight on. */
	static final double SIGHT = 10.0;
	/** How close a player must be for it to raise the mop, and still be when it comes down (+0.4). */
	public static final double REACH = 2.6;
	/** Ticks the mop is up before it comes down: the time to step back. */
	public static final int WINDUP = 20;
	static final int STRIKE_COOLDOWN = 36;
	/** Ticks it stands with its head up when it first smells blood. */
	public static final int NOTICE = 24;
	/** Ticks it swabs each spot of the trail it reaches. */
	static final int MOP = 8;
	/** Ticks a player who hurt it stays a mess to it. */
	static final int GRUDGE = 600;
	/** Speed multipliers on MOVEMENT_SPEED: pushing the bucket on its route, and after blood. */
	static final double ROUTE_SPEED = 0.62, FOLLOW_SPEED = 1.0;
	static final byte STRIKE_EVENT = 4;

	public static final SoundEvent SQUEAK = sound("squeak");
	public static final SoundEvent SLOSH = sound("slosh");
	public static final SoundEvent NOTICE_SOUND = sound("notice");
	public static final SoundEvent SWAB = sound("swab");
	public static final SoundEvent GULP = sound("gulp");
	public static final SoundEvent WINDUP_SOUND = sound("windup");
	public static final SoundEvent STRIKE = sound("strike");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState noticeAnimationState = new AnimationState();
	public final AnimationState mopAnimationState = new AnimationState();
	public final AnimationState windupAnimationState = new AnimationState();
	public final AnimationState strikeAnimationState = new AnimationState();

	/** What it has cleaned up: dropped on death. */
	public final List<ItemStack> bucket = new ArrayList<>();
	/** The way its route runs now. */
	private Direction heading = Direction.NORTH;
	private int windup, cooldown, noticing, mopping, squeakIn, sloshIn, stuck;
	private @Nullable Vec3 lastPos;
	private double noiseX, noiseZ;
	private Trail.@Nullable Spot spot;
	private @Nullable UUID grudge;
	private int grudgeTicks;
	/** For the QA: squeaks played, items swallowed, cells dried, spots mopped, wind-ups, strikes landed. */
	public int squeaks, swallowed, dried, mopped, windups, strikes;

	public Custodian(EntityType<? extends Custodian> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 0.34 is about 3.7 blocks a second after blood (a walking player, 4.3, slowly pulls away, a sprinting one
		// easily); on its route, at 0.62 of that (a mob's pace goes with the square), it pushes the bucket at about 1.4.
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 120.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, 8.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.custodian." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, ROUTE);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		if (state() != s) this.entityData.set(STATE, s);
	}

	public Direction heading() {
		return heading;
	}

	/** Sets the way its route runs (spawning, and the QA's summons). */
	public void setHeading(Direction d) {
		if (d.getAxis().isHorizontal()) heading = d;
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (cooldown > 0) cooldown--;
		if (grudgeTicks > 0 && --grudgeTicks == 0) grudge = null;
		clean(level);
		noise();

		Player mess = mess(level);
		this.setTarget(mess);
		if (windup > 0) {
			this.getNavigation().stop();
			if (mess != null) this.getLookControl().setLookAt(mess, 30.0F, 30.0F);
			if (--windup == 0) {
				cooldown = STRIKE_COOLDOWN;
				setState(FOLLOWING);
				level.broadcastEntityEvent(this, STRIKE_EVENT);
				this.playSound(STRIKE, 1.2F, 0.9F + this.random.nextFloat() * 0.15F);
				if (mess != null && this.distanceTo(mess) <= REACH + 0.4 && this.hasLineOfSight(mess) && this.doHurtTarget(level, mess)) strikes++;
			}
			return;
		}
		if (noticing > 0) {
			this.getNavigation().stop();
			if (spot != null) this.getLookControl().setLookAt(spot.pos().x, spot.pos().y + 0.5, spot.pos().z);
			if (--noticing == 0) setState(FOLLOWING);
			return;
		}

		boolean seen = mess != null && this.distanceTo(mess) < SIGHT && this.hasLineOfSight(mess);
		if (seen && state() == ROUTE) {
			startNotice(null);
			return;
		}
		if (mess != null && cooldown == 0 && this.distanceTo(mess) <= REACH && this.hasLineOfSight(mess)) {
			windup = WINDUP;
			windups++;
			mopping = 0;
			setState(WINDING);
			this.getNavigation().stop();
			this.playSound(WINDUP_SOUND, 1.1F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		if (seen || mess != null && mess.getUUID().equals(grudge)) {
			// it has the mess itself in view (or a grudge): no more following spots, straight on
			mopping = 0;
			setState(FOLLOWING);
			if (this.getNavigation().isDone() || this.tickCount % 5 == 0) this.getNavigation().moveTo(mess, FOLLOW_SPEED);
			return;
		}
		if (state() == FOLLOWING || state() == ROUTE) {
			if (follow(level)) return;
		}
		// nothing to clean up: back on its route
		if (state() != ROUTE) {
			setState(ROUTE);
			spot = null;
			this.getNavigation().stop();
			this.playSound(SLOSH, 1.5F, 0.8F);
		}
		route(level);
	}

	/** The player it is after: one whose blood it can smell close by, or one who hurt it; null if all are clean. */
	private @Nullable Player mess(ServerLevel level) {
		Player best = null;
		double bestD = SMELL * SMELL;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || !this.canAttack(p)) continue;
			boolean messy = p.getUUID().equals(grudge) || Trail.bleeding(p);
			if (!messy) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	private void startNotice(Trail.@Nullable Spot at) {
		spot = at;
		noticing = NOTICE;
		setState(NOTICING);
		this.getNavigation().stop();
		this.playSound(NOTICE_SOUND, 2.5F, 0.95F + this.random.nextFloat() * 0.1F);
	}

	/** Follows the nearest spot of blood it can smell, swabbing each one it reaches. False if there is none. */
	private boolean follow(ServerLevel level) {
		if (mopping > 0) {
			this.getNavigation().stop();
			if (--mopping == 0 && spot != null) {
				mopped += Trail.wipe(level, spot.pos(), 1.6);
				spot = null;
			}
			return true;
		}
		if (spot != null && !Trail.contains(level, spot)) spot = null;
		if (spot == null) {
			spot = Trail.nearest(level, this.position(), SMELL);
			if (spot == null) return false;
			if (state() == ROUTE) {
				startNotice(spot);
				return true;
			}
			if (!this.getNavigation().moveTo(spot.pos().x, spot.pos().y, spot.pos().z, FOLLOW_SPEED)) {
				Trail.wipe(level, spot.pos(), 0.5);   // can't get there: let it go
				spot = null;
			}
			return true;
		}
		Vec3 p = spot.pos();
		double dx = p.x - this.getX(), dz = p.z - this.getZ();
		if (dx * dx + dz * dz < 1.4 * 1.4) {
			mopping = MOP;
			this.getNavigation().stop();
			this.playSound(SWAB, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
			return true;
		}
		if (this.getNavigation().isDone()) {
			if (!this.getNavigation().moveTo(p.x, p.y, p.z, FOLLOW_SPEED)) {
				Trail.wipe(level, p, 0.5);
				spot = null;
			}
		}
		return true;
	}

	// ---- the route ----

	/** Pushes the bucket along straight runs of floor, turning where the hall ends or now and then at a side way. */
	private void route(ServerLevel level) {
		Vec3 here = this.position();
		if (!this.getNavigation().isDone()) {
			if (lastPos != null && here.distanceToSqr(lastPos) < 0.0004) {
				if (++stuck > 60) {
					stuck = 0;
					this.getNavigation().stop();
					heading = this.random.nextBoolean() ? heading.getClockWise() : heading.getCounterClockWise();
				}
			} else stuck = 0;
			lastPos = here;
			return;
		}
		lastPos = here;
		BlockPos from = this.blockPosition();
		Direction[] order = this.random.nextFloat() < 0.75F
				? new Direction[] {heading, turn(), turn().getOpposite(), heading.getOpposite()}
				: new Direction[] {turn(), heading, turn().getOpposite(), heading.getOpposite()};
		// order is shuffled between the two turns by turn(); the first that has a run of at least 3 wins
		for (Direction d : order) {
			int run = run(level, from, d, 14);
			if (run >= 3 || d == heading.getOpposite() && run >= 1) {
				heading = d;
				BlockPos to = from.relative(d, run);
				this.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, ROUTE_SPEED);
				return;
			}
		}
	}

	private Direction turn() {
		return (this.tickCount / 7 + this.getId()) % 2 == 0 ? heading.getClockWise() : heading.getCounterClockWise();
	}

	/** How many cells it can push the bucket straight on from {@code from} toward {@code d}, up to {@code max}. */
	static int run(Level level, BlockPos from, Direction d, int max) {
		BlockPos c = from;
		int n = 0;
		for (int i = 1; i <= max; i++) {
			BlockPos next = c.relative(d);
			BlockPos step = null;
			for (int dy : new int[] {0, 1, -1}) {
				if (standable(level, next.above(dy))) {
					step = next.above(dy);
					break;
				}
			}
			if (step == null) break;
			c = step;
			n = i;
		}
		return n;
	}

	/** Solid floor and three clear blocks over it (it stands 2.9 tall). */
	public static boolean standable(Level level, BlockPos c) {
		return Tenant.standable(level, c);
	}

	// ---- cleaning ----

	/** Every few ticks: items it rolls over go into the bucket; soaked carpet under it and the bucket dries. */
	private void clean(ServerLevel level) {
		if ((this.tickCount + this.getId()) % 4 != 0) return;
		AABB reach = this.getBoundingBox().inflate(0.6, 0, 0.6).expandTowards(bucketAhead().scale(1.4));
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, reach, e -> e.isAlive() && !e.getItem().isEmpty())) {
			ItemStack s = item.getItem().copy();
			stow(s);
			item.discard();
			swallowed++;
			this.playSound(GULP, 0.9F, 0.85F + this.random.nextFloat() * 0.3F);
		}
		if ((this.tickCount + this.getId()) % 8 != 0) return;
		Vec3 ahead = bucketAhead();
		BlockPos feet = this.blockPosition();
		for (BlockPos c : new BlockPos[] {feet, BlockPos.containing(this.getX() + ahead.x, this.getY(), this.getZ() + ahead.z)}) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos floor = c.offset(dx, -1, dz);
					BlockState st = level.getBlockState(floor);
					if (st.is(BackroomsBlocks.WET_CARPET) || st.is(BackroomsBlocks.MOIST_CARPET_PUDDLE)) {
						level.setBlock(floor, BackroomsBlocks.MOIST_CARPET.defaultBlockState(), Block.UPDATE_ALL);
						dried++;
					}
				}
			}
		}
	}

	/** Where the bucket is, from its feet: about a block ahead the way it faces. */
	private Vec3 bucketAhead() {
		float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
	}

	private void stow(ItemStack s) {
		for (ItemStack have : bucket) {
			if (ItemStack.isSameItemSameComponents(have, s) && have.getCount() < have.getMaxStackSize()) {
				int move = Math.min(s.getCount(), have.getMaxStackSize() - have.getCount());
				have.grow(move);
				s.shrink(move);
				if (s.isEmpty()) return;
			}
		}
		if (bucket.size() < 64) bucket.add(s);
	}

	/** The squeak of its wheels while it moves (heard far off), and the slosh of the bucket now and then. */
	private void noise() {
		if (squeakIn > 0) squeakIn--;
		if (sloshIn > 0) sloshIn--;
		double dx = this.getX() - noiseX, dz = this.getZ() - noiseZ;
		noiseX = this.getX();
		noiseZ = this.getZ();
		if (dx * dx + dz * dz < 0.02 * 0.02) return;   // still (under 0.4 blocks a second)
		if (squeakIn == 0) {
			this.playSound(SQUEAK, 3.0F, 0.9F + this.random.nextFloat() * 0.2F);
			squeaks++;
			squeakIn = 18 + this.random.nextInt(10);
		}
		if (sloshIn == 0) {
			this.playSound(SLOSH, 1.6F, 0.9F + this.random.nextFloat() * 0.2F);
			sloshIn = 90 + this.random.nextInt(80);
		}
	}

	/** The mop handle comes down on the head, the shoulders or an arm. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.TORSO, BodyPart.HEAD, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof ServerPlayer p && !p.isCreative()) {
			grudge = p.getUUID();
			grudgeTicks = GRUDGE;
			if (state() == ROUTE && windup == 0) setState(FOLLOWING);
		}
		return hurt;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		for (ItemStack s : bucket) this.spawnAtLocation(level, s.copy());
		bucket.clear();
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		// rare enough that it shouldn't vanish the moment you turn back for it: only well out of hearing
		return distSqr > 96 * 96;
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
		output.putString("heading", heading.getSerializedName());
		ValueOutput.TypedOutputList<ItemStack> list = output.list("bucket", ItemStack.CODEC);
		for (ItemStack s : bucket) if (!s.isEmpty()) list.add(s);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		Direction d = Direction.byName(input.getStringOr("heading", "north"));
		if (d != null && d.getAxis().isHorizontal()) heading = d;
		bucket.clear();
		input.list("bucket", ItemStack.CODEC).ifPresent(l -> l.forEach(bucket::add));
	}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.idleAnimationState.animateWhen(!this.walkAnimation.isMoving() && state() == ROUTE && !this.strikeAnimationState.isStarted(), this.tickCount);
			if (this.strikeAnimationState.isStarted() && this.strikeAnimationState.getTimeInMillis(this.tickCount) > 600) this.strikeAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor)) {
			byte s = state();
			if (s == NOTICING) this.noticeAnimationState.start(this.tickCount);
			else this.noticeAnimationState.stop();
			if (s == FOLLOWING) this.mopAnimationState.startIfStopped(this.tickCount);
			else this.mopAnimationState.stop();
			if (s == WINDING) this.windupAnimationState.start(this.tickCount);
			else this.windupAnimationState.stop();
		}
		super.onSyncedDataUpdated(accessor);
	}

	/** Its pose for the Codex: resting on the push bar. */
	public void showInCodex() {
		this.idleAnimationState.start(0);
	}

	// ---- the blood trail ----

	/**
	 * The spots of blood bleeding players leave on Level 0's floor, server side: one where a player's feet are every
	 * {@link #SPACING} blocks they move (or every {@link #POOL} ticks standing still) while blood drips from them, each
	 * lasting {@link #LIFE} ticks. There is nothing to see beyond the drips themselves; only the Custodian follows it.
	 */
	public static final class Trail {
		public record Spot(Vec3 pos, long time, UUID who) {}

		/** A player bleeds enough to drip (Afflictions drips any part above 0.004 L/min). */
		public static final float BLEEDING = 0.004f;
		static final double SPACING = 2.0;
		static final int POOL = 60;
		public static final int LIFE = 3 * 60 * 20;
		static final int MAX = 800;

		private static final List<Spot> SPOTS = new ArrayList<>();
		private static final java.util.Map<UUID, Spot> LAST = new java.util.HashMap<>();

		private Trail() {}

		public static boolean bleeding(Player p) {
			return Health.active(p) && Health.body(p).externalBleeding() > BLEEDING;
		}

		static void tick(ServerLevel level) {
			if (!level.dimension().equals(Level0.LEVEL)) return;
			long now = level.getGameTime();
			if (now % 10 != 0) return;
			SPOTS.removeIf(s -> now - s.time() > LIFE);
			for (ServerPlayer p : level.players()) {
				if (!bleeding(p) || !p.onGround()) continue;
				Spot last = LAST.get(p.getUUID());
				Vec3 at = p.position();
				boolean moved = last == null || last.pos().distanceToSqr(at) >= SPACING * SPACING;
				boolean pooled = last != null && now - last.time() >= POOL;
				if (!moved && !pooled) continue;
				add(level, new Spot(at, now, p.getUUID()));
			}
		}

		/** Puts a spot of blood down (the QA uses this directly). */
		public static void add(ServerLevel level, Spot s) {
			SPOTS.add(s);
			LAST.put(s.who(), s);
			if (SPOTS.size() > MAX) SPOTS.remove(0);
		}

		public static int count() {
			return SPOTS.size();
		}

		public static void clear() {
			SPOTS.clear();
			LAST.clear();
		}

		static boolean contains(ServerLevel level, Spot s) {
			return SPOTS.contains(s);
		}

		/** The nearest spot within {@code range} blocks across and 4 up or down, or null. */
		static @Nullable Spot nearest(ServerLevel level, Vec3 from, double range) {
			Spot best = null;
			double bestD = range * range;
			for (Spot s : SPOTS) {
				double dx = s.pos().x - from.x, dz = s.pos().z - from.z;
				double d = dx * dx + dz * dz;
				if (d < bestD && Math.abs(s.pos().y - from.y) < 4) {
					best = s;
					bestD = d;
				}
			}
			return best;
		}

		/** Mops up every spot within {@code r} blocks of {@code at}; how many. */
		static int wipe(ServerLevel level, Vec3 at, double r) {
			int n = 0;
			for (Iterator<Spot> it = SPOTS.iterator(); it.hasNext(); ) {
				Spot s = it.next();
				if (s.pos().distanceToSqr(at) < r * r) {
					it.remove();
					n++;
				}
			}
			return n;
		}
	}

	// ---- natural spawning ----

	/** Only this far from where Level 0's players wake (horizontally). */
	public static final double FROM_SPAWN = 200;
	/** A try per player a minute; the chance a try places one. */
	public static final int PERIOD = 1200;
	public static final float CHANCE = 0.005F;

	private static long spawnSeed = Long.MIN_VALUE;
	private static int[] spawnColumn;

	/** Horizontal distance from Level 0's spawn column. */
	public static double fromSpawn(ServerLevel level, Vec3 at) {
		long seed = level.getSeed();
		if (spawnColumn == null || spawnSeed != seed) {
			spawnColumn = Level0.spawnColumn(seed);
			spawnSeed = seed;
		}
		double dx = at.x - spawnColumn[0], dz = at.z - spawnColumn[1];
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Whether the rule may place one for this player: far enough out, and none in the level already. */
	public static boolean mayPlace(ServerLevel level, ServerPlayer player) {
		if (fromSpawn(level, player.position()) < FROM_SPAWN) return false;
		return level.getEntities(EntityTypeTest.forClass(Custodian.class), e -> e.isAlive()).isEmpty();
	}

	static void registerSpawns() {
		ServerLevelEvents.UNLOAD.register((server, level) -> {
			if (level.dimension() == Level0.LEVEL) Trail.clear();
		});
		ServerTickEvents.END_LEVEL_TICK.register(Trail::tick);
		Level0Spawner.register(new Level0Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.CUSTODIAN;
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
				return random.nextFloat() < CHANCE && mayPlace(level, player) && spawnNear(level, player, random) != null;
			}
		});
	}

	/**
	 * Places one on open floor 26-40 blocks from the player, out of their sight, set on a route heading roughly their
	 * way so they hear it coming; null if no spot was found.
	 */
	public static @Nullable Custodian spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		Level0Layout layout = new Level0Layout(level.getSeed());
		for (int i = 0; i < 64; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 26 + random.nextDouble() * 14;
			int x = Mth.floor(player.getX() + Math.cos(a) * r), z = Mth.floor(player.getZ() + Math.sin(a) * r);
			BlockPos c = new BlockPos(x, layout.floorY(x, z) + 1, z);
			if (!level.hasChunkAt(c) || !standable(level, c) || Tenant.seen(player, c)) continue;
			// head the way that points most toward the player, if the floor runs that way
			Direction toward = Direction.getApproximateNearest(player.getX() - x, 0, player.getZ() - z);
			Direction head = null;
			for (Direction d : new Direction[] {toward, toward.getClockWise(), toward.getCounterClockWise()}) {
				if (run(level, c, d, 4) >= 3) {
					head = d;
					break;
				}
			}
			if (head == null) continue;
			Custodian cu = BackroomsEntities.CUSTODIAN.create(level, EntitySpawnReason.NATURAL);
			if (cu == null) return null;
			cu.setPos(x + 0.5, c.getY(), z + 0.5);
			float yaw = head.toYRot();
			cu.setYRot(yaw);
			cu.setYBodyRot(yaw);
			cu.setYHeadRot(yaw);
			if (!level.noCollision(cu)) continue;
			cu.heading = head;
			cu.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
			level.addFreshEntity(cu);
			return cu;
		}
		return null;
	}
}
