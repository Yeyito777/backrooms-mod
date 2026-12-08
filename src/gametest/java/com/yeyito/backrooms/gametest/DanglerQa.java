package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Dangler;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Dangler in the game (BACKROOMS_QA=dangler): missing tiles generate in dim spots, natural spawns sit under
 * them and lower out of the ceiling, it idles, reaches for and hits a player who walks under it (not fatally, after a
 * telegraph), misses one who backs off, retracts when stared at or hurt, hides with no hitbox, and lowers again only
 * while nobody watches the hole.
 */
final class DanglerQa {
	/** The walk-through lanes use a hole over the usual floor (y 0) and ceiling (y 5); holes elsewhere follow the layout. */
	private static final int FLOOR = Level0Layout.FLOOR_Y + 1, CEIL = Level0Layout.CEILING_Y;
	private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	private DanglerQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		Level0Props props = new Level0Props(new Level0Layout(seed));
		String difficulty = server.computeOnServer(s -> s.getWorldData().getDifficulty().getSerializedName());
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		killAll(world);
		// a mouse button held over from earlier steps would have the player chipping at the ceiling (crumbs in the shots)
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.runOnClient(mc -> { if (mc.gameMode != null) mc.gameMode.stopDestroyBlock(); });

		// ---- tiles generate ----
		int r = 48;
		List<int[]> holes = Dangler.holes(seed, spawn[0], spawn[1], r);
		ClickQa.check(!holes.isEmpty(), "dangler: missing tiles are planned within " + r + " blocks of the spawn (" + holes.size() + ")");
		int[] world0 = server.computeOnServer(s -> {
			ServerLevel l = s.getLevel(Level0.LEVEL);
			int found = 0, lit = 0;
			for (int x = spawn[0] - r; x <= spawn[0] + r; x++) for (int z = spawn[1] - r; z <= spawn[1] + r; z++) {
				l.getChunk(x >> 4, z >> 4);
				int cy = props.layout().ceilingY(x, z);
				if (!l.getBlockState(new BlockPos(x, cy, z)).is(Level0Barriers.MISSING_CEILING_TILE)) continue;
				found++;
				boolean light = false;
				for (int ox = -2; ox <= 2; ox++) for (int oz = -2; oz <= 2; oz++)
					if (l.getBlockState(new BlockPos(x + ox, cy, z + oz)).is(com.yeyito.backrooms.block.BackroomsBlocks.FLUORESCENT_LIGHT)) light = true;
				if (light) lit++;
			}
			return new int[] {found, lit};
		});
		ClickQa.check(world0[0] == holes.size() && world0[0] > 0, "dangler: the world has exactly the planned missing tiles (" + world0[0] + " in "
				+ (2 * r + 1) + "x" + (2 * r + 1) + ")");
		ClickQa.check(world0[1] == 0, "dangler: no missing tile has a light within 2 blocks (" + world0[1] + " do)");

		// ---- natural spawns sit under the tiles and lower out of them ----
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 90);
		server.runCommand("gamerule spawn_mobs true");
		int[] natural = null;
		for (int t = 0; t < 900 && natural == null; t += 10) {
			ctx.waitTicks(10);
			natural = server.computeOnServer(s -> {
				for (Dangler d : danglers(s)) {
					int x = (int) Math.floor(d.getX()), z = (int) Math.floor(d.getZ());
					boolean centred = Math.abs(d.getX() - x - 0.5) < 1e-6 && Math.abs(d.getZ() - z - 0.5) < 1e-6;
					return new int[] {x, z, centred ? 1 : 0, (int) Math.round(d.getY() * 100)};
				}
				return null;
			});
		}
		server.runCommand("gamerule spawn_mobs false");
		// keep what the other creatures' rules put down in that window out of the later lanes' counts
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player,type=!backrooms:dangler]");
		if (natural == null) ClickQa.check(false, "dangler: a natural spawn appears near the player within 45 s");
		else {
			int[] n = natural;
			int nCeil = props.layout().ceilingY(n[0], n[1]), nFloor = props.layout().floorY(n[0], n[1]) + 1;
			boolean underTile = server.computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(new BlockPos(n[0], nCeil, n[1])).is(Level0Barriers.MISSING_CEILING_TILE));
			ClickQa.check(underTile && n[2] == 1 && n[3] == nFloor * 100, "dangler: a natural spawn hangs right under a missing tile (" + n[0] + ", " + n[1] + ", y " + n[3] / 100.0 + ")");
			String first = phaseOf(world);
			String lowered = poll(ctx, world, 300, p -> p.equals("LOWER") || p.equals("IDLE"));
			ClickQa.check(first.equals("HIDDEN") || first.equals("LOWER") || first.equals("IDLE"), "dangler: a natural spawn starts hidden in the ceiling (" + first + ")");
			ClickQa.check(lowered != null, "dangler: the natural spawn lowers out of the ceiling while nobody looks (" + lowered + ")");
		}
		killAll(world);

		// ---- a hole with a clear walk through it ----
		List<int[]> usual = new java.util.ArrayList<>(holes);
		usual.removeIf(h -> props.layout().floorY(h[0], h[1]) != Level0Layout.FLOOR_Y || props.layout().ceilingY(h[0], h[1]) != CEIL);
		int[] lane = lane(props, usual, spawn);
		if (lane == null) {
			ClickQa.check(false, "dangler: a missing tile near the spawn with a clear straight walk under it");
			return;
		}
		int hx = lane[0], hz = lane[1], dx = lane[2], dz = lane[3];
		double cx = hx + 0.5, cz = hz + 0.5;
		Level0Qa.tp(ctx, world, cx - dx * 5, cz - dz * 5, yaw(dx, dz), 0);
		summon(world, cx, cz, yaw(dx, dz) + 180);
		String idle = poll(ctx, world, 80, p -> p.equals("IDLE"));
		ClickQa.check(idle != null, "dangler: summoned under the hole, it lowers then idles");
		boolean fixed = server.computeOnServer(s -> {
			Dangler d = danglers(s).get(0);
			return Math.abs(d.getX() - cx) < 1e-6 && Math.abs(d.getZ() - cz) < 1e-6 && Math.abs(d.getY() - FLOOR) < 1e-6;
		});
		ClickQa.check(fixed, "dangler: it stays fixed under the hole (no gravity, no drift)");
		ctx.waitTicks(5); // the client hears of the phase a tick or two after the server
		String anim = ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof Dangler d && !d.isDeadOrDying())
				return d.idleAnimationState.isStarted() + "/" + (d.reachAnimationState.isStarted() || d.lowerAnimationState.isStarted() || d.retractAnimationState.isStarted());
			return "none";
		});
		ClickQa.check(anim.equals("true/false"), "dangler: the client plays idle (sway) and nothing else (" + anim + ")");
		boolean sounds = ctx.computeOnClient(mc -> {
			for (String n : new String[] {"creak", "reach", "grab", "retract", "hurt", "death"})
				if (mc.getSoundManager().getSoundEvent(Identifier.fromNamespaceAndPath("backrooms", "entity.dangler." + n)) == null) return false;
			return true;
		});
		ClickQa.check(sounds, "dangler: its six sounds are in sounds.json");
		hud(ctx, false);
		Level0Qa.tp(ctx, world, cx - dx * 4.5, cz - dz * 4.5, yaw(dx, dz), -12);
		Qa.shot(ctx, "dangler-1-floor");

		// ---- looking up into the hole (in creative, so it doesn't reach); staring makes it pull back up ----
		server.runCommand("gamemode creative @a");
		lookFrom(ctx, world, cx - dx * 1.1, cz - dz * 1.1, cx, cz, 0.3);
		ctx.waitTicks(10);
		Qa.shot(ctx, "dangler-2-up");
		server.runCommand("gamemode survival @a");
		double sd = 2.2;
		lookFrom(ctx, world, cx - dx * sd, cz - dz * sd, cx, cz, 0);
		float hpBefore = server.computeOnServer(s -> danglers(s).get(0).getHealth());
		List<String> seen = new ArrayList<>();
		String retract = poll(ctx, world, 300, p -> { seen.add(p); return p.equals("RETRACT"); });
		float hpAfter = server.computeOnServer(s -> danglers(s).isEmpty() ? -1 : danglers(s).get(0).getHealth());
		ClickQa.check(retract != null && !seen.contains("REACH") && hpAfter == hpBefore, "dangler: stared at from " + sd + " blocks it retracts without reaching (" + seen.get(seen.size() - 1) + ")");
		String hidden = poll(ctx, world, 40, p -> p.equals("HIDDEN"));
		ClickQa.check(hidden != null, "dangler: after retract it is hidden");
		hiddenChecks(ctx, world);

		// ---- lowers again only while unwatched ----
		lookFrom(ctx, world, cx - dx * 3.5, cz - dz * 3.5, cx, cz, 0);
		ctx.waitTicks(100);
		ClickQa.check(phaseOf(world).equals("HIDDEN"), "dangler: it stays hidden through its cooldown");
		server.runCommand("execute in backrooms:level_0 run data merge entity @e[type=backrooms:dangler,limit=1] {cooldown:20}");
		boolean stayed = true;
		for (int t = 0; t < 200; t += 10) {
			ctx.waitTicks(10);
			if (!phaseOf(world).equals("HIDDEN")) stayed = false;
		}
		ClickQa.check(stayed, "dangler: cooldown over, it stays hidden for 10 s while the player watches the hole");
		server.runCommand("execute in backrooms:level_0 run tp @p ~ ~ ~ " + (yaw(dx, dz) + 180) + " 0");
		String lower = poll(ctx, world, 60, p -> p.equals("LOWER"));
		ClickQa.check(lower != null, "dangler: once the player looks away it lowers");
		ClickQa.check(poll(ctx, world, 60, p -> p.equals("IDLE")) != null, "dangler: after lowering it idles again");

		// ---- walking under it: telegraphed reach, a bad but not fatal hit ----
		heal(world);
		Level0Qa.tp(ctx, world, cx - dx * 6, cz - dz * 6, yaw(dx, dz), 0);
		float before = health(world);
		float[] body0 = body(world);
		long[] reachAt = {-1};
		double[] trigger = {-1};
		ctx.getInput().holdKey(o -> o.keyUp);
		for (int t = 0; t < 100 && reachAt[0] < 0; t++) {
			ctx.waitTick();
			if (phaseOf(world).equals("REACH")) {
				reachAt[0] = gameTime(world);
				trigger[0] = server.computeOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().get(0);
					return Math.hypot(p.getX() - cx, p.getZ() - cz);
				});
			}
		}
		long hitAt = -1;
		for (int t = 0; t < 40 && hitAt < 0; t++) {
			ctx.waitTick();
			if (!wounds(body0, body(world)).isEmpty()) hitAt = gameTime(world);
			if (t == 25) ctx.getInput().releaseKey(o -> o.keyUp);
		}
		ctx.getInput().releaseKey(o -> o.keyUp);
		float after = health(world);
		String wound = wounds(body0, body(world));
		ClickQa.check(reachAt[0] >= 0, "dangler: walking toward the hole sets off the reach (at " + String.format("%.2f", trigger[0]) + " blocks)");
		ClickQa.check(hitAt >= 0, "dangler: the reach hits the walking player (" + wound + "; hearts " + before + " -> " + after + ")");
		ClickQa.check(armsOrHead(wound), "dangler: the grab wounds an arm or the head, and nothing else (" + wound + ")");
		ClickQa.check(maxMuscleLoss(body0, body(world)) >= 30, "dangler: it hurts badly (" + maxMuscleLoss(body0, body(world)) + " muscle off the part it grabs)");
		ClickQa.check(after > 0 && alive(world), "dangler: the hit does not kill from full health");
		ClickQa.check(hitAt < 0 || hitAt - reachAt[0] >= 12, "dangler: the hit lands " + (hitAt - reachAt[0]) + " ticks after the reach starts (telegraph >= 0.6 s)");
		ClickQa.check(poll(ctx, world, 20, p -> p.equals("RETRACT_GRAB")) != null, "dangler: after the reach it plays retract_grab");
		ClickQa.check(poll(ctx, world, 40, p -> p.equals("HIDDEN")) != null, "dangler: then hides in the ceiling");

		// ---- mid-reach, seen by a player who stepped in and jumped back out of range: missed ----
		killAll(world);
		ctx.waitTicks(80); // the last one's death poof drifts about for a few seconds
		heal(world);
		Level0Qa.tp(ctx, world, cx - dx * 4, cz - dz * 4, yaw(dx, dz), 0);
		summon(world, cx, cz);
		poll(ctx, world, 80, p -> p.equals("IDLE"));
		float[] body2 = body(world);
		server.runCommand("execute in backrooms:level_0 run tp @p " + (cx - dx * 1.4) + " " + FLOOR + " " + (cz - dz * 1.4) + " " + yaw(dx, dz) + " -20");
		String reach2 = poll(ctx, world, 10, p -> p.equals("REACH"));
		lookFrom(ctx, world, cx - dx * 4.2, cz - dz * 4.2, cx, cz, -1.4, false);
		ctx.waitTicks(6);
		Qa.shot(ctx, "dangler-3-reach");
		poll(ctx, world, 30, p -> p.equals("RETRACT_GRAB"));
		String wound2 = wounds(body2, body(world));
		ClickQa.check(reach2 != null && wound2.isEmpty(), "dangler: a player who backs off out of reach after it lurches is missed (" + reach2 + ", wounds: " + wound2 + ")");

		// ---- on hard, standing right under it: still not fatal from full health ----
		killAll(world);
		server.runCommand("difficulty hard");
		heal(world);
		Level0Qa.tp(ctx, world, cx - dx * 4, cz - dz * 4, yaw(dx, dz), 0);
		summon(world, cx, cz);
		poll(ctx, world, 80, p -> p.equals("IDLE"));
		float[] body3 = body(world);
		server.runCommand("execute in backrooms:level_0 run tp @p " + (cx - dx * 0.6) + " " + FLOOR + " " + (cz - dz * 0.6) + " " + yaw(dx, dz) + " 0");
		poll(ctx, world, 40, p -> p.equals("RETRACT_GRAB"));
		ctx.waitTicks(20);
		String wound3 = wounds(body3, body(world));
		ClickQa.check(!wound3.isEmpty() && armsOrHead(wound3) && alive(world), "dangler: on hard a grab wounds (" + wound3 + ") but does not kill from full health");
		server.runCommand("difficulty normal");

		// ---- hurt: it retracts, and it dies hauling itself up ----
		killAll(world);
		heal(world);
		Level0Qa.tp(ctx, world, cx - dx * 5, cz - dz * 5, yaw(dx, dz), 0);
		summon(world, cx, cz);
		poll(ctx, world, 80, p -> p.equals("IDLE"));
		server.runCommand("execute in backrooms:level_0 run damage @e[type=backrooms:dangler,limit=1] 3 minecraft:generic");
		ClickQa.check(poll(ctx, world, 5, p -> p.equals("RETRACT")) != null, "dangler: hurt while idle, it retracts");
		poll(ctx, world, 40, p -> p.equals("HIDDEN"));
		killAll(world);
		summon(world, cx, cz);
		poll(ctx, world, 80, p -> p.equals("IDLE"));
		server.runCommand("execute in backrooms:level_0 run damage @e[type=backrooms:dangler,limit=1] 100 minecraft:generic");
		ctx.waitTicks(40);
		ClickQa.check(server.computeOnServer(s -> danglers(s).isEmpty()), "dangler: killed, it dies and is gone");
		hud(ctx, true);
		killAll(world);
		heal(world);
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		server.runCommand("difficulty " + difficulty);
	}

	// ---- helpers ----

	private static void hiddenChecks(ClientGameTestContext ctx, TestSingleplayerContext world) {
		boolean server = world.getServer().computeOnServer(s -> {
			Dangler d = danglers(s).get(0);
			return d.isInvisible() && !d.isPickable() && !d.canBeHitByProjectile();
		});
		ClickQa.check(server, "dangler: hidden it is invisible with no hitbox (not pickable, no projectile hits)");
		ctx.waitTicks(5);
		boolean client = ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof Dangler d && !d.isDeadOrDying()) return d.isInvisible() && !d.isPickable();
			return false;
		});
		ClickQa.check(client, "dangler: hidden it is invisible and unpickable on the client too");
		float hp = world.getServer().computeOnServer(s -> danglers(s).get(0).getHealth());
		world.getServer().runCommand("execute in backrooms:level_0 run damage @e[type=backrooms:dangler,limit=1] 5 minecraft:generic");
		ctx.waitTicks(2);
		float hp2 = world.getServer().computeOnServer(s -> danglers(s).get(0).getHealth());
		ClickQa.check(hp2 == hp, "dangler: hidden it takes no damage");
	}

	/** The nearest hole to the spawn with a straight clear walk through it: {x, z, dx, dz}. */
	private static int[] lane(Level0Props props, List<int[]> holes, int[] spawn) {
		Level0Layout l = props.layout();
		List<int[]> sorted = new ArrayList<>(holes);
		sorted.sort(Comparator.comparingDouble(h -> dist(h, spawn)));
		for (int[] h : sorted) {
			for (int[] d : DIRS) {
				boolean ok = true;
				for (int k = -7; k <= 5 && ok; k++) {
					int x = h[0] + d[0] * k, z = h[1] + d[1] * k;
					if (l.wall(x, z) || !props.clear(x, z) || l.floorY(x, z) != Level0Layout.FLOOR_Y || l.step(x, z)) ok = false;
					// room on either side of the walk for a player turning and the arms swinging
					if (Math.abs(k) <= 2 && (l.wall(x + d[1], z + d[0]) || l.wall(x - d[1], z - d[0]))) ok = false;
				}
				if (ok) return new int[] {h[0], h[1], d[0], d[1]};
			}
		}
		return null;
	}

	private static double dist(int[] a, int[] b) {
		return Math.hypot(a[0] - b[0], a[1] - b[1]);
	}

	private static float yaw(int dx, int dz) {
		return (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
	}

	/** Stands the player at (x, z) looking at the hole above (hx, hz); dy shifts the point looked at. */
	private static void lookFrom(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, double hx, double hz, double dy) {
		lookFrom(ctx, world, x, z, hx, hz, dy, true);
	}

	private static void lookFrom(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, double hx, double hz, double dy, boolean settle) {
		double eye = FLOOR + 1.62;
		double h = Math.hypot(hx - x, hz - z);
		float yaw = (float) Math.toDegrees(Math.atan2(hz - z, hx - x)) - 90.0F;
		float pitch = (float) -Math.toDegrees(Math.atan2(CEIL - 0.05 + dy - eye, h));
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + x + " " + FLOOR + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(settle ? 10 : 2);
	}

	private static void summon(TestSingleplayerContext world, double x, double z) {
		summon(world, x, z, 0);
	}

	private static void summon(TestSingleplayerContext world, double x, double z, float yaw) {
		world.getServer().runCommand("execute in backrooms:level_0 run summon backrooms:dangler " + x + " " + FLOOR + " " + z + " {Rotation:[" + yaw + "f,0f]}");
	}

	private static void killAll(TestSingleplayerContext world) {
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:dangler]");
		if (!world.getServer().computeOnServer(s -> danglers(s).isEmpty())) throw new AssertionError("dangler QA: /kill left a Dangler alive");
	}

	/** A whole, unhurt body and full hearts (the health system's hearts follow blood). */
	private static void heal(TestSingleplayerContext world) {
		world.getServer().runCommand("effect clear @a");
		world.getServer().runOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			p.setAttached(Health.BODY, new Body());
			p.setHealth(p.getMaxHealth());
			Health.markDirty(p);
		});
	}

	private static final BodyPart[] PARTS = BodyPart.values();

	/** Per part: skin, muscle, bone, as a flat array. */
	private static float[] body(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			Body b = Health.body(s.getPlayerList().getPlayers().get(0));
			float[] out = new float[PARTS.length * 3];
			for (int i = 0; i < PARTS.length; i++) {
				Part t = b.part(PARTS[i]);
				out[i * 3] = t.skin;
				out[i * 3 + 1] = t.muscle;
				out[i * 3 + 2] = t.bone;
			}
			return out;
		});
	}

	/** The parts hurt between two readings, e.g. "left_arm muscle -42 dislocated"; empty if none. */
	private static String wounds(float[] a, float[] b) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < PARTS.length; i++) {
			float skin = b[i * 3] - a[i * 3], muscle = b[i * 3 + 1] - a[i * 3 + 1];
			boolean bone = b[i * 3 + 2] != a[i * 3 + 2];
			if (skin > -0.5f && muscle > -0.5f && !bone) continue;
			if (out.length() > 0) out.append(", ");
			out.append(PARTS[i].id).append(String.format(" skin %.0f muscle %.0f", skin, muscle));
			if (bone) out.append(b[i * 3 + 2] == Part.DISLOCATED ? " dislocated" : b[i * 3 + 2] == Part.BROKEN ? " broken" : " bone " + b[i * 3 + 2]);
		}
		return out.toString();
	}

	private static boolean armsOrHead(String wounds) {
		if (wounds.isEmpty()) return false;
		for (String w : wounds.split(", ")) if (!(w.startsWith("right_arm") || w.startsWith("left_arm") || w.startsWith("head"))) return false;
		return true;
	}

	private static float maxMuscleLoss(float[] a, float[] b) {
		float worst = 0;
		for (int i = 0; i < PARTS.length; i++) worst = Math.max(worst, a[i * 3 + 1] - b[i * 3 + 1]);
		return worst;
	}

	private static void hud(ClientGameTestContext ctx, boolean shown) {
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden() == shown) mc.gui.hud.toggle(); });
	}

	private static List<Dangler> danglers(MinecraftServer s) {
		return new ArrayList<>(s.getLevel(Level0.LEVEL).getEntities(BackroomsEntities.DANGLER, d -> d.isAlive()));
	}

	private static String phaseOf(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			List<Dangler> ds = danglers(s);
			return ds.isEmpty() ? "none" : ds.get(0).phase().name();
		});
	}

	/** Waits up to max ticks, one at a time, for the first Dangler's phase to pass test; the phase, or null on timeout. */
	private static String poll(ClientGameTestContext ctx, TestSingleplayerContext world, int max, Function<String, Boolean> test) {
		for (int t = 0; t <= max; t++) {
			String p = phaseOf(world);
			if (test.apply(p)) return p;
			if (t < max) ctx.waitTick();
		}
		return null;
	}

	private static float health(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).getHealth());
	}

	private static boolean alive(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).isAlive());
	}

	private static long gameTime(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getGameTime());
	}
}
