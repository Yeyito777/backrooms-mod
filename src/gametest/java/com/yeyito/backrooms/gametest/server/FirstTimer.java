package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.Level0Exits;
import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.FreightLiftBlockEntity;
import com.yeyito.backrooms.block.level1.FreightSignBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.MountedBlock;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A first-timer playing Level 1 from the arrival to the freight lift, for the play-through (sound lane): a scripted
 * player who knows only what a new player knows and sees only what a player would see, walking at a player's pace
 * through the real world, with sanity, creatures and loot all running as they do in the game.
 *
 * <p>What it knows: nothing of the layout. It reads the note by where it lands (the freight lift's: follow the
 * FREIGHT arrows), and every note it finds after (one of them says fuses can be pulled back out of a breaker). What it
 * sees: things in line of sight within 40 blocks when they stand in light (light over 5 around them), the amber
 * beacons on a lift's roof from 64, anything within 7 blocks in the dark. What it does, in order: gets away from
 * something hurting it (back to the nearest light it knows, sprinting); picks up a note it sees; when sanity is under
 * 0.3 goes back to light and waits there until it is 0.7; with the lift known and enough fuses, fuses the lift's box,
 * throws it, calls the car, gets in; goes through the containers it can see (3 s each); with the lift known but short
 * of fuses and the spare-fuses note read, pulls fuses from a lit district it knows; lights the district it is in when
 * its sanity runs low and it can spare the fuses; follows the last FREIGHT arrow it saw; otherwise wanders toward
 * districts it hasn't been to.
 *
 * <p>Moves by teleporting a walking step each tick (0.215 blocks, 4.3 blocks a second; 3 in the dark, where people
 * creep; sprinting 0.28) along an A* path over the floor, so the server sees it walk. At a person's pace, not a
 * bot's: it stops for a couple of seconds every 12 s of walking to look around, takes 5 s over a container and 8 s
 * over a note. Call {@link #tick} once a server tick; {@link #done} once it has
 * left, died or run out of time. {@link #log} holds the timeline; {@link #summary} the numbers.
 */
public final class FirstTimer {
	public static final double WALK = 0.215, SPRINT = 0.28, CREEP = 0.15;
	/** Human pace: seconds to go through a container, to read a note, and how often (s) and how long (s) it stops to look around. */
	static final int LOOT_TICKS = 100, READ_TICKS = 160, LOOK_EVERY = 12 * 20, LOOK_FOR = 2 * 20;
	static final int SEE_LIT = 40, SEE_DARK = 7, SEE_BEACON = 64, LIT = Vitals.DARK_LIGHT;

	public record Event(int tick, String what) {
		@Override
		public String toString() {
			return String.format("%2d:%02d %s", tick / 1200, tick / 20 % 60, what);
		}
	}

	private final ServerPlayer p;
	private final ServerLevel level;
	private final Level1Layout l;
	private final RandomSource random;
	private final int limit;
	private final Consumer<Event> onEvent;
	public final List<Event> log = new ArrayList<>();

	private int t, busy, perceived = -100;
	private boolean done, out, dead;
	private String why = "";

	// what it knows
	private final Set<Long> opened = new HashSet<>(), visitedDistricts = new HashSet<>(), litCells = new HashSet<>();
	private final Map<Long, BlockPos> containers = new LinkedHashMap<>(), breakers = new LinkedHashMap<>();
	private BlockPos note, liftCentre, liftBox, liftCall;
	private int[] heading;
	private BlockPos headingFrom;
	private final Set<Long> followed = new HashSet<>();
	private final Set<String> notesRead = new HashSet<>();

	// what it is doing
	private String doing = "arriving";
	private List<long[]> path = new ArrayList<>();
	private int step;
	private double speed = WALK;
	private Runnable arrive;
	private int fleeUntil, restUntil = -1;

	// numbers
	private int containersOpened, fusesFound, darkTicks, hurtTicks, liftSeenAt = -1, fusedAt = -1, restTicks, flees, lit, pulled;
	private float minSanity = 1;
	private double walked;
	private int lastHurtTime, hits, lightFailUntil;
	private float minBlood = Float.MAX_VALUE;

	public FirstTimer(ServerPlayer p, int limitTicks, long seed, Consumer<Event> onEvent) {
		this.p = p;
		this.level = (ServerLevel) p.level();
		this.l = Level1.layout(level);
		this.random = RandomSource.create(seed);
		this.limit = limitTicks;
		this.onEvent = onEvent;
	}

	public boolean done() {
		return done;
	}

	public boolean out() {
		return out;
	}

	public boolean dead() {
		return dead;
	}

	public int ticks() {
		return t;
	}

	public String doing() {
		return doing;
	}

	private void event(String what) {
		Event e = new Event(t, what);
		log.add(e);
		onEvent.accept(e);
	}

	// ---------------------------------------------------------------- the loop

	public void tick() {
		if (done) return;
		t++;
		if (p.isDeadOrDying() || p.isRemoved()) {
			dead = true;
			finish("died (" + (p.getLastDamageSource() == null ? "?" : p.getLastDamageSource().getMsgId()) + ")");
			return;
		}
		if (p.level() != level) {
			out = true;
			finish("left Level 1 for " + p.level().dimension().identifier());
			return;
		}
		if (t >= limit) {
			finish("ran out of time doing: " + doing);
			return;
		}
		float s = Vitals.sanity(p);
		minSanity = Math.min(minSanity, s);
		boolean dark = Vitals.inDark(p);
		if (dark) darkTicks++;
		else litCells.add(key(p.getBlockX(), p.getBlockZ()));
		// hurt: this mod's damage goes to blood and body parts, so watch the hurt animation, not vanilla health
		if (p.hurtTime > lastHurtTime) {
			hits++;
			Entity by = p.getLastHurtByMob();
			float blood = com.yeyito.backrooms.health.Health.body(p).blood;
			event(String.format("hurt by %s (%s), blood %.2f L", by == null ? "?" : by.getType().toShortString(),
					p.getLastDamageSource() == null ? "?" : p.getLastDamageSource().getMsgId(), blood));
			if (fleeUntil < t) flee(by);
		}
		lastHurtTime = p.hurtTime;
		minBlood = Math.min(minBlood, com.yeyito.backrooms.health.Health.body(p).blood);
		if (p.hurtTime > 0) hurtTicks++;
		visitedDistricts.add(Level1Layout.key(Level1Layout.district(p.getBlockX()), Level1Layout.district(p.getBlockZ())));
		if (t % 2400 == 0) {
			Map<String, Integer> near = new java.util.TreeMap<>();
			for (Entity e : level.getEntities((Entity) null, new AABB(p.blockPosition()).inflate(48), e -> e instanceof net.minecraft.world.entity.Mob))
				near.merge(e.getType().toShortString(), 1, Integer::sum);
			event(String.format("[%d, %d] %s; sanity %.2f, health %.1f, fuses %d; within 48: %s", p.getBlockX(), p.getBlockZ(), doing, s, p.getHealth(),
					count(BackroomsItems.FUSE), near));
		}
		if (t % 20 == 5 && dark) carryLight();
		if (t - perceived >= 20) {
			perceived = t;
			perceive();
		}
		if (restUntil >= 0) {
			restTicks++;
			if (s >= 0.7f || t > restUntil || dark) {
				event(String.format("rested to sanity %.2f", s));
				restUntil = -1;
			} else return;
		}
		if (busy > 0) {
			busy--;
			return;
		}
		if (!path.isEmpty()) {
			walk();
			return;
		}
		if (arrive != null) {
			Runnable r = arrive;
			arrive = null;
			r.run();
			return;
		}
		decide(s, dark);
	}

	private void finish(String what) {
		why = what;
		event(what);
		done = true;
	}

	// ---------------------------------------------------------------- deciding

	private void decide(float s, boolean dark) {
		speed = WALK;
		// a note in sight
		if (note != null) {
			BlockPos n = note;
			note = null;
			if (level.getBlockState(n).is(Level0Exits.LOOSE_NOTE) && goNear(n, 1.5, "picking up a note", () -> pickUpNote(n))) return;
		}
		// sanity low: back to the light, rest
		if (s < 0.3f && dark) {
			if (goToLight("sanity " + String.format("%.2f", s) + ": back to the light", 96, () -> {
				restUntil = t + 4800;
				event(String.format("resting in the light at sanity %.2f", Vitals.sanity(p)));
			})) return;
		}
		int fuses = count(BackroomsItems.FUSE);
		// the lift
		if (liftBox != null) {
			BlockState box = level.getBlockState(liftBox);
			if (box.is(Level1Blocks.BREAKER_BOX)) {
				int seated = box.getValue(BreakerBoxBlock.FUSES), need = box.getValue(BreakerBoxBlock.NEED);
				if (box.getValue(BreakerBoxBlock.POWERED)) {
					if (goNear(liftCall, 2.5, "calling the lift", this::callLift)) return;
				} else if (seated + fuses >= need) {
					if (goNear(liftBox, 2.5, "fusing the lift's breaker", this::fuseLift)) return;
				}
			}
		}
		// containers in sight
		BlockPos c = nearestContainer();
		if (c != null && goNear(c, 2.5, "opening a container", () -> open(c))) return;
		// short at the lift: pull fuses from a lit district, if a note said you can
		if (liftBox != null && notesRead.contains("spare_fuses")) {
			BlockPos from = poweredBreaker();
			if (from != null && goNear(from, 2.5, "pulling fuses from a lit district's breaker", () -> pull(from))) return;
		}
		// light where it stands when sanity runs low and it can spare the fuses
		if (s < 0.45f && dark) {
			BlockPos here = breakerOfDistrict(p.getBlockX(), p.getBlockZ());
			if (here != null) {
				BlockState b = level.getBlockState(here);
				int need = b.getValue(BreakerBoxBlock.NEED) - b.getValue(BreakerBoxBlock.FUSES);
				if (!b.getValue(BreakerBoxBlock.POWERED) && fuses >= need && (liftBox == null || fuses - need >= 3)
						&& goNear(here, 2.5, "lighting this district (sanity " + String.format("%.2f", s) + ")", () -> light(here))) return;
			}
		}
		// the lift seen but nothing to do there yet: look for fuses around it
		if (liftCentre != null && heading == null) heading = null;
		// a FREIGHT arrow
		if (heading != null && liftCentre == null) {
			int[] h = heading;
			BlockPos to = headingFrom.offset(h[0] * 28, 0, h[1] * 28);
			heading = null;
			if (goTo(to.getX(), to.getZ(), 6, "following a FREIGHT arrow", null)) return;
		}
		if (liftCentre != null && dist(liftCentre) > 30 && fuses < 3 && containers.isEmpty()) {
			// go back toward the lift and search around it
			if (goTo(liftCentre.getX(), liftCentre.getZ(), 20, "heading back toward the lift", null)) return;
		}
		explore();
	}

	private boolean goToLight(String what, int radius, Runnable then) {
		long[] cell = nearestLit(radius);
		if (cell != null) return route(cell, what, then);
		if (t < lightFailUntil) return false;
		// light remembered from before, nearest first; a cell that can't be reached (or has gone dark: a Hauler, a
		// Linesman) is forgotten, so it is tried once
		List<Long> cells = new ArrayList<>(litCells);
		cells.sort((a, b) -> Double.compare(Math.hypot(keyX(a) - p.getX(), keyZ(a) - p.getZ()), Math.hypot(keyX(b) - p.getX(), keyZ(b) - p.getZ())));
		for (int i = 0; i < Math.min(6, cells.size()); i++) {
			long k = cells.get(i);
			litCells.remove(k);
			if (standLight(keyX(k), keyZ(k)) <= LIT) continue;
			if (goTo(keyX(k), keyZ(k), 1, what + " (remembered)", then)) return true;
		}
		lightFailUntil = t + 1200; // nowhere: carry on for a minute before trying again
		event("no light it can get back to");
		return false;
	}

	private void flee(Entity by) {
		flees++;
		fleeUntil = t + 100;
		path.clear();
		arrive = null;
		busy = 0;
		restUntil = -1;
		speed = SPRINT;
		long[] cell = nearestLit(48);
		if (cell != null && route(cell, "running for the light", null)) {
			speed = SPRINT;
			return;
		}
		if (by != null) {
			Vec3 away = p.position().subtract(by.position()).normalize().scale(20);
			if (goTo((int) (p.getX() + away.x), (int) (p.getZ() + away.z), 6, "running away", null)) speed = SPRINT;
		}
	}

	private void explore() {
		int px = p.getBlockX(), pz = p.getBlockZ();
		double bestScore = -1e9;
		int[] best = null;
		for (int i = 0; i < 24; i++) {
			double a = random.nextDouble() * Math.PI * 2, d = 20 + random.nextDouble() * 22;
			int x = px + (int) (Math.cos(a) * d), z = pz + (int) (Math.sin(a) * d);
			if (!walkable(x, z)) continue;
			double score = random.nextDouble();
			long dk = Level1Layout.key(Level1Layout.district(x), Level1Layout.district(z));
			if (!visitedDistricts.contains(dk)) score += 3;
			if (liftCentre != null) score -= Math.hypot(x - liftCentre.getX(), z - liftCentre.getZ()) / 30.0; // stay near the lift
			if (score > bestScore) {
				bestScore = score;
				best = new int[] {x, z};
			}
		}
		if (best == null || !goTo(best[0], best[1], 3, "wandering", null)) {
			busy = 20; // nowhere to go from here: look around a moment
			doing = "looking around";
		}
	}

	// ---------------------------------------------------------------- doing

	private void pickUpNote(BlockPos n) {
		if (!level.getBlockState(n).is(Level0Exits.LOOSE_NOTE)) return;
		use(n, Direction.UP, false);
		read();
		busy = 100;
	}

	/** Gives every blank note in the inventory its text (as holding it does) and counts the new ones read. */
	private void read() {
		for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
			if (!s.is(BackroomsItems.NOTE)) continue;
			String id = Codex.noteOf(p, s);
			if (notesRead.add(id)) {
				Codex.unlock(p, Codex.NOTES + "/" + id);
				event("read note " + id);
				busy = Math.max(busy, READ_TICKS);
			}
		}
	}

	private void open(BlockPos c) {
		opened.add(c.asLong());
		containers.remove(c.asLong());
		if (!(level.getBlockEntity(c) instanceof RandomizableContainerBlockEntity box)) return;
		hold(null);
		use(c, Direction.UP, false); // opened as a player opens it (the run log sees it), then shut again
		p.closeContainer();
		box.unpackLootTable(p);
		int before = count(BackroomsItems.FUSE);
		List<String> got = new ArrayList<>();
		for (int i = 0; i < box.getContainerSize(); i++) {
			ItemStack s = box.getItem(i);
			if (s.isEmpty()) continue;
			got.add(s.getCount() + " " + s.getItem().toString().replace("backrooms:", "").replace("minecraft:", ""));
			ItemStack copy = s.copy();
			p.getInventory().add(copy);
			box.setItem(i, copy);
		}
		containersOpened++;
		int fuses = count(BackroomsItems.FUSE) - before;
		fusesFound += fuses;
		event("opened " + level.getBlockState(c).getBlock().getName().getString() + ": " + (got.isEmpty() ? "empty" : String.join(", ", got))
				+ (fuses > 0 ? "  [fuses held " + count(BackroomsItems.FUSE) + "]" : ""));
		read();
		busy = Math.max(busy, LOOT_TICKS);
	}

	private void fuseLift() {
		Direction f = level.getBlockState(liftBox).getValue(MountedBlock.FACING);
		int n = 0;
		while (n++ < 4) {
			BlockState b = level.getBlockState(liftBox);
			if (b.getValue(BreakerBoxBlock.FUSES) >= b.getValue(BreakerBoxBlock.NEED) || count(BackroomsItems.FUSE) == 0) break;
			hold(BackroomsItems.FUSE);
			use(liftBox, f, false);
		}
		hold(null);
		use(liftBox, f, false);
		BlockState b = level.getBlockState(liftBox);
		if (b.getValue(BreakerBoxBlock.POWERED)) {
			fusedAt = t;
			event("lift's breaker thrown: the lift has power");
		} else event("lift's breaker has " + b.getValue(BreakerBoxBlock.FUSES) + " of " + b.getValue(BreakerBoxBlock.NEED));
		busy = 60;
	}

	private void callLift() {
		Direction f = level.getBlockState(liftCall).getValue(MountedBlock.FACING);
		hold(null);
		use(liftCall, f, false);
		event("called the lift");
		busy = 30;
		arrive = () -> goTo(liftCentre.getX(), liftCentre.getZ(), 0, "stepping into the car", () -> {
			event("in the car");
			busy = 400;
		});
	}

	private void light(BlockPos box) {
		Direction f = level.getBlockState(box).getValue(MountedBlock.FACING);
		int n = 0;
		while (n++ < 4) {
			BlockState b = level.getBlockState(box);
			if (b.getValue(BreakerBoxBlock.FUSES) >= b.getValue(BreakerBoxBlock.NEED) || count(BackroomsItems.FUSE) == 0) break;
			hold(BackroomsItems.FUSE);
			use(box, f, false);
		}
		hold(null);
		use(box, f, false);
		if (level.getBlockState(box).getValue(BreakerBoxBlock.POWERED)) {
			lit++;
			event("lit a district  [fuses held " + count(BackroomsItems.FUSE) + "]");
		}
		busy = 40;
	}

	private void pull(BlockPos box) {
		Direction f = level.getBlockState(box).getValue(MountedBlock.FACING);
		hold(null);
		BlockState b = level.getBlockState(box);
		if (b.getValue(BreakerBoxBlock.POWERED)) use(box, f, true);
		int n = 0;
		while (n++ < 4 && level.getBlockState(box).getValue(BreakerBoxBlock.FUSES) > 0) use(box, f, true);
		breakers.remove(box.asLong());
		pulled++;
		event("pulled fuses from a breaker  [fuses held " + count(BackroomsItems.FUSE) + "]");
		busy = 60;
	}

	/**
	 * In the dark, a person holds a light if they have one: a flashlight in the off hand (switched on, a battery put in
	 * when flat), else a cracked glowstick. Both are real block light (item/Lights), so they light what it sees and
	 * keep the dark off its sanity while they last.
	 */
	private void carryLight() {
		ItemStack off = p.getOffhandItem();
		if (com.yeyito.backrooms.item.Lights.lit(off)) return;
		lightOn = false;
		var inv = p.getInventory();
		int flash = -1, glow = -1;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack it = inv.getItem(i);
			if (it.is(BackroomsItems.FLASHLIGHT) && flash < 0 && (com.yeyito.backrooms.item.Lights.left(it) > 0 || count(BackroomsItems.BATTERY) > 0)) flash = i;
			if (it.is(BackroomsItems.GLOWSTICK) && glow < 0) glow = i;
		}
		int pick = flash >= 0 ? flash : glow;
		if (pick < 0) return;
		ItemStack it = inv.getItem(pick);
		inv.setItem(pick, off);
		p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, it);
		p.getOffhandItem().use(level, p, InteractionHand.OFF_HAND);
		if (com.yeyito.backrooms.item.Lights.lit(p.getOffhandItem()) && !lightOn) event("took out a " + (flash >= 0 ? "flashlight" : "glowstick"));
		lightOn = com.yeyito.backrooms.item.Lights.lit(p.getOffhandItem());
	}

	private boolean lightOn;

	private void use(BlockPos pos, Direction face, boolean sneak) {
		p.setShiftKeyDown(sneak);
		p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos).add(face.getStepX() * 0.3, face.getStepY() * 0.3, face.getStepZ() * 0.3), face, pos, false));
		p.setShiftKeyDown(false);
	}

	/** Moves a stack of this item to the main hand (or empties the hand). */
	private void hold(Item item) {
		var inv = p.getInventory();
		int sel = inv.getSelectedSlot();
		if (item == null) {
			ItemStack h = inv.getItem(sel);
			if (!h.isEmpty()) {
				inv.setItem(sel, ItemStack.EMPTY);
				if (!inv.add(h)) inv.setItem(sel, h);
			}
			return;
		}
		if (inv.getItem(sel).is(item)) return;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (i != sel && inv.getItem(i).is(item)) {
				ItemStack h = inv.getItem(sel);
				inv.setItem(sel, inv.getItem(i));
				inv.setItem(i, h);
				return;
			}
		}
	}

	private int count(Item item) {
		return p.getInventory().countItem(item);
	}

	// ---------------------------------------------------------------- seeing

	private void perceive() {
		Vec3 eye = p.getEyePosition();
		int px = p.getBlockX(), pz = p.getBlockZ();
		int r = SEE_LIT;
		boolean lookLight = t % 60 < 20;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = px - r; x <= px + r; x++) {
			for (int z = pz - r; z <= pz + r; z++) {
				double dxz = Math.hypot(x + 0.5 - eye.x, z + 0.5 - eye.z);
				if (dxz > r) continue;
				int f = l.floorY(x, z);
				if (!level.isLoaded(m.set(x, f, z))) continue;
				// light the player could come back to
				if (lookLight && dxz < 24 && x % 3 == 0 && z % 3 == 0 && standLight(x, z) > LIT && walkable(x, z) && sees(eye, x + 0.5, f + 1.5, z + 0.5, null)) {
					litCells.add(key(x, z));
				}
				for (int y = f + 1; y <= f + 5; y++) {
					BlockState s = level.getBlockState(m.set(x, y, z));
					if (s.isAir()) continue;
					long k = m.asLong();
					if (s.is(Level0Exits.LOOSE_NOTE)) {
						if (note == null && visible(eye, m, dxz)) note = m.immutable();
					} else if (s.is(Level1Blocks.BREAKER_BOX)) {
						if (!breakers.containsKey(k) && visible(eye, m, dxz)) breakers.put(k, m.immutable());
					} else if (s.is(Level1Blocks.FREIGHT_SIGN)) {
						if (visible(eye, m, dxz)) arrow(m.immutable(), s);
					} else if (s.hasBlockEntity() && !opened.contains(k) && !containers.containsKey(k)) {
						BlockEntity be = level.getBlockEntity(m);
						if (be instanceof RandomizableContainerBlockEntity && visible(eye, m, dxz)) containers.put(k, m.immutable());
					}
				}
			}
		}
		if (liftCentre == null) lookForLift(eye);
	}

	/** The lifts of the sectors around: seen once their roof beacons are in line of sight within 64 blocks. */
	private void lookForLift(Vec3 eye) {
		int dx = Level1Layout.district(p.getBlockX()), dz = Level1Layout.district(p.getBlockZ());
		Set<Long> tried = new HashSet<>();
		for (int i = -2; i <= 2; i++) {
			for (int j = -2; j <= 2; j++) {
				int[] s = l.sector(dx + i, dz + j);
				if (!tried.add(Level1Layout.key(s[2], s[3]))) continue;
				int[] c = Level1Layout.liftCentre(s[2], s[3]);
				double d = Math.hypot(c[0] + 0.5 - eye.x, c[1] + 0.5 - eye.z);
				if (d > SEE_BEACON) continue;
				// beacons sit on the car's roof corners: any of them in sight
				int top = l.ceilingY(c[0], c[1]) - 1;
				for (int[] o : new int[][] {{0, -2}, {0, 2}, {-2, 0}, {2, 0}}) {
					BlockPos b = new BlockPos(c[0] + o[0], top, c[1] + o[1]);
					if (level.getBlockState(b).is(Level1Blocks.WARNING_BEACON) && sees(eye, b.getX() + 0.5, top + 0.5, b.getZ() + 0.5, b)) {
						foundLift(c);
						return;
					}
				}
				if (d < 12) foundLift(c);
			}
		}
	}

	private void foundLift(int[] c) {
		liftCentre = new BlockPos(c[0], l.floorY(c[0], c[1]) + 1, c[1]);
		liftSeenAt = t;
		for (BlockPos b : BlockPos.betweenClosed(c[0] - 5, liftCentre.getY(), c[1] - 5, c[0] + 5, liftCentre.getY() + 4, c[1] + 5)) {
			BlockState s = level.getBlockState(b);
			if (s.is(Level1Blocks.BREAKER_BOX)) liftBox = b.immutable();
			if (s.is(Level1Blocks.LIFT_CALL)) liftCall = b.immutable();
		}
		event(String.format("saw the lift's beacons, %.0f blocks off", dist(liftCentre)) + (liftBox == null ? " (its breaker not found!)" : ""));
	}

	private void arrow(BlockPos at, BlockState s) {
		if (liftCentre != null) return;
		int f = s.getValue(MountedBlock.FACING).get2DDataValue();
		int[] dx = {0, -1, 0, 1}, dz = {1, 0, -1, 0};
		int rx = dz[f], rz = -dx[f];
		boolean right = s.getValue(FreightSignBlock.ARROW) == FreightSignBlock.Arrow.RIGHT;
		int[] h = right ? new int[] {rx, rz} : new int[] {-rx, -rz};
		if (followed.add(at.asLong())) {
			event("saw a FREIGHT arrow pointing " + Direction.getApproximateNearest(h[0], 0, h[1]));
			heading = h;
			headingFrom = at;
		}
	}

	private boolean visible(Vec3 eye, BlockPos pos, double dxz) {
		if (dxz <= SEE_DARK) return sees(eye, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, pos);
		if (dxz > SEE_LIT) return false;
		int light = 0;
		for (Direction d : Direction.values()) light = Math.max(light, level.getMaxLocalRawBrightness(pos.relative(d)));
		return light > LIT && sees(eye, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, pos);
	}

	/** Line of sight to a point, through chain-link and chains. */
	private boolean sees(Vec3 eye, double x, double y, double z, BlockPos target) {
		Vec3 from = eye, to = new Vec3(x, y, z);
		for (int i = 0; i < 4; i++) {
			BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
			if (hit.getType() == HitResult.Type.MISS) return true;
			if (target != null && hit.getBlockPos().equals(target)) return true;
			if (target == null && hit.getLocation().distanceTo(to) < 0.8) return true;
			BlockState s = level.getBlockState(hit.getBlockPos());
			if (!s.is(com.yeyito.backrooms.block.level0.Level0Barriers.CHAIN_LINK_FENCE) && !s.is(net.minecraft.world.level.block.Blocks.IRON_CHAIN)) return false;
			from = hit.getLocation().add(to.subtract(hit.getLocation()).normalize().scale(0.6));
		}
		return false;
	}

	private int standLight(int x, int z) {
		return level.getMaxLocalRawBrightness(new BlockPos(x, l.floorY(x, z) + 2, z));
	}

	private BlockPos nearestContainer() {
		BlockPos best = null;
		double bd = 30;
		for (BlockPos c : containers.values()) {
			double d = dist(c);
			if (d < bd) {
				bd = d;
				best = c;
			}
		}
		return best;
	}

	private BlockPos poweredBreaker() {
		BlockPos best = null;
		double bd = 200;
		for (BlockPos b : breakers.values()) {
			BlockState s = level.getBlockState(b);
			if (!s.is(Level1Blocks.BREAKER_BOX) || b.equals(liftBox) || s.getValue(BreakerBoxBlock.FUSES) == 0) continue;
			double d = dist(b);
			if (d < bd) {
				bd = d;
				best = b;
			}
		}
		return best;
	}

	private BlockPos breakerOfDistrict(int x, int z) {
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		for (BlockPos b : breakers.values())
			if (Level1Layout.district(b.getX()) == dx && Level1Layout.district(b.getZ()) == dz && !b.equals(liftBox)) return b;
		return null;
	}

	private double dist(BlockPos b) {
		return Math.hypot(b.getX() + 0.5 - p.getX(), b.getZ() + 0.5 - p.getZ());
	}

	// ---------------------------------------------------------------- walking

	/** Walk to stand within {@code reach} blocks (eye to the block's centre) of {@code target}. */
	private boolean goNear(BlockPos target, double reach, String what, Runnable then) {
		if (p.getEyePosition().distanceTo(Vec3.atCenterOf(target)) <= reach + 0.3) {
			doing = what;
			then.run();
			return true;
		}
		return goTo(target.getX(), target.getZ(), Math.max(1, (int) Math.floor(reach - 0.6)), what, then);
	}

	/** A path to a walkable cell within {@code slack} blocks of (x, z). */
	private boolean goTo(int x, int z, int slack, String what, Runnable then) {
		List<long[]> found = astar(p.getBlockX(), p.getBlockZ(), x, z, slack);
		if (found == null) return false;
		path = found;
		step = 0;
		doing = what;
		arrive = then;
		return true;
	}

	private boolean route(long[] cell, String what, Runnable then) {
		return goTo((int) cell[0], (int) cell[1], 0, what, then);
	}

	private int walkedTicks;

	private void walk() {
		// a person stops now and then to look around, and creeps where it is dark (unless running)
		if (speed <= WALK && ++walkedTicks % LOOK_EVERY == 0) {
			busy = LOOK_FOR + random.nextInt(LOOK_FOR);
			return;
		}
		double left = speed <= WALK && Vitals.inDark(p) ? CREEP : speed;
		Vec3 at = p.position();
		while (left > 0 && step < path.size()) {
			long[] c = path.get(step);
			if (!walkable((int) c[0], (int) c[1])) { // something closed or fell in the way: plan again from here
				path.clear();
				arrive = null;
				return;
			}
			Vec3 to = new Vec3(c[0] + 0.5, l.floorY((int) c[0], (int) c[1]) + 1, c[1] + 0.5);
			Vec3 d = to.subtract(at);
			double len = Math.hypot(d.x, d.z);
			if (len <= left) {
				at = to;
				left -= len;
				step++;
			} else {
				at = at.add(d.scale(left / len));
				left = 0;
			}
		}
		Vec3 moved = at.subtract(p.position());
		walked += Math.hypot(moved.x, moved.z);
		float yaw = moved.lengthSqr() > 1e-6 ? (float) (Mth.atan2(moved.z, moved.x) * Mth.RAD_TO_DEG) - 90 : p.getYRot();
		p.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0, false);
		p.setSprinting(speed > WALK);
		if (step >= path.size()) {
			path.clear();
			p.setSprinting(false);
		}
	}

	private final Map<Long, Boolean> walkCache = new HashMap<>();
	private int walkCacheAt = -1;

	/** Feet and head clear over a floor you can stand on. */
	boolean walkable(int x, int z) {
		if (walkCacheAt != t / 20) {
			walkCache.clear();
			walkCacheAt = t / 20;
		}
		return walkCache.computeIfAbsent(key(x, z), k -> {
			int f = l.floorY(x, z);
			BlockPos floor = new BlockPos(x, f, z);
			if (!level.isLoaded(floor)) return false;
			BlockPos feet = floor.above(), head = feet.above();
			return !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()
					&& level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
					&& level.getBlockState(head).getCollisionShape(level, head).isEmpty();
		});
	}

	private List<long[]> astar(int sx, int sz, int tx, int tz, int slack) {
		record Node(long key, double f) {}
		PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
		Map<Long, Double> g = new HashMap<>();
		Map<Long, Long> from = new HashMap<>();
		long start = key(sx, sz);
		g.put(start, 0.0);
		open.add(new Node(start, Math.hypot(tx - sx, tz - sz)));
		int expanded = 0, bound = Math.max(96, Math.max(Math.abs(tx - sx), Math.abs(tz - sz)) + 32);
		while (!open.isEmpty() && expanded++ < 120000) {
			Node n = open.poll();
			int x = keyX(n.key), z = keyZ(n.key);
			if (Math.abs(x - tx) <= slack && Math.abs(z - tz) <= slack && (slack > 0 || walkable(x, z))) {
				ArrayDeque<long[]> out = new ArrayDeque<>();
				long k = n.key;
				while (k != start) {
					out.addFirst(new long[] {keyX(k), keyZ(k)});
					k = from.get(k);
				}
				return new ArrayList<>(out);
			}
			double gn = g.get(n.key);
			if (n.f - Math.hypot(tx - x, tz - z) > gn + 1e-9) continue;
			if (Math.abs(x - sx) > bound || Math.abs(z - sz) > bound) continue;
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dz == 0) continue;
					int nx = x + dx, nz = z + dz;
					if (!walkable(nx, nz)) continue;
					if (Math.abs(l.floorY(nx, nz) - l.floorY(x, z)) > 1) continue;
					if (dx != 0 && dz != 0 && (!walkable(x + dx, z) || !walkable(x, z + dz))) continue;
					double ng = gn + (dx != 0 && dz != 0 ? 1.4142 : 1);
					long nk = key(nx, nz);
					if (ng < g.getOrDefault(nk, Double.MAX_VALUE)) {
						g.put(nk, ng);
						from.put(nk, n.key);
						open.add(new Node(nk, ng + Math.hypot(tx - nx, tz - nz)));
					}
				}
			}
		}
		return null;
	}

	/** The nearest walkable lit cell by path, within {@code radius} steps (breadth-first). */
	private long[] nearestLit(int radius) {
		int sx = p.getBlockX(), sz = p.getBlockZ();
		ArrayDeque<long[]> q = new ArrayDeque<>();
		Set<Long> seen = new HashSet<>();
		q.add(new long[] {sx, sz, 0});
		seen.add(key(sx, sz));
		while (!q.isEmpty()) {
			long[] c = q.poll();
			int x = (int) c[0], z = (int) c[1];
			if (c[2] > 0 && standLight(x, z) > LIT && (litCells.contains(key(x, z)) || Math.hypot(x - sx, z - sz) < SEE_LIT)) return c;
			if (c[2] >= radius) continue;
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int nx = x + d[0], nz = z + d[1];
				if (seen.add(key(nx, nz)) && walkable(nx, nz)) q.add(new long[] {nx, nz, c[2] + 1});
			}
		}
		return null;
	}

	static long key(int x, int z) {
		return Level1Layout.key(x, z);
	}

	static int keyX(long k) {
		return Level1Layout.keyX(k);
	}

	static int keyZ(long k) {
		return Level1Layout.keyZ(k);
	}

	// ---------------------------------------------------------------- results

	/** The numbers of the run, one line. */
	public String summary() {
		return String.format("%s after %d:%02d; lift seen at %s, powered at %s; %d containers, %d fuses found, %d pulled from breakers, "
						+ "%d districts lit; %d notes read; walked %.0f blocks over %d districts; %.0f%% of the time in the dark, rested %d s, "
						+ "lowest sanity %.2f; hit %d times (lowest blood %.2f L), fled %d times",
				out ? "OUT" : dead ? "DEAD" : "STUCK", t / 1200, t / 20 % 60, mmss(liftSeenAt), mmss(fusedAt), containersOpened, fusesFound, pulled,
				lit, notesRead.size(), walked, visitedDistricts.size(), 100.0 * darkTicks / Math.max(1, t), restTicks / 20, minSanity, hits, minBlood, flees);
	}

	public Map<String, Object> numbers() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("result", out ? "out" : dead ? "dead" : "stuck");
		m.put("why", why);
		m.put("seconds", t / 20);
		m.put("liftSeen", liftSeenAt < 0 ? -1 : liftSeenAt / 20);
		m.put("liftPowered", fusedAt < 0 ? -1 : fusedAt / 20);
		m.put("containers", containersOpened);
		m.put("fusesFound", fusesFound);
		m.put("pulled", pulled);
		m.put("lit", lit);
		m.put("notes", notesRead.size());
		m.put("walked", (int) walked);
		m.put("districts", visitedDistricts.size());
		m.put("darkShare", Math.round(100.0 * darkTicks / Math.max(1, t)));
		m.put("rested", restTicks / 20);
		m.put("minSanity", Math.round(minSanity * 100) / 100.0);
		m.put("hits", hits);
		m.put("minBlood", minBlood == Float.MAX_VALUE ? -1 : Math.round(minBlood * 100) / 100.0);
		m.put("flees", flees);
		return m;
	}

	private static String mmss(int ticks) {
		return ticks < 0 ? "never" : String.format("%d:%02d", ticks / 1200, ticks / 20 % 60);
	}

	public List<Entity> nearbyEnemies() {
		return level.getEntities((Entity) null, new AABB(p.blockPosition()).inflate(16), e -> e instanceof Enemy);
	}
}
