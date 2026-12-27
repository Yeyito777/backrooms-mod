package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Bellows;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.AirBladderItem;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

/**
 * The Bellows read off the server, at a dead end of Level 2: natural spawning (only in a dead end whose straight run is
 * long enough, 24-80 blocks off, out of sight, never with the player already in its line, never for a creative
 * player); it lets a player out of its line be (out of reach, round a corner, creative); a player in line gets the
 * draw ({@link Bellows#DRAW}), the held breath and the blast: burns on the head, chest or arms, not deadly from full
 * even at its mouth, less far off; then it hangs slack; enough blasts kill through the health model; struck at rest,
 * it wakes and draws; a pipe patch in its mouth chokes it dead, and it drops the air bladder. The bladder: lungs
 * full again, a use and some sanity gone.
 */
public class BellowsTests {
	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 4000)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout lay = Level2Pressure.layout(l);
		// a dead end with a long run, near a sector's boiler room
		Bellows.Seat seat = null;
		for (int k = 0; k < 12 && seat == null; k++) {
			int[] mid = lay.sector(k - 6, 2).boilerCentre();
			for (Bellows.Seat s : Bellows.seats(l, lay, mid[0], mid[1], 8)) if (seat == null && s.reach() >= 26) seat = s;
		}
		c.check(seat != null, "bellows: a dead end with a long straight run");
		if (seat == null) {
			c.done();
			return;
		}
		final Bellows.Seat s = seat;
		final int fx = STEP[s.facing()][0], fz = STEP[s.facing()][1];
		Headless.loadChunks(l, s.x() + fx * 20, s.z() + fz * 20, 80);
		ServerPlayer[] p = {Headless.player(helper, l, s.x() + 0.5, lay.floorY(s.x(), s.z()) + 1, s.z() + 0.5)};

		// ---- natural spawning: a dead end 24-80 off, out of sight, not with the player in its line ----
		move(p[0], l, along(lay, s, Math.min(s.reach() - 2, 16)));
		RandomSource rnd = RandomSource.create(11);
		int placed = 0, good = 0;
		String bad = "";
		for (int i = 0; i < 20; i++) {
			Bellows b = Bellows.spawnFor(l, p[0], rnd);
			if (b == null) continue;
			placed++;
			double d = Math.hypot(b.getX() - p[0].getX(), b.getZ() - p[0].getZ());
			boolean ok = d >= 24 && d <= 80 && !Burnout.seen(p[0], b.blockPosition()) && b.inLine(l).isEmpty() && b.reach() >= Bellows.MIN_RUN;
			if (ok) good++;
			else bad = String.format("%.0f blocks, in line %s, reach %d", d, !b.inLine(l).isEmpty(), b.reach());
			b.discard();
		}
		c.check(placed > 0 && good == placed, "bellows: natural spawning seats it at a dead end 24-80 blocks off, out of sight, the player not in its line ("
				+ good + "/" + placed + (bad.isEmpty() ? "" : "; " + bad) + ")");
		p[0].setGameMode(GameType.CREATIVE);
		c.check(Bellows.spawnFor(l, p[0], rnd) == null, "bellows: never for a creative player");
		p[0].setGameMode(GameType.SURVIVAL);

		Bellows[] b = {null};
		float[][] body = new float[1][];
		float[] hp = {0};
		int[] t = {0, 0};
		Steps steps = new Steps(helper, c);
		// ---- out of its line it lets you be: beyond its reach, creative, round a corner ----
		BlockPos side = sideSpot(lay, s);
		steps.waitFor(300, () -> l.isPositionEntityTicking(new BlockPos(s.x(), 2, s.z())), ready -> {
			c.check(ready, "bellows: its dead end is loaded and ticking");
			b[0] = Bellows.place(l, s);
			BlockPos beyond = along(lay, s, s.reach() + 3);
			move(p[0], l, lay.open(beyond.getX(), beyond.getZ()) ? beyond : along(lay, s, s.reach() / 2));
			if (!lay.open(beyond.getX(), beyond.getZ())) p[0].setGameMode(GameType.CREATIVE);
		}).idle(60).then(() -> {
			c.check(b[0].draws == 0, "bellows: out of its reach, it doesn't draw");
			p[0].setGameMode(GameType.CREATIVE);
			move(p[0], l, along(lay, s, 8));
		}).idle(40).then(() -> {
			c.check(b[0].draws == 0, "bellows: it lets a creative player be");
			p[0].setGameMode(GameType.SURVIVAL);
			if (side != null) move(p[0], l, side);
		// Without a side tunnel we are already in its line. Start timing the draw immediately.
		}).idle(side == null ? 0 : 40).then(() -> {
			if (side != null) c.check(b[0].draws == 0, "bellows: round the corner of a side tunnel, it doesn't draw");
			else System.out.println("[headless] bellows: no side tunnel on this run, corner check skipped");
		});

		// ---- in line: the draw, the held breath, the blast (not deadly from full, even at its mouth) ----
		steps.then(() -> {
			p[0].setHealth(p[0].getMaxHealth());
			move(p[0], l, along(lay, s, 2));
			body[0] = body(p[0]);
			hp[0] = p[0].getHealth();
		}).waitFor(Bellows.NOTICE + 20, () -> b[0].mode() == Bellows.DRAWING, drew -> c.check(drew, "bellows: a player in its line, it draws"))
				.waitFor(Bellows.DRAW + Bellows.HOLD + 30, () -> {
					t[0]++;
					if (b[0].mode() == Bellows.DRAWING) t[1]++;
					return b[0].hits > 0;
				}, hit -> {
					c.check(t[1] >= Bellows.DRAW - 2, "bellows: the draw takes its time (" + t[1] + " ticks)");
					float[] b1 = body(p[0]);
					String hurt = "";
					boolean wrong = false;
					for (BodyPart bp : BodyPart.values()) {
						if (b1[bp.ordinal()] >= body[0][bp.ordinal()]) continue;
						hurt += (hurt.isEmpty() ? "" : ", ") + bp;
						if (bp != BodyPart.HEAD && bp != BodyPart.TORSO && bp != BodyPart.LEFT_ARM && bp != BodyPart.RIGHT_ARM) wrong = true;
					}
					c.check(hit && !hurt.isEmpty() && !wrong, "bellows: the blast burns (and near it strikes) the head, chest or an arm (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
					c.check(p[0].isAlive(), "bellows: one blast at its mouth is not deadly from full (" + hp[0] + " -> " + p[0].getHealth() + ")");
				}).waitFor(60, () -> b[0].mode() == Bellows.SPENT_MODE, spent -> c.check(spent, "bellows: after the blast it hangs slack"))
				.idle(Bellows.SPENT - 20).then(() -> c.check(b[0].blasts == 1, "bellows: slack, it doesn't draw again (" + b[0].blasts + " blasts)"));
		c.check(Bellows.scaldFor(2, 30) > Bellows.scaldFor(20, 30) && Bellows.scaldFor(30, 30) >= 1.4F,
				"bellows: the blast burns worse near it (" + Bellows.scaldFor(2, 30) + " at 2, " + Bellows.scaldFor(20, 30) + " at 20)");

		// ---- enough blasts kill (the health model lets its burns kill) ----
		int[] n = {0, 0};
		steps.waitFor(3000, () -> {
			// a blast every 21 ticks (past the hurt cooldown; in play they come about 250 ticks apart)
			if (p[0].isAlive() && n[1]++ % 21 == 0) {
				b[0].hit(l, p[0], 2);
				n[0]++;
			}
			return !p[0].isAlive();
		}, dead -> c.check(dead && n[0] >= 3, "bellows: its blasts can kill (dead after " + n[0] + " at its mouth)"));

		// ---- struck at rest, it wakes and draws ----
		steps.then(() -> {
			Headless.leave(p[0]);
			b[0].discard();
			b[0] = Bellows.place(l, s);
			p[0] = Headless.player(helper, l, s.x() + 0.5, 2, s.z() + 0.5);
			p[0].setGameMode(GameType.CREATIVE);
			move(p[0], l, along(lay, s, 2));
		}).idle(5).then(() -> {
			p[0].setGameMode(GameType.SURVIVAL);
			move(p[0], l, along(lay, s, 2));
			b[0].hurtServer(l, l.damageSources().playerAttack(p[0]), 2.0F);
			c.check(b[0].mode() == Bellows.DRAWING, "bellows: struck at rest, it wakes and draws at once (mode " + b[0].mode() + ")");
		});

		// ---- a pipe patch in its mouth: it chokes and dies, and drops the air bladder ----
		steps.then(() -> {
			l.getEntities(EntityTypeAll.ITEMS, new AABB(b[0].blockPosition()).inflate(16), e -> true).forEach(Entity::discard);
			p[0].setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.PIPE_PATCH, 2));
			p[0].interactOn(b[0], InteractionHand.MAIN_HAND, b[0].mouth().subtract(b[0].position()));
			c.check(b[0].mode() == Bellows.CHOKING && p[0].getMainHandItem().getCount() == 1, "bellows: a pipe patch stops its mouth (mode " + b[0].mode() + ", "
					+ p[0].getMainHandItem().getCount() + " patch left)");
		}).waitFor(Bellows.CHOKE + 60, () -> !b[0].isAlive(), dead -> {
			int got = 0;
			for (ItemEntity e : l.getEntities(EntityTypeAll.ITEMS, new AABB(b[0].blockPosition()).inflate(16), e -> e.getItem().is(BackroomsItems.AIR_BLADDER))) got += e.getItem().getCount();
			c.check(dead && b[0].blasts == 0, "bellows: choked on it, it dies without another blast");
			c.check(got == 1, "bellows: dead, it drops its air bladder (" + got + ")");
		}).run(() -> {
			Headless.leave(p[0]);
			l.getEntities(BackroomsEntities.BELLOWS, e -> true).forEach(Entity::discard);
			l.getEntities(EntityTypeAll.ITEMS, new AABB(b[0].blockPosition()).inflate(16), e -> true).forEach(Entity::discard);
		});
	}

	/** The air bladder: short of air, a squeeze fills the lungs; a use and some sanity gone; full lungs, nothing. */
	@GameTest
	public void bladder(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		ItemStack bladder = new ItemStack(BackroomsItems.AIR_BLADDER);
		p.setItemInHand(InteractionHand.MAIN_HAND, bladder);
		Vitals.setSanity(p, 0.8F);
		var none = bladder.use(p.level(), p, InteractionHand.MAIN_HAND);
		c.check(!none.consumesAction() && bladder.getDamageValue() == 0, "bladder: with full lungs it does nothing");
		p.setAirSupply(30);
		AirBladderItem.breathe(p, bladder, EquipmentSlot.MAINHAND);
		c.check(p.getAirSupply() == p.getMaxAirSupply(), "bladder: a squeeze fills the lungs (" + p.getAirSupply() + ")");
		c.check(Math.abs(Vitals.sanity(p) - (0.8F - AirBladderItem.SANITY)) < 1e-4, "bladder: the air costs sanity (" + Vitals.sanity(p) + ")");
		c.check(bladder.getDamageValue() == 1 && bladder.getMaxDamage() == AirBladderItem.USES, "bladder: a use gone (" + bladder.getDamageValue() + "/" + bladder.getMaxDamage() + ")");
		Headless.leave(p);
		c.done();
	}

	/**
	 * How often a try finds a seat (Codex.CREATURE_RARITY's arithmetic): over random tunnel nodes as the player's spot,
	 * the share with a dead end (long straight run) 24-80 blocks off (sight isn't counted: such ends are mostly round a
	 * corner or far down a dark run).
	 */
	@GameTest(environment = "backrooms-gametest:creature_behaviour")
	public void odds(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout lay = Level2Pressure.layout(l);
		RandomSource rnd = RandomSource.create(17);
		int n = 0, with = 0;
		for (int i = 0; i < 1500; i++) {
			int x = rnd.nextInt(4000) - 2000, z = rnd.nextInt(4000) - 2000;
			int I = Math.floorDiv(x, Level2Layout.GRID), J = Math.floorDiv(z, Level2Layout.GRID);
			if (!lay.nodeOpen(I, J)) continue;
			int px = I * Level2Layout.GRID + 4, pz = J * Level2Layout.GRID + 4;
			n++;
			List<Bellows.Seat> seats = Bellows.seats(l, lay, px, pz, 10);
			for (Bellows.Seat s : seats) {
				double d = Math.hypot(s.x() - px, s.z() - pz);
				if (d >= 24 && d <= 80) {
					with++;
					break;
				}
			}
		}
		double f = with / (double) Math.max(1, n);
		double perHour = 60.0 / Bellows.CHANCE * f;
		System.out.println("[headless] bellows odds: a seat at " + String.format("%.2f", f) + " of tries; " + String.format("%.2f", perHour) + " an hour");
		c.check(f > 0.3 && perHour > 0.6 && perHour < 1.6, "bellows: epic: a seat at " + String.format("%.0f%%", f * 100) + " of tries, about "
				+ String.format("%.2f", perHour) + " an hour");
		c.done();
	}

	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};

	private static final class EntityTypeAll {
		static final net.minecraft.world.level.entity.EntityTypeTest<Entity, ItemEntity> ITEMS =
				net.minecraft.world.level.entity.EntityTypeTest.forClass(ItemEntity.class);
	}

	/** Standing spot {@code k} blocks down its run from its centre. */
	private static BlockPos along(Level2Layout lay, Bellows.Seat s, int k) {
		int x = s.x() + STEP[s.facing()][0] * k, z = s.z() + STEP[s.facing()][1] * k;
		return new BlockPos(x, lay.floorY(x, z) + 1, z);
	}

	/** Four blocks into a side tunnel off its run (out of its line), or null if the run has none within its reach. */
	private static BlockPos sideSpot(Level2Layout lay, Bellows.Seat s) {
		int fx = STEP[s.facing()][0], fz = STEP[s.facing()][1];
		for (int k = 6; k <= s.reach() - 2; k++) {
			for (int sign = -1; sign <= 1; sign += 2) {
				int sx = -fz * sign, sz = fx * sign;
				int x = s.x() + fx * k, z = s.z() + fz * k;
				boolean open = true;
				for (int j = 2; j <= 5; j++) if (!lay.open(x + sx * j, z + sz * j)) open = false;
				if (open) return new BlockPos(x + sx * 5, lay.floorY(x, z) + 1, z + sz * 5);
			}
		}
		return null;
	}

	private static void move(ServerPlayer p, ServerLevel l, BlockPos to) {
		p.teleportTo(l, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, Set.of(), p.getYRot(), 0, false);
		p.level().getChunkSource().move(p);
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}
}
