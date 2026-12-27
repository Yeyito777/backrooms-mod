package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Undertow;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Levels;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * The Undertow off the server, in a stretch of Level 2 tunnel flooded one block deep for the test (the sumps' own water
 * comes with the world lane): it lies still a while once someone wades in, then comes on under the water slower than
 * wading, bubbling; close, it grabs and holds them flat under (swimming pose, eyes under, air running down); kicking
 * (jump presses) breaks the hold; stepping out of the water when it comes stops it, and it never leaves the water; a
 * full hold drowns someone whose lungs are already weak (its hold can kill through the health model). Natural ones go
 * only into the flooded sumps, under water, 14-28 blocks off and out of view.
 */
public class UndertowTests {
	private record Pool(ServerPlayer player, ServerLevel level, BlockPos centre, BlockPos far, List<BlockPos> water) {}

	/** Floods the tunnel cells within r of (x, z) one deep (the cell over the floor), returning them. */
	public static List<BlockPos> flood(ServerLevel level, Level2Layout l, int x, int z, int r) {
		List<BlockPos> out = new ArrayList<>();
		for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
			if (dx * dx + dz * dz > r * r) continue;
			if (l.cell(x + dx, z + dz) != Level2Layout.Cell.TUNNEL) continue;
			BlockPos c = new BlockPos(x + dx, l.floorY(x + dx, z + dz) + 1, z + dz);
			if (!level.getBlockState(c).isAir()) continue;
			level.setBlock(c, Blocks.WATER.defaultBlockState(), 2);
			out.add(c);
		}
		return out;
	}

	public static void drain(ServerLevel level, List<BlockPos> water) {
		for (BlockPos c : water) level.setBlock(c, Blocks.AIR.defaultBlockState(), 2);
		// flowing water that ran on past the pool
		for (BlockPos c : water) for (BlockPos n : BlockPos.betweenClosed(c.offset(-8, 0, -8), c.offset(8, 0, 8)))
			if (level.getFluidState(n).is(net.minecraft.tags.FluidTags.WATER)) level.setBlock(n, Blocks.AIR.defaultBlockState(), 2);
	}

	/** Down into Level 2, standing in a flooded tunnel midway along a line of the arrival sector; far = 8 blocks along it. */
	private static @Nullable Pool pool(GameTestHelper helper, Checks c, int line) {
		ServerPlayer p = Headless.playerAtSpawn(helper);
		boolean ok = Levels.travel(p, 2);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		c.check(ok && p.level() == level, "undertow: down into Level 2");
		if (!ok || p.level() != level) {
			Headless.leave(p);
			return null;
		}
		Level2Layout l = Level2.layout(level);
		Level2Layout.Sector s = l.sectorAt(p.getBlockX(), p.getBlockZ());
		int[][] route = Level2Layout.route(s, line);
		// A fixture at the midpoint can leave a full water cell but still block the 1.25-wide body.
		int k = -1;
		for (int i = 0; i + 1 < route.length; i++) {
			int j = (route.length / 2 + i) % (route.length - 1);
			if (clearRun(level, l, route[j], route[j + 1])) {
				k = j;
				break;
			}
		}
		c.check(k >= 0, "undertow: a clear eight-block run for the flooded stretch");
		if (k < 0) {
			Headless.leave(p);
			return null;
		}
		int[] a = route[k], b = route[k + 1];
		Headless.loadChunks(level, a[0], a[1], 48);
		List<BlockPos> water = flood(level, l, a[0], a[1], 14);
		BlockPos centre = new BlockPos(a[0], l.floorY(a[0], a[1]) + 1, a[1]);
		BlockPos far = new BlockPos(b[0], l.floorY(b[0], b[1]) + 1, b[1]);
		p.teleportTo(level, a[0] + 0.5, centre.getY(), a[1] + 0.5, Set.of(), 0, 0, false);
		p.level().getChunkSource().move(p);
		return new Pool(p, level, centre, far, water);
	}

	private static boolean clearRun(ServerLevel level, Level2Layout l, int[] a, int[] b) {
		int y = l.floorY(a[0], a[1]) + 1;
		for (int i = 0; i <= 8; i++) {
			int x = a[0] + i * Integer.signum(b[0] - a[0]), z = a[1] + i * Integer.signum(b[1] - a[1]);
			if (l.cell(x, z) != Level2Layout.Cell.TUNNEL || l.floorY(x, z) + 1 != y
					|| !level.getBlockState(new BlockPos(x, y, z)).isAir()
					|| !level.noCollision(BackroomsEntities.UNDERTOW.getSpawnAABB(x + 0.5, y, z + 0.5))) return false;
		}
		return true;
	}

	private static double flat(Entity a, Entity b) {
		double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Stalk, grab, hold under, kick free; out of the water it stops. */
	@GameTest(environment = "backrooms-gametest:undertow", maxTicks = 4000)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Pool pool = pool(helper, c, 2);
		if (pool == null) {
			c.done();
			return;
		}
		ServerLevel level = pool.level();
		ServerPlayer p = pool.player();
		Undertow[] u = {null};
		double[] d0 = {0};
		long[] t0 = {0};
		int[] air = {0};
		boolean[] jump = {false};
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(pool.far()), ready -> {
			c.check(ready, "undertow: the flooded stretch is loaded and ticking");
			c.check(Undertow.wading(p), "undertow: the player wades in the flooded tunnel");
			u[0] = Undertow.place(level, pool.far(), level.getRandom());
			c.check(u[0] != null, "undertow: one lies under the water 8 blocks along");
			if (u[0] != null) u[0].setPersistenceRequired();
		}).idle(30).then(() -> c.check(u[0] != null && u[0].state() == Undertow.LURK, "undertow: it lies still at first (not on the player at once)"))
				.waitFor(300, () -> u[0] != null && u[0].stalking(), ok -> {
					c.check(ok, "undertow: a wading player draws it within 15 s" + (ok ? "" : " [" + (u[0] == null ? "none" : u[0].debug()) + ", player wading " + Undertow.wading(p) + " at " + p.blockPosition() + "]"));
					d0[0] = u[0] == null ? 0 : flat(u[0], p);
					t0[0] = level.getGameTime();
				})
				.idle(40).then(() -> {
					double closed = d0[0] - flat(u[0], p);
					double perSecond = closed / ((level.getGameTime() - t0[0]) / 20.0);
					c.check(perSecond > 0.4 && perSecond < 2.0, String.format("undertow: it comes on slower than wading (%.2f blocks a second)", perSecond));
				})
				.waitFor(600, () -> u[0].holding(), ok -> {
					c.check(ok, "undertow: standing still, the player is grabbed and held");
					c.check(Undertow.heldUnder(p), "undertow: the player carries the hold (synced)");
					// Another one targeting the same swimmer misses. It cannot break the first one's grip.
					Undertow other = Undertow.place(level, pool.far(), level.getRandom());
					c.check(other != null, "undertow: a second one fits behind it");
					if (other != null) {
						other.hurtServer(level, level.damageSources().playerAttack(p), 1);
						c.check(other.stalking(), "undertow: both target the same swimmer");
						other.release(level, false);
						c.check(Undertow.heldUnder(p), "undertow: a second grab missing does not free the player");
						other.discard();
					}
					air[0] = p.getAirSupply();
				})
				.idle(20).then(() -> {
					c.check(p.getPose() == Pose.SWIMMING, "undertow: held flat (swimming pose: " + p.getPose() + ")");
					c.check(p.isUnderWater(), "undertow: the held player's eyes are under the water");
					c.check(p.getAirSupply() < air[0], "undertow: their air runs down (" + air[0] + " -> " + p.getAirSupply() + ")");
				})
				// kicking: jump pressed and let go, a press every 4 ticks
				.waitFor(200, () -> {
					jump[0] = !jump[0];
					p.setLastClientInput(new Input(false, false, false, false, jump[0], false, false));
					return !Undertow.heldUnder(p);
				}, ok -> {
					p.setLastClientInput(Input.EMPTY);
					c.check(ok && u[0].broken > 0, "undertow: kicking (" + Undertow.STRUGGLE + " jump presses) breaks the hold");
				})
				.idle(20).then(() -> {
					c.check(p.getPose() != Pose.SWIMMING || !p.isUnderWater(), "undertow: let go, the player is up again (" + p.getPose() + ")");
					// ---- out of the water when it comes: it stops at the edge ----
					u[0].discard();
					u[0] = Undertow.place(level, pool.far(), level.getRandom());
					if (u[0] != null) u[0].setPersistenceRequired();
					p.teleportTo(level, pool.centre().getX() + 0.5, pool.centre().getY(), pool.centre().getZ() + 0.5, Set.of(), 0, 0, false);
				})
				.waitFor(300, () -> u[0] != null && u[0].stalking(), ok -> {
					c.check(ok, "undertow: a second one comes");
					// out of the water: up onto a ledge (a block in the water, standing on top)
					level.setBlock(pool.centre(), Blocks.STONE.defaultBlockState(), 3);
					p.teleportTo(level, pool.centre().getX() + 0.5, pool.centre().getY() + 1, pool.centre().getZ() + 0.5, Set.of(), 0, 0, false);
				})
				.waitFor(200, () -> u[0].state() == Undertow.LURK, ok -> c.check(ok && !Undertow.heldUnder(p), "undertow: once the player is out of the water it stops coming" + (ok ? "" : " [" + u[0].debug() + " wading " + Undertow.wading(p) + "]")))
				.idle(100).then(() -> {
					c.check(u[0].isInWater(), "undertow: it never leaves the water");
					c.check(p.isAlive(), "undertow: the player is alive");
					level.setBlock(pool.centre(), Blocks.WATER.defaultBlockState(), 3);
					p.teleportTo(level, pool.centre().getX() + 0.5, pool.centre().getY(), pool.centre().getZ() + 0.5, Set.of(), 0, 0, false);
				})
				.waitFor(900, () -> u[0].holding(), ok -> {
					c.check(ok && Undertow.heldUnder(p), "undertow: held again before changing levels");
					c.check(Levels.travel(p, 0), "undertow: the player leaves the flooded tunnel");
				})
				.idle(10).then(() -> {
					c.check(!p.hasAttached(Undertow.HELD) && p.getPose() != Pose.SWIMMING,
							"undertow: changing levels ends the hold and the forced swimming pose");
				})
				.run(() -> {
					if (u[0] != null) u[0].discard();
					p.removeAttached(Undertow.HELD);
					level.setBlock(pool.centre(), Blocks.AIR.defaultBlockState(), 3);
					drain(level, pool.water());
					Headless.leave(p);
				});
	}

	/** A full hold drowns a player whose lungs are already hurt: the hold can kill through the health model. */
	@GameTest(environment = "backrooms-gametest:undertow_drowning", maxTicks = 2400)
	public void drowns(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Pool pool = pool(helper, c, 1);
		if (pool == null) {
			c.done();
			return;
		}
		ServerLevel level = pool.level();
		ServerPlayer p = pool.player();
		Undertow[] u = {null};
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(pool.far()), ready -> {
			c.check(ready, "undertow: the flooded stretch is loaded and ticking (drowning)");
			Body b = p.getAttachedOrCreate(Health.BODY);
			b.organs[Body.LUNGS] = 30;
			p.setAttached(Health.BODY, b);
			u[0] = Undertow.place(level, pool.far(), level.getRandom());
			if (u[0] != null) u[0].setPersistenceRequired();
		}).waitFor(900, () -> u[0] != null && u[0].holding(), ok -> c.check(ok, "undertow: it takes the player"))
				.waitFor(Undertow.HOLD_MAX + 100, () -> !p.isAlive() || !Undertow.heldUnder(p), ok -> {
					Body b = p.getAttachedOrCreate(Health.BODY);
					c.check(!p.isAlive(), String.format("undertow: held the full time without kicking, a player with weak lungs drowns (alive %b, lungs %.0f)",
							p.isAlive(), b.organs[Body.LUNGS]));
				})
				.run(() -> {
					if (u[0] != null) u[0].discard();
					p.removeAttached(Undertow.HELD);
					drain(level, pool.water());
					Headless.leave(p);
				});
	}

	/** One life: a full hold without kicking leaves a player who went in whole alive, lungs hurt (the next one kills). */
	@GameTest(environment = "backrooms-gametest:undertow_survive", maxTicks = 2400)
	public void survives(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Pool pool = pool(helper, c, 0);
		if (pool == null) {
			c.done();
			return;
		}
		ServerLevel level = pool.level();
		ServerPlayer p = pool.player();
		Undertow[] u = {null};
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(pool.far()), ready -> {
			c.check(ready, "undertow: the flooded stretch is loaded and ticking (whole)");
			u[0] = Undertow.place(level, pool.far(), level.getRandom());
			if (u[0] != null) u[0].setPersistenceRequired();
		}).waitFor(900, () -> u[0] != null && u[0].holding(), ok -> c.check(ok, "undertow: it takes the whole player"))
				.waitFor(Undertow.HOLD_MAX + 100, () -> !p.isAlive() || !Undertow.heldUnder(p), ok -> {
					Body b = p.getAttachedOrCreate(Health.BODY);
					c.check(p.isAlive() && b.organs[Body.LUNGS] < 90, String.format(
							"undertow: held the full time without kicking, a whole player lives, lungs hurt (alive %b, lungs %.0f, brain %.0f)",
							p.isAlive(), b.organs[Body.LUNGS], b.organs[Body.BRAIN]));
				})
				.run(() -> {
					if (u[0] != null) u[0].discard();
					p.removeAttached(Undertow.HELD);
					drain(level, pool.water());
					Headless.leave(p);
				});
	}

	/** Natural ones: only in the flooded sumps, under water, 14-28 off, out of view; none in dry tunnels or other regions. */
	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 400)
	public void spawning(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		boolean ok = Levels.travel(p, 2);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		if (!ok || p.level() != level) {
			c.check(false, "undertow: down into Level 2 (spawning)");
			Headless.leave(p);
			c.done();
			return;
		}
		Level2Layout l = Level2.layout(level);
		// a tunnel cell in the flooded sumps, nearest the landing
		BlockPos sump = null;
		for (int r = 16; r < 600 && sump == null; r += 16) {
			for (int a = 0; a < 64 && sump == null; a++) {
				int x = p.getBlockX() + (int) (Math.cos(a * Math.PI / 32) * r), z = p.getBlockZ() + (int) (Math.sin(a * Math.PI / 32) * r);
				if (l.region(x, z) == Level2Layout.Region.FLOODED_SUMPS && l.cell(x, z) == Level2Layout.Cell.TUNNEL && l.region(x + 20, z) == Level2Layout.Region.FLOODED_SUMPS
						&& l.region(x - 20, z) == Level2Layout.Region.FLOODED_SUMPS && l.region(x, z + 20) == Level2Layout.Region.FLOODED_SUMPS && l.region(x, z - 20) == Level2Layout.Region.FLOODED_SUMPS)
					sump = new BlockPos(x, l.floorY(x, z) + 1, z);
			}
		}
		c.check(sump != null, "undertow: a tunnel deep in the flooded sumps");
		if (sump == null) {
			Headless.leave(p);
			c.done();
			return;
		}
		BlockPos at = sump;
		Headless.loadChunks(level, at.getX(), at.getZ(), 48);
		p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), 0, 0, false);
		p.level().getChunkSource().move(p);
		List<BlockPos> water = new ArrayList<>();
		Steps steps = new Steps(helper, c);
		steps.waitFor(200, () -> level.isPositionEntityTicking(at), ready -> {
			int dryTries = 0;
			for (int i = 0; i < 10; i++) {
				Undertow u = Undertow.spawnNear(level, p, level.getRandom());
				if (u == null) continue;
				dryTries++;
				u.discard();
			}
			System.out.println("[headless] undertow tries " + dryTries + " of 10 in the sumps' own water");
			c.check(dryTries >= 5, "undertow: the generated sumps hold water it can lie in (" + dryTries + " of 10, before any flooding)");
			// the sumps' own water may already be there once the world lane fills them; flood the tunnels round anyway
			water.addAll(flood(level, l, at.getX(), at.getZ(), 30));
			int found = 0;
			List<String> bad = new ArrayList<>();
			for (int i = 0; i < 20; i++) {
				Undertow u = Undertow.spawnNear(level, p, level.getRandom());
				if (u == null) continue;
				found++;
				double r = flat(u, p);
				if (!Undertow.water(level, u.blockPosition()) || r < Undertow.NEAR - 1 || r > Undertow.FAR + 1
						|| l.region(u.getBlockX(), u.getBlockZ()) != Level2Layout.Region.FLOODED_SUMPS)
					bad.add(String.format("%d,%d r%.0f", u.getBlockX(), u.getBlockZ(), r));
				u.discard();
			}
			System.out.println("[headless] undertow tries " + found + " of 20 in flooded sumps");
			c.check(found >= 10, "undertow: tries in the flooded sumps find water to lie in (" + found + " of 20)");
			c.check(bad.isEmpty(), "undertow: every one lies under water in the sumps, 14-28 off" + (bad.isEmpty() ? "" : " " + bad));
			c.check(com.yeyito.backrooms.entity.Level2Spawner.rules().stream().anyMatch(r -> r.type() == BackroomsEntities.UNDERTOW),
					"undertow: its rule is on Level2Spawner");
			// the rule refuses outside the sumps
			ServerPlayer q = p;
			BlockPos dry = null;
			for (int r = 16; r < 600 && dry == null; r += 16) {
				int x = at.getX() + r, z = at.getZ();
				if (l.region(x, z) != Level2Layout.Region.FLOODED_SUMPS && l.cell(x, z) == Level2Layout.Cell.TUNNEL) dry = new BlockPos(x, l.floorY(x, z) + 1, z);
			}
			if (dry != null) {
				Headless.loadChunks(level, dry.getX(), dry.getZ(), 32);
				q.teleportTo(level, dry.getX() + 0.5, dry.getY(), dry.getZ() + 0.5, Set.of(), 0, 0, false);
				int outside = 0;
				for (var rule : com.yeyito.backrooms.entity.Level2Spawner.rules()) {
					if (rule.type() != BackroomsEntities.UNDERTOW) continue;
					for (int i = 0; i < 40; i++) if (rule.trySpawn(level, q, level.getRandom())) outside++;
				}
				c.check(outside == 0, "undertow: the rule places none for a player outside the sumps (" + outside + ")");
			}
		}).run(() -> {
			drain(level, water);
			Headless.leave(p);
		});
	}
}
