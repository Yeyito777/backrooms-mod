package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Level0Spawner;
import com.yeyito.backrooms.entity.Sop;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;

/**
 * The Sop in the game (BACKROOMS_QA=sop): it lies still until a player comes near, rises at the end of a dormant
 * cycle and switches its hitbox 6 ticks in, crawls after the player slower than a sprint and bites, lies back down
 * where it stopped once it loses the player, and natural spawns put it on soaked carpet. Every wait polls with a
 * timeout, so a failing check fails fast.
 */
final class SopQa {
	private SopQa() {}

	/** A spot: the block corner the Sop lies centred on, and an open direction to approach it from. */
	record Site(int x, int z, int dx, int dz) {}

	/** What the server sees of one Sop at a tick. */
	record Snap(byte state, int since, float height, float width, double x, double y, double z, float yaw, long time, boolean exists) {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] spawn = Level0.spawnColumn(seed);
		Site wet = find(props, spawn, Level0Layout.Floor.SOAKED);
		Site dry = find(props, spawn, Level0Layout.Floor.CARPET);
		ClickQa.check(wet != null, "sop: found a lit soaked patch with an open approach (" + wet + ")");
		if (wet == null) return;
		GameType mode = ctx.computeOnClient(mc -> mc.gameMode.getPlayerMode());
		String difficulty = server.computeOnServer(s -> s.getWorldData().getDifficulty().getSerializedName());
		Body body0 = server.computeOnServer(s -> Health.body(s.getPlayerList().getPlayers().get(0)).copy());
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("difficulty normal");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:sop]");
		server.runCommand("gamemode survival @a");
		try {
			behaviour(ctx, world, props, wet);
			if (dry != null) dryShot(ctx, world, dry);
			spawning(ctx, world, wet);
		} finally {
			server.runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:sop]");
			server.runCommand("gamemode " + mode.getName() + " @a");
			server.runCommand("difficulty " + difficulty);
			server.runCommand("gamerule spawn_mobs false");
			// the bite's wound goes away with the test: the player gets the body it came in with
			server.computeOnServer(s -> {
				for (ServerPlayer p : s.getPlayerList().getPlayers()) {
					p.setAttached(Health.BODY, body0.copy());
					p.setHealth(p.getMaxHealth());
				}
				return null;
			});
			hud(ctx, true);
		}
	}

	// ---- behaviour ----

	private static void behaviour(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, Site site) {
		var server = world.getServer();
		double cx = site.x, cz = site.z;
		// the player stands 8 blocks off, looking at the patch
		tpFacing(ctx, world, cx + site.dx * 8.0, cz + site.dz * 8.0, cx, cz);
		UUID id = server.computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			Sop sop = Sop.spawnDormant(level, new BlockPos(site.x, Level0Layout.FLOOR_Y + 1, site.z), yawToward(site), EntitySpawnReason.COMMAND);
			if (sop != null) sop.setPersistenceRequired();
			return sop == null ? null : sop.getUUID();
		});
		ClickQa.check(id != null, "sop: summoned dormant on the soaked patch");
		if (id == null) return;

		// dormant: a full dormant cycle (and more) with the player 8 blocks off; it stays flat and does not move
		Snap first = snap(world, id);
		ctx.waitTicks(Sop.DORMANT_LOOP + 20);
		Snap later = snap(world, id);
		ClickQa.check(first.state == Sop.DORMANT && later.state == Sop.DORMANT && later.since == first.since,
				"sop: stays dormant with a player 8 blocks away for 5 s (state " + later.state + ")");
		ClickQa.check(Math.abs(later.height - 0.25F) < 1e-4 && Math.abs(later.width - 1.5F) < 1e-4,
				"sop: dormant hitbox 1.5 x 0.25 (" + later.width + " x " + later.height + ")");
		ClickQa.check(dist(first, later) < 1e-3, "sop: dormant does not move");
		ClickQa.check(Math.abs(Mth.wrapDegrees(later.yaw) % 90.0F) < 0.01F, "sop: dormant yaw on the block grid (" + later.yaw + ")");
		boolean clientDormant = ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof Sop s && s.getUUID().equals(id)) return s.dormantAnimationState.isStarted();
			return false;
		});
		ClickQa.check(clientDormant, "sop: client plays the dormant loop");
		ClickQa.check(clientLook(ctx, id) == Boolean.TRUE, "sop: on soaked carpet it takes the wet carpet look");

		// a shot of it lying on the wet carpet, 6 blocks off (outside its wake range)
		tpFacing(ctx, world, cx + site.dx * 6.0, cz + site.dz * 6.0, cx, cz);
		hud(ctx, false);
		Qa.shot(ctx, "sop-1-dormant-wet-carpet");
		tpFacing(ctx, world, cx + site.dx * 5.0 + site.dz * 1.5, cz + site.dz * 5.0 + site.dx * 1.5, cx, cz);
		Qa.shot(ctx, "sop-1b-dormant-wet-carpet-angle");

		// approach: step within 3 blocks and stand there; it rises at the end of a dormant cycle
		int dormantSince = snap(world, id).since;
		tpFacing(ctx, world, cx + site.dx * 3.0, cz + site.dz * 3.0, cx, cz);
		Snap rising = poll(ctx, world, id, Sop.DORMANT_LOOP + 40, s -> s.state != Sop.DORMANT);
		ClickQa.check(rising != null && rising.state == Sop.RISING, "sop: rises once a player is within 3 blocks"
				+ (rising == null ? " (timed out)" : " (state " + rising.state + ")"));
		if (rising == null || rising.state != Sop.RISING) return;
		ClickQa.check((rising.since - dormantSince) % Sop.DORMANT_LOOP == 0,
				"sop: rise starts at the end of a dormant cycle (" + (rising.since - dormantSince) + " ticks after dormant began)");
		// every tick of the rise: low hitbox before tick 6, risen hitbox from it, never moves
		List<Snap> rise = new ArrayList<>();
		rise.add(rising);
		boolean shotRise = false;
		for (int i = 0; i < Sop.RISE + 5; i++) {
			ctx.waitTick();
			Snap s = snap(world, id);
			if (s.state != Sop.RISING) break;
			rise.add(s);
			if (!shotRise && s.time - s.since >= 14) {
				shotRise = true;
				Qa.shot(ctx, "sop-2-rising");
			}
		}
		boolean boxOk = true, still = true;
		StringBuilder boxes = new StringBuilder();
		for (Snap s : rise) {
			long t = s.time - s.since;
			float want = t >= Sop.RISE_TALL_AT ? 1.1F : 0.25F;
			// the server's box changes during the tick it reaches RISE_TALL_AT; allow it to be read either side of that tick
			if (Math.abs(s.height - want) > 1e-4 && t != Sop.RISE_TALL_AT) boxOk = false;
			if (dist(s, rising) > 1e-3) still = false;
			if (boxes.length() < 120) boxes.append(t).append(':').append(s.height).append(' ');
		}
		ClickQa.check(rise.size() >= 20 && boxOk, "sop: hitbox switches from 0.25 to 1.1 tall at tick " + Sop.RISE_TALL_AT + " of the rise (" + boxes + ")");
		ClickQa.check(still, "sop: does not move while rising");
		Snap risen = poll(ctx, world, id, 20, s -> s.state != Sop.RISING);
		ClickQa.check(risen != null && (risen.state == Sop.STANDING || risen.state == Sop.CRAWLING) && Math.abs(risen.width - 1.25F) < 1e-4,
				"sop: risen after " + Sop.RISE + " ticks with hitbox 1.25 x 1.1 (" + (risen == null ? "timed out" : risen.width + " x " + risen.height) + ")");
		if (risen == null) return;
		ctx.waitTicks(2);
		float clientHeight = ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof Sop s && s.getUUID().equals(id)) return s.getBbHeight();
			return -1F;
		});
		ClickQa.check(Math.abs(clientHeight - 1.1F) < 1e-4, "sop: client hitbox is the risen one too (" + clientHeight + ")");

		// chase: back off to 15 blocks and stand still; it crawls over and bites
		float hp0 = server.computeOnServer(s -> s.getPlayerList().getPlayers().get(0).getHealth());
		float[] skin0 = server.computeOnServer(s -> skins(s.getPlayerList().getPlayers().get(0)));
		tpFacing(ctx, world, cx + site.dx * 15.0, cz + site.dz * 15.0, cx, cz);
		Snap crawlStart = poll(ctx, world, id, 40, s -> s.state == Sop.CRAWLING);
		ClickQa.check(crawlStart != null, "sop: crawls after the player");
		if (crawlStart == null) return;
		ctx.waitTicks(10);
		Snap a = snap(world, id);
		ctx.waitTicks(20);
		Snap b = snap(world, id);
		Qa.shot(ctx, "sop-3-crawling");
		double px = cx + site.dx * 15.0, pz = cz + site.dz * 15.0;
		if (poll(ctx, world, id, 60, s -> s.state == Sop.CRAWLING && Math.hypot(s.x - px, s.z - pz) < 4.5) != null) Qa.shot(ctx, "sop-3b-crawling-close");
		double speed = dist(a, b) / ((b.time - a.time) / 20.0);
		ClickQa.check(speed > 3.5 && speed < 5.3, String.format("sop: crawls at %.2f blocks/s, slower than a sprinting player (5.6)", speed));
		hud(ctx, true);
		Snap bit = poll(ctx, world, id, 200, s -> server.computeOnServer(sv -> {
			var last = sv.getPlayerList().getPlayers().get(0).getLastHurtByMob();
			return last != null && last.getUUID().equals(id);
		}));
		float hp1 = server.computeOnServer(s -> s.getPlayerList().getPlayers().get(0).getHealth());
		boolean byIt = server.computeOnServer(s -> {
			var last = s.getPlayerList().getPlayers().get(0).getLastHurtByMob();
			return last != null && last.getUUID().equals(id);
		});
		ClickQa.check(bit != null && byIt, "sop: bites the player (health " + hp0 + " -> " + hp1 + ")");
		ClickQa.check(hp0 - hp1 <= 6.0F, "sop: one bite is not a one-shot (" + (hp0 - hp1) + " damage)");
		// the bite lands on a leg as a bite wound (Damage.aimed), nowhere else
		String wound = server.computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			Body body = Health.body(p);
			float[] skin1 = skins(p);
			StringBuilder legs = new StringBuilder(), others = new StringBuilder();
			for (BodyPart part : BodyPart.ALL) {
				boolean hurt = skin1[part.ordinal()] < skin0[part.ordinal()] || body.part(part).bitten > 0;
				if (!hurt) continue;
				(part.leg() ? legs : others).append(part.id).append(body.part(part).bitten > 0 ? "(bitten) " : " ");
			}
			return "legs: " + legs.toString().trim() + "; others: " + others.toString().trim();
		});
		ClickQa.check(wound.contains("(bitten)") && wound.endsWith("others: ") && !wound.startsWith("legs: ;"),
				"sop: a bite wounds a leg as a bite (" + wound + ")");

		// lose it: the player goes 28+ blocks off (past its 16 give-up range); it stops and lies down where it is
		server.computeOnServer(s -> { for (ServerPlayer p : s.getPlayerList().getPlayers()) p.setHealth(p.getMaxHealth()); return null; });
		hud(ctx, false);
		Snap here = snap(world, id);
		int[] away = farColumn(props, here.x, here.z, 28, 40);
		ClickQa.check(away != null, "sop: found an open spot 28-40 blocks off to retreat to");
		if (away == null) return;
		tpFacing(ctx, world, away[0] + 0.5, away[1] + 0.5, here.x, here.z);
		List<Snap> trace = new ArrayList<>();
		Snap flat = null;
		for (int i = 0; i < 200; i++) {
			ctx.waitTick();
			Snap s = snap(world, id);
			trace.add(s);
			if (s.state == Sop.FLATTENING) {
				flat = s;
				break;
			}
		}
		ClickQa.check(flat != null, "sop: starts to lie back down after losing the player");
		if (flat == null) return;
		// the crawl stops only at a crawl cycle end (the standing pose), and it flattens from standing
		boolean seams = true;
		for (int i = 1; i < trace.size(); i++) {
			Snap p = trace.get(i - 1), s = trace.get(i);
			if (p.state == Sop.CRAWLING && s.state != Sop.CRAWLING && (s.since - p.since) % Sop.CRAWL_LOOP != 0) seams = false;
			if (s.state == Sop.FLATTENING && p.state != Sop.STANDING && p.state != Sop.FLATTENING) seams = false;
		}
		ClickQa.check(seams, "sop: crawl ends on a cycle boundary and flatten starts from the standing pose");
		Snap before = trace.size() > 1 ? trace.get(trace.size() - 2) : flat;
		List<Snap> down = new ArrayList<>();
		down.add(flat);
		for (int i = 0; i < Sop.FLATTEN + 10; i++) {
			ctx.waitTick();
			Snap s = snap(world, id);
			down.add(s);
			if (s.state == Sop.DORMANT) break;
		}
		Snap end = down.get(down.size() - 1);
		boolean lowOk = true;
		for (Snap s : down) {
			if (s.state != Sop.FLATTENING) continue;
			long t = s.time - s.since;
			float want = t >= Sop.FLATTEN_LOW_AT ? 0.25F : 1.1F;
			if (Math.abs(s.height - want) > 1e-4 && t != Sop.FLATTEN_LOW_AT) lowOk = false;
		}
		ClickQa.check(end.state == Sop.DORMANT && Math.abs(end.height - 0.25F) < 1e-4, "sop: dormant again with the low hitbox after flatten");
		ClickQa.check(lowOk, "sop: hitbox goes back to 0.25 at tick " + Sop.FLATTEN_LOW_AT + " of flatten");
		ClickQa.check(dist(before, end) < 0.3, String.format("sop: lies down where it stopped (moved %.2f)", dist(before, end)));
		ClickQa.check(Math.abs(Mth.wrapDegrees(end.yaw) % 90.0F) < 0.6F, "sop: lies down squared to the block grid (yaw " + end.yaw + ")");
		// it stays down while the player is far off
		ctx.waitTicks(Sop.DORMANT_LOOP + 10);
		ClickQa.check(snap(world, id).state == Sop.DORMANT, "sop: stays down once dormant again");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:sop]");
	}

	/** The same patch on dry carpet: a slightly raised wet patch. */
	private static void dryShot(ClientGameTestContext ctx, TestSingleplayerContext world, Site site) {
		var server = world.getServer();
		server.runCommand("gamemode spectator @a");
		tpFacing(ctx, world, site.x + site.dx * 6.0, site.z + site.dz * 6.0, site.x, site.z);
		server.computeOnServer(s -> {
			Sop sop = Sop.spawnDormant(s.getLevel(Level0.LEVEL), new BlockPos(site.x, Level0Layout.FLOOR_Y + 1, site.z), yawToward(site), EntitySpawnReason.COMMAND);
			if (sop != null) sop.setPersistenceRequired();
			return null;
		});
		ctx.waitTicks(10);
		UUID dryId = server.computeOnServer(s -> {
			for (Sop sop : s.getLevel(Level0.LEVEL).getEntities(BackroomsEntities.SOP, e -> e.isAlive())) return sop.getUUID();
			return null;
		});
		ClickQa.check(dryId != null && clientLook(ctx, dryId) == Boolean.FALSE, "sop: on dry carpet it keeps the wet-patch look");
		hud(ctx, false);
		Qa.shot(ctx, "sop-4-dormant-dry-carpet");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:sop]");
		server.runCommand("gamemode survival @a");
	}

	// ---- natural spawning ----

	private static void spawning(ClientGameTestContext ctx, TestSingleplayerContext world, Site site) {
		var server = world.getServer();
		hud(ctx, true);
		boolean registered = Level0Spawner.rules().stream().anyMatch(r -> r.type() == BackroomsEntities.SOP);
		ClickQa.check(registered, "sop: has a natural-spawn rule");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:sop]");
		// stand by the soaked patch so soaked carpet is in range; run the rule's tries directly (its own period is 20 s)
		tpFacing(ctx, world, site.x + site.dx * 20.0, site.z + site.dz * 20.0, site.x, site.z);
		int placed = server.computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			Level0Spawner.Rule rule = Level0Spawner.rules().stream().filter(r -> r.type() == BackroomsEntities.SOP).findFirst().orElseThrow();
			int n = 0;
			for (int i = 0; i < 400 && n < 6; i++) if (rule.trySpawn(level, player, level.getRandom())) n++;
			return n;
		});
		ctx.waitTicks(5);
		String where = server.computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			int ok = 0, total = 0;
			StringBuilder bad = new StringBuilder();
			for (Sop sop : level.getEntities(BackroomsEntities.SOP, player.getBoundingBox().inflate(80), e -> e.isAlive())) {
				total++;
				int x = Mth.floor(sop.getX() - 0.5), z = Mth.floor(sop.getZ() - 0.5);
				int floorY = new Level0Layout(level.getSeed()).floorY(x, z);
				boolean wet = true;
				for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
					if (!level.getBlockState(new BlockPos(x + dx, floorY, z + dz)).is(BackroomsBlocks.WET_CARPET)) wet = false;
				}
				boolean onGrid = Math.abs(sop.getX() - Math.round(sop.getX())) < 1e-6 && Math.abs(sop.getZ() - Math.round(sop.getZ())) < 1e-6;
				if (wet && onGrid && sop.state() == Sop.DORMANT && Math.abs(sop.getY() - (floorY + 1)) < 1e-6) ok++;
				else bad.append(String.format(" (%.1f %.1f %.1f)", sop.getX(), sop.getY(), sop.getZ()));
			}
			return ok + "/" + total + bad;
		});
		int ok = Integer.parseInt(where.substring(0, where.indexOf('/')));
		int total = Integer.parseInt(where.substring(where.indexOf('/') + 1).split(" ")[0]);
		ClickQa.check(placed > 0 && total == placed && ok == total,
				"sop: natural spawns lie dormant on 2 x 2 soaked carpet (" + placed + " placed, " + where + " on wet carpet)");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:sop]");
	}

	// ---- helpers ----

	/** Nearest lit spot (spiralling out from the spawn) where a 2 x 2 of this floor has open room on one side. */
	static Site find(Level0Props props, int[] from, Level0Layout.Floor floor) {
		Level0Layout l = props.layout();
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int r = 0; r < 400; r++) {
			for (int i = -r; i <= r; i++) {
				for (int[] c : new int[][] {{i, -r}, {i, r}, {-r, i}, {r, i}}) {
					int x = from[0] + c[0], z = from[1] + c[1];
					if (!patch(props, x, z, floor) || !lit(l, x, z)) continue;
					for (int[] d : dirs) if (open(props, x, z, d)) return new Site(x, z, d[0], d[1]);
				}
			}
		}
		return null;
	}

	private static boolean patch(Level0Props props, int x, int z, Level0Layout.Floor floor) {
		Level0Layout l = props.layout();
		for (int dx = -1; dx <= 0; dx++) for (int dz = -1; dz <= 0; dz++) {
			if (l.floor(x + dx, z + dz) != floor || l.wall(x + dx, z + dz) || !props.clear(x + dx, z + dz)) return false;
			if (l.floorY(x + dx, z + dz) != Level0Layout.FLOOR_Y || l.step(x + dx, z + dz)) return false;
		}
		return true;
	}

	private static boolean lit(Level0Layout l, int x, int z) {
		if (l.dark(x, z)) return false;
		for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (l.ceiling(x + dx, z + dz) == Level0Layout.Ceiling.LIGHT) return true;
		return false;
	}

	/** A 3-wide open lane 21 blocks long from the patch along d (and the patch's own other half). */
	private static boolean open(Level0Props props, int x, int z, int[] d) {
		Level0Layout l = props.layout();
		for (int k = 1; k <= 21; k++) {
			for (double o = -1.5; o <= 1.5; o += 1.0) {
				double px = x + d[0] * k + d[1] * o, pz = z + d[1] * k + d[0] * o;
				int bx = Mth.floor(px), bz = Mth.floor(pz);
				if (l.wall(bx, bz) || !props.clear(bx, bz)) return false;
			}
		}
		return true;
	}

	/** An open, prop-free column between min and max blocks from (x, z), or null. */
	private static int[] farColumn(Level0Props props, double x, double z, int min, int max) {
		Level0Layout l = props.layout();
		for (int r = min; r <= max; r++) {
			for (int i = 0; i < 64; i++) {
				double a = i * Math.PI * 2 / 64;
				int bx = Mth.floor(x + Math.cos(a) * r), bz = Mth.floor(z + Math.sin(a) * r);
				boolean ok = true;
				for (int dx = -1; dx <= 1 && ok; dx++) for (int dz = -1; dz <= 1 && ok; dz++) ok = !l.wall(bx + dx, bz + dz) && props.clear(bx + dx, bz + dz);
				if (ok) return new int[] {bx, bz};
			}
		}
		return null;
	}

	/** The client's soakedLook for the Sop, or null if the client has not got it. */
	private static Boolean clientLook(ClientGameTestContext ctx, UUID id) {
		return ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof Sop s && s.getUUID().equals(id)) return s.soakedLook;
			return null;
		});
	}

	private static float yawToward(Site site) {
		// yaw 0 faces +z
		return (float) Math.toDegrees(Math.atan2(-site.dx, site.dz));
	}

	private static void tpFacing(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, double lookX, double lookZ) {
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + x + " " + Level0Qa.standY(world, x, z) + " " + z
				+ " facing " + lookX + " " + (Level0Layout.FLOOR_Y + 1.1) + " " + lookZ);
		ctx.waitTicks(3);
		world.getConnection().waitForChunksRender();
	}

	private static void hud(ClientGameTestContext ctx, boolean shown) {
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden() == shown) mc.gui.hud.toggle(); });
	}

	static Snap snap(TestSingleplayerContext world, UUID id) {
		return world.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			if (!(level.getEntity(id) instanceof Sop sop)) return new Snap((byte) -1, 0, 0, 0, 0, 0, 0, 0, level.getGameTime(), false);
			return new Snap(sop.state(), sop.since(), sop.getBbHeight(), sop.getBbWidth(), sop.getX(), sop.getY(), sop.getZ(), sop.getYRot(), level.getGameTime(), true);
		});
	}

	/** Polls every tick for up to {@code ticks}; the first snap that matches, or null. */
	static Snap poll(ClientGameTestContext ctx, TestSingleplayerContext world, UUID id, int ticks, Function<Snap, Boolean> until) {
		for (int i = 0; i < ticks; i++) {
			Snap s = snap(world, id);
			if (!s.exists) return null;
			if (until.apply(s)) return s;
			ctx.waitTick();
		}
		return null;
	}

	private static float[] skins(ServerPlayer p) {
		Body b = Health.body(p);
		float[] out = new float[BodyPart.ALL.length];
		for (BodyPart part : BodyPart.ALL) out[part.ordinal()] = b.part(part).skin;
		return out;
	}

	private static double dist(Snap a, Snap b) {
		return Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z));
	}
}
