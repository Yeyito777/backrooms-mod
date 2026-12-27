package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.ValveWheelBlock;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.entity.Stoker;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Corpses;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Stoker's behaviour read off the server, in one Level 2 sector: natural spawning (only once a line is not as the
 * sector started, on that line's route 20-64 blocks off and out of sight; never for a creative player); it walks the
 * line rapping the pipe, turns the valve back over {@link Stoker#TURN_TICKS} and leaves; a player at the wheel keeps
 * it off and it gives the line up; a chained wheel it rattles and leaves; someone in the line's stash room keeps it
 * from shutting the door on them; struck, it heaves and brings the key down (blunt, not deadly from full, but enough
 * blows kill through the health model); killed by a player, it drops the valve chain.
 */
public class StokerTests {
	// PlumberTests shuts every line in sectors (2,1) and (3,1). Do not run the valve test alongside it.
	@GameTest(environment = "backrooms-gametest:stoker", maxTicks = 7000)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout lay = Level2Pressure.layout(l);
		// a sector with one line live at the start, so turning one more on leaves the boiler shut (it comes only then)
		Level2Layout.Sector found = lay.sector(2, 1);
		for (int k = 0; k < 20; k++) {
			Level2Layout.Sector t = lay.sector(2 + k, 1);
			int live = 0;
			for (int i = 0; i < 3; i++) if (t.lines[i].startsLive) live++;
			if (live == 1) {
				found = t;
				break;
			}
		}
		final Level2Layout.Sector s = found;
		Level2Pressure pr = Level2Pressure.get(l);
		// a line that starts dead (one always does): the player has turned it live
		int L = -1;
		for (int i = 0; i < 3; i++) if (!s.lines[i].startsLive && L < 0) L = i;
		c.check(L >= 0, "stoker: a line that starts dead");
		final int line = L < 0 ? 0 : L;
		int[] mid = s.boilerCentre();
		Headless.loadChunks(l, mid[0], mid[1], 80);
		for (int i = 0; i < 3; i++) pr.set(s, i, s.lines[i].startsLive, s.lines[i].startsLive ? Level2Pressure.FULL : 0);

		BlockPos wheel = Level2Pressure.wheel(s, line), stand = Stoker.standAt(l, s, line);
		int[][] route = Level2Layout.route(s, line);
		BlockPos far = farSpot(lay, s, route, wheel);
		ServerPlayer[] p = {Headless.player(helper, l, far.getX() + 0.5, far.getY(), far.getZ() + 0.5)};

		// ---- natural spawning: from where the player stands, onto the changed line ----
		RandomSource rnd = RandomSource.create(5);
		c.check(Stoker.spawnFor(l, p[0], rnd) == null, "stoker: no line turned, nothing to put right, no Stoker");
		pr.set(s, line, true, Level2Pressure.FULL);
		int placed = 0, good = 0;
		String bad = "";
		for (int i = 0; i < 20; i++) {
			Stoker st = Stoker.spawnFor(l, p[0], rnd);
			if (st == null) continue;
			placed++;
			double d = Math.hypot(st.getX() - p[0].getX(), st.getZ() - p[0].getZ());
			boolean onRoute = false;
			for (int[] n : route) if (Math.abs(n[0] + 0.5 - st.getX()) < 0.01 && Math.abs(n[1] + 0.5 - st.getZ()) < 0.01) onRoute = true;
			boolean ok = st.line() == line && onRoute && d >= 20 && d <= 64 && !Burnout.seen(p[0], st.blockPosition());
			if (ok) good++;
			else bad = "line " + st.line() + " at " + String.format("%.0f", d) + " blocks, on route " + onRoute;
			st.discard();
		}
		c.check(placed > 0 && good == placed, "stoker: natural spawning puts it on the turned line's pipe 20-64 blocks off, out of sight (" + good + "/" + placed
				+ (bad.isEmpty() ? "" : "; " + bad) + ")");
		p[0].setGameMode(GameType.CREATIVE);
		c.check(Stoker.spawnFor(l, p[0], rnd) == null, "stoker: never for a creative player");
		p[0].setGameMode(GameType.SURVIVAL);

		// ---- the work: from three nodes back along the line it walks to the wheel, rapping, and turns it back ----
		Stoker[] st = {null};
		int[] t = {0, 0, 0};   // ticks, ticks seen turning, taps when it got there
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> l.isPositionEntityTicking(wheel) && l.isPositionEntityTicking(nodeAt(lay, route, 3)), ready -> {
			c.check(ready, "stoker: the line is loaded and ticking");
			st[0] = summon(l, nodeAt(lay, route, Math.max(0, route.length - 4)));
			st[0].assign(s, line);
		}).waitFor(1200, () -> {
			t[0]++;
			if (st[0].mode() == Stoker.TURNING) t[1]++;
			return !pr.live(s, line);
		}, turned -> {
			c.check(turned && st[0].turnedBack == 1, "stoker: it walks the line to the wheel and turns it back (" + t[0] + " ticks)");
			c.check(st[0].taps >= 3, "stoker: it raps the pipe as it walks (" + st[0].taps + " raps)");
			c.check(t[1] >= Stoker.TURN_TICKS - 2, "stoker: the turn takes its time (" + t[1] + " ticks at the wheel)");
			c.check(st[0].position().distanceTo(Vec3.atBottomCenterOf(stand)) < 1.6, "stoker: it stands at the wheel to turn it");
		}).waitFor(40, () -> st[0].mode() == Stoker.LEAVING, left -> c.check(left, "stoker: nothing left to set right, it leaves"))
				.waitFor(60, () -> {
					BlockState w = l.getBlockState(wheel);
					return w.is(Level2Blocks.VALVE_WHEEL) && !w.getValue(ValveWheelBlock.OPEN);
				}, shut -> c.check(shut, "stoker: the wheel shows shut"));

		// ---- watched down the tunnel it stands silent; looked away from, it goes on ----
		double[] at = new double[3];
		int[] tapsBefore = {0};
		BlockPos approach = nodeAt(lay, route, Math.max(0, route.length - 4));
		steps.then(() -> {
			pr.set(s, line, true, Level2Pressure.FULL);
			st[0].discard();
			// Start on the stretch just walked. It can take longer to wade out of a sump.
			st[0] = summon(l, approach);
			st[0].assign(s, line);
			// Look back down the same tunnel. Two nodes on may be around a corner.
			BlockPos w = nodeAt(lay, route, Math.max(0, route.length - 3));
			move(p[0], l, w);
			p[0].lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, st[0].position().add(0, 1.2, 0));
			p[0].setYHeadRot(p[0].getYRot());
			c.check(Burnout.seen(p[0], st[0].blockPosition()), "stoker: the watcher sees the Stoker");
		}).idle(30).then(() -> {
			at[0] = st[0].getX();
			at[2] = st[0].getZ();
			tapsBefore[0] = st[0].taps;
		}).idle(80).then(() -> {
			double moved = Math.hypot(st[0].getX() - at[0], st[0].getZ() - at[2]);
			c.check(st[0].mode() == Stoker.WAITING && moved < 0.5 && st[0].taps == tapsBefore[0],
					"stoker: watched down the tunnel it stands silent (moved " + String.format("%.1f", moved) + ", raps " + (st[0].taps - tapsBefore[0]) + ")");
			p[0].setYRot(p[0].getYRot() + 180);
			p[0].setYHeadRot(p[0].getYRot());
		}).waitFor(lay.flooded(approach.getX(), approach.getZ()) ? 1200 : 200,
				() -> Math.hypot(st[0].getX() - at[0], st[0].getZ() - at[2]) > 2 && st[0].taps > tapsBefore[0],
				went -> c.check(went, "stoker: looked away from, it walks on rapping"));

		// ---- a player at the wheel keeps it off: it waits, then gives the line up ----
		int[] waited = {0};
		steps.then(() -> {
			pr.set(s, line, true, Level2Pressure.FULL);
			move(p[0], l, wheelSide(l, s, line));
			// facing the wheel, the Stoker coming up behind (it walks only unwatched)
			p[0].lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(wheel));
			p[0].setYHeadRot(p[0].getYRot());
		}).waitFor(Stoker.WAIT_MAX + 900, () -> {
			if (st[0].mode() == Stoker.WAITING) waited[0]++;
			return st[0].guardedOff > 0;
		}, gave -> {
			c.check(waited[0] > 40, "stoker: with a player at the wheel it stands and waits (" + waited[0] + " ticks)");
			c.check(gave && pr.live(s, line), "stoker: and gives the line up, leaving it as the player set it");
		});

		// ---- a chained wheel: rattled, left alone ----
		steps.then(() -> {
			st[0].discard();
			move(p[0], l, far);
			l.setBlock(wheel, l.getBlockState(wheel).setValue(ValveWheelBlock.CHAINED, true), 3);
			st[0] = summon(l, stand);
			st[0].assign(s, line);
		}).waitFor(300, () -> st[0].rattled > 0 && st[0].mode() == Stoker.LEAVING, gave -> {
			c.check(gave && pr.live(s, line), "stoker: a chained wheel it rattles and leaves be (rattled " + st[0].rattled + ")");
			l.setBlock(wheel, l.getBlockState(wheel).setValue(ValveWheelBlock.CHAINED, false), 3);
		});

		// ---- someone in the line's stash room: it won't shut the door on them ----
		Level2Layout.Door door = null;
		for (Level2Layout.Door d : s.doors) if (d.line() == line) door = d;
		if (door != null) {
			final Level2Layout.Door dd = door;
			int[] held = {0};
			steps.then(() -> {
				st[0].discard();
				move(p[0], l, new BlockPos(dd.x(), lay.floorY(dd.x(), dd.z()) + 1, dd.z()));
				st[0] = summon(l, stand);
				st[0].assign(s, line);
			}).waitFor(120, () -> {
				if (st[0].mode() == Stoker.WAITING) held[0]++;
				return !pr.live(s, line);
			}, shut -> c.check(!shut && held[0] > 60, "stoker: with someone at the line's stash door it waits rather than shut it on them"));
		}

		// ---- struck: it heaves, then brings the key down; not deadly from full ----
		float[][] body = new float[1][];
		float[] hp = {0};
		int[] heave = {0};
		steps.then(() -> {
			st[0].discard();
			pr.set(s, line, true, Level2Pressure.FULL);
			st[0] = summon(l, stand);
			st[0].assign(s, line);
			move(p[0], l, stand.relative(dirAway(s, line), 2));
		}).idle(5).then(() -> {
			body[0] = body(p[0]);
			hp[0] = p[0].getHealth();
			st[0].hurtServer(l, l.damageSources().playerAttack(p[0]), 1.0F);
		}).waitFor(200, () -> {
			if (st[0].mode() == Stoker.SWINGING) heave[0]++;
			// the player stands still at arm's length
			p[0].teleportTo(l, st[0].getX() + 1.6 * dx(s, line), p[0].getY(), st[0].getZ() + 1.6 * dz(s, line), Set.of(), p[0].getYRot(), 0, false);
			return st[0].blows > 0;
		}, hit -> {
			c.check(heave[0] >= Stoker.WINDUP - 2, "stoker: struck, it heaves the key up first (" + heave[0] + " ticks)");
			float[] b1 = body(p[0]);
			String hurt = "";
			boolean wrong = false;
			for (BodyPart bp : BodyPart.values()) {
				if (b1[bp.ordinal()] >= body[0][bp.ordinal()]) continue;
				hurt += (hurt.isEmpty() ? "" : ", ") + bp;
				if (bp != BodyPart.HEAD && bp != BodyPart.TORSO && bp != BodyPart.LEFT_ARM && bp != BodyPart.RIGHT_ARM) wrong = true;
			}
			c.check(hit && !hurt.isEmpty() && !wrong, "stoker: then the key comes down on the head, chest or an arm (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
			c.check(p[0].isAlive(), "stoker: one blow is not deadly from full (" + hp[0] + " -> " + p[0].getHealth() + ")");
		});

		// ---- enough blows kill (the health model lets its hit kill) ----
		int[] blows = {0};
		steps.waitFor(3000, () -> {
			if (p[0].isAlive() && st[0].doHurtTarget(l, p[0])) blows[0]++;
			return !p[0].isAlive();
		}, dead -> c.check(dead && blows[0] >= 3, "stoker: its blows can kill (dead after " + blows[0] + " blows)"));

		// ---- killed by a player: the valve chain ----
		steps.then(() -> {
			// The body drifts down a flooded line and can later block the Plumber's walk.
			l.getEntities(EntityTypes.MANNEQUIN, m -> {
				var corpse = Corpses.data(m);
				return corpse != null && corpse.owner.equals(p[0].getUUID());
			}).forEach(Entity::discard);
			Headless.leave(p[0]);
			p[0] = Headless.player(helper, l, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
			l.getEntities(EntityTypeAll.ITEMS, new AABB(stand).inflate(16), e -> true).forEach(Entity::discard);
			st[0].hurtServer(l, l.damageSources().playerAttack(p[0]), 500.0F);
		}).idle(3).then(() -> {
			int n = 0;
			for (ItemEntity e : l.getEntities(EntityTypeAll.ITEMS, new AABB(stand).inflate(16), e -> e.getItem().is(BackroomsItems.VALVE_CHAIN))) n += e.getItem().getCount();
			c.check(!st[0].isAlive() && n == 1, "stoker: killed by a player, it drops the valve chain (" + n + ")");
		}).run(() -> {
			Headless.leave(p[0]);
			l.getEntities(BackroomsEntities.STOKER, e -> true).forEach(Entity::discard);
			for (int i = 0; i < 3; i++) pr.set(s, i, s.lines[i].startsLive, s.lines[i].startsLive ? Level2Pressure.FULL : 0);
		});
	}

	/** The valve chain: on a wheel it stops a valve key turning it; sneak-use with an empty hand gives it back. */
	@GameTest
	public void chain(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout.Sector s = Level2Pressure.layout(l).sector(-2, 1);
		Level2Pressure pr = Level2Pressure.get(l);
		BlockPos wheel = Level2Pressure.wheel(s, 0);
		Headless.loadChunks(l, wheel.getX(), wheel.getZ(), 16);
		boolean before = pr.live(s, 0);
		l.setBlock(wheel, l.getBlockState(wheel).setValue(ValveWheelBlock.CHAINED, true), 3);
		Level2Pressure.turn(l, wheel, l.getBlockState(wheel));
		c.check(pr.live(s, 0) == before, "chain: a chained wheel doesn't turn");
		c.check(Level2Pressure.chained(l, s, 0), "chain: Level2Pressure sees the chain");
		l.setBlock(wheel, l.getBlockState(wheel).setValue(ValveWheelBlock.CHAINED, false), 3);
		Level2Pressure.turn(l, wheel, l.getBlockState(wheel));
		c.check(pr.live(s, 0) != before, "chain: unchained, it turns again");
		Level2Pressure.turn(l, wheel, l.getBlockState(wheel));
		c.done();
	}

	/**
	 * How often a try finds a spot (Codex.CREATURE_RARITY's arithmetic): over random tunnel nodes of random sectors as
	 * the player's spot and a random line of that sector turned, the share where the line has a route node 20-64 blocks
	 * off (sight isn't counted: tunnels turn, so most of a line is out of view).
	 */
	@GameTest
	public void odds(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level2Layout lay = new Level2Layout(Headless.seed(helper));
		RandomSource rnd = RandomSource.create(13);
		int n = 0, with = 0;
		for (int i = 0; i < 4000; i++) {
			int x = rnd.nextInt(4000) - 2000, z = rnd.nextInt(4000) - 2000;
			int I = Math.floorDiv(x, Level2Layout.GRID), J = Math.floorDiv(z, Level2Layout.GRID);
			if (!lay.nodeOpen(I, J)) continue;
			int px = I * Level2Layout.GRID + 4, pz = J * Level2Layout.GRID + 4;
			Level2Layout.Sector s = lay.sectorAt(px, pz);
			int[][] route = Level2Layout.route(s, rnd.nextInt(3));
			n++;
			for (int[] r : route) {
				double d = Math.hypot(r[0] - px, r[1] - pz);
				if (d >= 20 && d <= 64) {
					with++;
					break;
				}
			}
		}
		double f = with / (double) Math.max(1, n);
		double perHour = 60.0 / Stoker.CHANCE * 0.6 * f;
		System.out.println("[headless] stoker odds: a spot at " + String.format("%.2f", f) + " of tries; " + String.format("%.1f", perHour) + " an hour at s = 0.6");
		c.check(f > 0.7 && perHour > 1 && perHour < 3, "stoker: rare: a spot at " + String.format("%.0f%%", f * 100) + " of tries, about "
				+ String.format("%.1f", perHour) + " an hour while lines stand changed 60% of the time");
		c.done();
	}

	private static final class EntityTypeAll {
		static final net.minecraft.world.level.entity.EntityTypeTest<Entity, ItemEntity> ITEMS =
				net.minecraft.world.level.entity.EntityTypeTest.forClass(ItemEntity.class);
	}

	private static BlockPos nodeAt(Level2Layout lay, int[][] route, int k) {
		int[] n = route[Math.min(route.length - 1, Math.max(0, k))];
		return new BlockPos(n[0], lay.floorY(n[0], n[1]) + 1, n[1]);
	}

	/** An open node of the sector 22+ blocks from the line's route and 24+ from its wheel, the nearest such to the wheel. */
	private static BlockPos farSpot(Level2Layout lay, Level2Layout.Sector s, int[][] route, BlockPos wheel) {
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (int i = 0; i < Level2Layout.N; i++) {
			for (int j = 0; j < Level2Layout.N; j++) {
				int I = s.sx * Level2Layout.N + i, J = s.sz * Level2Layout.N + j;
				if (!lay.nodeOpen(I, J)) continue;
				int x = I * Level2Layout.GRID + 4, z = J * Level2Layout.GRID + 4;
				double dw = Math.hypot(x - wheel.getX(), z - wheel.getZ());
				double dr = Double.MAX_VALUE;
				for (int[] r : route) dr = Math.min(dr, Math.hypot(x - r[0], z - r[1]));
				if (dr >= 22 && dw >= 24 && dw < bestD) {
					bestD = dw;
					best = new BlockPos(x, lay.floorY(x, z) + 1, z);
				}
			}
		}
		return best;
	}

	private static int[] facing(Level2Layout.Sector s, int line) {
		int[][] step = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
		return step[s.lines[line].valveFacing];
	}

	private static int dx(Level2Layout.Sector s, int line) {
		return facing(s, line)[0];
	}

	private static int dz(Level2Layout.Sector s, int line) {
		return facing(s, line)[1];
	}

	private static net.minecraft.core.Direction dirAway(Level2Layout.Sector s, int line) {
		int[] f = facing(s, line);
		return net.minecraft.core.Direction.getNearest(f[0], 0, f[1], net.minecraft.core.Direction.NORTH);
	}

	/** Beside the wheel, a step to the side of where the Stoker stands. */
	private static BlockPos wheelSide(ServerLevel l, Level2Layout.Sector s, int line) {
		int[] f = facing(s, line);
		BlockPos stand = Stoker.standAt(l, s, line);
		return stand.offset(f[1], 0, -f[0]).relative(dirAway(s, line), 1);
	}

	private static void move(ServerPlayer p, ServerLevel l, BlockPos to) {
		p.teleportTo(l, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, Set.of(), p.getYRot(), 0, false);
		p.level().getChunkSource().move(p);
	}

	private static Stoker summon(ServerLevel l, BlockPos at) {
		Stoker st = BackroomsEntities.STOKER.create(l, EntitySpawnReason.COMMAND);
		st.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		st.setPersistenceRequired();
		l.addFreshEntity(st);
		return st;
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}
}
