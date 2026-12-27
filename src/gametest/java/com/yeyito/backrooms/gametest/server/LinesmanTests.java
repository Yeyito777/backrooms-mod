package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.IndustrialLampBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Hauler;
import com.yeyito.backrooms.entity.Level1Spawner;
import com.yeyito.backrooms.entity.Linesman;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

/**
 * The Linesman read off the server: natural spawning (only for a player in a lit district that is not a landing or
 * lift, from outside the far side, on the lamp line nearest them; never for a creative player); crossing, the lamp rows
 * pop one after another toward the player and the breaker trips at the far side; hunting the dark, it lowers itself
 * over a player who stands still and the discharge burns (head or torso, not deadly from full); a player who moves off
 * during the buzz isn't hit; the breaker thrown back on while it is on the lines fries it: it falls, dies, and its drop
 * and experience go to the player who threw it; with no one in its district it leaves along its line and is gone.
 */
public class LinesmanTests {
	private static final EntityTypeTest<Entity, ItemEntity> ITEMS = EntityTypeTest.forClass(ItemEntity.class);
	private static final EntityTypeTest<Entity, ExperienceOrb> ORBS = EntityTypeTest.forClass(ExperienceOrb.class);

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 4000)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout lay = Level1.layout(l);
		int[] d = null;
		for (int r = 6; r < 40 && d == null; r++) {
			int dx = -r, dz = r / 3;
			// The discharge reaches six blocks down. An open mezzanine hall can be thirteen high.
			if (lay.kind(dx, dz) == Level1Layout.Kind.OPEN && lay.shape(dx, dz) == Level1Layout.Shape.FLAT
					&& !lay.landing(dx, dz) && !lay.lift(dx, dz)
					&& !lay.landing(dx + 1, dz) && !lay.lift(dx + 1, dz)) {
				Headless.loadChunks(l, dx * Level1Layout.DISTRICT + 24, dz * Level1Layout.DISTRICT + 24, 80);
				if (Hauler.boxOf(l, dx, dz) != null) d = new int[] {dx, dz};
			}
		}
		c.check(d != null, "linesman: an open district with a breaker to test in");
		if (d == null) {
			c.done();
			return;
		}
		final int dx = d[0], dz = d[1];
		final int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		BlockPos box = Hauler.boxOf(l, dx, dz);
		BlockState bs = l.getBlockState(box);
		l.setBlock(box, bs.setValue(BreakerBoxBlock.FUSES, bs.getValue(BreakerBoxBlock.NEED)), 3);
		BreakerBoxBlock.turn(l, box, l.getBlockState(box), true);
		c.check(Level1Power.get(l).powered(lay, dx, dz), "linesman: the test district is lit");

		// ---- natural spawning ----
		BlockPos stand = stand(l, x0 + 36, z0 + 20);
		ServerPlayer[] p = {Headless.player(helper, l, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5)};
		RandomSource rnd = RandomSource.create(5);
		int placed = 0, good = 0;
		String bad = "";
		for (int i = 0; i < 12; i++) {
			Linesman ln = Linesman.spawnFor(l, p[0], rnd);
			if (ln == null) continue;
			placed++;
			int bx = ln.getBlockX(), bz = ln.getBlockZ();
			boolean outside = Level1Layout.district(bx) != dx || Level1Layout.district(bz) != dz;
			boolean high = Math.abs(ln.getY() + Linesman.HEIGHT - lay.ceilingY(bx, bz)) < 0.01;
			boolean nearLine = Math.abs(ln.getX() - p[0].getX()) <= 4 || Math.abs(ln.getZ() - p[0].getZ()) <= 4;
			if (outside && high && nearLine && ln.mode() == Linesman.APPROACH) good++;
			else bad = "at " + ln.blockPosition() + (outside ? "" : " inside") + (high ? "" : " not at the ceiling") + (nearLine ? "" : " off the player's line");
			ln.discard();
		}
		c.check(placed == 12 && good == placed, "linesman: natural spawning starts it outside the district, at the ceiling, on the lamp line nearest the player (" + good + "/" + placed + (bad.isEmpty() ? "" : "; " + bad) + ")");
		p[0].setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		c.check(Linesman.spawnFor(l, p[0], rnd) == null, "linesman: never for a creative player");
		p[0].setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		c.check(Level1Spawner.rules().stream().anyMatch(r -> r == Linesman.RULE && r.cap() == 1 && r.period() == Linesman.PERIOD),
				"linesman: has a Level 1 spawn rule, one at a time, a try a minute");
		// The same single-player UUID can go straight from one world to another. Use a winning roll each time.
		c.check(Linesman.RULE.trySpawn(l, p[0], RandomSource.create(0)), "linesman: a winning roll brings it in");
		l.getEntities(BackroomsEntities.LINESMAN, e -> true).forEach(Entity::discard);
		c.check(!Linesman.RULE.trySpawn(l, p[0], RandomSource.create(0)), "linesman: another sighting must wait in this world");
		ServerLevelEvents.UNLOAD.invoker().onLevelUnload(l.getServer(), l);
		c.check(Linesman.RULE.trySpawn(l, p[0], RandomSource.create(0)), "linesman: a closed world's wait doesn't follow the player");
		l.getEntities(BackroomsEntities.LINESMAN, e -> true).forEach(Entity::discard);
		int[] sec = lay.sector(dx, dz);
		Headless.leave(p[0]);
		BlockPos ls = stand(l, sec[0] * Level1Layout.DISTRICT + 30, sec[1] * Level1Layout.DISTRICT + 30);
		Headless.loadChunks(l, ls.getX(), ls.getZ(), 32);
		p[0] = Headless.player(helper, l, ls.getX() + 0.5, ls.getY(), ls.getZ() + 0.5);
		c.check(Linesman.spawnFor(l, p[0], rnd) == null, "linesman: never in a landing's district");
		Headless.leave(p[0]);

		// ---- the crossing: west to east along the lamp line at local z 21, the player at local (40, 22) ----
		final int line = z0 + 21;
		p[0] = Headless.player(helper, l, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
		Linesman[] ln = {null};
		List<int[]> pops = new ArrayList<>();   // x, z, tick
		int[] t = {0, -1};
		List<BlockPos> lamps = new ArrayList<>();
		for (int x = x0 + 3; x < x0 + Level1Layout.DISTRICT; x += 6)
			for (int z = z0 + 3; z < z0 + Level1Layout.DISTRICT; z += 6)
				if (lay.lamp(x, z)) lamps.add(new BlockPos(x, lay.lampY(x, z), z));
		List<BlockPos> lit = new ArrayList<>();
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> l.isPositionEntityTicking(new BlockPos(x0 - 12, 0, line)) && l.isPositionEntityTicking(new BlockPos(x0 + 60, 0, line)),
				ready -> c.check(ready, "linesman: the district is loaded and ticking"))
		// the lamps come on in a sweep out from the box
		.waitFor(200, () -> lamps.stream().allMatch(b -> !l.getBlockState(b).is(Level1Blocks.INDUSTRIAL_LAMP) || l.getBlockState(b).getValue(IndustrialLampBlock.LIT)), x -> {
			for (BlockPos b : lamps) if (l.getBlockState(b).is(Level1Blocks.INDUSTRIAL_LAMP) && l.getBlockState(b).getValue(IndustrialLampBlock.LIT)) lit.add(b);
			c.check(lit.size() > 20, "linesman: the district's lamps are lit (" + lit.size() + " of " + lamps.size() + ")");
			ln[0] = summon(l, x0 - 12.5, line + 0.5);
			ln[0].pass(dx, dz, 0, 1, line);
		}).waitFor(1000, () -> {
			t[0]++;
			for (BlockPos b : lit) {
				BlockState s = l.getBlockState(b);
				if (s.is(Level1Blocks.INDUSTRIAL_LAMP) && !s.getValue(IndustrialLampBlock.LIT) && pops.stream().noneMatch(q -> q[0] == b.getX() && q[1] == b.getZ()))
					pops.add(new int[] {b.getX(), b.getZ(), t[0]});
			}
			if (t[1] < 0 && !l.getBlockState(box).getValue(BreakerBoxBlock.POWERED)) t[1] = t[0];
			return ln[0].mode() == Linesman.HUNTING;
		}, crossed -> {
			c.check(crossed, "linesman: it crosses the district and starts hunting (" + t[0] + " ticks, mode " + ln[0].mode() + ")");
			c.check(pops.size() == lit.size(), "linesman: every lit lamp in the district pops (" + pops.size() + " of " + lit.size() + ")");
			// row by row: lamps further along its line pop later; in a row, the one on its line first
			boolean rows = true;
			int last = -1;
			for (int x = x0 + 3; x < x0 + Level1Layout.DISTRICT; x += 6) {
				final int fx = x;
				int first = pops.stream().filter(q -> q[0] == fx).mapToInt(q -> q[2]).min().orElse(-1);
				if (first < 0) continue;
				if (first <= last) rows = false;
				last = first;
			}
			c.check(rows, "linesman: the lamps pop one row after another, across the district toward the player");
			int span = pops.isEmpty() ? 0 : pops.get(pops.size() - 1)[2] - pops.get(0)[2];
			c.check(span >= 300, "linesman: a row every ~3 s, the dark taking ~20 s to cross (" + span / 20.0 + " s)");
			c.check(t[1] >= 0 && !Level1Power.get(l).powered(lay, dx, dz) && !l.getBlockState(box).getValue(BreakerBoxBlock.POWERED),
					"linesman: at the far side the district's breaker trips (" + t[1] + " ticks)");
		});

		// ---- hunting: over a player who stands still, it lowers itself and discharges ----
		float[][] body = new float[1][];
		float[] hp = {0};
		int[] buzz = {0};
		steps.then(() -> {
			body[0] = body(p[0]);
			hp[0] = p[0].getHealth();
		}).waitFor(900, () -> {
			if (ln[0].mode() == Linesman.LOWERING) buzz[0]++;
			return ln[0].zaps > 0;
		}, zapped -> {
			c.check(zapped && buzz[0] >= Linesman.LOWER - 2, "linesman: over a still player it buzzes and lowers itself first (" + buzz[0] + " ticks)");
			float[] b1 = body(p[0]);
			String hurt = "";
			boolean elsewhere = false;
			for (BodyPart bp : BodyPart.values()) {
				if (b1[bp.ordinal()] >= body[0][bp.ordinal()]) continue;
				hurt += (hurt.isEmpty() ? "" : ", ") + bp;
				if (bp != BodyPart.TORSO && bp != BodyPart.HEAD) elsewhere = true;
			}
			c.check(ln[0].hits == 1 && !hurt.isEmpty() && !elsewhere, "linesman: then the discharge burns the head or torso (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
			c.check(p[0].isAlive() && p[0].getHealth() >= hp[0] - 9, "linesman: and is survivable from full (" + hp[0] + " -> " + p[0].getHealth() + ")");
		});
		// ---- a player who moves off during the buzz is not hit ----
		int[] z0s = {0};
		steps.then(() -> {
			Health.body(p[0]);
			p[0].setHealth(p[0].getMaxHealth());
			z0s[0] = ln[0].zaps;
		}).waitFor(400, () -> {
			if (ln[0].mode() == Linesman.LOWERING && Math.hypot(p[0].getX() - ln[0].getX(), p[0].getZ() - ln[0].getZ()) < 3) {
				BlockPos to = stand(l, p[0].getBlockX() + 4, p[0].getBlockZ());
				p[0].teleportTo(l, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, Set.of(), p[0].getYRot(), 0, false);
			}
			return ln[0].zaps > z0s[0];
		}, zapped -> c.check(zapped && ln[0].hits == 1, "linesman: a player who moves off during the buzz isn't hit (" + (ln[0].zaps - z0s[0]) + " discharge, " + (ln[0].hits - 1) + " hit)"));

		// ---- the breaker thrown back on while it is on the lines: it fries, falls, dies; the kill is the thrower's ----
		steps.then(() -> {
			Headless.leave(p[0]);
			BlockPos at = stand(l, box.getX() + 1, box.getZ());
			p[0] = Headless.player(helper, l, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			l.getEntities(ITEMS, new AABB(box).inflate(90), e -> true).forEach(Entity::discard);
			l.getEntities(ORBS, new AABB(box).inflate(90), e -> true).forEach(Entity::discard);
			// keep it hunting inside the district (it has nobody to follow there now otherwise)
			if (Level1Layout.district(ln[0].getBlockX()) != dx || Level1Layout.district(ln[0].getBlockZ()) != dz)
				ln[0].teleportTo(x0 + 24.5, ln[0].getY(), z0 + 24.5);
			BreakerBoxBlock.turn(l, box, l.getBlockState(box), true);
		}).waitFor(10, () -> ln[0].mode() == Linesman.FRYING, fry -> c.check(fry, "linesman: the current coming back fries it on the lines"))
				.waitFor(200, () -> !ln[0].isAlive(), dead -> {
					c.check(dead, "linesman: it convulses, lets go, falls and dies");
					AABB around = ln[0].getBoundingBox().inflate(6, 8, 6);
					int fuses = 0, master = 0;
					for (ItemEntity e : l.getEntities(ITEMS, around, e -> e.getItem().is(BackroomsItems.FUSE))) fuses += e.getItem().getCount();
					for (ItemEntity e : l.getEntities(ITEMS, around, e -> e.getItem().is(com.yeyito.backrooms.item.Level1Items.MASTER_FUSE))) master += e.getItem().getCount();
					c.check(master == 1 && fuses >= 1, "linesman: it drops its reward where it fell (" + master + " master fuse, " + fuses + " fuses)");
					c.check(!l.getEntities(ORBS, around, e -> true).isEmpty(), "linesman: the kill counts as the thrower's (experience dropped)");
					c.check(Level1Power.get(l).powered(lay, dx, dz), "linesman: the district has its power back");
				});

		// ---- with no one in its district it leaves along its line and is gone ----
		Linesman[] gone = {null};
		steps.then(() -> {
			BreakerBoxBlock.turn(l, box, l.getBlockState(box), false);
			// the player in the district to the west, behind it
			Headless.leave(p[0]);
			BlockPos w = stand(l, x0 - 20, z0 + 24);
			p[0] = Headless.player(helper, l, w.getX() + 0.5, w.getY(), w.getZ() + 0.5);
			gone[0] = summon(l, x0 - 4.5, z0 + 33.5);
			gone[0].pass(dx, dz, 0, 1, z0 + 33);
		}).waitFor(1200, () -> gone[0].isRemoved(), left -> c.check(left, "linesman: with nobody in the dark district it hunts a while, then leaves along its line and is gone (mode " + gone[0].mode() + ")"))
				.run(() -> {
					Headless.leave(p[0]);
					l.getEntities(BackroomsEntities.LINESMAN, e -> true).forEach(Entity::discard);
				});
	}

	/**
	 * The rarity arithmetic (Codex.CREATURE_RARITY): it comes only to a player in a lit district away from the landings
	 * and lifts, a try a minute at 1 in CHANCE, and not again for REST minutes. The time players spend there is at least
	 * the share of Level 1 lit when the world is made (measured here) and more as they light districts themselves, so a
	 * sighting comes every REST + CHANCE / share minutes.
	 */
	@GameTest
	public void odds(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level1Layout lay = Level1.props(Headless.seed(helper)).layout();
		RandomSource rnd = RandomSource.create(13);
		int n = 4000, with = 0;
		for (int i = 0; i < n; i++) {
			int dx = rnd.nextInt(160) - 80, dz = rnd.nextInt(160) - 80;
			if (!lay.landing(dx, dz) && !lay.lift(dx, dz) && lay.litAtStart(dx, dz)) with++;
		}
		double f = with / (double) n;
		double low = perHour(f), high = perHour(0.3);
		System.out.println("[headless] linesman odds: lit non-landing districts " + String.format("%.2f", f) + "; "
				+ String.format("%.2f", low) + " an hour at that share, " + String.format("%.2f", high) + " at 0.3");
		c.check(low > 0.4 && high < 1.5, "linesman: epic: lit districts away from the landings are " + String.format("%.0f%%", f * 100)
				+ " of Level 1 at the start, so one every " + String.format("%.0f", 60 / low) + " minutes there, every "
				+ String.format("%.0f", 60 / high) + " for a player who keeps to districts they lit (30% of the time)");
		c.done();
	}

	private static double perHour(double share) {
		return 60.0 / (Linesman.REST + Linesman.CHANCE / share);
	}

	private static Linesman summon(ServerLevel l, double x, double z) {
		Linesman ln = BackroomsEntities.LINESMAN.create(l, EntitySpawnReason.COMMAND);
		Level1Layout lay = Level1.layout(l);
		ln.setPos(x, lay.ceilingY((int) Math.floor(x), (int) Math.floor(z)) - Linesman.HEIGHT, z);
		ln.setPersistenceRequired();
		l.addFreshEntity(ln);
		return ln;
	}

	private static BlockPos stand(ServerLevel l, int x, int z) {
		for (int r = 0; r < 8; r++) {
			for (int ox = -r; ox <= r; ox++) {
				for (int oz = -r; oz <= r; oz++) {
					if (Math.max(Math.abs(ox), Math.abs(oz)) != r) continue;
					BlockPos c = new BlockPos(x + ox, Level1Spawner.floorY(l, x + ox, z + oz), z + oz);
					if (com.yeyito.backrooms.entity.Burnout.standable(l, c)) return c;
				}
			}
		}
		return new BlockPos(x, Level1Spawner.floorY(l, x, z), z);
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}
}
