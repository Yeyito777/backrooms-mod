package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Level0Spawner;
import com.yeyito.backrooms.entity.Tenant;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * The Tenant in the game (BACKROOMS_QA=tenant). In a walled test corridor built off the spawn: it doesn't move
 * while looked at and does when the player turns away; it freezes again on the next look; it comes on at about
 * 5 blocks a second and, adjacent and unseen, winds up and strikes for less than a full health bar; a look during
 * the wind-up cancels the strike. Then the look back over the shoulder on the watcher's side, its two eyes in an
 * unlit patch, and natural spawns: against a wall, face to it, 14-26 blocks off and out of the player's sight.
 */
final class TenantQa {
	private TenantQa() {}

	private record S(double x, double z, boolean watched, int turn, int windups, int strikes, float hp, float yaw) {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		boolean wasCreative = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).isCreative());
		String difficulty = world.getServer().computeOnServer(s -> s.getWorldData().getDifficulty().getSerializedName());
		com.yeyito.backrooms.health.Body bodyIn = world.getServer().computeOnServer(s -> Health.body(s.getPlayerList().getPlayers().get(0)).copy());
		cmd(world, "gamerule spawn_mobs false");
		cmd(world, "difficulty normal");
		clear(ctx, world);

		// a corridor 21 x 7 inside walls, lit, well off the spawn: interior x0+1..x0+21, z0+1..z0+7
		int x0 = spawn[0] + 200, z0 = spawn[1] + 200;
		Level0Qa.tp(ctx, world, x0 + 2.5, z0 + 4.5, -90, 0);
		cmd(world, "fill " + x0 + " 1 " + z0 + " " + (x0 + 22) + " 1 " + (z0 + 8) + " backrooms:wallpaper_baseboard");
		cmd(world, "fill " + x0 + " 2 " + z0 + " " + (x0 + 22) + " 3 " + (z0 + 8) + " backrooms:wallpaper");
		cmd(world, "fill " + (x0 + 1) + " 1 " + (z0 + 1) + " " + (x0 + 21) + " 3 " + (z0 + 7) + " air");
		cmd(world, "fill " + x0 + " 4 " + z0 + " " + (x0 + 22) + " 4 " + (z0 + 8) + " backrooms:ceiling_tile");
		for (int i = 0; i < 5; i++) cmd(world, "setblock " + (x0 + 3 + i * 4) + " 4 " + (z0 + 4) + " backrooms:fluorescent_light");
		cmd(world, "kill @e[type=item]");
		int y = Level0Layout.FLOOR_Y + 1;

		// ---- 1. frozen while watched ----
		cmd(world, "gamemode survival @p");
		summon(world, x0 + 19.5, y, z0 + 4.5, 90, false);
		look(ctx, world, x0 + 19.5, 1.5, z0 + 4.5);
		ctx.waitTicks(10);
		S a = state(world);
		ctx.waitTicks(60);
		S b = state(world);
		ClickQa.check(a != null && b != null && b.watched() && dist(a, b) < 0.02,
				"tenant: doesn't move while watched (3 s, moved " + fmt(a, b) + ")");

		// ---- 2. moves while unwatched ----
		face(ctx, world, 90);
		S moved = null;
		for (int t = 0; t < 100 && moved == null; t++) {
			ctx.waitTicks(1);
			S c = state(world);
			if (c != null && dist(b, c) > 1.5) moved = c;
		}
		ClickQa.check(moved != null && !moved.watched(), "tenant: moves once the player looks away (moved " + fmt(b, moved) + ")");

		// ---- 3. frozen again on the next look ----
		S c0 = state(world);
		look(ctx, world, c0.x(), 1.5, c0.z());
		ctx.waitTicks(2);
		S c1 = state(world);
		ctx.waitTicks(40);
		S c2 = state(world);
		ClickQa.check(c2.watched() && dist(c1, c2) < 0.02, "tenant: freezes again the moment it's looked at (moved " + fmt(c1, c2) + " in 2 s)");
		hud(ctx, false);
		Qa.shot(ctx, "tenant-1-caught");
		hud(ctx, true);

		// ---- 4. closes in at about 5 blocks/s, winds up, strikes, doesn't kill ----
		clear(ctx, world);
		heal(ctx, world);
		Level0Qa.tp(ctx, world, x0 + 4.5, z0 + 4.5, 90, 0);
		float hp0 = state0Hp(world);
		float[] body0 = body(world);
		summon(world, x0 + 11.5, y, z0 + 4.5, 90, false);
		List<double[]> track = new ArrayList<>();
		int tWind = -1, tHit = -1;
		S last = null;
		for (int t = 0; t < 160 && tHit < 0; t++) {
			ctx.waitTicks(1);
			S s = state(world);
			if (s == null) continue;
			track.add(new double[] {t, s.x(), s.z()});
			if (tWind < 0 && s.windups() > 0) tWind = t;
			if (s.strikes() > 0) tHit = t;
			last = s;
		}
		double speed = 0;
		for (int i = 5; i < track.size(); i++) {
			double[] p = track.get(i), q = track.get(i - 5);
			speed = Math.max(speed, Math.hypot(p[1] - q[1], p[2] - q[2]) / ((p[0] - q[0]) / 20.0));
		}
		ClickQa.check(speed > 3.5 && speed < 5.6, "tenant: closes in faster than a walk, slower than a sprint (" + String.format("%.1f", speed) + " blocks/s)");
		ClickQa.check(tWind >= 0, "tenant: winds up when adjacent and unwatched");
		ClickQa.check(tWind >= 0 && tHit >= 0 && tHit - tWind >= Tenant.WINDUP - 1,
				"tenant: strikes after its wind-up (" + (tHit - tWind) + " ticks between the sound and the hit)");
		ctx.waitTicks(5);
		float[] body1 = body(world);
		String hurt = "";
		boolean elsewhere = false;
		for (BodyPart bp : BodyPart.values()) {
			if (body1[bp.ordinal()] >= body0[bp.ordinal()]) continue;
			hurt += (hurt.isEmpty() ? "" : ", ") + bp + " " + String.format("%.0f", body0[bp.ordinal()] - body1[bp.ordinal()]);
			if (bp != BodyPart.TORSO && bp != BodyPart.RIGHT_ARM && bp != BodyPart.LEFT_ARM) elsewhere = true;
		}
		ClickQa.check(!hurt.isEmpty() && !elsewhere, "tenant: the strike wounds the torso or an arm (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
		float hpAfter = state0Hp(world);
		boolean alive = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).isAlive());
		ClickQa.check(alive && hpAfter > 0, "tenant: one strike doesn't kill from full (hearts " + hpAfter + " of " + hp0 + ")");

		// ---- 5. a look during the wind-up cancels the strike ----
		clear(ctx, world);
		heal(ctx, world);
		Level0Qa.tp(ctx, world, x0 + 4.5, z0 + 4.5, 90, 0);
		float[] body2 = body(world);
		summon(world, x0 + 6.8, y, z0 + 4.5, 90, false);
		S w = null;
		for (int t = 0; t < 80 && w == null; t++) {
			ctx.waitTicks(1);
			S s = state(world);
			if (s != null && s.windups() > 0) w = s;
		}
		if (w != null) look(ctx, world, w.x(), 1.5, w.z());
		ctx.waitTicks(30);
		S after = state(world);
		// the earlier strike's wound keeps changing as it heals: a new hit would show as a part losing skin or muscle
		float[] body3 = body(world);
		boolean unhurt = true;
		for (int i = 0; i < body3.length; i++) if (body3[i] < body2[i] - 0.5f) unhurt = false;
		ClickQa.check(w != null && after.strikes() == 0 && unhurt && after.watched(),
				"tenant: turning round during its wind-up stops the strike (strikes " + (after == null ? "?" : after.strikes()) + ", new wounds " + !unhurt + ")");
		hud(ctx, false);
		Qa.shot(ctx, "tenant-5-turned-in-time");
		hud(ctx, true);

		// ---- 6. against the wall; the look back over the watcher's shoulder ----
		clear(ctx, world);
		cmd(world, "gamemode creative @p");
		Vec3 far = Tenant.flushPoint(new BlockPos(x0 + 19, y, z0 + 1), Direction.NORTH);
		summon(world, far.x, far.y, far.z, 180, false);
		Level0Qa.tp(ctx, world, x0 + 1.5, z0 + 5.5, -90, 0);
		look(ctx, world, far.x, 1.8, far.z);
		hud(ctx, false);
		Qa.shot(ctx, "tenant-0-wall-far");
		Level0Qa.tp(ctx, world, x0 + 14.5, z0 + 1.6, 90, 0);
		look(ctx, world, far.x, 1.8, far.z);
		ctx.waitTicks(10);
		Qa.shot(ctx, "tenant-0-wall-side");
		S side = state(world);
		ClickQa.check(side.watched() && side.turn() == 0, "tenant: no look back at a watcher beside it along the wall");
		clear(ctx, world);

		Vec3 post = Tenant.flushPoint(new BlockPos(x0 + 10, y, z0 + 1), Direction.NORTH);
		summon(world, post.x, post.y, post.z, 180, false);
		turnCheck(ctx, world, x0 + 13.5, z0 + 6.5, post, 1, "tenant-2-turn-right");
		turnCheck(ctx, world, x0 + 7.5, z0 + 6.5, post, 2, "tenant-2-turn-left");
		S still = state(world);
		ClickQa.check(Math.abs(still.x() - post.x) < 0.05 && Math.abs(still.z() - post.z) < 0.05 && Math.abs(net.minecraft.util.Mth.wrapDegrees(still.yaw() - 180)) < 1,
				"tenant: stays flat against the wall, face to it, with no one to hunt");
		hud(ctx, true);

		// ---- 7. in an unlit patch only the eyes show ----
		clear(ctx, world);
		int[] dark = darkWall(seed, spawn);
		if (dark == null) {
			ClickQa.check(false, "tenant: found an unlit patch with a wall near the spawn");
		} else {
			Vec3 dp = Tenant.flushPoint(new BlockPos(dark[0], y, dark[1]), Direction.NORTH);
			Level0Qa.tp(ctx, world, dark[0] + 1.5, dark[1] + 6.5, 0, 0);
			int light = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, new BlockPos(dark[0], y + 2, dark[1])));
			ClickQa.check(light <= 3, "tenant: the dark-patch spot is unlit (block light " + light + ")");
			summon(world, dp.x, dp.y, dp.z, 180, false);
			ctx.waitTicks(10);
			hud(ctx, false);
			look(ctx, world, dp.x, 1.8, dp.z);
			ctx.waitTicks(62);
			Qa.shot(ctx, "tenant-3-dark-eyes-turned");
			clear(ctx, world);
			summon(world, dark[0] + 1.5, y, dark[1] + 0.5, 0, true);
			ctx.waitTicks(10);
			look(ctx, world, dark[0] + 1.5, 1.8, dark[1] + 0.5);
			Qa.shot(ctx, "tenant-3-dark-eyes-facing");
			hud(ctx, true);
		}

		// ---- 8. natural spawning ----
		clear(ctx, world);
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		Level0Spawner.Rule rule = Level0Spawner.rules().stream().filter(r -> r.type() == BackroomsEntities.TENANT).findFirst().orElse(null);
		ClickQa.check(rule != null && rule.cap() == 1, "tenant: has a natural-spawn rule, one at a time");
		int placed = 0, good = 0;
		String bad = "";
		for (int i = 0; i < 12; i++) {
			String r = world.getServer().computeOnServer(s -> {
				ServerLevel l = s.getLevel(Level0.LEVEL);
				ServerPlayer p = s.getPlayerList().getPlayers().get(0);
				Tenant t = Tenant.spawnNear(l, p, l.getRandom());
				if (t == null) return "none";
				BlockPos c = t.blockPosition();
				Direction facing = Direction.fromYRot(t.getYRot());
				BlockPos wall = c.relative(facing);
				boolean flat = l.getBlockState(wall).isCollisionShapeFullBlock(l, wall) && l.getBlockState(wall.above()).isCollisionShapeFullBlock(l, wall.above());
				boolean hidden = !Tenant.seen(p, c);
				double d = Math.sqrt(p.distanceToSqr(t));
				t.discard();
				return (flat && hidden && d >= 13.5 && d <= 26.6) ? "ok" : "wall " + flat + " hidden " + hidden + " dist " + String.format("%.1f", d);
			});
			if (!r.equals("none")) placed++;
			if (r.equals("ok")) good++;
			else bad = r;
		}
		ClickQa.check(placed >= 10 && good == placed, "tenant: natural spawns stand against a wall, face to it, 14-26 blocks off, out of sight (" + good + "/" + placed + " of 12 tries" + (bad.isEmpty() ? "" : "; " + bad) + ")");
		boolean ruled = false;
		for (int i = 0; i < 40 && !ruled; i++) {
			ruled = world.getServer().computeOnServer(s -> {
				ServerLevel l = s.getLevel(Level0.LEVEL);
				return rule != null && rule.trySpawn(l, s.getPlayerList().getPlayers().get(0), l.getRandom());
			});
		}
		ClickQa.check(ruled, "tenant: the spawn rule places one");
		// look at the one the rule placed from the room in front of it
		double[] at = world.getServer().computeOnServer(s -> {
			var list = s.getLevel(Level0.LEVEL).getEntities(BackroomsEntities.TENANT, e -> e.isAlive());
			if (list.isEmpty()) return null;
			Tenant t = list.get(0);
			Direction back = Direction.fromYRot(t.getYRot()).getOpposite();
			BlockPos c = t.blockPosition();
			int n = 1;
			while (n < 6 && Tenant.standable(s.getLevel(Level0.LEVEL), c.relative(back, n + 1))) n++;
			BlockPos v = c.relative(back, n);
			return new double[] {v.getX() + 0.5, v.getZ() + 0.5, t.getX(), t.getZ()};
		});
		if (at != null) {
			cmd(world, "gamemode creative @p");
			Level0Qa.tp(ctx, world, at[0], at[1], 0, 0);
			hud(ctx, false);
			look(ctx, world, at[2], 1.6, at[3]);
			Qa.shot(ctx, "tenant-4-natural-spawn");
			hud(ctx, true);
		}

		clear(ctx, world);
		heal(ctx, world);
		cmd(world, "gamemode " + (wasCreative ? "creative" : "survival") + " @p");
		cmd(world, "difficulty " + difficulty);
		// the strike's wound goes with the test: the player leaves with the body it came in with
		world.getServer().computeOnServer(s -> {
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				p.setAttached(Health.BODY, bodyIn.copy());
				p.setHealth(p.getMaxHealth());
			}
			return null;
		});
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
	}

	/** Player at (px, pz) behind the Tenant at P, first looking away, then at it: TURN must become WANT; a shot when the turn has played. */
	private static void turnCheck(ClientGameTestContext ctx, TestSingleplayerContext world, double px, double pz, Vec3 p, int want, String shot) {
		Level0Qa.tp(ctx, world, px, pz, 0, 0);
		ctx.waitTicks(5);
		S away = state(world);
		look(ctx, world, p.x, 2.3, p.z);
		// the integrated server can run a tick or two behind the client: poll (1 s at most) for the first watched tick
		S s = state(world);
		for (int t = 0; t < 20 && !s.watched(); t++) {
			ctx.waitTicks(1);
			s = state(world);
		}
		ClickQa.check(away.turn() == 0 && s.watched() && s.turn() == want,
				"tenant: looks back over its " + (want == 1 ? "right" : "left") + " shoulder at a watcher on that side (turn " + s.turn() + ")");
		ctx.waitTicks(62);
		hud(ctx, false);
		Qa.shot(ctx, shot);
		S held = state(world);
		ClickQa.check(held.turn() == want, "tenant: holds the " + (want == 1 ? "right" : "left") + " look back while watched");
		face(ctx, world, 0);
		ctx.waitTicks(3);
		ClickQa.check(state(world).turn() == 0, "tenant: drops the look back once unseen");
	}

	/** A floor cell with a wall on its north side, an open run of 7 south of it, deep in an unlit patch. */
	private static int[] darkWall(long seed, int[] spawn) {
		Level0Layout l = new Level0Layout(seed);
		for (int r = 4; r < 300; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{spawn[0] + i, spawn[1] - r}, {spawn[0] + i, spawn[1] + r}, {spawn[0] - r, spawn[1] + i}, {spawn[0] + r, spawn[1] + i}};
				for (int[] c : cs) {
					int x = c[0], z = c[1];
					if (l.wall(x, z) || !l.wall(x, z - 1)) continue;
					boolean ok = true;
					for (int k = 1; k <= 7 && ok; k++) ok = !l.wall(x, z + k) && !l.wall(x + 1, z + k);
					for (int ox = -9; ox <= 9 && ok; ox += 3) for (int oz = -9; oz <= 12 && ok; oz += 3) ok = l.dark(x + ox, z + oz);
					if (ok) return c;
				}
			}
		}
		return null;
	}

	/** Kills every Tenant and waits out the death animation and its puff, so the next shot and state() see only the new one. */
	private static void clear(ClientGameTestContext ctx, TestSingleplayerContext world) {
		cmd(world, "kill @e[type=backrooms:tenant]");
		ctx.waitTicks(60);
	}

	private static void cmd(TestSingleplayerContext world, String c) {
		world.getServer().runCommand("execute in backrooms:level_0 run " + c);
	}

	private static void summon(TestSingleplayerContext world, double x, double y, double z, float yaw, boolean noAi) {
		cmd(world, "summon backrooms:tenant " + x + " " + y + " " + z + " {PersistenceRequired:1b,Rotation:[" + yaw + "f,0f]" + (noAi ? ",NoAI:1b" : "") + "}");
	}

	/** Turns the player to look at a point (server side, so the Tenant's check sees it on the next tick). */
	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double y, double z) {
		world.getServer().runCommand("execute in backrooms:level_0 as @p at @s run tp @s ~ ~ ~ facing " + x + " " + y + " " + z);
		ctx.waitTicks(1);
	}

	private static void face(ClientGameTestContext ctx, TestSingleplayerContext world, float yaw) {
		world.getServer().runCommand("execute in backrooms:level_0 as @p at @s run tp @s ~ ~ ~ " + yaw + " 0");
		ctx.waitTicks(1);
	}

	private static void heal(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("effect give @p minecraft:instant_health 1 4 true");
		ctx.waitTicks(15);
	}

	private static void hud(ClientGameTestContext ctx, boolean show) {
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden() == show) mc.gui.hud.toggle(); });
	}

	/** Skin + muscle of each body part (BodyPart order), to see where a hit landed. */
	private static float[] body(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			var b = Health.body(s.getPlayerList().getPlayers().get(0));
			float[] out = new float[BodyPart.values().length];
			for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
			return out;
		});
	}

	private static float state0Hp(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).getHealth());
	}

	private static S state(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			var list = s.getLevel(Level0.LEVEL).getEntities(BackroomsEntities.TENANT, e -> e.isAlive());
			float hp = s.getPlayerList().getPlayers().get(0).getHealth();
			if (list.isEmpty()) return null;
			Tenant t = list.get(0);
			return new S(t.getX(), t.getZ(), t.isWatched(), t.turn(), t.windups, t.strikes, hp, t.getYRot());
		});
	}

	private static double dist(S a, S b) {
		return a == null || b == null ? Double.NaN : Math.hypot(a.x() - b.x(), a.z() - b.z());
	}

	private static String fmt(S a, S b) {
		return String.format("%.2f blocks", dist(a, b));
	}
}
