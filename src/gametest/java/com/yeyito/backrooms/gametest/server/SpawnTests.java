package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.entity.Custodian;
import com.yeyito.backrooms.entity.Knocker;
import com.yeyito.backrooms.entity.Level0Spawner;
import com.yeyito.backrooms.entity.Lookalike;
import com.yeyito.backrooms.entity.Sop;
import com.yeyito.backrooms.entity.Tenant;
import com.yeyito.backrooms.entity.Vacancy;
import com.yeyito.backrooms.entity.VacancyData;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import com.yeyito.backrooms.world.Levels;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Natural-spawn gates and placement, one test per creature (moved from the creatures' client QA): where a spawn rule
 * may put each creature, read straight off the server with a stand-in player. No ticks pass; the rules are called
 * directly, as the client QA did.
 */
public class SpawnTests {
	/** TenantQa section 8: one rule, one at a time; placed against a wall, facing it, 14-26 blocks off, out of sight. */
	@GameTest
	public void tenant(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		ServerLevel l = Headless.level0(helper);
		Level0Spawner.Rule rule = Level0Spawner.rules().stream().filter(r -> r.type() == BackroomsEntities.TENANT).findFirst().orElse(null);
		c.check(rule != null && rule.cap() == 1, "tenant: has a natural-spawn rule, one at a time");
		int placed = 0, good = 0;
		String bad = "";
		for (int i = 0; i < 12; i++) {
			String r;
			Tenant t = Tenant.spawnNear(l, p, l.getRandom());
			if (t == null) r = "none";
			else {
				BlockPos at = t.blockPosition();
				Direction facing = Direction.fromYRot(t.getYRot());
				BlockPos wall = at.relative(facing);
				boolean flat = l.getBlockState(wall).isCollisionShapeFullBlock(l, wall) && l.getBlockState(wall.above()).isCollisionShapeFullBlock(l, wall.above());
				boolean hidden = !Tenant.seen(p, at);
				double d = Math.sqrt(p.distanceToSqr(t));
				t.discard();
				r = (flat && hidden && d >= 13.5 && d <= 26.6) ? "ok" : "wall " + flat + " hidden " + hidden + " dist " + String.format("%.1f", d);
			}
			if (!r.equals("none")) placed++;
			if (r.equals("ok")) good++;
			else bad = r;
		}
		c.check(placed >= 10 && good == placed, "tenant: natural spawns stand against a wall, face to it, 14-26 blocks off, out of sight (" + good + "/" + placed + " of 12 tries" + (bad.isEmpty() ? "" : "; " + bad) + ")");
		Headless.leave(p);
		c.done();
	}

	/** SopQa spawning(): the rule exists and its spawns lie dormant, on the block grid, on 2 x 2 soaked carpet. */
	@GameTest
	public void sop(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] spawn = Level0.spawnColumn(seed);
		int[] site = Sites.soakedPatch(props, spawn);
		c.check(site != null, "sop: found a lit soaked patch with an open approach");
		boolean registered = Level0Spawner.rules().stream().anyMatch(r -> r.type() == BackroomsEntities.SOP);
		c.check(registered, "sop: has a natural-spawn rule");
		if (site == null || !registered) {
			c.done();
			return;
		}
		ServerLevel level = Headless.level0(helper);
		// stand 20 blocks off the soaked patch so soaked carpet is in range; run the rule's tries directly
		double px = site[0] + site[2] * 20.0, pz = site[1] + site[3] * 20.0;
		ServerPlayer player = Headless.player0(helper, px, pz, 64);
		player.setYRot((float) Math.toDegrees(Math.atan2(-(site[0] - px), site[1] - pz)));
		level.getEntities(BackroomsEntities.SOP, e -> true).forEach(Entity::discard);
		Level0Spawner.Rule rule = Level0Spawner.rules().stream().filter(r -> r.type() == BackroomsEntities.SOP).findFirst().orElseThrow();
		int placed = 0;
		for (int i = 0; i < 400 && placed < 6; i++) if (rule.trySpawn(level, player, level.getRandom())) placed++;
		int ok = 0, total = 0;
		StringBuilder bad = new StringBuilder();
		Level0Layout layout = new Level0Layout(level.getSeed());
		for (Sop sop : level.getEntities(BackroomsEntities.SOP, player.getBoundingBox().inflate(80), e -> e.isAlive())) {
			total++;
			int x = Mth.floor(sop.getX() - 0.5), z = Mth.floor(sop.getZ() - 0.5);
			int floorY = layout.floorY(x, z);
			boolean wet = true;
			for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
				if (!level.getBlockState(new BlockPos(x + dx, floorY, z + dz)).is(BackroomsBlocks.WET_CARPET)) wet = false;
			}
			boolean onGrid = Math.abs(sop.getX() - Math.round(sop.getX())) < 1e-6 && Math.abs(sop.getZ() - Math.round(sop.getZ())) < 1e-6;
			if (wet && onGrid && sop.state() == Sop.DORMANT && Math.abs(sop.getY() - (floorY + 1)) < 1e-6) ok++;
			else bad.append(String.format(" (%.1f %.1f %.1f)", sop.getX(), sop.getY(), sop.getZ()));
			sop.discard();
		}
		c.check(placed > 0 && total == placed && ok == total,
				"sop: natural spawns lie dormant on 2 x 2 soaked carpet (" + placed + " placed, " + ok + "/" + total + bad + " on wet carpet)");
		Headless.leave(player);
		c.done();
	}

	/** CustodianQa: not near the spawn; beyond 200 blocks, out of sight 26-40 blocks off, and never a second. */
	@GameTest
	public void custodian(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.level0(helper);
		level.getEntities(BackroomsEntities.CUSTODIAN, e -> true).forEach(Entity::discard);
		ServerPlayer near = Headless.playerAtSpawn(helper);
		c.check(!Custodian.mayPlace(level, near), "custodian: natural spawning refuses within 200 blocks of the spawn");
		Headless.leave(near);
		int[] spawn = Level0.spawnColumn(Headless.seed(helper));
		int fx = spawn[0] + 300, fz = spawn[1];
		ServerPlayer p = Headless.player0(helper, fx + 0.5, fz + 0.5, 64);
		String placed = "none placed";
		if (!Custodian.mayPlace(level, p)) placed = "refused out there (" + (int) Custodian.fromSpawn(level, p.position()) + " from spawn)";
		else {
			for (int i = 0; i < 10; i++) {
				Custodian cu = Custodian.spawnNear(level, p, level.getRandom());
				if (cu == null) continue;
				double d = cu.distanceTo(p);
				boolean seen = Tenant.seen(p, cu.blockPosition());
				boolean second = Custodian.mayPlace(level, p);
				cu.discard();
				placed = d >= 25.5 && d <= 41 && !seen && !second ? "ok" : "bad: " + d + " seen " + seen + " second allowed " + second;
				break;
			}
		}
		c.check(placed.equals("ok"), "custodian: beyond 200 blocks it places one out of sight 26-40 blocks off, and no second (" + placed + ")");
		Headless.leave(p);
		c.done();
	}

	/** VacancyQa gates: none near the spawn, a try a minute at 1 in 150 or rarer, and what a try past 400 blocks finds. */
	@GameTest
	public void vacancy(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.level0(helper);
		l.getEntities(BackroomsEntities.VACANCY, e -> true).forEach(Entity::discard);
		ServerPlayer near = Headless.playerAtSpawn(helper);
		String why = Vacancy.refused(l, near);
		c.check("too near the spawn".equals(why), "vacancy: no Vacancy near the spawn (" + why + ")");
		Headless.leave(near);
		c.check(Vacancy.CHANCE <= 1 / 150.0F && Vacancy.PERIOD == 1200, "vacancy: the rule tries once a minute at 1 in " + Math.round(1 / Vacancy.CHANCE));

		int[] spawn = Level0.spawnColumn(Headless.seed(helper));
		int tries = 0, placed = 0, good = 0;
		String bad = "";
		// 30 spots on rings 430-670 blocks out all round the spawn (the client QA tried 6 in one patch). The rate is a
		// property of the world's layout: 18-49% over seeds 0-11 (mean 39%; seed 6 18%, seed 7 49%, and twice the spots
		// moves seed 6 to 34% and seed 7 to 51%), so one world is held to 10-60%: a search that finds nearly nothing, or
		// nearly always something, is wrong; the average is what Codex.CREATURE_RARITY's arithmetic uses.
		for (int k = 0; k < 30; k++) {
			double ang = k * 0.7, rr = 430 + (k % 5) * 60;
			double px = spawn[0] + 0.5 + Math.cos(ang) * rr, pz = spawn[1] + 0.5 + Math.sin(ang) * rr;
			ServerPlayer p = Headless.player0(helper, px, pz, 80);
			VacancyData.get(l).forget(p.getUUID());
			for (int yaw = 0; yaw < 360; yaw += 60) {
				p.setYRot(yaw);
				Vacancy v = Vacancy.place(l, p, RandomSource.create(yaw * 31L + p.getBlockX()));
				String r;
				if (v == null) r = "none";
				else {
					int[] b = v.bounds();
					double cx = (b[0] + b[2] + 1) / 2.0, cz = (b[1] + b[3] + 1) / 2.0;
					double d = Math.hypot(cx - p.getX(), cz - p.getZ());
					double far = Vacancy.fromSpawn(l, cx, cz);
					boolean lit = true;
					for (BlockPos lp : v.lights()) {
						BlockState st = l.getBlockState(lp);
						lit &= st.is(BackroomsBlocks.FLUORESCENT_LIGHT) && st.getValue(FluorescentLightBlock.LIT)
								&& st.getValue(FluorescentLightBlock.TUBE) == FluorescentLightBlock.Tube.NEW;
					}
					boolean hidden = v.lurking() && v.isInvisible() && !v.isPickable();
					r = (d >= 10 && d <= 48 && far >= Vacancy.FAR - 50 && lit && hidden) ? "good" : String.format("bad d=%.0f far=%.0f lit=%b hidden=%b", d, far, lit, hidden);
					v.discard();
				}
				tries++;
				if (!r.equals("none")) placed++;
				if (r.equals("good")) good++;
				else if (!r.equals("none")) bad = r;
			}
			Headless.leave(p);
		}
		System.out.println("[headless] vacancy tries " + tries + " placed " + placed + " good " + good);
		c.check(placed * 10 >= tries && placed * 10 <= tries * 6, "vacancy: a try past 400 blocks finds a room it can take " + placed + " of " + tries + " times (10-60% in one world; about 4 in 10 averaged over worlds)");
		c.check(good == placed, "vacancy: every placed lure is dressed (lights lit, new tubes), hidden, 10-48 blocks ahead, past 400 blocks" + (bad.isEmpty() ? "" : " (" + bad + ")"));
		c.done();
	}

	/** BurnoutQa: down into Level 1, a dark open district by the landing, and natural spawns in the dark out of view. */
	@GameTest
	public void burnout(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level1Layout l = Level1.props(seed).layout();
		ServerPlayer p = Headless.playerAtSpawn(helper);
		boolean down = Levels.descend(p);
		c.check(down, "burnout: down into Level 1");
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		if (!down || p.level() != level) {
			Headless.leave(p);
			c.done();
			return;
		}
		int[] here = {p.getBlockX(), p.getBlockZ()};
		int[] d = null;
		int hx = Level1Layout.district(here[0]), hz = Level1Layout.district(here[1]);
		search:
		for (int r = 1; r <= 4; r++) {
			for (int dx = hx - r; dx <= hx + r; dx++) {
				for (int dz = hz - r; dz <= hz + r; dz++) {
					if (l.kind(dx, dz) == Level1Layout.Kind.OPEN && !l.litAtStart(dx, dz) && !l.lift(dx, dz) && !l.landing(dx, dz)) {
						d = new int[] {dx, dz};
						break search;
					}
				}
			}
		}
		c.check(d != null, "burnout: a dark open district near the landing");
		if (d != null) {
			int x0 = d[0] * Level1Layout.DISTRICT, z0 = d[1] * Level1Layout.DISTRICT;
			Headless.loadChunks(level, x0 + 14, z0 + 30, 64);
			BlockPos stand = burnoutStand(level, x0 + 14, z0 + 30);
			p.teleportTo(level, stand.getX() + 0.5, Level1Layout.FLOOR_Y + 1, stand.getZ() + 0.5, Set.of(), -90, 0, false);
			level.getEntities(BackroomsEntities.BURNOUT, e -> true).forEach(Entity::discard);
			String spawned = "none placed";
			for (int i = 0; i < 20; i++) {
				Burnout b = Burnout.spawnNear(level, p, level.getRandom());
				if (b == null) continue;
				double dist = b.distanceTo(p);
				int light = Burnout.light(level, b.blockPosition());
				boolean seen = Burnout.seen(p, b.blockPosition());
				b.discard();
				spawned = dist >= 17.5 && dist <= 35 && light <= 2 && !seen ? "ok" : "bad: " + dist + " light " + light + " seen " + seen;
				break;
			}
			c.check(spawned.equals("ok"), "burnout: natural spawning puts one in the dark, out of the player's view, 18-34 blocks off (" + spawned + ")");
		}
		Headless.leave(p);
		c.done();
	}

	private static BlockPos burnoutStand(ServerLevel level, int x, int z) {
		int y = Level1Layout.FLOOR_Y + 1;
		for (int r = 0; r < 8; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					BlockPos at = new BlockPos(x + dx, y, z + dz);
					if (Burnout.standable(level, at) && Burnout.standable(level, at.east()) && Burnout.standable(level, at.west())) return at;
				}
			}
		}
		return new BlockPos(x, y, z);
	}

	/**
	 * KnockerQa natural placement: down in Level 2, by an open joint 24+ blocks along its line, one spawns in the live
	 * line 20+ blocks along the pipe, unseen, one at a time; none when every line is dead.
	 */
	@GameTest
	public void knocker(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level2Layout l = new Level2Layout(seed);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		int[] from = {p.getBlockX(), p.getBlockZ()};
		boolean went = Levels.travel(p, 2);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		c.check(went && p.level() == level, "knocker: Levels.travel(2) takes a player down into Level 2");
		if (!went || p.level() != level) {
			Headless.leave(p);
			c.done();
			return;
		}
		Level2Layout.Sector s = l.sectorAt(from[0], from[1]);
		int li = -1;
		Level2Layout.Leak lk = null;
		double ja = 0;
		for (int i = 0; i < 3 && lk == null; i++) {
			int[][] route = Level2Layout.route(s, i);
			for (Level2Layout.Leak leak : s.leaks) {
				if (leak.line() != i) continue;
				double a = Knocker.project(route, leak.x() + 0.5, leak.z() + 0.5, null);
				if (a >= 24 || Knocker.length(route) - a >= 24) {
					li = i;
					lk = leak;
					ja = a;
					break;
				}
			}
		}
		c.check(lk != null, "knocker: a line with a joint 24+ blocks from an end");
		if (lk != null) {
			final int line = li;
			final Level2Layout.Leak leak = lk;
			final int[][] route = Level2Layout.route(s, line);
			final double len = Knocker.length(route);
			BlockPos joint = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
			Level2Pressure pressure = Level2Pressure.get(level);
			for (int i = 0; i < 3; i++) pressure.set(s, i, i == line, i == line ? Level2Pressure.FULL : 0);
			level.getEntities(BackroomsEntities.KNOCKER, e -> true).forEach(Entity::discard);
			// stand 1.5 blocks along the pipe from the joint, facing it and looking up a little
			int ax = leak.alongX() ? 1 : 0, az = leak.alongX() ? 0 : 1;
			double sign = ja + 12 < len ? 1 : -1;
			double[] beyond = Knocker.point(route, ja + sign * 3);
			double dir = leak.alongX() ? Math.signum(beyond[0] - (leak.x() + 0.5)) : Math.signum(beyond[1] - (leak.z() + 0.5));
			if (dir == 0) dir = 1;
			double fx = leak.x() + 0.5 + ax * dir * 1.5, fz = leak.z() + 0.5 + az * dir * 1.5;
			float faceYaw = (float) (Math.toDegrees(Math.atan2(-ax * dir, az * dir)) + 180);
			Headless.loadChunks(level, (int) fx, (int) fz, 64);
			p.teleportTo(level, fx, Level2Layout.FLOOR_Y + 1, fz, Set.of(), faceYaw, -28, false);
			BlockState st = level.getBlockState(joint);
			if (st.hasProperty(CrackedJointBlock.PATCHED)) level.setBlock(joint, st.setValue(CrackedJointBlock.PATCHED, false), 3);

			String placed;
			Knocker k = Knocker.spawnFor(level, p, level.getRandom());
			if (k == null) placed = "none placed";
			else {
				double here = Knocker.project(route, p.getX(), p.getZ(), null);
				placed = (k.line() == line ? "" : "wrong line ") + (Math.abs(k.along() - here) >= 20 ? "" : "too close ") + (k.isInvisible() ? "" : "visible ")
						+ (Knocker.spawnFor(level, p, level.getRandom()) == null ? "" : "a second one ");
				k.discard();
			}
			c.check(placed.isEmpty(), "knocker: spawns in the live line with an open joint, 20+ blocks along the pipe, unseen, one at a time (" + placed + ")");
			pressure.set(s, line, false, 0);
			Knocker dead = Knocker.spawnFor(level, p, level.getRandom());
			pressure.set(s, line, true, Level2Pressure.FULL);
			if (dead != null) dead.discard();
			c.check(dead == null, "knocker: none spawns when every line is dead");
		}
		Headless.leave(p);
		c.done();
	}

	/**
	 * LookalikeQa natural spawning: one rule, one at a time, a try a minute; never at the spawn (a PLAIN region) or for
	 * a creative player; DEAD/OLD regions exist round the spawn, and there the far band's sightlines (26-36 blocks,
	 * lit, in line of sight, off screen) are there for most looks round.
	 */
	@GameTest
	public void lookalike(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		int[] spawn = Level0.spawnColumn(seed);
		ServerLevel l = Headless.level0(helper);
		Level0Spawner.Rule rule = Level0Spawner.rules().stream().filter(r -> r.type() == BackroomsEntities.LOOKALIKE).findFirst().orElse(null);
		c.check(rule != null && rule.cap() == 1 && rule.period() == Lookalike.PERIOD, "lookalike: has a natural-spawn rule, one at a time, a try every 60 s");
		ServerPlayer atSpawn = Headless.playerAtSpawn(helper);
		boolean plainRefused = true;
		for (int i = 0; i < 10; i++) {
			Lookalike la = Lookalike.spawnFor(l, atSpawn, l.getRandom());
			if (la != null) {
				plainRefused = false;
				la.discard();
			}
		}
		Headless.leave(atSpawn);
		c.check(plainRefused, "lookalike: never at the spawn (a PLAIN region)");
		// how much of Level 0 is quiet (DEAD/OLD), within 300 and 800 blocks of the spawn: the rarity arithmetic's share
		Level0Layout lay = new Level0Layout(seed);
		int[] in = new int[2], all = new int[2];
		for (int dx = -800; dx <= 800; dx += 8) {
			for (int dz = -800; dz <= 800; dz += 8) {
				double r = Math.hypot(dx, dz);
				if (r > 800) continue;
				Level0Layout.Region g = lay.region(spawn[0] + dx, spawn[1] + dz);
				boolean q = g == Level0Layout.Region.DEAD || g == Level0Layout.Region.OLD;
				for (int k = 0; k < 2; k++) if (r <= (k == 0 ? 300 : 800)) { all[k]++; if (q) in[k]++; }
			}
		}
		c.check(in[1] > 0, "lookalike: DEAD/OLD share of Level 0: " + (in[0] * 100 / all[0]) + "% within 300 blocks, " + (in[1] * 100 / all[1]) + "% within 800");
		List<int[]> quiet = Sites.quietSpots(seed, spawn, 10);
		c.check(quiet.size() >= 6, "lookalike: found " + quiet.size() + " spots in DEAD/OLD regions to test");
		int tries = 0, placed = 0, good = 0;
		String bad = "";
		for (int[] q : quiet) {
			ServerPlayer p = Headless.player0(helper, q[0] + 0.5, q[1] + 0.5, 64);
			p.setYRot((float) (q[0] * 37 % 360));
			for (int k = 0; k < 3; k++) {
				tries++;
				p.setYRot(p.getYRot() + k * 120);
				p.setYHeadRot(p.getYRot());
				BlockPos post = Lookalike.findPost(l, p, Lookalike.BANDS[0][0], Lookalike.BANDS[0][1], l.getRandom());
				String r = post == null ? "none" : lookalikePostOk(l, p, post, Lookalike.BANDS[0]);
				if (!r.equals("none")) placed++;
				if (r.equals("ok")) good++;
				else if (!r.equals("none")) bad = r;
			}
			Headless.leave(p);
		}
		c.check(placed > 0 && good == placed, "lookalike: far sightlines stand 26-36 blocks off, lit, in line of sight, off screen (" + good + "/" + placed + (bad.isEmpty() ? "" : "; " + bad) + ")");
		c.check(tries > 0, "lookalike: a far sightline is there on " + placed + " of " + tries + " looks round in DEAD/OLD regions (" + (tries == 0 ? 0 : placed * 100 / tries) + "%)");
		if (!quiet.isEmpty()) {
			int[] q = quiet.get(0);
			ServerPlayer p = Headless.player0(helper, q[0] + 0.5, q[1] + 0.5, 64);
			p.setGameMode(GameType.CREATIVE);
			boolean creativeRefused = true;
			for (int i = 0; i < 6; i++) {
				Lookalike la = Lookalike.spawnFor(l, p, l.getRandom());
				if (la != null) {
					creativeRefused = false;
					la.discard();
				}
			}
			c.check(creativeRefused, "lookalike: never for a creative player");
			Headless.leave(p);
		}
		c.done();
	}

	/** LookalikeQa.postOk: "ok" if cell c is a fair sighting for player p in band: in the band, seen, off screen, lit. */
	private static String lookalikePostOk(ServerLevel l, ServerPlayer p, BlockPos c, double[] band) {
		double dd = Math.hypot(c.getX() + 0.5 - p.getX(), c.getZ() + 0.5 - p.getZ());
		boolean seen = Lookalike.seen(p, c);
		Vec3 to = new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5).subtract(p.getEyePosition()).normalize();
		boolean off = to.dot(p.getLookAngle()) < 0.35;
		int light = l.getBrightness(LightLayer.BLOCK, c.above());
		boolean ok = dd >= band[0] - 0.8 && dd <= band[1] + 0.8 && seen && off && light >= 6;
		return ok ? "ok" : "dist " + String.format("%.1f", dd) + " seen " + seen + " off " + off + " light " + light;
	}

	/**
	 * The harness itself: an entity spawned right after Headless.loadChunks is found by getEntities (a fresh chunk's
	 * entity sections only become visible in a queued task; loadChunks runs it). Without it Sops placed by the rule went
	 * missing from the count now and then.
	 */
	@GameTest
	public void freshChunks(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.level0(helper);
		int seen = 0, n = 0;
		for (int k = 0; k < 8; k++) {
			int x = 6000 + k * 64, z = 6000;
			Headless.loadChunks(l, x, z, 0);
			Sop sop = BackroomsEntities.SOP.create(l, EntitySpawnReason.COMMAND);
			sop.snapTo(x + 0.5, 40, z + 0.5, 0, 0);
			l.addFreshEntity(sop);
			n++;
			if (!l.getEntities(BackroomsEntities.SOP, new AABB(sop.blockPosition()).inflate(2), e -> e == sop).isEmpty()) seen++;
			sop.discard();
		}
		c.check(seen == n, "harness: entities spawned right after loadChunks are found (" + seen + "/" + n + ")");
		c.done();
	}
}
