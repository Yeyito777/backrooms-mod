package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.entity.Level1Spawner;
import com.yeyito.backrooms.entity.NightWatchman;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Night Watchman (NightWatchmanQa keeps the pictures): natural spawning only 200+ blocks from where the player came
 * down, 36-56 blocks off out of sight, never a second; the whistle calls Burnouts; and its behaviour in a dark Level 1
 * district: the lantern is real light, it walks its round and clocks in at a breaker pillar, its beam finds a player
 * (lantern up, whistle, a Burnout far off turns toward them), it comes and strikes without killing, a step back during
 * the wind-up makes it miss, and out of its light it loses them, searches, and goes back to its round.
 */
public class NightWatchmanTests {
	/** A dark open district a few districts out from the origin with a strip of clear floor across it: {dx, dz}. */
	static int[] darkDistrict(Level1Layout l) {
		for (int r = 3; r < 12; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					if (l.kind(dx, dz) == Level1Layout.Kind.OPEN && !l.litAtStart(dx, dz) && !l.lift(dx, dz) && !l.landing(dx, dz)
							&& l.plainDistrict(dx, dz)) return new int[] {dx, dz};
				}
			}
		}
		return null;
	}

	@GameTest(maxTicks = 200)
	public void spawning(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout l = Level1.props(seed).layout();
		int[] d = darkDistrict(l);
		c.check(d != null, "night watchman: a dark open district to test in");
		if (d == null) {
			c.done();
			return;
		}
		int x = d[0] * Level1Layout.DISTRICT + 20, z = d[1] * Level1Layout.DISTRICT + 18;
		Headless.loadChunks(level, x, z, 72);
		level.getEntities(BackroomsEntities.NIGHT_WATCHMAN, e -> true).forEach(Entity::discard);
		ServerPlayer p = Headless.player(helper, level, x + 0.5, Level1Spawner.floorY(level, x, z), z + 0.5);
		// came down right here: too near the arrival
		p.setAttached(Level1Spawner.ARRIVAL, p.blockPosition());
		c.check(!NightWatchman.mayPlace(level, p), "night watchman: natural spawning refuses within 200 blocks of where the player came down");
		c.check(Level1Spawner.rules().stream().anyMatch(r -> r.type() == BackroomsEntities.NIGHT_WATCHMAN && r.fromArrival() >= 200 && r.cap() == 1),
				"night watchman: its Level1Spawner rule asks for 200+ blocks from the arrival, one at a time");
		// came down 260 blocks away
		p.setAttached(Level1Spawner.ARRIVAL, p.blockPosition().offset(260, 0, 0));
		c.check(NightWatchman.mayPlace(level, p), "night watchman: 260 blocks from the arrival it may place one");
		int tries = 30, placed = 0;
		String bad = "";
		for (int i = 0; i < tries; i++) {
			NightWatchman w = NightWatchman.spawnNear(level, p, level.getRandom());
			if (w == null) continue;
			placed++;
			double dist = Math.hypot(w.getX() - p.getX(), w.getZ() - p.getZ());
			boolean seen = Burnout.seen(p, w.blockPosition());
			if (dist < 35.5 || dist > 57 || seen || w.stations().size() != 4) bad += String.format(" %.0f%s", dist, seen ? " seen" : "");
			if (i == 0) {
				c.check(!NightWatchman.mayPlace(level, p), "night watchman: never a second while one is in the level");
				// its round passes the player: the player's district is one of its four
				long mine = Level1Layout.key(Level1Layout.district(p.getBlockX()), Level1Layout.district(p.getBlockZ()));
				c.check(w.stations().contains(mine), "night watchman: its round takes in the player's own district");
			}
			w.discard();
		}
		System.out.println("[headless] night watchman placed " + placed + " of " + tries);
		c.check(placed * 10 >= tries * 8, "night watchman: a try finds a spot " + placed + " of " + tries + " times (about 9 in 10)");
		c.check(bad.isEmpty(), "night watchman: every one placed 36-56 blocks off, out of sight, on a round of four" + (bad.isEmpty() ? "" : " (" + bad + ")"));
		// the whistle calls the dark's things: with none about, one or two come out of the dark
		level.getEntities(BackroomsEntities.BURNOUT, e -> true).forEach(Entity::discard);
		int n = NightWatchman.call(level, p);
		int near = level.getEntities(BackroomsEntities.BURNOUT, p.getBoundingBox().inflate(NightWatchman.CALL), Entity::isAlive).size();
		c.check(n >= 1 && near >= 1 && near <= 2, "night watchman: its whistle brings Burnouts out of the dark when none are about (" + near + ")");
		level.getEntities(BackroomsEntities.BURNOUT, e -> true).forEach(Entity::discard);
		Headless.leave(p);
		c.done();
	}

	private record W(double x, double z, byte state, int found, int whistles, int called, int clocked, int windups, int strikes) {}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 3000)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout l = Level1.props(seed).layout();
		int[] d = darkDistrict(l);
		c.check(d != null, "night watchman: a dark open district to test in");
		if (d == null) {
			c.done();
			return;
		}
		int x0 = d[0] * Level1Layout.DISTRICT, z0 = d[1] * Level1Layout.DISTRICT;
		int y = Level1Spawner.floorY(level, x0 + 24, z0 + 18);
		Headless.loadChunks(level, x0 + 24, z0 + 24, 64);
		// a clear strip across the district, between the pillar rows (z 14..22), and a closed concrete box at its end
		cmd(helper, "fill " + (x0 + 2) + " " + y + " " + (z0 + 14) + " " + (x0 + 46) + " " + (y + 6) + " " + (z0 + 22) + " air");
		cmd(helper, "fill " + (x0 + 40) + " " + y + " " + (z0 + 15) + " " + (x0 + 44) + " " + (y + 3) + " " + (z0 + 19) + " minecraft:stone hollow");
		level.getEntities(BackroomsEntities.NIGHT_WATCHMAN, e -> true).forEach(Entity::discard);
		level.getEntities(BackroomsEntities.BURNOUT, e -> true).forEach(Entity::discard);

		ServerPlayer[] p = {Headless.player(helper, level, x0 + 20.5, y, z0 + 18.5)};
		p[0].setGameMode(GameType.CREATIVE);   // part 1: it mustn't find anyone
		NightWatchman[] w = new NightWatchman[1];
		Burnout[] b = new Burnout[1];
		List<double[]> track = new ArrayList<>();
		int[] t = {0};
		float[][] body = new float[2][];
		W[] s = new W[4];
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(new BlockPos(x0 + 4, y, z0 + 18)) && level.isPositionEntityTicking(new BlockPos(x0 + 44, y, z0 + 18)),
				ready -> c.check(ready, "night watchman: the district is loaded and ticking"));
		// ---- 1. its lantern is real light; it walks its round and clocks in at the breaker pillar ----
		steps.then(() -> {
			w[0] = summon(level, x0 + 6.5, y, z0 + 18.5, -90);
			w[0].setRound(d[0], d[1]);
		}).waitFor(80, () -> lit(level, w[0], false) >= NightWatchman.GLOW_LEVEL - 1 && lit(level, w[0], true) >= NightWatchman.BEAM_LEVEL - 1, ok -> {
			// waits for the light engine (slow on a loaded machine) rather than reading after a fixed few ticks
			int glow = lit(level, w[0], false), beam = lit(level, w[0], true);
			c.check(glow >= NightWatchman.GLOW_LEVEL - 1, "night watchman: its lantern lights the cells round it (block light " + glow + ")");
			c.check(beam >= NightWatchman.BEAM_LEVEL - 1, "night watchman: its beam lights where it points (block light " + beam + ")");
		}).waitFor(900, () -> {
			t[0]++;
			if (t[0] % 10 == 0) track.add(new double[] {t[0], w[0].getX(), w[0].getZ()});
			return w[0].clocked > 0 || w[0].state() == NightWatchman.CLOCKING;
		}, clocked -> {
			BlockPos pil = new BlockPos(x0 + 24, y, z0 + 24);
			double dist = Math.sqrt(w[0].blockPosition().distSqr(pil));
			c.check(clocked && dist < 5, "night watchman: walks its round to the district's breaker pillar and stops at it (" + String.format("%.1f", dist) + " blocks off)");
			double speed = 0;
			for (int i = 2; i < track.size(); i++) {
				double[] a = track.get(i), q = track.get(i - 2);
				speed = Math.max(speed, Math.hypot(a[1] - q[1], a[2] - q[2]) / ((a[0] - q[0]) / 20.0));
			}
			c.check(speed > 0.9 && speed < 2.3, "night watchman: on its round it walks slowly (" + String.format("%.1f", speed) + " blocks/s)");
		}).waitFor(120, () -> w[0].clocked > 0, done -> c.check(done, "night watchman: turns its key and goes on to the next station"))
		// ---- 2. the beam finds a player: lantern up, the whistle, a Burnout far off turns toward them ----
		.then(() -> {
			// Chunk unload calls setRemoved directly. A beam can reach into a chunk that stays loaded.
			BlockPos at = BlockPos.containing(w[0].lanternPos());
			var cells = Lights.cells(level).stream().filter(pos -> pos.distSqr(at) <= 4).toList();
			w[0].setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
			c.check(!cells.isEmpty() && cells.stream().noneMatch(pos -> Lights.claimed(level, pos)),
					"night watchman: the lantern releases its claims on unload");
			p[0].setGameMode(GameType.SURVIVAL);
			p[0].teleportTo(level, x0 + 22.5, y, z0 + 18.5, Set.of(), 90, 0, false);
			body[0] = body(p[0]);
			BlockPos far = farDark(level, p[0], 36, 46);
			if (far != null) {
				b[0] = BackroomsEntities.BURNOUT.create(level, EntitySpawnReason.COMMAND);
				b[0].setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
				b[0].setPersistenceRequired();
				level.addFreshEntity(b[0]);
			}
			w[0] = summon(level, x0 + 8.5, y, z0 + 18.5, -90);
			w[0].setRound(d[0], d[1]);
		}).waitFor(60, () -> w[0].found > 0, found -> {
			c.check(found, "night watchman: its beam finds a player 14 blocks ahead of it");
		}).waitFor(20, () -> w[0].whistles > 0, whistled -> {
			s[0] = state(w[0]);
			c.check(whistled && s[0].state() == NightWatchman.FOUND_YOU, "night watchman: it stops, lifts the lantern and blows its whistle");
			c.check(b[0] != null, "night watchman: a dark spot 36-46 blocks off for a Burnout");
		}).idle(4).then(() -> {
			BlockPos goal = b[0] == null || b[0].getNavigation().getPath() == null ? null : b[0].getNavigation().getPath().getTarget();
			double off = goal == null ? -1 : Math.sqrt(goal.distSqr(p[0].blockPosition()));
			c.check(w[0].called >= 1 && goal != null && off < 4, "night watchman: the whistle turns a Burnout 36-46 blocks off toward the player (" + w[0].called + " called, path ends " + String.format("%.1f", off) + " off)");
			if (b[0] != null) b[0].discard();
		})
		// ---- 3. it comes at a walk, winds up in reach, strikes without killing ----
		.waitFor(400, () -> w[0].strikes > 0, struck -> {
			c.check(w[0].windups > 0, "night watchman: winds up the truncheon in reach");
			c.check(struck, "night watchman: comes for the player and strikes");
		}).idle(3).then(() -> {
			float[] b1 = body(p[0]);
			String hurt = "";
			for (BodyPart bp : BodyPart.values()) {
				if (b1[bp.ordinal()] < body[0][bp.ordinal()]) hurt += (hurt.isEmpty() ? "" : ", ") + bp;
			}
			c.check(!hurt.isEmpty() && !hurt.contains("LEG") && !hurt.contains("FOOT"), "night watchman: the truncheon lands on the head, torso or an arm (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
			c.check(p[0].isAlive(), "night watchman: one strike doesn't kill from full");
			s[1] = state(w[0]);
		})
		// ---- 4. a step back during the wind-up: it misses ----
		.waitFor(120, () -> w[0].state() == NightWatchman.WINDING && w[0].windups > s[1].windups(), wound -> {
			if (wound) p[0].teleportTo(level, p[0].getX() + 4.5, y, p[0].getZ(), Set.of(), 90, 0, false);
			body[1] = body(p[0]);
			c.check(wound, "night watchman: winds up again after its pause");
		}).idle(NightWatchman.WINDUP + 4).then(() -> {
			float[] b2 = body(p[0]);
			boolean unhurt = true;
			for (int i = 0; i < b2.length; i++) if (b2[i] < body[1][i] - 0.5f) unhurt = false;
			c.check(w[0].strikes == s[1].strikes() && unhurt, "night watchman: stepping out of reach during the wind-up makes it miss");
		})
		// ---- 5. out of its light it loses them, searches, goes back to its round ----
		.then(() -> p[0].teleportTo(level, x0 + 42.5, y + 1, z0 + 17.5, Set.of(), 90, 0, false))
		.waitFor(NightWatchman.LOSE + 60, () -> w[0].state() == NightWatchman.SEARCHING, lost -> {
			c.check(lost, "night watchman: shut away out of its light, it loses the player and searches");
		}).waitFor(NightWatchman.SEARCH + 400, () -> w[0].state() == NightWatchman.ROUND, back -> {
			c.check(back && w[0].quarry() == null, "night watchman: after its search it goes back to its round");
		}).run(() -> {
			Headless.leave(p[0]);
			level.getEntities(BackroomsEntities.NIGHT_WATCHMAN, e -> true).forEach(Entity::discard);
			level.getEntities(BackroomsEntities.BURNOUT, new AABB(x0 - 64, -32, z0 - 64, x0 + 112, 64, z0 + 112), e -> true).forEach(Entity::discard);
		});
	}

	/** The brightest block light among its carried cells: round the lantern, or (beam) further off down the beam. */
	private static int lit(ServerLevel level, NightWatchman w, boolean beam) {
		BlockPos at = BlockPos.containing(w.lanternPos());
		int best = 0;
		for (BlockPos cell : Lights.cells(level)) {
			if (beam ? cell.distSqr(at) > 9 : cell.distSqr(at) <= 4) best = Math.max(best, level.getBrightness(LightLayer.BLOCK, cell));
		}
		return best;
	}

	private static NightWatchman summon(ServerLevel level, double x, double y, double z, float yaw) {
		NightWatchman w = BackroomsEntities.NIGHT_WATCHMAN.create(level, EntitySpawnReason.COMMAND);
		w.setPos(x, y, z);
		w.setYRot(yaw);
		w.setYBodyRot(yaw);
		w.setYHeadRot(yaw);
		w.setPersistenceRequired();
		level.addFreshEntity(w);
		return w;
	}

	/** A dark standable cell min..max blocks from the player (horizontally), or null. */
	private static BlockPos farDark(ServerLevel level, ServerPlayer p, int min, int max) {
		for (int i = 0; i < 400; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2, r = min + level.getRandom().nextDouble() * (max - min);
			int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
			BlockPos cell = new BlockPos(x, Level1Spawner.floorY(level, x, z), z);
			if (level.hasChunkAt(cell) && Burnout.standable(level, cell) && Burnout.dark(level, cell)) return cell;
		}
		return null;
	}

	private static W state(NightWatchman w) {
		return new W(w.getX(), w.getZ(), w.state(), w.found, w.whistles, w.called, w.clocked, w.windups, w.strikes);
	}

	private static void cmd(GameTestHelper helper, String c) {
		Headless.command(helper, "execute in backrooms:level_1 run " + c);
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}

	static Vec3 at(int x, int y, int z) {
		return new Vec3(x + 0.5, y, z + 0.5);
	}
}
