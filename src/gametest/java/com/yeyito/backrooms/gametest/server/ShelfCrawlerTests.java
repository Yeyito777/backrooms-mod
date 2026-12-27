package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.ShelfCrawler;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Levels;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Shelf crawler off the server. Natural spawning: only on dark rack tops in racks districts without power, out of
 * view, 16-32 blocks off. Behaviour, in a dark racks district: it gets into place over the aisle ahead of a player;
 * walking on toward the spot sets the shelving rattling (the tell) for 1.5 s before it drops, and keeping on walking
 * gets you hit (not killed); stopping and backing off at the rattle keeps it up; sprinting through it stays up too;
 * light on it makes it recoil and creep off; with the district's lamps on it never drops. After a drop it climbs back.
 */
public class ShelfCrawlerTests {
	/** A dark racks district near the landing: {dx, dz}, or null. */
	public static int @Nullable [] darkRacks(Level1Layout l, int x, int z) {
		int hx = Level1Layout.district(x), hz = Level1Layout.district(z);
		for (int r = 1; r <= 6; r++) {
			for (int dx = hx - r; dx <= hx + r; dx++) {
				for (int dz = hz - r; dz <= hz + r; dz++) {
					if (Math.max(Math.abs(dx - hx), Math.abs(dz - hz)) != r) continue;
					if (l.kind(dx, dz) == Level1Layout.Kind.RACKS && !l.litAtStart(dx, dz) && !l.lift(dx, dz) && !l.landing(dx, dz)) return new int[] {dx, dz};
				}
			}
		}
		return null;
	}

	/** An aisle in district d: {rack-top cell, drop floor cell, aisle direction (a unit step along it), player start}, or null. */
	public static @Nullable Aisle aisle(ServerLevel level, int[] d) {
		Level1Layout l = Level1.layout(level);
		int x0 = d[0] * 48, z0 = d[1] * 48;
		boolean alongX = l.racksAlongX(d[0], d[1]);
		Direction along = alongX ? Direction.EAST : Direction.SOUTH;
		for (int i = 8; i < 40; i++) {
			for (int j = 8; j < 40; j++) {
				int x = x0 + i, z = z0 + j;
				BlockPos top = new BlockPos(x, l.floorY(x, z) + l.rackTop(d[0], d[1]) + 1, z);
				if (!ShelfCrawler.top(level, top)) continue;
				for (Direction side : Direction.Plane.HORIZONTAL) {
					if (side.getAxis() == along.getAxis()) continue;
					BlockPos drop = ShelfCrawler.dropFloor(level, top, side);
					if (drop == null) continue;
					for (Direction way : new Direction[] {along, along.getOpposite()}) {
						boolean clear = true;
						for (int k = 1; k <= 14 && clear; k++) {
							BlockPos c = drop.relative(way, k);
							clear = level.getBlockState(c).isAir() && level.getBlockState(c.above()).isAir() && !level.getBlockState(c.below()).isAir();
							// It aims seven blocks ahead of the start. Give it a shelf there, not a gap
							// in the row or a hanging chain that catches it on the way down.
							if (k == 6 && !ShelfCrawler.top(level, top.relative(way, k))) clear = false;
							if (k >= 3 && k <= 9) for (int y = c.getY() + 2; y <= top.getY() && clear; y++) {
								BlockPos over = c.atY(y);
								clear = level.getBlockState(over).getCollisionShape(level, over).isEmpty();
							}
						}
						if (clear) return new Aisle(top, drop, way.getOpposite(), drop.relative(way, 13));
					}
				}
			}
		}
		return null;
	}

	public record Aisle(BlockPos top, BlockPos drop, Direction toward, BlockPos start) {}

	// its own environment (the same rules as creature_behaviour), so a batch of its own: it discards every one in the
	// level, which would take the behaviour test's out from under it if the two ran side by side
	@GameTest(environment = "backrooms-gametest:shelf_crawler_spawning", maxTicks = 350)
	public void spawning(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		boolean down = Levels.descend(p);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		c.check(down && p.level() == level, "shelf crawler: down into Level 1");
		if (!down || p.level() != level) {
			Headless.leave(p);
			c.done();
			return;
		}
		Level1Layout l = Level1.layout(level);
		int[] d = darkRacks(l, p.getBlockX(), p.getBlockZ());
		c.check(d != null, "shelf crawler: a dark racks district near the landing");
		if (d == null) {
			Headless.leave(p);
			c.done();
			return;
		}
		// Stand beside the central pillar and give the chunk tickets time to catch up.
		int x = d[0] * 48 + 21, z = d[1] * 48 + 21;
		Headless.loadChunks(level, x, z, 32);
		p.teleportTo(level, x + 0.5, l.floorY(x, z) + 1, z + 0.5, Set.of(), 0, 0, false);
		// The behaviour test can run first. It throws the breaker back off on exit, but the
		// lamps go out in a sweep lasting up to 21 ticks, then the light engine catches up.
		new Steps(helper, c).waitFor(300, () -> level.isPositionEntityTicking(p.blockPosition()),
				ready -> c.check(ready, "shelf crawler: the player is in a ticking racks district"))
				.idle(30).then(() -> {
			level.getEntities(BackroomsEntities.SHELF_CRAWLER, e -> true).forEach(Entity::discard);
			int placed = 0;
			List<String> bad = new ArrayList<>();
			RandomSource random = RandomSource.create(level.getSeed());
			for (int i = 0; i < 30; i++) {
				ShelfCrawler s = ShelfCrawler.spawnNear(level, p, random);
				if (s == null) continue;
				placed++;
				BlockPos b = s.blockPosition();
				double dist = Math.sqrt(s.distanceToSqr(p.getX(), s.getY(), p.getZ()));
				int dx = Level1Layout.district(b.getX()), dz = Level1Layout.district(b.getZ());
				if (dist < 15.5 || dist > 33 || !ShelfCrawler.top(level, b) || l.kind(dx, dz) != Level1Layout.Kind.RACKS
						|| b.getY() != l.floorY(b.getX(), b.getZ()) + l.rackTop(dx, dz) + 1
						|| Level1Power.get(level).powered(l, dx, dz) || ShelfCrawler.light(level, b) > 5 || s.state() != ShelfCrawler.PERCHED)
					bad.add(b.toShortString() + String.format(" d %.0f", dist));
				s.discard();
			}
			System.out.println("[headless] shelf crawler placed " + placed + " of 30");
			c.check(placed >= 10, "shelf crawler: tries from a racks district find a rack top (" + placed + " of 30)");
			c.check(bad.isEmpty(), "shelf crawler: each lies on a dark rack top in an unpowered racks district, out of view, 16-32 blocks off" + (bad.isEmpty() ? "" : " " + bad));
			Aisle a = aisle(level, d);
			if (a != null) {
				Level1Power.get(level).set(level, d[0], d[1], true, a.top());
				boolean lit = ShelfCrawler.ground(level, a.top());
				Level1Power.get(level).set(level, d[0], d[1], false, a.top());
				// an open district's floor is never a rack top
				int[] o = StowawayTests.darkOpen(l, p.getBlockX(), p.getBlockZ(), 0);
				BlockPos open = o == null ? null : new BlockPos(o[0] * 48 + 20, l.floorY(o[0] * 48 + 20, o[1] * 48 + 20) + Level1Layout.RACK_TOP + 1, o[1] * 48 + 20);
				c.check(!lit && (open == null || !ShelfCrawler.ground(level, open)), "shelf crawler: none in a racks district with power or outside the racks");
			}
			highBay(c, p, level, l);
		}).run(() -> Headless.leave(p));
	}

	private static void highBay(Checks c, ServerPlayer p, ServerLevel level, Level1Layout l) {
		// a high bay's racks are 7 shelves high: their tops still have a drop spot on the aisle floor 8 below
		int[] hb = null;
		int hx = Level1Layout.district(p.getBlockX()), hz = Level1Layout.district(p.getBlockZ());
		for (int r = 1; r <= 12 && hb == null; r++) {
			for (int dx = hx - r; dx <= hx + r && hb == null; dx++) {
				for (int dz = hz - r; dz <= hz + r; dz++) {
					if (Math.max(Math.abs(dx - hx), Math.abs(dz - hz)) != r || l.shape(dx, dz) != Level1Layout.Shape.HIGH_BAY
							|| l.kind(dx, dz) != Level1Layout.Kind.RACKS || l.lift(dx, dz) || l.landing(dx, dz)) continue;
					hb = new int[] {dx, dz};
					break;
				}
			}
		}
		if (hb != null) {
			Headless.loadChunks(level, hb[0] * 48 + 24, hb[1] * 48 + 24, 40);
			Aisle a = aisle(level, hb);
			c.check(a != null && a.top().getY() - a.drop().getY() >= 7,
					"shelf crawler: a high bay's 7-shelf racks have drop spots (" + (a == null ? "none" : (a.top().getY() - a.drop().getY()) + " up") + ")");
		} else System.out.println("[headless] shelf crawler: no high bay racks district within 12 of the landing");
	}

	private static final class Run {
		ShelfCrawler s;
		int t, rattleAt = -1, dropAt = -1;
		float hp;
		double walked;
	}

	/** Walks the player down the aisle toward the crawler's spot at {@code speed} blocks a tick (0 = stand). */
	private static void walk(ServerPlayer p, ServerLevel level, Vec3 to, double speed) {
		Vec3 at = p.position();
		Vec3 d = new Vec3(to.x - at.x, 0, to.z - at.z);
		if (speed <= 0 || d.lengthSqr() < 1e-4) {
			p.setKnownMovement(Vec3.ZERO);
			return;
		}
		Vec3 step = d.normalize().scale(speed);
		float yaw = (float) Math.toDegrees(Math.atan2(-step.x, step.z));
		p.teleportTo(level, at.x + step.x, at.y, at.z + step.z, Set.of(), yaw, 0, false);
		p.setKnownMovement(step);
	}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 3600)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p0 = Headless.playerAtSpawn(helper);
		boolean down = Levels.descend(p0);
		// what a client does after a level change (its first move there): until then the player can't be hurt
		if (down) p0.hasChangedDimension();
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		if (!down || p0.level() != level) {
			c.check(false, "shelf crawler: down into Level 1");
			Headless.leave(p0);
			c.done();
			return;
		}
		Level1Layout l = Level1.layout(level);
		int[] d = darkRacks(l, p0.getBlockX(), p0.getBlockZ());
		Aisle a = null;
		if (d != null) {
			Headless.loadChunks(level, d[0] * 48 + 24, d[1] * 48 + 24, 64);
			a = aisle(level, d);
		}
		c.check(a != null, "shelf crawler: a dark racks district with a long aisle");
		if (a == null) {
			Headless.leave(p0);
			c.done();
			return;
		}
		Aisle aisle = a;
		ServerPlayer p = p0;
		Run r = new Run();
		Vec3 start = Vec3.atBottomCenterOf(aisle.start());
		BlockPos[] light = {null};
		Steps steps = new Steps(helper, c);
		Runnable reset = () -> {
			level.getEntities(BackroomsEntities.SHELF_CRAWLER, e -> true).forEach(Entity::discard);
			p.teleportTo(level, start.x, start.y, start.z, Set.of(), aisle.toward().toYRot(), 0, false);
			p.setKnownMovement(Vec3.ZERO);
			p.setHealth(p.getMaxHealth());
			r.s = ShelfCrawler.place(level, aisle.top());
			r.t = 0;
			r.rattleAt = -1;
			r.dropAt = -1;
			r.hp = p.getHealth();
		};
		Runnable track = () -> {
			r.t++;
			if (r.rattleAt < 0 && r.s.rattles > 0) r.rattleAt = r.t;
			if (r.dropAt < 0 && r.s.drops > 0) r.dropAt = r.t;
		};
		// Take the player's chunk tickets into the aisle before waiting for it to tick.
		p.teleportTo(level, start.x, start.y, start.z, Set.of(), aisle.toward().toYRot(), 0, false);
		steps.waitFor(300, () -> level.isPositionEntityTicking(aisle.top()) && level.isPositionEntityTicking(aisle.start()), ready -> {
			c.check(ready, "shelf crawler: the aisle is loaded and ticking");
			reset.run();
		})
				// ---- 1. it gets into place over the aisle ahead of the player (who stands looking down the aisle) ----
				.waitFor(200, () -> r.s.dropSpot() != null && r.s.blockPosition().equals(perchOf(r.s)), ok -> c.check(ok,
						"shelf crawler: it creeps along the rack tops into place over the aisle ahead (" + r.s.dropSpot() + ")"))
				// ---- 2. walking on: the rattle first, 1.5 s, then the drop; keeping on walking gets you hit, not killed ----
				.waitFor(400, () -> {
					track.run();
					BlockPos spot = r.s.dropSpot();
					walk(p, level, spot == null ? Vec3.atBottomCenterOf(aisle.drop()) : Vec3.atBottomCenterOf(spot).add(Vec3.atLowerCornerOf(aisle.toward().getUnitVec3i()).scale(6)), 0.2);
					return r.s.state() == ShelfCrawler.GROUND && r.dropAt > 0;
				}, ok -> {
					c.check(r.rattleAt > 0, "shelf crawler: a player walking toward the spot sets the shelves rattling (" + r.s.rattles + ")");
					c.check(ok && r.dropAt - r.rattleAt >= ShelfCrawler.RATTLE - 1, "shelf crawler: it drops " + (r.dropAt - r.rattleAt) + " ticks after the rattle starts (" + ShelfCrawler.RATTLE + " expected)");
					c.check(r.s.hits == 1 && p.isAlive() && p.getHealth() < r.hp && p.getHealth() >= r.hp - ShelfCrawler.DROP_DAMAGE - 0.01,
							"shelf crawler: walking on under it gets you hit, not killed (" + r.s.hits + " hit, health " + r.hp + " -> " + p.getHealth()
									+ ", landed " + String.format("%.2f", r.s.landedMiss) + " from the player at " + r.s.landedAt + ", spot " + r.s.dropSpot() + ")");
					walk(p, level, start, 0);
					p.teleportTo(level, start.x, start.y, start.z, Set.of(), 0, 0, false);
				})
				// ---- 3. down in the aisle it climbs back onto the racks ----
				.waitFor(300, () -> r.s.state() == ShelfCrawler.PERCHED && ShelfCrawler.top(level, r.s.blockPosition()),
						ok -> c.check(ok, "shelf crawler: after the drop it climbs back onto a rack top (" + r.s.blockPosition().toShortString() + " state " + r.s.state() + " top " + ShelfCrawler.top(level, r.s.blockPosition()) + ")"))
				// ---- 4. stopping at the rattle and backing off: it stays up ----
				.then(reset)
				.waitFor(200, () -> r.s.dropSpot() != null && r.s.blockPosition().equals(perchOf(r.s)), ok -> {})
				.waitFor(300, () -> {
					track.run();
					BlockPos spot = r.s.dropSpot();
					if (r.rattleAt < 0) walk(p, level, spot == null ? Vec3.atBottomCenterOf(aisle.drop()) : Vec3.atBottomCenterOf(spot), 0.2);
					else if (r.t - r.rattleAt > 10) walk(p, level, start, 0.15);   // half a second to react, then back off
					else walk(p, level, start, 0);
					return r.rattleAt > 0 && r.t - r.rattleAt > ShelfCrawler.RATTLE + 20;
				}, ok -> c.check(ok && r.s.drops == 0 && r.s.aborts >= 1 && r.s.state() != ShelfCrawler.GROUND,
						"shelf crawler: stopping at the rattle and backing off, it stays up (" + r.s.drops + " drops, " + r.s.aborts + " held back)"))
				// ---- 5. sprinting through: it stays up (or lands behind) and doesn't hit ----
				.then(reset)
				.waitFor(200, () -> r.s.dropSpot() != null && r.s.blockPosition().equals(perchOf(r.s)), ok -> {})
				.then(() -> r.hp = p.getHealth())
				.waitFor(200, () -> {
					track.run();
					BlockPos spot = r.s.dropSpot();
					Vec3 past = spot == null ? Vec3.atBottomCenterOf(aisle.drop()) : Vec3.atBottomCenterOf(spot);
					walk(p, level, past.add(Vec3.atLowerCornerOf(aisle.toward().getUnitVec3i()).scale(30)), 0.28);
					return r.rattleAt > 0 && r.t - r.rattleAt > ShelfCrawler.RATTLE + 25;
				}, ok -> c.check(ok && r.s.hits == 0 && p.getHealth() > r.hp - 1,   // step 2's wound still bleeds a little
						"shelf crawler: sprinting through the rattle, it doesn't catch you (" + r.s.rattles + " rattles, " + r.s.drops + " drops, " + r.s.hits + " hits, health " + r.hp + " -> " + p.getHealth() + ")"))
				// ---- 6. light on it while it rattles: it recoils and creeps off ----
				.then(reset)
				.waitFor(200, () -> r.s.dropSpot() != null && r.s.blockPosition().equals(perchOf(r.s)), ok -> {})
				.waitFor(300, () -> {
					track.run();
					BlockPos spot = r.s.dropSpot();
					if (r.rattleAt < 0) walk(p, level, spot == null ? Vec3.atBottomCenterOf(aisle.drop()) : Vec3.atBottomCenterOf(spot), 0.2);
					else walk(p, level, start, 0);
					if (r.rattleAt > 0 && light[0] == null) {
						light[0] = r.s.blockPosition().above();
						level.setBlock(light[0], Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
					}
					return light[0] != null && r.s.recoils > 0 && r.s.position().distanceTo(Vec3.atCenterOf(light[0])) > 5;
				}, ok -> {
					c.check(ok && r.s.drops == 0, "shelf crawler: a light on it during the rattle makes it recoil and creep off without dropping ("
							+ r.s.recoils + " recoils, " + r.s.drops + " drops, " + String.format("%.1f", light[0] == null ? -1 : r.s.position().distanceTo(Vec3.atCenterOf(light[0])))
							+ " from the light, leaving " + r.s.leaving() + ", path " + r.s.pathLeft() + ", exposure " + r.s.exposure() + ")");
					if (light[0] != null) level.setBlock(light[0], Blocks.AIR.defaultBlockState(), 3);
					light[0] = null;
				})
				// ---- 7. the district's lamps on: walking the aisle, no rattle, no drop ----
				.then(() -> {
					reset.run();
					Level1Power.get(level).set(level, d[0], d[1], true, aisle.top());
				})
				.idle(60)
				.waitFor(240, () -> {
					track.run();
					if (r.s.isAlive()) walk(p, level, Vec3.atBottomCenterOf(aisle.drop()).add(Vec3.atLowerCornerOf(aisle.toward().getUnitVec3i()).scale(6)), 0.2);
					return false;
				}, ok -> c.check(!r.s.isAlive() || r.s.rattles == 0 && r.s.drops == 0,
						"shelf crawler: with the district's lamps on it never drops (" + r.s.rattles + " rattles, " + r.s.drops + " drops, alive " + r.s.isAlive() + ")"))
				.run(() -> {
					Level1Power.get(level).set(level, d[0], d[1], false, aisle.top());
					if (light[0] != null) level.setBlock(light[0], Blocks.AIR.defaultBlockState(), 3);
					level.getEntities(BackroomsEntities.SHELF_CRAWLER, e -> true).forEach(Entity::discard);
					Headless.leave(p);
				});
	}

	/** The rack-top cell above and beside its drop spot (where it lies in wait), or null. */
	private static @Nullable BlockPos perchOf(ShelfCrawler s) {
		return s.perchCell();
	}
}
