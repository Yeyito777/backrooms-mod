package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.entity.Level2Spawner;
import com.yeyito.backrooms.entity.Plumber;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Plumber (PlumberQa keeps the pictures): natural spawning only 200+ blocks from where the player came down into
 * Level 2, under one of the sector's lines 32-60 blocks off and out of sight, never a second; its behaviour on a line:
 * it walks the line slowly knocking on the pipe and wraps an open joint it comes to; it hears a player walking under
 * its line (not one sneaking), goes still, clangs and comes; strikes the head, torso or an arm without killing from
 * full; a step back during the wind-up makes it miss; a player who steps off its line is given up and it never leaves
 * the line; its blows can kill; and the Plumber's Wrench turns a line from anywhere along its pipe.
 */
public class PlumberTests {
	/** The test sector: well away from the origin's landing. */
	static final int SX = 2, SZ = 1;

	static Level2Layout layout(ServerLevel level) {
		return Level2Pressure.layout(level);
	}

	/** The line with the longest route in the sector. */
	static int longest(Level2Layout.Sector s) {
		int best = 0;
		for (int i = 1; i < 3; i++) if (Plumber.length(Level2Layout.route(s, i)) > Plumber.length(Level2Layout.route(s, best))) best = i;
		return best;
	}

	static Vec3 on(int[][] r, double along) {
		double[] p = Plumber.at(r, along);
		return new Vec3(p[0], Level2Layout.FLOOR_Y + 1, p[1]);
	}

	/** Dead lines: no steam on anyone while the tests run. */
	static void deadLines(ServerLevel level, Level2Layout.Sector s) {
		Level2Pressure p = Level2Pressure.get(level);
		for (int i = 0; i < 3; i++) p.set(s, i, false, 0);
	}

	@GameTest(maxTicks = 200)
	public void spawning(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = layout(level);
		Level2Layout.Sector s = l.sector(SX, SZ);
		int line = longest(s);
		int[][] r = Level2Layout.route(s, line);
		Vec3 at = on(r, Plumber.length(r) / 2);
		Headless.loadChunks(level, (int) at.x, (int) at.z, 72);
		level.getEntities(BackroomsEntities.PLUMBER, e -> true).forEach(Entity::discard);
		ServerPlayer p = Headless.player(helper, level, at.x, at.y, at.z);
		p.setAttached(Level2Spawner.ARRIVAL, p.blockPosition());
		c.check(!Plumber.mayPlace(level, p), "plumber: natural spawning refuses within 200 blocks of where the player came down");
		c.check(Level2Spawner.rules().stream().anyMatch(rule -> rule.type() == BackroomsEntities.PLUMBER && rule.fromArrival() >= 200 && rule.cap() == 1
				&& rule.period() == Plumber.PERIOD), "plumber: its Level2Spawner rule asks for 200+ blocks from the arrival, one at a time, a try a minute");
		p.setAttached(Level2Spawner.ARRIVAL, p.blockPosition().offset(260, 0, 0));
		c.check(Plumber.mayPlace(level, p), "plumber: 260 blocks from the arrival it may place one");
		int tries = 30, placed = 0;
		String bad = "";
		for (int i = 0; i < tries; i++) {
			Plumber pl = Plumber.spawnNear(level, p, level.getRandom());
			if (pl == null) continue;
			placed++;
			double dist = Math.hypot(pl.getX() - p.getX(), pl.getZ() - p.getZ());
			boolean seen = Burnout.seen(p, pl.blockPosition());
			double[] off = new double[1];
			Plumber.project(Level2Layout.route(s, pl.line()), pl.getX(), pl.getZ(), off);
			if (dist < 31.5 || dist > 61 || seen || off[0] > 0.6) bad += String.format(" %.0f%s off %.1f", dist, seen ? " seen" : "", off[0]);
			if (i == 0) c.check(!Plumber.mayPlace(level, p), "plumber: never a second while one is in the level");
			pl.discard();
		}
		System.out.println("[headless] plumber placed " + placed + " of " + tries);
		c.check(placed * 10 >= tries * 8, "plumber: a try finds a spot " + placed + " of " + tries + " times");
		c.check(bad.isEmpty(), "plumber: every one placed 32-60 blocks off, out of sight, under a line of the sector" + (bad.isEmpty() ? "" : " (" + bad + ")"));
		Headless.leave(p);
		c.done();
	}

	@GameTest(maxTicks = 20)
	public void wrench(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = layout(level);
		Level2Layout.Sector s = l.sector(SX, SZ);
		int line = longest(s);
		int[][] r = Level2Layout.route(s, line);
		Vec3 at = on(r, 8);
		Headless.loadChunks(level, (int) at.x, (int) at.z, 24);
		ServerPlayer p = Headless.player(helper, level, at.x, at.y, at.z);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.PLUMBERS_WRENCH));
		BlockPos pipe = BlockPos.containing(at.x, Level2Layout.PIPE_Y, at.z);
		BlockState st = level.getBlockState(pipe);
		c.check(st.is(Level2Blocks.STEAM_PIPE) || st.is(Level2Blocks.LARGE_STEAM_PIPE) || st.is(Level2Blocks.CRACKED_JOINT),
				"plumber's wrench: the line's pipe is over the tunnel (" + st + ")");
		Level2Pressure pr = Level2Pressure.get(level);
		boolean before = pr.live(s, line);
		use(p, pipe);
		c.check(pr.live(s, line) != before, "plumber's wrench: knocked on a line's pipe, the line turns (" + before + " -> " + pr.live(s, line) + ")");
		p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getMainHandItem()));
		use(p, pipe);
		c.check(pr.live(s, line) == before, "plumber's wrench: knocked again, it turns back");
		// the knock rings down the line: a Plumber walking it far off hears it and comes
		Vec3 farOn = on(r, Math.min(Plumber.length(r) - 2, 8 + 40));
		Headless.loadChunks(level, (int) farOn.x, (int) farOn.z, 16);
		Plumber listener = summon(level, s, line, farOn, false);
		Plumber other = summon(level, s, (line + 1) % 3, farOn, false);
		p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getMainHandItem()));
		use(p, pipe);
		c.check(p.getUUID().equals(listener.quarry()) && listener.state() == Plumber.LISTENING,
				"plumber's wrench: a Plumber " + (int) listener.distanceTo(p) + " blocks down the same line hears the knock (state " + listener.state() + ")");
		c.check(other.quarry() == null, "plumber's wrench: one on another line doesn't");
		listener.discard();
		other.discard();
		p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getMainHandItem()));
		use(p, pipe);
		// grey pipe carries nothing
		BlockPos grey = null;
		for (int dx = -40; dx <= 40 && grey == null; dx++) {
			for (int dz = -40; dz <= 40 && grey == null; dz++) {
				int[] pp = l.pipe((int) at.x + dx, (int) at.z + dz);
				if (pp != null && pp[0] == Level2Layout.GREY) grey = new BlockPos((int) at.x + dx, Level2Layout.PIPE_Y, (int) at.z + dz);
			}
		}
		if (grey != null) {
			boolean[] lives = {pr.live(s, 0), pr.live(s, 1), pr.live(s, 2)};
			p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getMainHandItem()));
			use(p, grey);
			c.check(pr.live(s, 0) == lives[0] && pr.live(s, 1) == lives[1] && pr.live(s, 2) == lives[2], "plumber's wrench: grey pipe turns nothing");
		}
		Headless.leave(p);
		c.done();
	}

	private static void use(ServerPlayer p, BlockPos pos) {
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false);
		p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
	}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 3600)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = layout(level);
		Level2Layout.Sector s = l.sector(SX, SZ);
		deadLines(level, s);
		// the line with a cracked joint furthest along it, so there is room to walk up to it
		int line = -1;
		Level2Layout.Leak leak = null;
		double leakAlong = 0;
		for (Level2Layout.Leak k : s.leaks) {
			double a = Plumber.project(Level2Layout.route(s, k.line()), k.x() + 0.5, k.z() + 0.5, null);
			if (a > leakAlong) {
				leakAlong = a;
				leak = k;
				line = k.line();
			}
		}
		c.check(leak != null && leakAlong >= 14, "plumber: a line with a cracked joint 14+ blocks along it to test on");
		if (leak == null || leakAlong < 14) {
			c.done();
			return;
		}
		int[][] r = Level2Layout.route(s, line);
		double len = Plumber.length(r);
		final int L = line;
		final double A = leakAlong;
		final BlockPos joint = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
		Vec3 mid = on(r, A);
		Headless.loadChunks(level, (int) mid.x, (int) mid.z, 80);
		level.getEntities(BackroomsEntities.PLUMBER, e -> true).forEach(Entity::discard);
		// an open joint to wrap
		BlockState js = level.getBlockState(joint);
		if (js.is(Level2Blocks.CRACKED_JOINT)) level.setBlock(joint, js.setValue(CrackedJointBlock.PATCHED, false), 2);

		ServerPlayer[] p = {Headless.player(helper, level, mid.x + 0.0, mid.y, mid.z)};
		p[0].setGameMode(GameType.CREATIVE);
		Vec3 far = on(r, 0);
		p[0].teleportTo(level, far.x, far.y, far.z, Set.of(), 0, 0, false);
		Plumber[] pl = new Plumber[1];
		double[] maxOff = {0}, speed = {0};
		int[] t = {0}, before = new int[3];
		double[] track = new double[2];
		float[][] body = new float[2][];
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(BlockPos.containing(mid)) && level.isPositionEntityTicking(BlockPos.containing(on(r, A - 12))),
				ready -> c.check(ready, "plumber: its stretch of line is loaded and ticking"));
		// ---- 1. it walks its line slowly, knocking on the pipe, and wraps the open joint it comes to ----
		steps.then(() -> {
			pl[0] = summon(level, s, L, on(r, A - 12), true);
		}).waitFor(900, () -> {
			t[0]++;
			double[] off = new double[1];
			Plumber.project(r, pl[0].getX(), pl[0].getZ(), off);
			maxOff[0] = Math.max(maxOff[0], off[0]);
			if (t[0] == 20) track[0] = Plumber.project(r, pl[0].getX(), pl[0].getZ(), null);
			if (t[0] == 120) speed[0] = (Plumber.project(r, pl[0].getX(), pl[0].getZ(), null) - track[0]) / 5.0;
			return pl[0].wrapped > 0;
		}, wrapped -> {
			c.check(pl[0].taps > 0, "plumber: knocks on the pipe as it walks (" + pl[0].taps + " taps)");
			c.check(wrapped && level.getBlockState(joint).getValue(CrackedJointBlock.PATCHED), "plumber: wraps the open joint on its line for good");
			c.check(speed[0] > 0.5 && speed[0] < 2.3, "plumber: walks its line slowly (" + String.format("%.1f", speed[0]) + " blocks/s along it, taps included)");
			c.check(maxOff[0] < 1.6, "plumber: keeps under its pipe (" + String.format("%.1f", maxOff[0]) + " blocks off at most)");
		})
		// ---- 2. a sneaking player under its line isn't heard; a walking one is: still, the clang, it comes ----
		.then(() -> {
			p[0].setGameMode(GameType.SURVIVAL);
			body[0] = body(p[0]);
			double here = Plumber.project(r, pl[0].getX(), pl[0].getZ(), null);
			t[0] = 0;
			track[0] = here > len / 2 ? here - 10 : here + 10;
			track[1] = here > len / 2 ? -1 : 1;     // the player walks on away from it, this way
			Vec3 q = on(r, track[0]);
			p[0].setShiftKeyDown(true);
			p[0].teleportTo(level, q.x, q.y, q.z, Set.of(), 0, 0, false);
			before[0] = pl[0].heard;
		}).waitFor(40, () -> {
			walk(level, p[0], r, track, 0.04);
			return pl[0].heard > before[0];
		}, heard -> c.check(!heard, "plumber: doesn't hear a player sneaking under its line 10 blocks off"))
		.then(() -> p[0].setShiftKeyDown(false))
		.waitFor(40, () -> {
			walk(level, p[0], r, track, 0.06);
			return pl[0].heard > before[0];
		}, heard -> c.check(heard && pl[0].state() == Plumber.LISTENING, "plumber: hears a player walking under its line and goes still to listen"))
		.waitFor(Plumber.LISTEN + 10, () -> pl[0].clangs > 0, clang -> c.check(clang, "plumber: then strikes the pipe once, hard"))
		.waitFor(Plumber.FOUND + 10, () -> pl[0].state() == Plumber.COMING, coming -> c.check(coming, "plumber: and comes along its line"))
		// ---- 3. it strikes the head, torso or an arm without killing from full ----
		.waitFor(400, () -> pl[0].strikes > 0, struck -> {
			c.check(pl[0].windups > 0, "plumber: draws the wrench back in reach");
			c.check(struck, "plumber: comes for the player and strikes");
		}).idle(3).then(() -> {
			float[] b1 = body(p[0]);
			String hurt = "";
			for (BodyPart bp : BodyPart.values()) if (b1[bp.ordinal()] < body[0][bp.ordinal()]) hurt += (hurt.isEmpty() ? "" : ", ") + bp;
			c.check(!hurt.isEmpty() && !hurt.contains("LEG") && !hurt.contains("FOOT"), "plumber: the wrench lands on the head, torso or an arm (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
			c.check(p[0].isAlive(), "plumber: one blow doesn't kill from full");
			before[1] = pl[0].windups;
			before[2] = pl[0].strikes;
		})
		// ---- 4. a step back during the wind-up: it misses ----
		.waitFor(160, () -> pl[0].state() == Plumber.WINDING && pl[0].windups > before[1], wound -> {
			if (wound) {
				double here = Plumber.project(r, p[0].getX(), p[0].getZ(), null), it = Plumber.project(r, pl[0].getX(), pl[0].getZ(), null);
				Vec3 q = on(r, here + Math.signum(here - it) * 3.5);
				p[0].teleportTo(level, q.x, q.y, q.z, Set.of(), 0, 0, false);
			}
			body[1] = body(p[0]);
			c.check(wound, "plumber: draws back again after its pause");
		}).idle(Plumber.WINDUP + 4).then(() -> {
			float[] b2 = body(p[0]);
			boolean unhurt = true;
			for (int i = 0; i < b2.length; i++) if (b2[i] < body[1][i] - 0.5f) unhurt = false;
			c.check(pl[0].strikes == before[2] && unhurt, "plumber: stepping out of reach during the wind-up makes it miss");
		})
		// ---- 5. off its line, it can't follow: it gives up and walks its line again ----
		.then(() -> {
			BlockPos side = sideTunnel(l, r, pl[0]);
			c.check(side != null, "plumber: a side tunnel off its line near it");
			if (side != null) p[0].teleportTo(level, side.getX() + 0.5, side.getY(), side.getZ() + 0.5, Set.of(), 0, 0, false);
			maxOff[0] = 0;
			before[2] = pl[0].strikes;
		}).waitFor(Plumber.LOSE + 120, () -> {
			double[] off = new double[1];
			Plumber.project(r, pl[0].getX(), pl[0].getZ(), off);
			maxOff[0] = Math.max(maxOff[0], off[0]);
			return pl[0].state() == Plumber.WALK || pl[0].state() == Plumber.TAP;
		}, back -> {
			c.check(back && pl[0].quarry() == null, "plumber: gives up on a player who stepped off its line and walks its line again");
			c.check(pl[0].strikes == before[2] && maxOff[0] < 1.6, "plumber: never leaves its line after them (" + String.format("%.1f", maxOff[0]) + " off) nor reaches them");
		}).run(() -> {
			Headless.leave(p[0]);
			level.getEntities(BackroomsEntities.PLUMBER, e -> true).forEach(Entity::discard);
		});
	}

	/** Its blows can kill through the health model: a player who stands and takes them dies, though not from the first. */
	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 1600)
	public void kills(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout.Sector s = layout(level).sector(SX + 1, SZ);
		deadLines(level, s);
		int[][] r = Level2Layout.route(s, 0);
		Vec3 a = on(r, 2), b = on(r, 4);
		Headless.loadChunks(level, (int) a.x, (int) a.z, 32);
		ServerPlayer p = Headless.player(helper, level, b.x, b.y, b.z);
		Plumber pl = summon(level, s, 0, a, true);
		pl.setNoAi(true);
		int[] hits = {0};
		boolean[] firstAlive = {true};
		Steps steps = new Steps(helper, c);
		steps.waitFor(1500, () -> {
			if (!p.isAlive()) return true;
			if (level.getGameTime() % 12 == 0 && pl.doHurtTarget(level, p)) {
				hits[0]++;
				if (hits[0] == 1) firstAlive[0] = p.isAlive();
			}
			return !p.isAlive();
		}, dead -> {
			c.check(firstAlive[0], "plumber: the first blow doesn't kill from full");
			c.check(dead, "plumber: its blows can kill (dead after " + hits[0] + " blows)");
		}).run(() -> {
			Headless.leave(p);
			pl.discard();
		});
	}

	/** Moves the player on along the line by {@code step} a tick, the way track[1] says. */
	private static void walk(ServerLevel level, ServerPlayer p, int[][] r, double[] track, double step) {
		track[0] += track[1] * step;
		Vec3 q = on(r, track[0]);
		p.teleportTo(level, q.x, q.y, q.z, Set.of(), 0, 0, false);
	}

	/** An open column 4-7 blocks off the line, within 10 blocks of the Plumber: a side tunnel's mouth. */
	private static BlockPos sideTunnel(Level2Layout l, int[][] r, Plumber pl) {
		for (int d = 4; d <= 10; d++) {
			for (int dx = -d; dx <= d; dx++) {
				for (int dz = -d; dz <= d; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
					int x = pl.getBlockX() + dx, z = pl.getBlockZ() + dz;
					if (l.cell(x, z) != Level2Layout.Cell.TUNNEL) continue;
					double[] off = new double[1];
					Plumber.project(r, x + 0.5, z + 0.5, off);
					if (off[0] >= 4.5 && off[0] <= 7) return new BlockPos(x, Level2Layout.FLOOR_Y + 1, z);
				}
			}
		}
		return null;
	}

	private static Plumber summon(ServerLevel level, Level2Layout.Sector s, int line, Vec3 at, boolean towardValve) {
		Plumber pl = BackroomsEntities.PLUMBER.create(level, EntitySpawnReason.COMMAND);
		pl.setPos(at.x, at.y, at.z);
		pl.setLine(s, line, towardValve);
		pl.setPersistenceRequired();
		level.addFreshEntity(pl);
		return pl;
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}
}
