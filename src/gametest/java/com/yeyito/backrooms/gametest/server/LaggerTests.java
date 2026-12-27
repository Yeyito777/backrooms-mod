package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Lagger;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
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
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Lagger off the server: natural ones go only under a live line's pipe, 12-40 blocks off and out of view, never
 * on a dead line; clinging they creep along their pipe and stay under it; one flinches when a player walks under it;
 * shutting the line makes every one on it peel off and drop to the floor, and dropped ones crawl off and are gone
 * once nobody is near; a hit knocks one off. Never hurts anyone.
 */
public class LaggerTests {
	private record Down(ServerPlayer player, ServerLevel level, Level2Layout layout, Level2Layout.Sector sector) {}

	private static @Nullable Down down(GameTestHelper helper, Checks c) {
		ServerPlayer p = Headless.playerAtSpawn(helper);
		boolean ok = Levels.travel(p, 2);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		c.check(ok && p.level() == level, "lagger: down into Level 2");
		if (!ok || p.level() != level) {
			Headless.leave(p);
			return null;
		}
		Level2Layout layout = Level2Pressure.layout(level);
		Level2Layout.Sector s = layout.sectorAt(p.getBlockX(), p.getBlockZ());
		// the landing is at the sector's edge, often 40+ blocks from any line: stand in the tunnel under line 0, midway
		int[][] route = Level2Layout.route(s, 0);
		int[] mid = route[route.length / 2];
		Headless.loadChunks(level, mid[0], mid[1], 48);
		p.teleportTo(level, mid[0] + 0.5, layout.floorY(mid[0], mid[1]) + 1, mid[1] + 0.5, Set.of(), 0, 0, false);
		p.level().getChunkSource().move(p);
		return new Down(p, level, layout, s);
	}

	/** Whether the lagger hangs under a warm pipe of the line coloured {@code colour} (or any warm line pipe if -1). */
	private static boolean underWarmPipe(ServerLevel level, Lagger g) {
		BlockPos cell = BlockPos.containing(g.getX(), g.getY() + Lagger.SOLE + 0.1, g.getZ());
		return Lagger.warm(level, cell) && g.position().distanceTo(Lagger.hang(level, cell)) < 1.01;
	}

	private static void setLines(ServerLevel level, Level2Layout.Sector s, boolean... live) {
		Level2Pressure p = Level2Pressure.get(level);
		for (int l = 0; l < 3; l++) p.set(s, l, live[l], live[l] ? Level2Pressure.FULL : 0);
	}

	/**
	 * Natural placement: under live pipe only, 12-40 off, out of sight; nothing while every line is dead. Its own
	 * environment (the same rules as creature_behaviour) puts it in a batch of its own: it turns the landing sector's
	 * lines dead and back, which would pull the behaviour test's laggers off their pipe if the two ran side by side.
	 */
	@GameTest(environment = "backrooms-gametest:lagger_spawning", maxTicks = 400)
	public void spawning(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Down d = down(helper, c);
		if (d == null) {
			c.done();
			return;
		}
		ServerLevel level = d.level();
		ServerPlayer p = d.player();
		Headless.loadChunks(level, p.getBlockX(), p.getBlockZ(), 48);
		Steps steps = new Steps(helper, c);
		steps.waitFor(200, () -> level.isPositionEntityTicking(p.blockPosition()), ready -> {
			c.check(ready, "lagger: the landing is loaded and ticking");
			level.getEntities(BackroomsEntities.LAGGER, e -> true).forEach(Entity::discard);
			setLines(level, d.sector(), true, true, false);
			int tries = 40, found = 0, placed = 0;
			List<String> bad = new ArrayList<>();
			for (int i = 0; i < tries; i++) {
				List<Lagger> got = Lagger.spawnNear(level, p, level.getRandom());
				if (!got.isEmpty()) found++;
				for (Lagger g : got) {
					placed++;
					double dx = g.getX() - p.getX(), dz = g.getZ() - p.getZ(), r = Math.sqrt(dx * dx + dz * dz);
					BlockPos cell = BlockPos.containing(g.getX(), g.getY() + Lagger.SOLE + 0.1, g.getZ());
					int colour = level.getBlockState(cell).getValue(com.yeyito.backrooms.block.level2.LineColour.PROPERTY).ordinal();
					boolean onLive = colour == d.sector().lines[0].colour || colour == d.sector().lines[1].colour;
					if (!underWarmPipe(level, g) || !onLive || r < Lagger.NEAR - 4 || r > Lagger.FAR + 4 || Lagger.seen(p, g.position()))
						bad.add(String.format("%.0f,%.0f r%.0f", g.getX(), g.getZ(), r));
				}
				level.getEntities(BackroomsEntities.LAGGER, e -> true).forEach(Entity::discard);
			}
			System.out.println("[headless] lagger tries " + found + " of " + tries + ", " + placed + " placed");
			c.check(found >= tries / 2, "lagger: tries find a live pipe near the landing (" + found + " of " + tries + ")");
			c.check(placed >= found, "lagger: 1-3 a try (" + placed + " in " + found + ")");
			c.check(bad.isEmpty(), "lagger: every one hangs under a live line's warm pipe, 12-40 off, out of view"
					+ (bad.isEmpty() ? "" : " (" + bad.subList(0, Math.min(4, bad.size())) + ")"));
			setLines(level, d.sector(), false, false, false);
			int dead = 0;
			for (int i = 0; i < 20; i++) dead += Lagger.spawnNear(level, p, level.getRandom()).size();
			c.check(dead == 0, "lagger: none go on while every line is dead (" + dead + ")");
			c.check(com.yeyito.backrooms.entity.Level2Spawner.rules().stream().anyMatch(r -> r.type() == BackroomsEntities.LAGGER),
					"lagger: its rule is on Level2Spawner");
		}).run(() -> {
			Level2Pressure pr = Level2Pressure.get(level);
			for (int l = 0; l < 3; l++) pr.set(d.sector(), l, d.sector().lines[l].startsLive, d.sector().lines[l].startsLive ? Level2Pressure.FULL : 0);
			level.getEntities(BackroomsEntities.LAGGER, e -> true).forEach(Entity::discard);
			Headless.leave(p);
		});
	}

	/** A gate valve (Level2Details, set in the line's pipe) a cell behind to four ahead along the route: not pipe a lagger creeps on. */
	private static boolean valveNear(ServerLevel level, int x, int z, int[] from, int[] to) {
		Level2Layout l = com.yeyito.backrooms.world.Level2Pressure.layout(level);
		int sx = Integer.signum(to[0] - from[0]), sz = Integer.signum(to[1] - from[1]);
		for (int i = -1; i <= 4; i++)
			for (var pl : com.yeyito.backrooms.world.Level2Details.column(l, x + sx * i, z + sz * i))
				if (pl.thing() == com.yeyito.backrooms.world.Level2Details.Thing.GATE_VALVE) return true;
		return false;
	}

	/** Behaviour: creeps on its pipe, flinches under a player, drops when the line is shut, crawls off and goes; harmless. */
	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 2400)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Down d = down(helper, c);
		if (d == null) {
			c.done();
			return;
		}
		ServerLevel level = d.level();
		ServerPlayer p = d.player();
		Level2Layout.Sector s = d.sector();
		// a stretch of line 0's pipe 16-40 blocks from the player
		int[][] route = Level2Layout.route(s, 0);
		BlockPos[] at = {null};
		for (int k = 0; k + 1 < route.length && at[0] == null; k++) {
			for (int t = 1; t < 8 && at[0] == null; t++) {
				int x = route[k][0] + Integer.signum(route[k + 1][0] - route[k][0]) * t, z = route[k][1] + Integer.signum(route[k + 1][1] - route[k][1]) * t;
				double r = Math.hypot(x - p.getX(), z - p.getZ());
				if (r >= 16 && r <= 40 && !valveNear(level, x, z, route[k], route[k + 1])) at[0] = new BlockPos(x, Level2Layout.PIPE_Y, z);
			}
		}
		c.check(at[0] != null, "lagger: a stretch of line pipe 16-40 blocks from the landing");
		if (at[0] == null) {
			Headless.leave(p);
			c.done();
			return;
		}
		Headless.loadChunks(level, at[0].getX(), at[0].getZ(), 48);
		List<Lagger> hung = new ArrayList<>();
		List<Vec3> start = new ArrayList<>();
		float[] hp = {0};
		Lagger[] watched = {null};
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(at[0]), ready -> {
			c.check(ready, "lagger: the stretch is loaded and ticking");
			level.getEntities(BackroomsEntities.LAGGER, e -> true).forEach(Entity::discard);
			setLines(level, s, true, false, false);
			hp[0] = p.getHealth();
			// three along the pipe, a block or two apart
			BlockPos[] cells = {at[0], null, null};
			BlockPos pipe = Lagger.pipeIn(level, at[0].getX(), at[0].getZ());
			c.check(pipe != null && Lagger.warm(level, pipe), "lagger: the line's pipe there is warm with the line live");
			if (pipe == null) return;
			Lagger g = Lagger.place(level, pipe, level.getRandom());
			if (g != null) hung.add(g);
			for (BlockPos n : BlockPos.betweenClosed(pipe.offset(-3, 0, -3), pipe.offset(3, 0, 3))) {
				if (hung.size() >= 3) break;
				if (n.distManhattan(pipe) < 2 || !Lagger.warm(level, n)) continue;
				BlockPos m = n.immutable();
				if (hung.stream().anyMatch(o -> o.blockPosition().closerThan(m, 1.5))) continue;
				Lagger h = Lagger.place(level, m, level.getRandom());
				if (h != null) hung.add(h);
			}
			hung.forEach(h -> start.add(h.position()));
			c.check(hung.size() >= 2, "lagger: " + hung.size() + " hung under the live pipe");
		}).idle(500).then(() -> {
			long under = hung.stream().filter(h -> h.isAlive() && h.clinging() && underWarmPipe(level, h)).count();
			c.check(under == hung.size(), "lagger: after 25 s all still cling under the warm pipe (" + under + " of " + hung.size() + ")");
			double moved = 0;
			for (int i = 0; i < hung.size(); i++) moved = Math.max(moved, hung.get(i).position().distanceTo(start.get(i)));
			c.check(moved >= 0.5, String.format("lagger: they creep along it (furthest %.1f blocks)", moved));
			// ---- a player walks under one: it flinches ----
			watched[0] = hung.get(0);
			watched[0].flinches = 0;
			p.teleportTo(level, watched[0].getX(), d.layout().floorY(watched[0].getBlockX(), watched[0].getBlockZ()) + 1,
					watched[0].getZ(), Set.of(), 0, 0, false);
		}).waitFor(40, () -> watched[0].flinches > 0, ok -> {
			c.check(ok, "lagger: a player under it makes it flinch");
			// ---- the line is shut: every one on it peels off and drops ----
			p.teleportTo(level, watched[0].getX() + 6, d.layout().floorY(watched[0].getBlockX() + 6, watched[0].getBlockZ()) + 1,
					watched[0].getZ(), Set.of(), 0, 0, false);
			Level2Pressure pr = Level2Pressure.get(level);
			pr.set(s, 0, false, pr.pressure(s, 0));
		}).waitFor(300, () -> hung.stream().allMatch(h -> h.letGos > 0), ok -> c.check(ok, "lagger: shutting the line makes every one let go ("
				+ hung.stream().filter(h -> h.letGos > 0).count() + " of " + hung.size() + ")"))
				.waitFor(200, () -> hung.stream().allMatch(h -> !h.isAlive() || h.fallen() && h.onGround()), ok -> {
					long floor = hung.stream().filter(h -> h.isAlive() && h.fallen() && h.onGround()
							&& Math.abs(h.getY() - (d.layout().floorY(h.getBlockX(), h.getBlockZ()) + 1)) < 0.6).count();
					c.check(ok && floor >= 1, "lagger: they drop to the tunnel floor (" + floor + " on the floor)");
					// leave them: out of sight and far, they crawl off and go
					p.teleportTo(level, p.getX() + 30, p.getY(), p.getZ(), Set.of(), 0, 0, false);
				})
				.waitFor(400, () -> hung.stream().noneMatch(Entity::isAlive), ok -> {
					c.check(ok, "lagger: dropped ones are gone once nobody is near (" + hung.stream().filter(Entity::isAlive).count() + " left)");
					// ---- a hit knocks a clinging one off ----
					setLines(level, s, true, false, false);
					BlockPos pipe = Lagger.pipeIn(level, at[0].getX(), at[0].getZ());
					Lagger g = pipe == null ? null : Lagger.place(level, pipe, level.getRandom());
					c.check(g != null, "lagger: one placed again on the relit line");
					if (g != null) {
						g.hurtServer(level, level.damageSources().playerAttack(p), 1.0F);
						hung.clear();
						hung.add(g);
					}
				})
				.waitFor(100, () -> !hung.isEmpty() && hung.get(0).fallen() && hung.get(0).onGround(), ok -> {
					c.check(ok, "lagger: a hit knocks it off the pipe to the floor");
					c.check(p.isAlive() && p.getHealth() >= hp[0], "lagger: never hurts the player");
				})
				.run(() -> {
					Level2Pressure pr = Level2Pressure.get(level);
					for (int l = 0; l < 3; l++) pr.set(s, l, s.lines[l].startsLive, s.lines[l].startsLive ? Level2Pressure.FULL : 0);
					level.getEntities(BackroomsEntities.LAGGER, e -> true).forEach(Entity::discard);
					Headless.leave(p);
				});
	}
}
