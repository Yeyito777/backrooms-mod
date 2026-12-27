package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's uncommon creature (design/creatures/shelf_crawler/): a long-limbed, blind thing that lives flat on the
 * tops of the racks. It creeps along the shelf tops (and leaps the aisles between them) to lie in wait over the aisle a
 * player is walking down. When they come on toward the spot it presses down and the shelving rattles hard for 1.5 s:
 * the tell. Then, if they are still coming, it drops on them. Ways out: stop or back off at the rattle (it stays up),
 * sprint through (it lands behind you), go round by another aisle, or put light on it (it recoils and creeps off).
 * It never drops in a district with power: the lamps hang level with the rack tops, and it leaves a lit district.
 * On the floor it is slow to recover and clumsy: one rake if you're close, then it climbs back up.
 */
public class ShelfCrawler extends Monster {
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(ShelfCrawler.class, EntityDataSerializers.BYTE);
	/** On the rack tops: still or creeping. */
	public static final byte PERCHED = 0;
	/** The tell: pressed down at the edge, the shelving rattling. */
	public static final byte RATTLING = 1;
	/** Falling into the aisle. */
	public static final byte DROPPING = 2;
	/** Down in the aisle. */
	public static final byte GROUND = 3;
	/** Going back up a rack. */
	public static final byte CLIMBING = 4;

	static final byte SWIPE_EVENT = 70, RECOIL_EVENT = 71;

	/** Ticks of rattling before it drops: the tell. */
	public static final int RATTLE = 30;
	/** A player this near the drop spot (horizontally), coming on, starts the rattle. */
	public static final double TRIGGER = 5.5;
	/**
	 * At the end of the rattle it drops only if the player is this near the spot (horizontally): one who stopped or
	 * backed off at the rattle is further, one who kept walking is just past it, one who sprinted through is beyond.
	 */
	public static final double COMMIT = 2.5;
	/** Landing within this of a player (horizontally) hits them. */
	public static final double LAND_HIT = 1.4;
	public static final float DROP_DAMAGE = 5.0F, SWIPE_DAMAGE = 3.0F;
	/** Light on its body that makes it recoil. */
	public static final int FLINCH_LIGHT = Vitals.DARK_LIGHT + 2;
	/** Rack-top speeds, blocks a tick: creeping, and leaping an aisle. */
	static final double CREEP = 0.12, LEAP = 0.3;
	/** Ticks after an ambush (dropped, or the player stopped) before the next. */
	static final int COOLDOWN = 300;
	/** Ticks on the floor before it climbs back up. */
	static final int GROUND_TIME = 70;
	static final int SWIPE_WINDUP = 8;

	public static final SoundEvent CREAK = sound("creak");
	public static final SoundEvent RATTLE_SOUND = sound("rattle");
	public static final SoundEvent DROP_SOUND = sound("drop");
	public static final SoundEvent LAND = sound("land");
	public static final SoundEvent SWIPE = sound("swipe");
	public static final SoundEvent RECOIL = sound("recoil");
	public static final SoundEvent TAP = sound("tap");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");

	public final AnimationState perchAnimationState = new AnimationState();
	public final AnimationState rattleAnimationState = new AnimationState();
	public final AnimationState dropAnimationState = new AnimationState();
	public final AnimationState swipeAnimationState = new AnimationState();
	public final AnimationState recoilAnimationState = new AnimationState();

	/** Rack-top cells still to walk to, in order. */
	private final ArrayDeque<BlockPos> path = new ArrayDeque<>();
	/** Where it lies in wait (a rack-top cell) and the aisle floor cell it drops to from there. */
	private @Nullable BlockPos perch, dropAt;
	private int dropTicks, flinchIn, rattle, cooldown, groundTicks, swipeIn, planIn, creakIn, climbTicks;
	private @Nullable Vec3 climbFrom, climbTo;
	/** No dark rack top left to go to: it leaves, gone once nobody sees it. */
	private boolean leaving;
	/** For the QA: rattles started, drops made, drops that hit, rattles aborted by the player stopping, recoils. */
	public int rattles, drops, hits, aborts, recoils;
	/** For the QA: where it last landed, and how far (horizontally) the nearest player was then. */
	public @Nullable Vec3 landedAt;
	public double landedMiss = -1;

	public ShelfCrawler(EntityType<? extends ShelfCrawler> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// on the floor 0.3 (about 4.5 blocks/s): a walking player keeps away, it gives up after a few seconds
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 18.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, SWIPE_DAMAGE)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.shelf_crawler." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(STATE, PERCHED);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(byte s) {
		this.entityData.set(STATE, s);
		this.setNoGravity(s == PERCHED || s == RATTLING || s == CLIMBING);
	}

	public @Nullable BlockPos dropSpot() {
		return dropAt;
	}

	/** The rack-top cell it means to lie in wait on (null when it has none). */
	public @Nullable BlockPos perchCell() {
		return perch;
	}

	/** For the QA: no dark rack top to go to, it is leaving; and the cells still to creep. */
	public boolean leaving() {
		return leaving;
	}

	public int pathLeft() {
		return path.size();
	}

	// ---- racks ----

	/** A rack's shelving (empty or stocked). */
	public static boolean shelf(BlockState s) {
		return !s.isAir() && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("shelf");
	}

	static boolean empty(Level level, BlockPos p) {
		return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty();
	}

	/** A rack-top cell: shelving under it, room for it to lie there. */
	public static boolean top(Level level, BlockPos c) {
		return level.hasChunkAt(c) && shelf(level.getBlockState(c.below())) && empty(level, c) && empty(level, c.above());
	}

	/** The aisle floor cell it would drop to from top cell C going side D: open over the aisle, floor within 9 below; or null. */
	public static @Nullable BlockPos dropFloor(Level level, BlockPos c, Direction d) {
		BlockPos side = c.relative(d);
		if (!empty(level, side) || shelf(level.getBlockState(side.below()))) return null;
		// a high bay's racks are 7 shelves: their tops are 8 over the aisle floor
		for (int dy = 1; dy <= 9; dy++) {
			BlockPos p = side.below(dy);
			if (!empty(level, p)) {
				BlockPos floor = p.above();
				return floor.equals(side) ? null : empty(level, floor.above()) ? floor : null;
			}
		}
		return null;
	}

	/** The light on its body: its cell, the one above, and round it (a beam's pool), less 1. */
	public int exposure() {
		Level level = this.level();
		BlockPos c = this.blockPosition();
		int best = Math.max(light(level, c), light(level, c.above()));
		for (Direction d : Direction.Plane.HORIZONTAL) best = Math.max(best, light(level, c.relative(d)) - 1);
		return best;
	}

	public static int light(Level level, BlockPos p) {
		return level.getMaxLocalRawBrightness(p);
	}

	/** Rack-top cells reachable from START within {@code limit} steps: cell -> the cell it was reached from. */
	static Map<BlockPos, BlockPos> reach(Level level, BlockPos start, int radius, int limit) {
		Map<BlockPos, BlockPos> from = new HashMap<>();
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		from.put(start, start);
		open.add(start);
		while (!open.isEmpty() && from.size() < limit) {
			BlockPos c = open.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int k = 1; k <= 5; k++) {
					BlockPos n = c.relative(d, k);
					if (Math.abs(n.getX() - start.getX()) > radius || Math.abs(n.getZ() - start.getZ()) > radius) break;
					if (top(level, n)) {
						if (!from.containsKey(n)) {
							from.put(n, c);
							open.add(n);
						}
						break;
					}
					// a leap: only over open air at its own height (an aisle), never through a wall
					if (k == 1 && !empty(level, n)) break;
					if (k > 1 && (!empty(level, n) || !empty(level, n.above()))) break;
				}
			}
		}
		return from;
	}

	private static List<BlockPos> trace(Map<BlockPos, BlockPos> from, BlockPos to) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos c = to; !from.get(c).equals(c); c = from.get(c)) out.addFirst(c);
		return out;
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (cooldown > 0) cooldown--;
		switch (state()) {
			case PERCHED -> perched(level);
			case RATTLING -> rattling(level);
			case DROPPING -> dropping(level);
			case GROUND -> ground(level);
			case CLIMBING -> climbing(level);
			default -> {}
		}
	}

	private void perched(ServerLevel level) {
		this.setDeltaMovement(Vec3.ZERO);
		if (path.isEmpty() && !top(level, this.blockPosition())) {
			// shelving gone from under it (or placed off the racks): down it goes
			setState(GROUND);
			groundTicks = 0;
			return;
		}
		if (flinchIn > 0) flinchIn--;
		if (exposure() >= FLINCH_LIGHT && path.isEmpty() && flinchIn == 0) {
			flinch(level);
		}
		if (leaving) {
			if (nearest(level, 12) == null && !Stowaway.seenByAnyone(level, this.blockPosition())) {
				this.discard();
				return;
			}
		}
		if (!path.isEmpty()) {
			creep(level);
			return;
		}
		Player target = cooldown > 0 || leaving ? null : target(level);
		if (target == null) {
			if (!leaving && this.random.nextInt(600) == 0) this.playSound(TAP, 0.35F, 0.9F + this.random.nextFloat() * 0.2F);
			return;
		}
		if (perch != null && dropAt != null && this.blockPosition().equals(perch)) {
			// lying in wait over the aisle: the player coming on toward the spot starts the rattle
			face(dropAt);
			double d = flat(target.position(), Vec3.atBottomCenterOf(dropAt));
			Vec3 v = target.getKnownMovement();
			Vec3 to = Vec3.atBottomCenterOf(dropAt).subtract(target.position());
			boolean coming = v.x * to.x + v.z * to.z > 0.01 || d < 2.5;
			if (d <= TRIGGER && coming && Math.abs(target.getY() - dropAt.getY()) < 2) {
				startRattle(level);
				return;
			}
		}
		// in place over an aisle with the player on their way to it: stay
		boolean waiting = perch != null && dropAt != null && this.blockPosition().equals(perch)
				&& flat(target.position(), Vec3.atBottomCenterOf(dropAt)) < 12;
		if (--planIn <= 0 && !waiting) {
			planIn = 30 + this.random.nextInt(20);
			plan(level, target);
		}
	}

	/** Picks a rack-top cell over the aisle ahead of the player and sets off for it. */
	private void plan(ServerLevel level, Player target) {
		Map<BlockPos, BlockPos> from = reach(level, this.blockPosition(), 24, 900);
		Vec3 look = target.getLookAngle().multiply(1, 0, 1);
		Vec3 v = target.getKnownMovement().multiply(1, 0, 1);
		Vec3 dir = v.lengthSqr() > 0.002 ? v.normalize() : look.lengthSqr() > 0.01 ? look.normalize() : Vec3.ZERO;
		Vec3 ahead = target.position().add(dir.scale(7));
		BlockPos best = null, bestDrop = null;
		double bestScore = Double.MAX_VALUE;
		for (BlockPos c : from.keySet()) {
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos floor = dropFloor(level, c, d);
				if (floor == null || light(level, c) >= FLINCH_LIGHT) continue;
				double fromPlayer = flat(target.position(), Vec3.atBottomCenterOf(floor));
				if (fromPlayer < TRIGGER + 1) continue;   // never right over them: they'd get no tell
				double score = flat(ahead, Vec3.atBottomCenterOf(floor)) + 0.15 * Math.sqrt(c.distSqr(this.blockPosition()));
				if (score < bestScore) {
					bestScore = score;
					best = c;
					bestDrop = floor;
				}
			}
		}
		if (best == null || bestScore > 14) return;
		if (best.equals(perch) && bestDrop.equals(dropAt)) return;
		perch = best;
		dropAt = bestDrop;
		path.clear();
		path.addAll(trace(from, best));
	}

	/** One tick along the rack tops toward the next cell (a leap over an aisle goes faster). */
	private void creep(ServerLevel level) {
		BlockPos next = path.peek();
		Vec3 at = this.position();
		Vec3 to = Vec3.atBottomCenterOf(next);
		Vec3 delta = to.subtract(at);
		double len = delta.length();
		double speed = len > 1.6 ? LEAP : CREEP;
		if (len <= speed) {
			this.setPos(to);
			path.poll();
			if (len > 1.6) this.playSound(CREAK, 0.8F, 0.8F);
		} else {
			this.setPos(at.add(delta.scale(speed / len)));
		}
		face(next);
		if (--creakIn <= 0) {
			creakIn = 12 + this.random.nextInt(10);
			this.playSound(CREAK, 0.45F, 0.85F + this.random.nextFloat() * 0.3F);
		}
	}

	private void startRattle(ServerLevel level) {
		setState(RATTLING);
		rattle = RATTLE;
		rattles++;
		this.playSound(RATTLE_SOUND, 1.4F, 0.95F + this.random.nextFloat() * 0.1F);
	}

	private void rattling(ServerLevel level) {
		this.setDeltaMovement(Vec3.ZERO);
		if (dropAt == null) {
			setState(PERCHED);
			return;
		}
		face(dropAt);
		// dust shaken off the top shelf drifts down over the spot
		if (this.tickCount % 2 == 0) {
			BlockPos over = dropAt.above(Math.max(1, this.blockPosition().getY() - dropAt.getY()));
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.GRAVEL.defaultBlockState()),
					over.getX() + 0.5, over.getY() - 0.05, over.getZ() + 0.5, 2, 0.45, 0.02, 0.45, 0);
		}
		if (exposure() >= FLINCH_LIGHT) {
			flinch(level);
			return;
		}
		if (--rattle > 0) return;
		Player target = target(level);
		Vec3 spot = Vec3.atBottomCenterOf(dropAt);
		if (target == null || flat(target.position(), spot) > COMMIT || Math.abs(target.getY() - dropAt.getY()) > 2) {
			// they stopped or turned back: it stays up, and tries elsewhere later
			aborts++;
			cooldown = COOLDOWN / 3;
			perch = null;
			setState(PERCHED);
			return;
		}
		drop(level, target);
	}

	/** Falls toward the player: aimed where they will be when it lands, kept near the spot. */
	private void drop(ServerLevel level, Player target) {
		Vec3 spot = Vec3.atBottomCenterOf(dropAt);
		// it swings off the edge: the fall starts with all of it out over the aisle, clear of the shelving
		this.setPos(spot.x, this.getY(), spot.z);
		double h = Math.max(1, this.getY() - dropAt.getY());
		int ticks = Mth.clamp((int) Math.round(Math.sqrt(2 * h / 0.08)), 6, 14);
		// where they'll be when it lands, kept over the aisle near the spot
		Vec3 aim = target.position().add(target.getKnownMovement().multiply(ticks, 0, ticks));
		Vec3 off = aim.subtract(spot).multiply(1, 0, 1);
		if (off.length() > COMMIT) aim = spot.add(off.normalize().scale(COMMIT));
		Vec3 v = aim.subtract(this.position()).multiply(1.0 / ticks, 0, 1.0 / ticks);
		setState(DROPPING);
		dropTicks = 0;
		drops++;
		cooldown = COOLDOWN;
		perch = null;
		path.clear();
		this.setDeltaMovement(v.x, 0, v.z);
		this.playSound(DROP_SOUND, 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
	}

	private void dropping(ServerLevel level) {
		// it starts standing on the shelf: only a landing after it has left it counts
		if (++dropTicks < 2 || !this.onGround()) {
			// keep the aim through the fall (vanilla drag would cut it short)
			Vec3 v = this.getDeltaMovement();
			this.setDeltaMovement(v.x / 0.91, v.y, v.z / 0.91);
			return;
		}
		this.playSound(LAND, 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
		Player hit = null;
		landedAt = this.position();
		Player near = nearest(level, 16);
		landedMiss = near == null ? -1 : flat(near.position(), this.position());
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
			if (flat(p.position(), this.position()) <= LAND_HIT && Math.abs(p.getY() - this.getY()) < 2.2) hit = p;
		}
		if (hit != null) {
			Player victim = hit;
			// it lands on head and shoulders
			if (Damage.aimed(() -> victim.hurtServer(level, this.damageSources().mobAttack(this), DROP_DAMAGE), Damage.Kind.BLUNT,
					BodyPart.HEAD, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM)) hits++;
		}
		this.setDeltaMovement(Vec3.ZERO);
		setState(GROUND);
		groundTicks = 0;
		swipeIn = 0;
	}

	private void ground(ServerLevel level) {
		if (top(level, this.blockPosition())) {
			// on a rack top already (it fell short, or was put there): it is home
			cooldown = Math.max(cooldown, COOLDOWN);
			setState(PERCHED);
			return;
		}
		groundTicks++;
		if (groundTicks < 14) {
			// sprawled from the fall: a moment to get away
			this.getNavigation().stop();
			return;
		}
		Player target = target(level);
		if (swipeIn > 0) {
			this.getNavigation().stop();
			if (target != null) this.getLookControl().setLookAt(target, 30, 30);
			if (--swipeIn == 0 && target != null && this.distanceTo(target) <= 2.4 && this.hasLineOfSight(target)) {
				this.doHurtTarget(level, target);
			}
			return;
		}
		boolean lit = exposure() >= FLINCH_LIGHT;
		if (groundTicks > GROUND_TIME || target == null || this.distanceTo(target) > 10 || lit) {
			if (lit && flinchIn == 0) {
				recoil(level);
				flinchIn = 30;
			}
			if (flinchIn > 0) flinchIn--;
			if (leaving) {
				// on foot and away: gone once nobody is near or looking
				if (nearest(level, 12) == null && !Stowaway.seenByAnyone(level, this.blockPosition())) this.discard();
				return;
			}
			climb(level);
			return;
		}
		if (this.distanceTo(target) <= 2.0 && this.hasLineOfSight(target) && groundTicks > 20) {
			swipeIn = SWIPE_WINDUP;
			level.broadcastEntityEvent(this, SWIPE_EVENT);
			this.playSound(SWIPE, 1.0F, 1.0F);
			return;
		}
		if (this.tickCount % 10 == 0) this.getNavigation().moveTo(target, 1.0);
	}

	/** Goes back up the nearest rack: a scramble up its side onto the top. */
	private void climb(ServerLevel level) {
		this.getNavigation().stop();
		BlockPos here = this.blockPosition();
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (BlockPos c : BlockPos.betweenClosed(here.offset(-6, 0, -6), here.offset(6, 7, 6))) {
			if (c.getY() <= here.getY() || !top(level, c) || light(level, c) >= FLINCH_LIGHT) continue;
			double d = c.distSqr(here);
			if (d < bestD) {
				bestD = d;
				best = c.immutable();
			}
		}
		if (best == null) {
			// nowhere up here: off it goes on foot, and away once nobody sees it
			leaving = true;
			groundTicks = 0;
			Player p = nearest(level, 16);
			if (p != null) {
				Vec3 away = this.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(16);
				this.getNavigation().moveTo(this.getX() + away.x, this.getY(), this.getZ() + away.z, 1.0);
			}
			if (p == null && !Stowaway.seenByAnyone(level, here)) this.discard();
			return;
		}
		climbFrom = this.position();
		climbTo = Vec3.atBottomCenterOf(best);
		climbTicks = 0;
		setState(CLIMBING);
		this.playSound(CREAK, 1.0F, 0.75F);
	}

	private void climbing(ServerLevel level) {
		if (climbFrom == null || climbTo == null) {
			setState(GROUND);
			return;
		}
		int n = 14;
		climbTicks++;
		double t = Math.min(1, climbTicks / (double) n);
		// straight up the face first, then over onto the top
		double up = Math.min(1, t * 1.6), across = Math.max(0, (t - 0.4) / 0.6);
		this.setPos(climbFrom.x + (climbTo.x - climbFrom.x) * across, climbFrom.y + (climbTo.y - climbFrom.y) * up,
				climbFrom.z + (climbTo.z - climbFrom.z) * across);
		this.setDeltaMovement(Vec3.ZERO);
		face(BlockPos.containing(climbTo));
		if (t >= 1) {
			cooldown = Math.max(cooldown, COOLDOWN);
			perch = null;
			setState(PERCHED);
		}
	}

	/** Light on it up on the racks: it jerks back and creeps off away from the light. */
	private void flinch(ServerLevel level) {
		flinchIn = 30;
		recoil(level);
		cooldown = Math.max(cooldown, COOLDOWN / 2);
		perch = null;
		dropAt = null;
		if (state() == RATTLING) setState(PERCHED);
		Map<BlockPos, BlockPos> from = reach(level, this.blockPosition(), 20, 700);
		BlockPos best = null;
		double bestD = -1;
		Player p = nearest(level, 24);
		Vec3 threat = p != null ? p.position() : this.position();
		for (BlockPos c : from.keySet()) {
			if (light(level, c) > Vitals.DARK_LIGHT) continue;
			double d = flat(threat, Vec3.atBottomCenterOf(c));
			if (d > bestD) {
				bestD = d;
				best = c;
			}
		}
		path.clear();
		if (best == null || bestD < 6) {
			leaving = true;
			return;
		}
		path.addAll(trace(from, best));
	}

	private void recoil(ServerLevel level) {
		recoils++;
		level.broadcastEntityEvent(this, RECOIL_EVENT);
		this.playSound(RECOIL, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
	}

	/** Its long fingers rake the arms or the torso. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.CUT, BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.isAlive() && (state() == PERCHED || state() == RATTLING)) flinch(level);
		return hurt;
	}

	/** The nearest survival player in reach in a district without power, or null: it never drops into a lit aisle. */
	private @Nullable Player target(ServerLevel level) {
		Player best = null;
		double bestD = 24 * 24;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || !this.canAttack(p)) continue;
			if (level.dimension().equals(Level1.LEVEL) && Level1Power.get(level).powered(level, p.getBlockX(), p.getBlockZ())) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	private @Nullable Player nearest(ServerLevel level, double range) {
		Player best = null;
		double bestD = range * range;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive()) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	private void face(BlockPos c) {
		double dx = c.getX() + 0.5 - this.getX(), dz = c.getZ() + 0.5 - this.getZ();
		if (dx * dx + dz * dz < 0.01) return;
		float yaw = (float) (Mth.atan2(dz, dx) * (180F / Math.PI)) - 90F;
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
		this.setYHeadRot(yaw);
	}

	static double flat(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	@Override
	public boolean isPushable() {
		return state() == GROUND && super.isPushable();
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Down", state() == GROUND || state() == DROPPING);
	}

	@Override
	public void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setState(input.getBooleanOr("Down", false) ? GROUND : PERCHED);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == SWIPE_EVENT) this.swipeAnimationState.start(this.tickCount);
		else if (id == RECOIL_EVENT) this.recoilAnimationState.start(this.tickCount);
		else super.handleEntityEvent(id);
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
	protected void playStepSound(BlockPos pos, BlockState blockState) {
		this.playSound(TAP, 0.3F, 1.1F);
	}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte s = state();
			boolean still = !this.walkAnimation.isMoving();
			this.perchAnimationState.animateWhen(s == PERCHED && still, this.tickCount);
			this.rattleAnimationState.animateWhen(s == RATTLING, this.tickCount);
			this.dropAnimationState.animateWhen(s == DROPPING || s == CLIMBING, this.tickCount);
			if (this.swipeAnimationState.isStarted() && this.swipeAnimationState.getTimeInMillis(this.tickCount) > 600) this.swipeAnimationState.stop();
			if (this.recoilAnimationState.isStarted() && this.recoilAnimationState.getTimeInMillis(this.tickCount) > 600) this.recoilAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (STATE.equals(accessor)) this.setNoGravity(state() == PERCHED || state() == RATTLING || state() == CLIMBING);
		super.onSyncedDataUpdated(accessor);
	}

	// ---- natural spawning ----

	/** Whether the player would see a cell: in their view and a clear line to it. */
	static boolean seen(Player player, BlockPos c) {
		return Stowaway.seen(player, c);
	}

	public static final int PERIOD = 600, CAP = 1;
	public static final float CHANCE = 0.35F;
	/** Spawned this far from the player, on a rack top out of their sight. */
	public static final int NEAR = 16, FAR = 32;
	/** Not near where the player came down. */
	public static final double FROM_ARRIVAL = 32;

	static void registerSpawns() {
		Level1Spawner.register(new Level1Spawner.Rule() {
			@Override
			public EntityType<?> type() {
				return BackroomsEntities.SHELF_CRAWLER;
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
			public double fromArrival() {
				return FROM_ARRIVAL;
			}

			@Override
			public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
				return random.nextFloat() < CHANCE && spawnNear(level, player, random) != null;
			}
		});
	}

	/** Whether one may lie at rack-top cell C: Level 1, a racks district without power, a dark top. */
	public static boolean ground(ServerLevel level, BlockPos c) {
		if (!level.dimension().equals(Level1.LEVEL)) return false;
		Level1Layout l = Level1.layout(level);
		int dx = Level1Layout.district(c.getX()), dz = Level1Layout.district(c.getZ());
		if (l.kind(dx, dz) != Level1Layout.Kind.RACKS || Level1Power.get(level).powered(l, dx, dz)) return false;
		return top(level, c) && light(level, c) <= Vitals.DARK_LIGHT;
	}

	/** Places one on a dark rack top 16-32 blocks off, out of the player's sight; null if there is none. */
	public static @Nullable ShelfCrawler spawnNear(ServerLevel level, ServerPlayer player, RandomSource random) {
		Level1Layout l = Level1.layout(level);
		for (int i = 0; i < 40; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = NEAR + random.nextDouble() * (FAR - NEAR);
			int x = Mth.floor(player.getX() + Math.cos(a) * r), z = Mth.floor(player.getZ() + Math.sin(a) * r);
			if (!l.rack(x, z)) continue;
			int shelves = l.rackTop(Level1Layout.district(x), Level1Layout.district(z));
			BlockPos c = new BlockPos(x, l.floorY(x, z) + shelves + 1, z);
			if (!ground(level, c) || seen(player, c)) continue;
			ShelfCrawler s = BackroomsEntities.SHELF_CRAWLER.create(level, EntitySpawnReason.NATURAL);
			if (s == null) return null;
			s.snapTo(x + 0.5, c.getY(), z + 0.5, random.nextFloat() * 360, 0);
			s.finalizeSpawn(level, level.getCurrentDifficultyAt(c), EntitySpawnReason.NATURAL, null);
			s.setState(PERCHED);
			level.addFreshEntity(s);
			return s;
		}
		return null;
	}

	/** Puts one on rack-top cell C (the QA). */
	public static @Nullable ShelfCrawler place(ServerLevel level, BlockPos c) {
		ShelfCrawler s = BackroomsEntities.SHELF_CRAWLER.create(level, EntitySpawnReason.COMMAND);
		if (s == null) return null;
		s.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
		s.setState(PERCHED);
		s.setPersistenceRequired();
		level.addFreshEntity(s);
		return s;
	}
}
