package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.Boilerman;
import com.yeyito.backrooms.entity.Plumber;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.BoilermansHeartItem;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Boiler;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Boilerman (BoilermanQa keeps the pictures): once per world, its boiler picked 450-900 blocks from where the
 * first player came down; put in that boiler room in front of the firebox when someone comes near, asleep and facing
 * the door, and never again once killed. In its room: a player in its sight wakes it; it turns, inhales, breathes a
 * cone of steam that burns the head, torso and arms (one breath never kills from full; enough of them do); the drum
 * and a step out of the cone keep you out of it; spent, it takes double damage; alone, it goes back to sleep. Its
 * heart takes a player through a live line to its far end, leaving the line dead and ringing it; a dead line only
 * knocks.
 */
public class BoilermanTests {
	/** Test sectors, away from the other tests' and from the origin's landing. */
	static final int SITE_X = -4, SITE_Z = 5, ROOM_X = -5, ROOM_Z = 5, LINE_X = -6, LINE_Z = 5;

	static Level2Layout layout(ServerLevel level) {
		return Level2Pressure.layout(level);
	}

	/** World position at canonical (cx, cz) of sector S's boiler room, standing on its floor. */
	static Vec3 room(Level2Layout.Sector s, double cx, double cz) {
		int[] w = Level2Boiler.toWorld(s, (int) Math.floor(cx), (int) Math.floor(cz));
		return new Vec3(w[0] + 0.5, Level2Layout.FLOOR_Y + 1, w[1] + 0.5);
	}

	static void deadLines(ServerLevel level, Level2Layout.Sector s) {
		Level2Pressure p = Level2Pressure.get(level);
		for (int i = 0; i < 3; i++) p.set(s, i, false, 0);
	}

	@GameTest(maxTicks = 400)
	public void site(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = layout(level);
		// the pick: 450-900 blocks out (its boiler room's middle at least 450), the same every time for a seed
		Boilerman.Data scratch = new Boilerman.Data();
		double worst = 1e9, far = 0;
		for (int k = 0; k < 6; k++) {
			double ax = 300 * k - 700, az = 211 * k - 400;
			scratch.pick(level, l, ax, az);
			int[] bc = scratch.sector(l).boilerCentre();
			double d = Math.hypot(bc[0] - ax, bc[1] - az);
			worst = Math.min(worst, d);
			far = Math.max(far, d);
		}
		c.check(worst >= Boilerman.SITE_MIN && far <= Boilerman.SITE_MAX + 128,
				"boilerman: its boiler is picked 450-900 blocks from the first arrival (" + (int) worst + "-" + (int) far + ")");
		Boilerman.Data data = Boilerman.Data.get(level);
		data.set(SITE_X, SITE_Z);
		Level2Layout.Sector s = l.sector(SITE_X, SITE_Z);
		deadLines(level, s);
		int[] bc = s.boilerCentre();
		Vec3 stand = Boilerman.stand(s);
		Headless.loadChunks(level, bc[0], bc[1], 40);
		// someone in the tunnels 70 blocks off: it is put in its room
		Vec3 near = room(s, 64 - 70, 64);
		ServerPlayer p = Headless.player(helper, level, near.x, Level2Layout.FLOOR_Y + 1, near.z);
		Boilerman[] b = {null};
		Steps steps = new Steps(helper, c);
		steps.waitFor(100, () -> (b[0] = find(level, stand)) != null, ok -> {
			c.check(ok, "boilerman: with someone within 96 blocks of its boiler it is put in the room");
			if (!ok) return;
			c.check(b[0].position().distanceTo(stand) < 0.6, "boilerman: in front of the firebox, the key cage at its feet ("
					+ b[0].position() + " vs " + stand + ")");
			c.check(b[0].state() == Boilerman.SLEEP, "boilerman: asleep");
			c.check(Math.abs(net.minecraft.util.Mth.wrapDegrees(b[0].getYRot() - Boilerman.doorYaw(s))) < 1, "boilerman: facing the room's door");
			c.check(!b[0].shouldBeSaved(), "boilerman: not kept with the chunk (the site puts it back)");
			c.check(level.noCollision(b[0]), "boilerman: clear of the drum and the cage");
		}).then(() -> {
			if (b[0] != null) b[0].discard();
		}).waitFor(60, () -> find(level, stand) != null, ok -> c.check(ok, "boilerman: gone (the chunk left), it is put back"))
				.then(() -> {
					Boilerman x = find(level, stand);
					if (x != null) x.kill(level);
				}).idle(60).then(() -> {
					c.check(data.stage() == 2, "boilerman: killed, its boiler is done for good (stage " + data.stage() + ")");
					c.check(find(level, stand) == null, "boilerman: and it is never put back");
				}).run(() -> Headless.leave(p));
	}

	private static Boilerman find(ServerLevel level, Vec3 at) {
		for (Boilerman b : level.getEntitiesOfClass(Boilerman.class, new AABB(at, at).inflate(8))) if (b.isAlive()) return b;
		return null;
	}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 4000)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout.Sector s = layout(level).sector(ROOM_X, ROOM_Z);
		deadLines(level, s);
		int[] bc = s.boilerCentre();
		Headless.loadChunks(level, bc[0], bc[1], 40);
		// the door side: 7 blocks in front of it; behind the drum; off to its side, out of the cone
		Vec3 front = room(s, 51, 64), behind = room(s, 72, 64), side = room(s, 58, 52), out = room(s, 64 - 60, 64);
		ServerPlayer p = Headless.player(helper, level, out.x, out.y, out.z);
		Boilerman b = Boilerman.place(level, s, false);
		Vec3 home = b.position();
		float[] full = new float[1];
		float[][] before = {null};
		int[] at = new int[3];
		Steps steps = new Steps(helper, c);
		steps.idle(20).then(() -> c.check(b.state() == Boilerman.SLEEP, "boilerman: nobody in sight, it sleeps"))
				.then(() -> p.teleportTo(level, front.x, front.y, front.z, Set.of(), 90, 0, false))
				.waitFor(20, () -> b.state() == Boilerman.WAKING, ok -> c.check(ok, "boilerman: a player in its sight 7 blocks off wakes it"))
				.waitFor(Boilerman.WAKING_TICKS + Boilerman.WATCH + 20, () -> b.state() == Boilerman.INHALING,
						ok -> c.check(ok, "boilerman: it heaves up, watches, then draws breath (state " + b.state() + ")"))
				.then(() -> {
					full[0] = p.getHealth();
					before[0] = body(p);
				})
				.waitFor(Boilerman.INHALE + 5, () -> b.state() == Boilerman.BREATHING, ok -> c.check(ok, "boilerman: then breathes"))
				.waitFor(Boilerman.BREATH + 5, () -> {
					p.teleportTo(level, front.x, front.y, front.z, Set.of(), 90, 0, false);
					return b.state() == Boilerman.SPENT_STATE;
				}, ok -> {
					c.check(ok, "boilerman: then sags, spent");
					c.check(b.burns >= 3, "boilerman: a player in front of it is burned through the breath (" + b.burns + " burns)");
					c.check(p.isAlive(), "boilerman: one breath doesn't kill from full (health " + full[0] + " -> " + p.getHealth() + ")");
					float[] after = body(p);
					String hurt = "";
					for (BodyPart bp : BodyPart.values()) if (after[bp.ordinal()] < before[0][bp.ordinal()]) hurt += (hurt.isEmpty() ? "" : ", ") + bp;
					c.check(!hurt.isEmpty() && !hurt.contains("LEG") && !hurt.contains("FOOT"),
							"boilerman: the breath burns the head, torso and arms (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
					c.check(b.position().distanceTo(home) < 0.05, "boilerman: it never moves (" + String.format("%.2f", b.position().distanceTo(home)) + ")");
					// spent: double damage
					float h0 = b.getHealth();
					b.hurtServer(level, level.damageSources().playerAttack(p), 10);
					at[0] = Math.round((h0 - b.getHealth()) * 10);
				})
				.waitFor(Boilerman.SPENT + Boilerman.WATCH, () -> b.state() == Boilerman.AWAKE, ok -> {
					float h0 = b.getHealth();
					b.hurtServer(level, level.damageSources().playerAttack(p), 10);
					at[1] = Math.round((h0 - b.getHealth()) * 10);
					c.check(at[0] >= at[1] * 1.8, "boilerman: spent, it takes double damage (" + at[0] / 10f + " vs " + at[1] / 10f + ")");
				})
				// behind the drum: out of its breath
				.then(() -> {
					p.teleportTo(level, behind.x, behind.y, behind.z, Set.of(), 0, 0, false);
					at[2] = b.burns;
				})
				.waitFor(400, () -> b.breaths >= 2 && b.state() == Boilerman.SPENT_STATE || b.state() == Boilerman.SLEEP, ok -> {
					c.check(!b.inBreath(p), "boilerman: behind the drum the breath can't reach");
					c.check(b.burns == at[2], "boilerman: no burns behind the drum (" + (b.burns - at[2]) + ")");
				})
				// off to its side when the aim locks: out of the cone
				.then(() -> p.teleportTo(level, front.x, front.y, front.z, Set.of(), 90, 0, false))
				.waitFor(300, () -> b.state() == Boilerman.INHALING && b.timerLeft() <= Boilerman.LOCK, ok -> {
					c.check(ok, "boilerman: draws breath again");
					p.teleportTo(level, side.x, side.y, side.z, Set.of(), 0, 0, false);
					at[2] = b.burns;
				})
				.waitFor(Boilerman.LOCK + Boilerman.BREATH + 10, () -> b.state() == Boilerman.SPENT_STATE, ok -> {
					c.check(ok, "boilerman: breathes and is spent again");
					c.check(b.burns == at[2], "boilerman: a step out of the cone as the aim locks and it turns too slowly to follow ("
							+ (b.burns - at[2]) + " burns)");
				})
				// it can kill: stay in front of it
				.then(() -> {
					p.teleportTo(level, front.x, front.y, front.z, Set.of(), 90, 0, false);
					at[2] = b.breaths;
				})
				.waitFor(2400, () -> {
					if (p.isAlive()) p.teleportTo(level, front.x, front.y, front.z, Set.of(), 90, 0, false);
					return !p.isAlive();
				}, dead -> c.check(dead, "boilerman: its breath can kill (dead after " + (b.breaths - at[2]) + " more breaths)"))
				.run(() -> {
					Headless.leave(p);
					b.discard();
				});
	}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 600)
	public void settles(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout.Sector s = layout(level).sector(ROOM_X, ROOM_Z + 1);
		deadLines(level, s);
		int[] bc = s.boilerCentre();
		Headless.loadChunks(level, bc[0], bc[1], 40);
		Vec3 front = room(s, 51, 64), out = room(s, 64 - 60, 64);
		ServerPlayer p = Headless.player(helper, level, front.x, front.y, front.z);
		Boilerman b = Boilerman.place(level, s, false);
		new Steps(helper, c)
				.waitFor(20, () -> b.state() == Boilerman.WAKING, ok -> c.check(ok, "boilerman (settles): woken"))
				.then(() -> p.teleportTo(level, out.x, out.y, out.z, Set.of(), 0, 0, false))
				.waitFor(Boilerman.WAKING_TICKS + Boilerman.INHALE + Boilerman.BREATH + Boilerman.SPENT + Boilerman.SETTLE + 60,
						() -> b.state() == Boilerman.SLEEP, ok -> c.check(ok, "boilerman: with nobody near it slumps back to sleep"))
				.run(() -> {
					Headless.leave(p);
					b.discard();
				});
	}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 400)
	public void mask(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout.Sector s = layout(level).sector(ROOM_X, ROOM_Z + 2);
		deadLines(level, s);
		int[] bc = s.boilerCentre();
		Headless.loadChunks(level, bc[0], bc[1], 40);
		Vec3 front = room(s, 51, 64);
		ServerPlayer p = Headless.player(helper, level, front.x, front.y, front.z);
		p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(com.yeyito.backrooms.item.Level2Items.STEAM_MASK));
		Boilerman b = Boilerman.place(level, s, false);
		new Steps(helper, c)
				.waitFor(350, () -> {
					p.teleportTo(level, front.x, front.y, front.z, Set.of(), 90, 0, false);
					return b.state() == Boilerman.SPENT_STATE;
				}, ok -> {
					float lungs = Health.body(p).organs[com.yeyito.backrooms.health.Body.LUNGS];
					c.check(ok && b.burns >= 3 && lungs >= 99.9f, "boilerman: a steam mask keeps a full breath (" + b.burns + " burns) out of the lungs (" + lungs + ")");
				})
				.run(() -> {
					Headless.leave(p);
					b.discard();
				});
	}

	@GameTest(maxTicks = 60)
	public void heart(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = layout(level);
		Level2Layout.Sector s = l.sector(LINE_X, LINE_Z);
		int line = PlumberTests.longest(s);
		int[][] r = Level2Layout.route(s, line);
		double len = Plumber.length(r);
		Vec3 start = PlumberTests.on(r, len * 0.3);
		Headless.loadChunks(level, (int) start.x, (int) start.z, 24);
		ServerPlayer p = Headless.player(helper, level, start.x, start.y, start.z);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.BOILERMANS_HEART));
		BlockPos pipe = BlockPos.containing(start.x, Level2Layout.PIPE_Y, start.z);
		Level2Pressure pr = Level2Pressure.get(level);
		// a dead line: only a knock
		pr.set(s, line, false, 0);
		use(p, pipe);
		c.check(p.position().distanceTo(start) < 0.5, "boilerman's heart: on a dead line it only knocks");
		p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getMainHandItem()));
		// a live line, full: through it to the far end (the valve end, from 30% along)
		pr.set(s, line, true, Level2Pressure.FULL);
		Vec3 end = BoilermansHeartItem.farEnd(level, s, line, start);
		Vec3 farOn = PlumberTests.on(r, Math.max(2, len - 12));
		Headless.loadChunks(level, (int) end.x, (int) end.z, 24);
		Plumber listener = com.yeyito.backrooms.entity.BackroomsEntities.PLUMBER.create(level, EntitySpawnReason.COMMAND);
		listener.setPos(farOn.x, farOn.y, farOn.z);
		listener.setLine(s, line, false);
		level.addFreshEntity(listener);
		use(p, pipe);
		double along = Plumber.project(r, p.getX(), p.getZ(), null);
		c.check(p.position().distanceTo(start) > 10 && Math.abs(along - len) < 2.5,
				"boilerman's heart: on a live line it takes you to the line's far end (" + (int) along + " of " + (int) len + " along, from " + (int) (len * 0.3) + ")");
		c.check(l.cell(p.getBlockX(), p.getBlockZ()) != Level2Layout.Cell.BOILER && level.noCollision(p),
				"boilerman's heart: you come out standing in a tunnel, not in a boiler room or a wall");
		c.check(!pr.live(s, line) && pr.pressure(s, line) == 0, "boilerman's heart: the line is left dead and empty");
		c.check(p.getUUID().equals(listener.quarry()), "boilerman's heart: and the rush rings it: a Plumber on the line hears");
		c.check(p.getCooldowns().isOnCooldown(p.getMainHandItem()), "boilerman's heart: then it rests a while");
		listener.discard();
		Headless.leave(p);
		c.done();
	}

	private static void use(ServerPlayer p, BlockPos pos) {
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false);
		p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}
}
