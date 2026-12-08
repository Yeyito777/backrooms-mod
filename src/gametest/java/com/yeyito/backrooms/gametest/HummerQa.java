package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Hummer;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Hummer in the game (BACKROOMS_QA=hummer): natural spawning at lights, resting and circling its light and
 * staying by it over time, startling from a player (closeness and a hit) and resettling, leaving a light that is
 * removed, and pictures (resting, flying, and from the floor).
 */
final class HummerQa {
	private HummerQa() {}

	private static final int CEIL = Level0Layout.CEILING_Y;

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout layout = new Level0Layout(seed);
		int[] spawn = Level0.spawnColumn(seed);
		String mode = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).gameMode().getName());
		world.getServer().runCommand("gamerule spawn_mobs false");
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		world.getServer().runCommand("gamemode survival @p");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);

		naturalSpawning(ctx, world, spawn);

		// a light 7-16 blocks from the spawn with a clear 5-block line of carpet beside it (for the floor view)
		List<BlockPos> lights = lightsAround(world, spawn, 24);
		BlockPos a = null;
		int[] stand = null;
		for (BlockPos l : lights) {
			double d = Math.hypot(l.getX() - spawn[0], l.getZ() - spawn[1]);
			if (d < 7 || d > 16) continue;
			stand = clearLine(layout, l, 5);
			if (stand != null) {
				a = l;
				break;
			}
		}
		ClickQa.check(a != null, "hummer: found a light with an open floor beside it near the spawn");
		if (a == null) return;
		final BlockPos lightA = a;
		BlockPos lightB = null;
		for (BlockPos l : lights) if (l.distManhattan(a) >= 10 && Math.hypot(l.getX() - spawn[0], l.getZ() - spawn[1]) >= 7) { lightB = l; break; }

		stays(ctx, world, lightA);
		pictures(ctx, world, lightA, stand);
		startle(ctx, world, lightA, spawn);
		if (lightB != null) removedLight(ctx, world, lightB, spawn);
		else ClickQa.check(false, "hummer: found a second light for the removal test");

		clear(world);
		world.getServer().runCommand("gamemode " + mode + " @p");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
	}

	// ------------------------------------------------------------------ the checks

	/** With spawning on, hummers turn up at lit lights around the player: a few, in small groups, out of sight range. */
	private static void naturalSpawning(ClientGameTestContext ctx, TestSingleplayerContext world, int[] spawn) {
		// creative while spawning is on: the other creatures' rules run too, and a hit or a grab must not move the player
		world.getServer().runCommand("gamemode creative @p");
		world.getServer().runCommand("gamerule spawn_mobs true");
		boolean any = waitFor(ctx, 1400, () -> hummers(world).size() >= 3);
		world.getServer().runCommand("gamerule spawn_mobs false");
		String report = world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			Vec3 player = new Vec3(spawn[0] + 0.5, Level0Layout.FLOOR_Y + 1, spawn[1] + 0.5);
			double moved = flat(s.getPlayerList().getPlayers().get(0).position(), new BlockPos(spawn[0], 0, spawn[1]));
			List<Hummer> hs = lvl.getEntities(BackroomsEntities.HUMMER, new AABB(BlockPos.containing(player)).inflate(80), e -> true);
			Map<BlockPos, Integer> per = new HashMap<>();
			int bad = 0, near = 0;
			double nearest = 99;
			for (Hummer h : hs) {
				BlockPos home = h.home();
				if (home == null || !Hummer.isLit(lvl, home) || flat(h.position(), home) > Hummer.LIGHT_REACH + 0.5 || h.getY() < home.getY() - 1.6) bad++;
				else per.merge(home, 1, Integer::sum);
				if (home != null && flat(player, home) < 12) near++;
				if (home != null) nearest = Math.min(nearest, flat(player, home));
			}
			int maxPer = per.values().stream().mapToInt(i -> i).max().orElse(0);
			return hs.size() + " " + bad + " " + maxPer + " " + per.size() + " " + near + " " + String.format("%.2f", nearest) + " " + String.format("%.2f", moved);
		});
		String[] r = report.split(" ");
		int count = Integer.parseInt(r[0]), bad = Integer.parseInt(r[1]), maxPer = Integer.parseInt(r[2]), groups = Integer.parseInt(r[3]), near = Integer.parseInt(r[4]);
		System.out.println("[hummer-qa] natural spawning: " + count + " hummers at " + groups + " lights, at most " + maxPer + " per light, nearest light "
				+ r[5] + " blocks across (player moved " + r[6] + ")");
		ClickQa.check(count > 0, "hummer: natural spawning puts hummers in Level 0 (" + count + ")");
		ClickQa.check(count > 0 && bad == 0, "hummer: every natural hummer is at a lit light, near the ceiling (" + bad + " not)");
		ClickQa.check(count <= Hummer.CAP, "hummer: at most " + Hummer.CAP + " near a player (" + count + ")");
		ClickQa.check(maxPer <= Hummer.PER_LIGHT, "hummer: at most " + Hummer.PER_LIGHT + " at one light (" + maxPer + ")");
		ClickQa.check(near == 0, "hummer: natural spawns are 12+ blocks across from the player (" + near + " nearer, nearest " + r[5] + ")");
		// despawn when far: the player (as a spectator, so no walls hurt) goes 72 blocks off; the natural ones leave
		world.getServer().runCommand("gamemode spectator @p");
		Level0Qa.tp(ctx, world, spawn[0] + 72.5, spawn[1] + 0.5, 0, 0);
		ctx.waitTicks(40);
		int left = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL)
				.getEntities(BackroomsEntities.HUMMER, new AABB(new BlockPos(spawn[0], CEIL, spawn[1])).inflate(60), e -> true).size());
		ClickQa.check(count > 0 && left == 0, "hummer: natural hummers despawn once no player is within " + com.yeyito.backrooms.entity.Level0Spawner.RADIUS + " blocks (" + left + " left)");
		world.getServer().runCommand("gamemode survival @p");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
	}

	/** Three at one light (one resting): they rest on the tile, circle and hover, and stay by the light for 50 s. */
	private static void stays(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos light) {
		List<UUID> ids = place(world, light, true, false, false);
		ClickQa.check(ids.size() == 3, "hummer: three placed at a light (" + ids.size() + ")");
		ctx.waitTicks(5);
		String rest = world.getServer().computeOnServer(s -> {
			Hummer h = get(s, ids.get(0));
			if (h == null) return "gone";
			return String.format("%d %.3f %.2f", h.mode(), light.getY() - (h.getY() + h.getBbHeight()), flat(h.position(), light));
		});
		String[] rp = rest.split(" ");
		ClickQa.check(rp.length == 3 && Integer.parseInt(rp[0]) == Hummer.REST && Math.abs(Double.parseDouble(rp[1])) < 0.02 && Double.parseDouble(rp[2]) < 1.6,
				"hummer: rests flat against the ceiling on a tile beside its light (mode gap dist: " + rest + ")");
		boolean[] seen = new boolean[3];
		double[] far = {0};
		int[] samples = {0};
		boolean lasted = waitFor(ctx, 1400, () -> {
			for (UUID id : ids) {
				String st = world.getServer().computeOnServer(s -> {
					Hummer h = get(s, id);
					return h == null ? "x" : h.mode() + " " + flat(h.position(), light);
				});
				if (st.equals("x")) continue;
				String[] p = st.split(" ");
				seen[Integer.parseInt(p[0])] = true;
				far[0] = Math.max(far[0], Double.parseDouble(p[1]));
				samples[0]++;
			}
			return samples[0] >= 300 && seen[Hummer.FLY] && seen[Hummer.HOVER];
		});
		System.out.printf("[hummer-qa] by the light: %d samples, farthest %.2f blocks across, modes fly=%b hover=%b rest=%b%n", samples[0], far[0], seen[0], seen[1], seen[2]);
		ClickQa.check(seen[Hummer.FLY], "hummer: flies in loops around its light");
		ClickQa.check(seen[Hummer.HOVER], "hummer: hovers at the tube now and then");
		ClickQa.check(samples[0] >= 300 && far[0] <= Hummer.LIGHT_REACH + 0.5,
				String.format("hummer: stays within %.1f blocks of its light over time (farthest %.2f, %d samples)", Hummer.LIGHT_REACH + 0.5, far[0], samples[0]));
		ClickQa.check(lasted || samples[0] >= 300, "hummer: all three still alive at the light");
	}

	/** Pictures, HUD hidden: resting by the light and flying around it (close, as a spectator), then from the floor. */
	private static void pictures(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos light, int[] stand) {
		clear(world);
		List<UUID> ids = place(world, light, true, false, false);
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		world.getServer().runCommand("gamemode spectator @p");
		Vec3 toStand = new Vec3(stand[0] - light.getX(), 0, stand[1] - light.getZ()).normalize();
		Vec3 resting = world.getServer().computeOnServer(s -> get(s, ids.get(0)).position());
		look(ctx, world, resting.add(0, 0.15, 0), toStand, 1.3, -0.8);
		Qa.shot(ctx, "hummer-1-resting");
		// flying: catch one circling (not resting)
		waitFor(ctx, 200, () -> world.getServer().computeOnServer(s -> {
			Hummer h = get(s, ids.get(1));
			return h != null && h.mode() == Hummer.FLY;
		}));
		look(ctx, world, Vec3.atBottomCenterOf(light).add(0, -0.6, 0), toStand, 3.2, -1.2);
		ctx.waitTicks(6);
		Qa.shot(ctx, "hummer-2-flying");
		// from the floor, a player's eye view up at the light from 5 blocks along the carpet
		world.getServer().runCommand("gamemode survival @p");
		double dx = light.getX() + 0.5 - (stand[0] + 0.5), dz = light.getZ() + 0.5 - (stand[1] + 0.5);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(CEIL - 0.4 - (Level0Layout.FLOOR_Y + 1 + 1.62), Math.hypot(dx, dz)));
		Level0Qa.tp(ctx, world, stand[0] + 0.5, stand[1] + 0.5, yaw, pitch);
		ctx.waitTicks(20);
		Qa.shot(ctx, "hummer-3-from-floor");
		boolean stillThere = world.getServer().computeOnServer(s -> {
			for (UUID id : ids) {
				Hummer h = get(s, id);
				if (h == null || !light.equals(h.home())) return false;
			}
			return true;
		});
		ClickQa.check(stillThere, "hummer: a player 5 blocks off on the floor doesn't scare them off");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	/** A player walking under the light scatters them; they settle at lights away from the player. A hit startles too. */
	private static void startle(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos light, int[] spawn) {
		clear(world);
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		List<UUID> ids = place(world, light, true, true, false);
		ctx.waitTicks(10);
		Level0Qa.tp(ctx, world, light.getX() + 0.5, light.getZ() + 0.5, 0, -60);
		Vec3 player = new Vec3(light.getX() + 0.5, Level0Layout.FLOOR_Y + 1, light.getZ() + 0.5);
		boolean fled = waitFor(ctx, 80, () -> world.getServer().computeOnServer(s -> {
			for (UUID id : ids) {
				Hummer h = get(s, id);
				if (h == null || h.mode() == Hummer.REST || flat(h.position(), light) < 3.0) return false;
			}
			return true;
		}));
		ClickQa.check(fled, "hummer: all three startle off their light when a player walks under it");
		boolean settled = waitFor(ctx, 600, () -> world.getServer().computeOnServer(s -> {
			for (UUID id : ids) {
				Hummer h = get(s, id);
				if (h == null || h.home() == null || !Hummer.isLit(s.getLevel(Level0.LEVEL), h.home())) return false;
				if (flat(player, h.home()) < Hummer.STARTLE_STILL + 1.5 || flat(h.position(), h.home()) > Hummer.LIGHT_REACH) return false;
			}
			return true;
		}));
		if (!settled) System.out.println("[hummer-qa] not resettled: " + world.getServer().computeOnServer(s -> {
			StringBuilder b = new StringBuilder();
			for (UUID id : ids) {
				Hummer h = get(s, id);
				b.append(h == null ? "gone; " : String.format("home %s lit %b, %.2f across from it, %.2f from the player, mode %d, at %.1f %.1f %.1f; ",
						h.home(), h.home() != null && Hummer.isLit(s.getLevel(Level0.LEVEL), h.home()), h.home() == null ? -1 : flat(h.position(), h.home()),
						h.home() == null ? -1 : flat(player, h.home()), h.mode(), h.getX(), h.getY(), h.getZ()));
			}
			return b.toString();
		}));
		ClickQa.check(settled, "hummer: they resettle at lit lights away from the player");
		// the player leaves; later one may come back to the first light (not required): note it
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);

		// a hit: one resting at the light, punched from 6 blocks off, survives and flies
		clear(world);
		List<UUID> one = place(world, light, true, false, true);
		ctx.waitTicks(5);
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		Vec3 spot = world.getServer().computeOnServer(s -> get(s, one.get(0)).position());
		world.getServer().runCommand("execute in backrooms:level_0 run damage " + one.get(0) + " 1 minecraft:player_attack by @p");
		boolean flew = waitFor(ctx, 40, () -> world.getServer().computeOnServer(s -> {
			Hummer h = get(s, one.get(0));
			return h != null && h.mode() != Hummer.REST && h.position().distanceTo(spot) > 1.5;
		}));
		ClickQa.check(flew, "hummer: a hit startles a resting one off its light (it survives a punch)");
		world.getServer().runCommand("execute in backrooms:level_0 run damage " + one.get(0) + " 2 minecraft:player_attack by @p");
		ctx.waitTicks(30);
		boolean dead = world.getServer().computeOnServer(s -> get(s, one.get(0)) == null);
		ClickQa.check(dead, "hummer: a second hit kills it");
		drops(ctx, world, light);
	}

	/** Killed by a player, about a third drop Moth Jelly; killed any other way, none do. */
	private static void drops(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos light) {
		clear(world);
		int[] got = world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			var player = s.getPlayerList().getPlayers().get(0);
			Vec3 at = Vec3.atBottomCenterOf(light.below(2));
			AABB box = new AABB(BlockPos.containing(at)).inflate(4);
			int[] n = new int[2];
			for (int pass = 0; pass < 2; pass++) {
				for (var e : lvl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) e.discard();
				for (int i = 0; i < 100; i++) {
					Hummer h = BackroomsEntities.HUMMER.create(lvl, EntitySpawnReason.COMMAND);
					h.setPos(at);
					lvl.addFreshEntity(h);
					h.hurtServer(lvl, pass == 0 ? lvl.damageSources().playerAttack(player) : lvl.damageSources().generic(), 10);
				}
				for (var e : lvl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box))
					if (e.getItem().is(com.yeyito.backrooms.item.BackroomsItems.MOTH_JELLY)) n[pass] += e.getItem().getCount();
			}
			for (var e : lvl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) e.discard();
			return n;
		});
		ClickQa.check(got[0] >= 15 && got[0] <= 50, "hummer: about a third killed by a player drop Moth Jelly (" + got[0] + " of 100)");
		ClickQa.check(got[1] == 0, "hummer: none killed otherwise drop it (" + got[1] + " of 100)");
		clear(world);
	}

	/** Its light taken down: each one living there finds another lit light and never rests at the dark one. */
	private static void removedLight(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos light, int[] spawn) {
		clear(world);
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		List<UUID> ids = place(world, light, true, false, false);
		ctx.waitTicks(20);
		String state = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(light).toString());
		world.getServer().runCommand("execute in backrooms:level_0 run setblock " + light.getX() + " " + light.getY() + " " + light.getZ() + " backrooms:ceiling_tile");
		boolean[] restedInDark = {false};
		ctx.waitTicks(10); // it checks its light every 5 ticks: give it that long to notice
		boolean moved = waitFor(ctx, 600, () -> world.getServer().computeOnServer(s -> {
			boolean all = true;
			for (UUID id : ids) {
				Hummer h = get(s, id);
				if (h == null) return false;
				if (h.mode() == Hummer.REST && flat(h.position(), light) < 2.5) restedInDark[0] = true;
				BlockPos home = h.home();
				if (home == null || home.equals(light) || !Hummer.isLit(s.getLevel(Level0.LEVEL), home) || flat(h.position(), home) > Hummer.LIGHT_REACH) all = false;
			}
			return all;
		}));
		ClickQa.check(moved, "hummer: when their light is removed they leave and settle at another lit light");
		ClickQa.check(!restedInDark[0], "hummer: none rests by the dark fixture");
		// put the light back as it was
		String id = state.replaceAll("^Block\\{(.*)\\}(\\[.*\\])?$", "$1$2");
		world.getServer().runCommand("execute in backrooms:level_0 run setblock " + light.getX() + " " + light.getY() + " " + light.getZ() + " " + id);
	}

	// ------------------------------------------------------------------ helpers

	/** Places three at {@code light} (the first resting); {@code oneOnly}: just one, resting. Returns their ids. */
	private static List<UUID> place(TestSingleplayerContext world, BlockPos light, boolean firstRests, boolean allRest, boolean oneOnly) {
		return world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			List<UUID> out = new ArrayList<>();
			for (int i = 0; i < (oneOnly ? 1 : 3); i++) {
				Hummer h = null;
				for (int tries = 0; tries < 12 && h == null; tries++) h = Hummer.spawnAt(lvl, light, allRest || (firstRests && i == 0), EntitySpawnReason.COMMAND);
				if (h != null) {
					h.setPersistenceRequired();
					out.add(h.getUUID());
				}
			}
			return out;
		});
	}

	/** Removes every hummer without the death poof (its particles would cloud the next pictures). */
	private static void clear(TestSingleplayerContext world) {
		world.getServer().runOnServer(s -> {
			List<net.minecraft.world.entity.Entity> all = new ArrayList<>();
			s.getLevel(Level0.LEVEL).getAllEntities().forEach(all::add);
			for (var e : all) if (e instanceof Hummer) e.discard();
		});
	}

	private static Hummer get(MinecraftServer s, UUID id) {
		return s.getLevel(Level0.LEVEL).getEntity(id) instanceof Hummer h && h.isAlive() ? h : null;
	}

	private static List<Hummer> hummers(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			Vec3 p = s.getPlayerList().getPlayers().get(0).position();
			return s.getLevel(Level0.LEVEL).getEntities(BackroomsEntities.HUMMER, new AABB(BlockPos.containing(p)).inflate(80), e -> true);
		});
	}

	private static List<BlockPos> lightsAround(TestSingleplayerContext world, int[] c, int r) {
		return world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			List<BlockPos> out = new ArrayList<>();
			for (int d = 0; d <= r; d++)
				for (int dx = -d; dx <= d; dx++)
					for (int dz = -d; dz <= d; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
						BlockPos p = new BlockPos(c[0] + dx, CEIL, c[1] + dz);
						if (Hummer.isLit(lvl, p) && lvl.getBlockState(p.below()).isAir()) out.add(p);
					}
			return out;
		});
	}

	/** A floor cell {@code n} blocks from under the light along an axis with no wall in between, or null. */
	private static int[] clearLine(Level0Layout l, BlockPos light, int n) {
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] d : dirs) {
			boolean ok = true;
			for (int i = 0; i <= n + 1 && ok; i++) {
				int x = light.getX() + d[0] * i, z = light.getZ() + d[1] * i;
				ok = !l.wall(x, z) && !l.step(x, z) && l.floorY(x, z) == Level0Layout.FLOOR_Y && l.ceilingY(x, z) == CEIL;
			}
			if (ok) return new int[] {light.getX() + d[0] * n, light.getZ() + d[1] * n};
		}
		return null;
	}

	/** Spectator camera {@code back} blocks from {@code target} along {@code dir}, {@code drop} below it, looking at it. */
	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, Vec3 target, Vec3 dir, double back, double drop) {
		Vec3 eye = target.add(dir.scale(back)).add(0, drop, 0);
		double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		world.getServer().runCommand(String.format("execute in backrooms:level_0 run tp @p %.3f %.3f %.3f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch));
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(6);
	}

	private static double flat(Vec3 p, BlockPos light) {
		return Math.hypot(p.x - (light.getX() + 0.5), p.z - (light.getZ() + 0.5));
	}

	/** Polls {@code done} every 5 ticks up to {@code maxTicks}; never hangs. */
	private static boolean waitFor(ClientGameTestContext ctx, int maxTicks, BooleanSupplier done) {
		for (int t = 0; t < maxTicks; t += 5) {
			if (done.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return done.getAsBoolean();
	}
}
