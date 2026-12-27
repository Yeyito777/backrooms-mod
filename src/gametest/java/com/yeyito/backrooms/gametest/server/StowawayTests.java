package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Stowaway;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Visits;
import com.yeyito.backrooms.world.Levels;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import org.jspecify.annotations.Nullable;

/**
 * The Stowaway off the server: natural nests go only by heaps in the dark, in dark districts nobody has walked, out
 * of view, 20-40 blocks off; nested ones keep still; light on one makes it bolt and the nest goes with it; they settle
 * again in the dark; a player stepping close sends them off; lamps coming on empty the district. Never hurts anyone.
 */
public class StowawayTests {
	/** A dark open district with heaps near the landing, not the landing or a lift: {dx, dz}, or null. */
	public static int @Nullable [] darkOpen(Level1Layout l, int x, int z, int skip) {
		return darkOpen(l, x, z, skip, false);
	}

	private static int @Nullable [] darkOpen(Level1Layout l, int x, int z, int skip, boolean flat) {
		int hx = Level1Layout.district(x), hz = Level1Layout.district(z);
		for (int r = 1; r <= (flat ? 10 : 5); r++) {
			for (int dx = hx - r; dx <= hx + r; dx++) {
				for (int dz = hz - r; dz <= hz + r; dz++) {
					if (Math.max(Math.abs(dx - hx), Math.abs(dz - hz)) != r) continue;
					// The observer stands east of the heap. Leave the escape route to the west open.
					if (flat && (l.shape(dx, dz) != Level1Layout.Shape.FLAT || l.sideEdge(dx, dz, 0) != Level1Layout.Edge.OPEN)) continue;
					if (l.kind(dx, dz) == Level1Layout.Kind.OPEN && !l.litAtStart(dx, dz) && !l.lift(dx, dz) && !l.landing(dx, dz) && skip-- <= 0)
						return new int[] {dx, dz};
				}
			}
		}
		return null;
	}

	private static @Nullable ServerPlayer down(GameTestHelper helper, Checks c, String what) {
		ServerPlayer p = Headless.playerAtSpawn(helper);
		boolean ok = Levels.descend(p);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		c.check(ok && p.level() == level, what + ": down into Level 1");
		if (!ok || p.level() != level) {
			Headless.leave(p);
			return null;
		}
		return p;
	}

	/** A nest spot (dark floor against a heap) in district (dx, dz), nearest its middle; null if none. */
	public static @Nullable BlockPos nestIn(ServerLevel level, int dx, int dz) {
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		Level1Layout l = Level1.layout(level);
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (int x = x0 + 4; x < x0 + 44; x++) {
			for (int z = z0 + 4; z < z0 + 44; z++) {
				BlockPos c = new BlockPos(x, l.floorY(x, z) + 1, z);
				if (!Stowaway.nestSpot(level, c)) continue;
				double d = Math.abs(x - x0 - 24) + Math.abs(z - z0 - 24);
				if (d < bestD) {
					bestD = d;
					best = c;
				}
			}
		}
		return best;
	}

	/** Natural nests: by heaps, in the dark, in unwalked dark districts, out of view, 20-40 blocks off; groups of 2-4. */
	// its own environment (the same rules as creature_behaviour), so a batch of its own: it discards every one in the
	// level, which would take the behaviour test's out from under it if the two ran side by side
	@GameTest(environment = "backrooms-gametest:stowaway_spawning")
	public void spawning(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = down(helper, c, "stowaway");
		if (p == null) {
			c.done();
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		Level1Layout l = Level1.layout(level);
		int[] d = darkOpen(l, p.getBlockX(), p.getBlockZ(), 0);
		c.check(d != null, "stowaway: a dark open district near the landing");
		if (d != null) {
			// stand at the district's edge so nests can go inside it
			int x = d[0] * Level1Layout.DISTRICT - 6, z = d[1] * Level1Layout.DISTRICT + 24;
			Headless.loadChunks(level, x, z, 72);
			p.teleportTo(level, x + 0.5, l.floorY(x, z) + 1, z + 0.5, Set.of(), 180, 0, false);
			Level1Visits visits = Level1Visits.get(level);
			visits.visit(Level1Layout.district(x), Level1Layout.district(z));
			level.getEntities(BackroomsEntities.STOWAWAY, e -> true).forEach(Entity::discard);
			int nests = 0, placed = 0;
			List<String> bad = new ArrayList<>();
			RandomSource random = RandomSource.create(31);
			double spread = Math.hypot(2, 2);   // the others lie within two cells each way of the nest
			for (int i = 0; i < 40; i++) {
				List<Stowaway> got = Stowaway.spawnNear(level, p, random);
				if (got.isEmpty()) continue;
				nests++;
				placed += got.size();
				if (got.size() < 2 || got.size() > 4) bad.add("nest of " + got.size());
				for (Stowaway s : got) {
					BlockPos b = s.blockPosition();
					double dist = Math.sqrt(s.distanceToSqr(p.getX(), s.getY(), p.getZ()));
					int dx = Level1Layout.district(b.getX()), dz = Level1Layout.district(b.getZ());
					if (dist < Stowaway.NEAR - spread || dist > Stowaway.FAR + spread
							|| Stowaway.light(level, b) > Stowaway.NEST_LIGHT || Stowaway.heapSide(level, b) == null
							|| visits.visited(dx, dz) || Level1Power.get(level).powered(l, dx, dz) || Stowaway.seen(p, b) || !s.nested())
						bad.add(String.format("%s d %.0f light %d", b.toShortString(), dist, Stowaway.light(level, b)));
				}
				level.getEntities(BackroomsEntities.STOWAWAY, e -> true).forEach(Entity::discard);
			}
			System.out.println("[headless] stowaway nests " + nests + " of 40 tries, " + placed + " placed");
			c.check(nests >= 10, "stowaway: tries find a nest by a heap (" + nests + " of 40)");
			c.check(bad.isEmpty(), "stowaway: every nest is 2-4 by a heap, dark, out of view, 20-40 blocks off, in an unwalked dark district" + (bad.isEmpty() ? "" : " (" + bad.subList(0, Math.min(4, bad.size())) + ")"));

			// a walked district, or one with power, gets none
			BlockPos spot = nestIn(level, d[0], d[1]);
			c.check(spot != null && Stowaway.nestGround(level, spot), "stowaway: the district takes nests");
			if (spot != null) {
				visits.visit(d[0], d[1]);
				boolean walked = Stowaway.nestGround(level, spot);
				visits.forget(d[0], d[1]);
				Level1Power.get(level).set(level, d[0], d[1], true, spot);
				boolean powered = Stowaway.nestGround(level, spot);
				Level1Power.get(level).set(level, d[0], d[1], false, spot);
				c.check(!walked && !powered, "stowaway: none nest in a district someone walked (" + walked + ") or that has power (" + powered + ")");
			}
		}
		Headless.leave(p);
		c.done();
	}

	/** Behaviour: still in the dark, bolting from light as a nest, settling again in the dark, off from a close player, gone when the lamps come on. */
	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 2400)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p0 = down(helper, c, "stowaway");
		if (p0 == null) {
			c.done();
			return;
		}
		ServerPlayer[] p = {p0};
		ServerLevel level = (ServerLevel) p0.level();
		Level1Layout l = Level1.layout(level);
		// A mezzanine or a second deck can keep a nest in shadow even with every lamp on.
		int[] d = darkOpen(l, p0.getBlockX(), p0.getBlockZ(), 1, true);
		BlockPos spot = d == null ? null : nestInLoaded(level, d);
		c.check(spot != null, "stowaway: a nest spot in a dark open district");
		if (spot == null) {
			Headless.leave(p0);
			c.done();
			return;
		}
		p0.teleportTo(level, spot.getX() + 12.5, l.floorY(spot.getX() + 12, spot.getZ()) + 1, spot.getZ() + 0.5, Set.of(), -90, 0, false);
		List<Stowaway> nest = new ArrayList<>();
		BlockPos[] light = {null};
		float[] hp = {0};
		int[] settled = {0};
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(spot), ready -> {
			c.check(ready, "stowaway: the district is loaded and ticking");
			level.getEntities(BackroomsEntities.STOWAWAY, e -> true).forEach(Entity::discard);
			// the player 12 blocks off, in the dark, looking away; three nested round the spot
			hp[0] = p[0].getHealth();
			for (BlockPos n : BlockPos.betweenClosed(spot.offset(-2, 0, -2), spot.offset(2, 0, 2))) {
				if (nest.size() >= 3) break;
				if (!Stowaway.nestSpot(level, n)) continue;
				Stowaway s = Stowaway.place(level, n.immutable(), level.getRandom());
				if (s != null) {
					s.setPersistenceRequired();
					s.getRandom().setSeed(n.asLong());
					nest.add(s);
				}
			}
		}).idle(60).then(() -> {
			long still = nest.stream().filter(s -> s.isAlive() && s.nested()).count();
			c.check(nest.size() >= 2 && still == nest.size(), "stowaway: a nest of " + nest.size() + " keeps still in the dark with a player 12 blocks off (" + still + " nested)");
			// ---- light on one: it bolts, and the rest of the nest follows ----
			light[0] = nest.get(0).blockPosition().above();
			level.setBlock(light[0], Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12), 3);
		}).waitFor(40, () -> nest.get(0).bolts > 0, ok -> c.check(ok, "stowaway: light on its box makes it bolt"))
				.waitFor(40, () -> nest.stream().allMatch(s -> s.bolts > 0), ok -> c.check(ok, "stowaway: the rest of the nest bolts with it ("
						+ nest.stream().filter(s -> s.bolts > 0).count() + " of " + nest.size() + ")"))
				.waitFor(600, () -> nest.stream().allMatch(s -> !s.isAlive() || s.nested() && s.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(light[0])) > 49), ok -> {
					long far = nest.stream().filter(s -> s.isAlive() && s.nested() && s.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(light[0])) > 49
							&& Stowaway.light(level, s.blockPosition()) <= Stowaway.NEST_LIGHT).count();
					settled[0] = (int) far;
					c.check(ok && far == nest.size(), "stowaway: they run 7+ blocks and nest again in the dark (" + far + " of " + nest.size() + ")");
					level.setBlock(light[0], Blocks.AIR.defaultBlockState(), 3);
					// ---- a player stepping close sends one off ----
					Stowaway s = nest.get(0);
					BlockPos at = s.blockPosition();
					s.bolts = 0;
					p[0].teleportTo(level, at.getX() + 2.5, l.floorY(at.getX() + 2, at.getZ()) + 1, at.getZ() + 0.5, Set.of(), 90, 0, false);
				})
				.waitFor(40, () -> nest.get(0).bolts > 0, ok -> {
					c.check(ok, "stowaway: a player walking up within 3.5 blocks sends it off");
					p[0].teleportTo(level, p[0].getX() + 40, p[0].getY(), p[0].getZ(), Set.of(), 90, 0, false);
				})
				.waitFor(600, () -> nest.stream().allMatch(s -> !s.isAlive() || s.nested()), ok -> {
					c.check(ok, "stowaway: it settles again");
					// ---- the district's lamps come on: they run, and with no dark left they leave ----
					Level1Power.get(level).set(level, d[0], d[1], true, spot);
				})
				.waitFor(1200, () -> nest.stream().noneMatch(s -> s.isAlive() && inDistrict(s, d) && s.nested()), ok -> {
					long stay = nest.stream().filter(s -> s.isAlive() && inDistrict(s, d) && s.nested()).count();
					c.check(ok, "stowaway: when the lamps come on none stay nested in the district (" + stay + " left)");
					c.check(p[0].isAlive() && p[0].getHealth() >= hp[0], "stowaway: never hurts the player");
				})
				.run(() -> {
					Level1Power.get(level).set(level, d[0], d[1], false, spot);
					if (light[0] != null) level.setBlock(light[0], Blocks.AIR.defaultBlockState(), 3);
					level.getEntities(BackroomsEntities.STOWAWAY, e -> true).forEach(Entity::discard);
					Headless.leave(p[0]);
				});
	}

	private static boolean inDistrict(Stowaway s, int[] d) {
		return Level1Layout.district(s.getBlockX()) == d[0] && Level1Layout.district(s.getBlockZ()) == d[1];
	}

	private static @Nullable BlockPos nestInLoaded(ServerLevel level, int[] d) {
		Headless.loadChunks(level, d[0] * 48 + 24, d[1] * 48 + 24, 64);
		return nestIn(level, d[0], d[1]);
	}
}
