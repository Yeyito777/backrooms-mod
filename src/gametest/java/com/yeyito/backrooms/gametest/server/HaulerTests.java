package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Hauler;
import com.yeyito.backrooms.entity.Level1Spawner;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Hauler's behaviour read off the server: natural spawning (at a box with fuses 24-96 blocks off, out of sight,
 * never the landing's or a lift's, never for a creative player); at a lit box it throws the handle (the district goes
 * dark) and pulls every fuse into its sack; seen up close it runs, a little slower than a sprint; kept on its heels it
 * drops a fuse; a hit knocks one out; cornered it hisses and shoves (blunt, torso, not deadly); killed it spills the
 * rest and its own fuse. In Level 1 districts well off the arrival, with the creature_behaviour environment.
 */
public class HaulerTests {
	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 2400)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout lay = Level1.layout(l);
		// The chase measures speed over dry floor. A wet district can put it in a channel.
		int[] d = null;
		for (int dx = 6; dx < 30 && d == null; dx++) for (int dz = 3; dz < 16 && d == null; dz++) {
			if (lay.kind(dx, dz) == Level1Layout.Kind.OPEN && lay.shape(dx, dz) == Level1Layout.Shape.FLAT
					&& !lay.landing(dx, dz) && !lay.lift(dx, dz)
					&& !lay.landing(dx + 1, dz) && !lay.lift(dx + 1, dz)) d = new int[] {dx, dz};
		}
		c.check(d != null, "hauler: an open district to test in");
		if (d == null) {
			c.done();
			return;
		}
		final int dx = d[0], dz = d[1];
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		Headless.loadChunks(l, x0 + 40, z0 + 24, 90);
		BlockPos box = Hauler.boxOf(l, dx, dz);
		BlockState bs = box == null ? null : l.getBlockState(box);
		c.check(bs != null && bs.getBlock() instanceof BreakerBoxBlock, "hauler: found the district's breaker box (" + box + ")");
		if (bs == null || !(bs.getBlock() instanceof BreakerBoxBlock)) {
			c.done();
			return;
		}
		int need = bs.getValue(BreakerBoxBlock.NEED);
		// light it: every fuse seated, handle thrown
		l.setBlock(box, bs.setValue(BreakerBoxBlock.FUSES, need), 3);
		BreakerBoxBlock.turn(l, box, l.getBlockState(box), true);
		c.check(Level1Power.get(l).powered(l, box.getX(), box.getZ()), "hauler: the test district is lit");
		c.check(Hauler.boxOf(l, lay.sector(dx, dz)[0], lay.sector(dx, dz)[1]) == null && Hauler.boxOf(l, lay.sector(dx, dz)[2], lay.sector(dx, dz)[3]) == null,
				"hauler: it never goes after a landing's or a lift's box");

		// ---- natural spawning: a player 40 blocks off, facing away ----
		ServerPlayer[] p = {Headless.player(helper, l, box.getX() + 40.5, Level1Spawner.floorY(l, box.getX() + 40, box.getZ()), box.getZ() + 0.5)};
		face(p[0], -90);
		RandomSource rnd = RandomSource.create(7);
		int placed = 0, good = 0;
		String bad = "";
		for (int i = 0; i < 20; i++) {
			Hauler h = Hauler.spawnFor(l, p[0], rnd);
			if (h == null) continue;
			placed++;
			BlockPos b = h.box();
			double dist = b == null ? -1 : Math.sqrt(b.distSqr(p[0].blockPosition()));
			boolean ok = b != null && dist >= 24 && dist <= 96 && !com.yeyito.backrooms.entity.Burnout.seen(p[0], b)
					&& h.position().distanceTo(Vec3.atCenterOf(b)) < 3.5;
			if (ok) good++;
			else bad = "box " + b + " at " + String.format("%.0f", dist) + " blocks";
			h.discard();
		}
		c.check(placed > 0 && good == placed, "hauler: natural spawning puts it at a box with fuses 24-96 blocks off, out of sight (" + good + "/" + placed + (bad.isEmpty() ? "" : "; " + bad) + ")");
		p[0].setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		c.check(Hauler.spawnFor(l, p[0], rnd) == null, "hauler: never for a creative player");
		p[0].setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		boolean ruleOk = Level1Spawner.rules().stream().anyMatch(r -> r == Hauler.RULE && r.period() == Hauler.PERIOD && r.cap() == 1);
		c.check(ruleOk, "hauler: has a Level 1 spawn rule, one at a time, a try a minute");

		// ---- the theft: from 10 blocks off it walks to the box, throws the handle, pulls every fuse ----
		Hauler[] h = {null};
		int[] t = {0, -1, -1};   // ticks, handle thrown at, emptied at
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> l.isPositionEntityTicking(box) && l.isPositionEntityTicking(box.east(12)), ready -> {
			c.check(ready, "hauler: the district is loaded and ticking");
			BlockPos at = stand(l, box.getX() - 10, box.getZ());
			h[0] = summon(l, at);
			h[0].goFor(box);
		}).waitFor(900, () -> {
			t[0]++;
			BlockState s = l.getBlockState(box);
			if (t[1] < 0 && !s.getValue(BreakerBoxBlock.POWERED)) t[1] = t[0];
			if (t[2] < 0 && s.getValue(BreakerBoxBlock.FUSES) == 0) t[2] = t[0];
			return t[2] >= 0;
		}, emptied -> {
			c.check(t[1] >= 0 && !Level1Power.get(l).powered(l, box.getX(), box.getZ()), "hauler: it throws the box's handle and the district goes dark (" + t[1] + " ticks)");
			c.check(emptied && h[0].carried() == need && h[0].pulled == need, "hauler: then pulls the fuses into its sack (" + h[0].carried() + " of " + need + ", box empty after " + t[2] + " ticks)");
			c.check(t[2] > t[1] && t[2] - t[1] >= Hauler.PULL_EVERY * need - 2, "hauler: one fuse at a time, " + Hauler.PULL_EVERY / 20.0 + " s apart");
			// give it a full-ish sack for the chase
			for (int i = h[0].carried(); i < 4; i++) give(h[0]);
			// ---- seen up close it runs ----
			Headless.leave(p[0]);
			p[0] = Headless.player(helper, l, h[0].getX() + 7, h[0].getY(), h[0].getZ() + 0.5);
			// The breaker pillar can be between the Hauler and a player on the east side.
			for (int i = 0; i < 8 && (!h[0].hasLineOfSight(p[0]) || !l.noCollision(p[0])); i++) {
				double a = i * Math.PI / 4;
				BlockPos at = stand(l, h[0].getBlockX() - (int) Math.round(7 * Math.cos(a)),
						h[0].getBlockZ() - (int) Math.round(7 * Math.sin(a)));
				p[0].teleportTo(l, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), 0, 0, false);
			}
			c.check(h[0].hasLineOfSight(p[0]) && h[0].distanceTo(p[0]) > 3 && h[0].distanceTo(p[0]) < 12,
					"hauler: the chase starts in view, outside the close-range trigger");
			look(p[0], h[0]);
		}).waitFor(30, () -> h[0].mode() == Hauler.FLEEING, ran -> c.check(ran, "hauler: a player in sight within 12 blocks makes it run"));
		List<double[]> track = new ArrayList<>();
		int[] tick = {0};
		steps.waitFor(60, () -> {
			track.add(new double[] {++tick[0], h[0].getX(), h[0].getZ()});
			return false;
		}, x -> {
			double speed = 0;
			for (int i = 10; i < track.size(); i++) {
				double[] a = track.get(i), b = track.get(i - 10);
				speed = Math.max(speed, Math.hypot(a[1] - b[1], a[2] - b[2]) / ((a[0] - b[0]) / 20.0));
			}
			c.check(speed > 3.0 && speed < 5.4, "hauler: it runs about as fast as a walk, slower than a sprint, with a full sack (" + String.format("%.1f", speed) + " blocks/s)");
		});
		// ---- kept on its heels it sheds a fuse ----
		int[] before = {0};
		steps.then(() -> before[0] = h[0].carried()).waitFor(Hauler.PRESSED * 3, () -> {
			// the player keeps 2.5 blocks behind it
			Vec3 away = h[0].position().subtract(p[0].position()).multiply(1, 0, 1);
			if (away.lengthSqr() > 0.01) {
				Vec3 to = h[0].position().subtract(away.normalize().scale(2.5));
				p[0].teleportTo(l, to.x, h[0].getY(), to.z, Set.of(), p[0].getYRot(), 0, false);
				look(p[0], h[0]);
			}
			return h[0].carried() < before[0];
		}, shed -> c.check(shed && fuses(l, h[0]) > 0, "hauler: kept on its heels it drops a fuse (" + before[0] + " -> " + h[0].carried() + ", " + fuses(l, h[0]) + " on the floor)"));
		// ---- a hit knocks one out ----
		steps.then(() -> {
			before[0] = h[0].carried();
			h[0].hurtServer(l, l.damageSources().playerAttack(p[0]), 2.0F);
		}).idle(2).then(() -> c.check(h[0].carried() == before[0] - 1, "hauler: a hit knocks a fuse out of the sack (" + before[0] + " -> " + h[0].carried() + ")"));
		// ---- cornered: a player it can't shake, right on top of it: it hisses and shoves ----
		float[][] body = new float[1][];
		float[] hp = new float[1];
		int[] seen = {0};
		steps.then(() -> {
			l.getEntities(EntityTypeAll.ITEMS, new AABB(box).inflate(80), e -> true).forEach(Entity::discard);
			body[0] = body(p[0]);
			hp[0] = p[0].getHealth();
		}).waitFor(300, () -> {
			if (h[0].mode() == Hauler.SHOVING) seen[0]++;
			else {
				Vec3 away = h[0].position().subtract(p[0].position()).multiply(1, 0, 1);
				if (away.lengthSqr() > 0.01) {
					Vec3 to = h[0].position().subtract(away.normalize().scale(1.6));
					p[0].teleportTo(l, to.x, h[0].getY(), to.z, Set.of(), p[0].getYRot(), 0, false);
				}
			}
			look(p[0], h[0]);
			return h[0].shoves > 0;
		}, shoved -> {
			c.check(seen[0] >= Hauler.WINDUP - 2, "hauler: cornered, it hisses and rears back first (" + seen[0] + " ticks of wind-up)");
			float[] b1 = body(p[0]);
			String hurt = "";
			boolean elsewhere = false;
			for (BodyPart bp : BodyPart.values()) {
				if (b1[bp.ordinal()] >= body[0][bp.ordinal()]) continue;
				hurt += (hurt.isEmpty() ? "" : ", ") + bp;
				if (bp != BodyPart.TORSO) elsewhere = true;
			}
			c.check(shoved && !hurt.isEmpty() && !elsewhere, "hauler: then shoves, a blow to the torso (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
			c.check(p[0].isAlive() && p[0].getHealth() >= hp[0] - 6, "hauler: the shove is no worse than three hearts (" + hp[0] + " -> " + p[0].getHealth() + ")");
		});
		// ---- killed, it spills the sack and its own fuse ----
		steps.then(() -> {
			l.getEntities(EntityTypeAll.ITEMS, new AABB(box).inflate(80), e -> true).forEach(Entity::discard);
			for (int i = 0; i < 3; i++) give(h[0]);
			before[0] = h[0].carried();
			h[0].hurtServer(l, l.damageSources().playerAttack(p[0]), 100.0F);
		}).idle(3).then(() -> {
			int n = fuses(l, h[0]);
			c.check(!h[0].isAlive() && n == before[0] + 1, "hauler: killed, it spills its sack and its own fuse (" + n + " fuses for " + before[0] + " carried)");
		}).run(() -> {
			Headless.leave(p[0]);
			l.getEntities(BackroomsEntities.HAULER, e -> true).forEach(Entity::discard);
		});
	}

	/**
	 * How often a try can find a box (Codex.CREATURE_RARITY's arithmetic): over random spots in Level 1, the share with
	 * a box that starts lit (so has fuses) 24-96 blocks off, not a landing's or a lift's. Boxes the player lit
	 * themselves only add to it; sight is not counted (a box out of view is the usual case: pillars and racks).
	 */
	@GameTest
	public void odds(GameTestHelper helper) {
		Checks c = new Checks(helper);
		var props = Level1.props(Headless.seed(helper));
		Level1Layout lay = props.layout();
		RandomSource rnd = RandomSource.create(11);
		int n = 4000, with = 0;
		for (int i = 0; i < n; i++) {
			int x = rnd.nextInt(4000) - 2000, z = rnd.nextInt(4000) - 2000;
			int pdx = Level1Layout.district(x), pdz = Level1Layout.district(z);
			boolean any = false;
			for (int dx = pdx - 2; dx <= pdx + 2 && !any; dx++) {
				for (int dz = pdz - 2; dz <= pdz + 2 && !any; dz++) {
					if (lay.landing(dx, dz) || lay.lift(dx, dz) || !lay.litAtStart(dx, dz)) continue;
					int[] b = props.breaker(dx, dz);
					double d = Math.hypot(b[0] - x, b[2] - z);
					if (d >= 24 && d <= 96) any = true;
				}
			}
			if (any) with++;
		}
		double f = with / (double) n;
		System.out.println("[headless] hauler odds: a box to take within reach at " + String.format("%.2f", f) + " of spots; "
				+ String.format("%.1f", 60.0 / Hauler.CHANCE * f) + " Haulers an hour");
		c.check(f > 0.5 && 60.0 / Hauler.CHANCE * f < 4, "hauler: rare: a box to take at " + String.format("%.0f%%", f * 100)
				+ " of spots, so about " + String.format("%.1f", 60.0 / Hauler.CHANCE * f) + " an hour at 1 in " + Hauler.CHANCE + " a minute");
		c.done();
	}

	/** Entity-type filters. */
	private static final class EntityTypeAll {
		static final net.minecraft.world.level.entity.EntityTypeTest<Entity, ItemEntity> ITEMS =
				net.minecraft.world.level.entity.EntityTypeTest.forClass(ItemEntity.class);
	}

	private static int fuses(ServerLevel l, Entity near) {
		int n = 0;
		for (ItemEntity e : l.getEntities(EntityTypeAll.ITEMS, near.getBoundingBox().inflate(16), e -> e.getItem().is(BackroomsItems.FUSE))) n += e.getItem().getCount();
		return n;
	}

	private static void give(Hauler h) {
		h.stow(new net.minecraft.world.item.ItemStack(BackroomsItems.FUSE));
	}

	private static Hauler summon(ServerLevel l, BlockPos at) {
		Hauler h = BackroomsEntities.HAULER.create(l, EntitySpawnReason.COMMAND);
		h.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		h.setPersistenceRequired();
		l.addFreshEntity(h);
		return h;
	}

	/** The standable floor cell nearest (x, z). */
	private static BlockPos stand(ServerLevel l, int x, int z) {
		for (int r = 0; r < 8; r++) {
			for (int ox = -r; ox <= r; ox++) {
				for (int oz = -r; oz <= r; oz++) {
					if (Math.max(Math.abs(ox), Math.abs(oz)) != r) continue;
					BlockPos c = new BlockPos(x + ox, Level1Spawner.floorY(l, x + ox, z + oz), z + oz);
					if (com.yeyito.backrooms.entity.Burnout.standable(l, c) && com.yeyito.backrooms.entity.Burnout.standable(l, c.east())) return c;
				}
			}
		}
		return new BlockPos(x, Level1Spawner.floorY(l, x, z), z);
	}

	private static void look(ServerPlayer p, Entity e) {
		p.lookAt(EntityAnchorArgument.Anchor.EYES, e.position().add(0, 0.8, 0));
		p.setYHeadRot(p.getYRot());
	}

	private static void face(ServerPlayer p, float yaw) {
		p.setYRot(yaw);
		p.setXRot(0);
		p.setYHeadRot(yaw);
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}
}
