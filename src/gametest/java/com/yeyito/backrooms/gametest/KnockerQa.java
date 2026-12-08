package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Knocker;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Knocker in the game: natural placement, following along its line with knocks, the lunge out of an open joint
 * with its warning, the bite, dodging by stepping back, flinching when struck first, a dead line holding it, a patched
 * joint shutting it out, and no harm to it while it's in the pipe. Runs at the end of Level2Qa (or alone:
 * BACKROOMS_QA=knocker), with the player in Level 2.
 */
final class KnockerQa {
	private KnockerQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, Level2Layout.Sector s) {
		// a line with a joint at least 24 blocks along its pipe from one end
		int li = -1;
		Level2Layout.Leak lk = null;
		double ja = 0;
		for (int i = 0; i < 3 && lk == null; i++) {
			int[][] route = Level2Layout.route(s, i);
			for (Level2Layout.Leak leak : s.leaks) {
				if (leak.line() != i) continue;
				double a = Knocker.project(route, leak.x() + 0.5, leak.z() + 0.5, null);
				if (a >= 24 || Knocker.length(route) - a >= 24) {
					li = i;
					lk = leak;
					ja = a;
					break;
				}
			}
		}
		if (lk == null) {
			ClickQa.check(false, "knocker: a line with a joint 24+ blocks from an end");
			return;
		}
		final int line = li;
		final Level2Layout.Leak leak = lk;
		final double jointAt = ja;
		final int[][] route = Level2Layout.route(s, line);
		final double len = Knocker.length(route);
		BlockPos joint = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty normal");
		world.getServer().runOnServer(srv -> {
			ServerLevel level = srv.getLevel(Level2.LEVEL);
			Level2Pressure p = Level2Pressure.get(level);
			for (int i = 0; i < 3; i++) p.set(s, i, i == line, i == line ? Level2Pressure.FULL : 0);
			level.getEntities(BackroomsEntities.KNOCKER, e -> true).forEach(Entity::discard);
		});
		// stand 1.5 blocks along the pipe from the joint, facing it and looking up a little
		int ax = leak.alongX() ? 1 : 0, az = leak.alongX() ? 0 : 1;
		double sign = jointAt + 12 < len ? 1 : -1; // which way along the route is "further on"
		double[] beyond = Knocker.point(route, jointAt + sign * 3);
		double dir = leak.alongX() ? Math.signum(beyond[0] - (leak.x() + 0.5)) : Math.signum(beyond[1] - (leak.z() + 0.5));
		if (dir == 0) dir = 1;
		final double fx = leak.x() + 0.5 + ax * dir * 1.5, fz = leak.z() + 0.5 + az * dir * 1.5;
		final float faceYaw = (float) (Math.toDegrees(Math.atan2(-ax * dir, az * dir)) + 180);
		Level2Qa.tp(ctx, world, fx, fz, faceYaw, -28);
		unpatch(world, joint);

		// natural placement
		String placed = world.getServer().computeOnServer(srv -> {
			ServerLevel level = srv.getLevel(Level2.LEVEL);
			ServerPlayer pl = player(srv);
			Knocker k = Knocker.spawnFor(level, pl, level.getRandom());
			if (k == null) return "none placed";
			double here = Knocker.project(route, pl.getX(), pl.getZ(), null);
			String r = (k.line() == line ? "" : "wrong line ") + (Math.abs(k.along() - here) >= 20 ? "" : "too close ") + (k.isInvisible() ? "" : "visible ")
					+ (Knocker.spawnFor(level, pl, level.getRandom()) == null ? "" : "a second one ");
			k.discard();
			return r;
		});
		ClickQa.check(placed.isEmpty(), "knocker: spawns in the live line with an open joint, 20+ blocks along the pipe, unseen, one at a time (" + placed + ")");
		boolean noneDead = world.getServer().computeOnServer(srv -> {
			ServerLevel level = srv.getLevel(Level2.LEVEL);
			Level2Pressure.get(level).set(s, line, false, 0);
			Knocker k = Knocker.spawnFor(level, player(srv), level.getRandom());
			Level2Pressure.get(level).set(s, line, true, Level2Pressure.FULL);
			if (k != null) k.discard();
			return k == null;
		});
		ClickQa.check(noneDead, "knocker: none spawns when every line is dead");

		// it comes along the pipe, knocking, to the joint by the player
		double start = Math.max(0, Math.min(len, jointAt - sign * 18));
		world.getServer().runOnServer(srv -> {
			ServerLevel level = srv.getLevel(Level2.LEVEL);
			Knocker k = BackroomsEntities.KNOCKER.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
			k.setLine(s, line, start);
			level.addFreshEntity(k);
		});
		// back off out of reach while it comes, so it only travels
		Level2Qa.tp(ctx, world, leak.x() + 0.5 + ax * dir * 3.5, leak.z() + 0.5 + az * dir * 3.5, faceYaw, -20);
		boolean arrived = poll(ctx, 260, () -> {
			Knocker k = knocker(world);
			return k != null && Math.abs(k.along() - jointAt) < 1.0;
		});
		Knocker k0 = knocker(world);
		ClickQa.check(arrived, "knocker: travels along its pipe to the open joint by the player (along " + (k0 == null ? "gone" : String.format("%.1f", k0.along())) + ", joint at " + String.format("%.1f", jointAt) + ")");
		int knocks = world.getServer().computeOnServer(srv -> knocker(srv) == null ? 0 : knocker(srv).knocks);
		ClickQa.check(knocks >= 4, "knocker: knocks on the pipe as it comes (" + knocks + " knocks)");
		ClickQa.check(world.getServer().computeOnServer(srv -> knocker(srv) != null && knocker(srv).inPipe() && knocker(srv).isInvisible()),
				"knocker: unseen while in the pipe");
		boolean safe = world.getServer().computeOnServer(srv -> {
			ServerLevel level = srv.getLevel(Level2.LEVEL);
			Knocker k = knocker(srv);
			return k != null && !k.hurtServer(level, level.damageSources().playerAttack(player(srv)), 6);
		});
		ClickQa.check(safe, "knocker: can't be hurt inside the pipe");

		// step up to the joint: it comes out, warns, and bites
		heal(world);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		waitPhase(ctx, world, leak, Level2Pressure.REST + 2); // the joint between jets, so its steam doesn't hide the shots
		Level2Qa.tpQuick(world, fx, fz, faceYaw, -28);
		long t0 = waitLunge(ctx, world, 80);
		ClickQa.check(t0 >= 0, "knocker: lunges out of the joint when the player stands by it");
		if (t0 >= 0) {
			int stamp = stamp(world);
			float before = wounds(world);
			long[] bitAt = {-1};
			boolean bit = poll1(ctx, 40, () -> world.getServer().computeOnServer(srv -> {
				ServerPlayer pl = player(srv);
				boolean b = pl.getLastHurtByMobTimestamp() != stamp && pl.getLastHurtByMob() instanceof Knocker;
				if (b && bitAt[0] < 0) bitAt[0] = srv.getLevel(Level2.LEVEL).getGameTime();
				return b;
			}));
			Qa.shot(ctx, "knocker-1-bite");
			float after = wounds(world);
			ClickQa.check(bit && after > before, "knocker: bites the player still standing there (wounds " + before + " -> " + after + ")");
			ClickQa.check(bit && bitAt[0] - t0 >= 18, "knocker: hiss and head out at least 0.9 s before the bite (" + (bitAt[0] - t0) + " ticks)");
			String state = world.getServer().computeOnServer(srv -> {
				ServerPlayer pl = player(srv);
				com.yeyito.backrooms.health.Body b = com.yeyito.backrooms.health.Health.body(pl);
				return pl.isAlive() && !b.unconscious && b.blood > com.yeyito.backrooms.health.Body.BLOOD_LETHAL + 1 && !b.part(com.yeyito.backrooms.health.BodyPart.HEAD).lost()
						? "" : "alive " + pl.isAlive() + ", blood " + b.blood + ", unconscious " + b.unconscious;
			});
			ClickQa.check(state.isEmpty(), "knocker: one bite doesn't come near killing from full health " + state);
			boolean back = poll(ctx, 80, () -> world.getServer().computeOnServer(srv -> knocker(srv) != null && knocker(srv).inPipe()));
			ClickQa.check(back, "knocker: slides back into the pipe after");
		}

		// step back as it comes out: no bite (and a wide view of it)
		heal(world);
		Level2Qa.tpQuick(world, leak.x() + 0.5 + ax * dir * 3.5, leak.z() + 0.5 + az * dir * 3.5, faceYaw, -20);
		ctx.waitTicks(115); // its rest in the pipe
		waitPhase(ctx, world, leak, Level2Pressure.REST + 2);
		Level2Qa.tpQuick(world, fx, fz, faceYaw, -28);
		long t1 = waitLunge(ctx, world, 60);
		if (t1 >= 0) {
			int stamp = stamp(world);
			Level2Qa.tpQuick(world, leak.x() + 0.5 + ax * dir * 4.6, leak.z() + 0.5 + az * dir * 4.6, faceYaw, -18);
			waitUntil(ctx, world, t1 + 13);
			Qa.shot(ctx, "knocker-2-rearing");
			waitUntil(ctx, world, t1 + 21);
			Qa.shot(ctx, "knocker-3-strike");
			ctx.waitTicks(20);
			ClickQa.check(stamp(world) == stamp, "knocker: stepping back out of reach dodges the bite");
		} else ClickQa.check(false, "knocker: lunges again after its cooldown");

		// hit it first: it flinches back in without biting
		heal(world);
		Level2Qa.tp(ctx, world, fx, fz, faceYaw, -28);
		Level2Qa.tpQuick(world, leak.x() + 0.5 + ax * dir * 3.5, leak.z() + 0.5 + az * dir * 3.5, faceYaw, -20);
		ctx.waitTicks(115);
		waitPhase(ctx, world, leak, Level2Pressure.REST + 2);
		Level2Qa.tpQuick(world, fx, fz, faceYaw, -28);
		long t2 = waitLunge(ctx, world, 60);
		if (t2 >= 0) {
			// a lit look at it (night vision), from a step back, before it's struck
			world.getServer().runCommand("effect give @p night_vision 10 0 true");
			Level2Qa.tpQuick(world, leak.x() + 0.5 + ax * dir * 3.2, leak.z() + 0.5 + az * dir * 3.2, faceYaw, -22);
			waitUntil(ctx, world, t2 + 12);
			Qa.shot(ctx, "knocker-4-lit");
			world.getServer().runCommand("effect clear @p night_vision");
			Level2Qa.tpQuick(world, fx, fz, faceYaw, -28);
			int stamp = stamp(world);
			boolean flinched = world.getServer().computeOnServer(srv -> {
				ServerLevel level = srv.getLevel(Level2.LEVEL);
				Knocker k = knocker(srv);
				if (k == null) return false;
				k.hurtServer(level, level.damageSources().playerAttack(player(srv)), 4);
				return k.phase() == Knocker.Phase.RETRACT;
			});
			ctx.waitTicks(25);
			ClickQa.check(flinched, "knocker: struck before it bites, it pulls back in at once");
			ClickQa.check(stamp(world) == stamp, "knocker: and doesn't bite");
		} else ClickQa.check(false, "knocker: lunges a third time");

		// shut the valve: it can't move or come out
		world.getServer().runOnServer(srv -> Level2Pressure.get(srv.getLevel(Level2.LEVEL)).set(s, line, false, 0));
		poll(ctx, 60, () -> world.getServer().computeOnServer(srv -> knocker(srv) != null && knocker(srv).inPipe()));
		double[] still = world.getServer().computeOnServer(srv -> knocker(srv) == null ? new double[] {-1, -1} : new double[] {knocker(srv).along(), knocker(srv).knocks});
		Level2Qa.tp(ctx, world, leak.x() + 0.5 + ax * dir * 9, leak.z() + 0.5 + az * dir * 9, faceYaw, 0);
		ctx.waitTicks(30);
		Level2Qa.tp(ctx, world, fx, fz, faceYaw, -28);
		boolean lunged = pollFor(ctx, 60, () -> world.getServer().computeOnServer(srv -> knocker(srv) != null && !knocker(srv).inPipe()));
		double[] then = world.getServer().computeOnServer(srv -> knocker(srv) == null ? new double[] {-2, -2} : new double[] {knocker(srv).along(), knocker(srv).knocks});
		ClickQa.check(still[0] >= 0 && Math.abs(then[0] - still[0]) < 0.01 && then[1] == still[1] && !lunged,
				"knocker: a dead line holds it still and silent, and it stays in (" + still[0] + "/" + still[1] + " -> " + then[0] + "/" + then[1] + ")");

		// live again, joint patched: it stays shut
		world.getServer().runOnServer(srv -> {
			ServerLevel level = srv.getLevel(Level2.LEVEL);
			Level2Pressure.get(level).set(s, line, true, Level2Pressure.FULL);
			BlockState st = level.getBlockState(joint);
			if (st.hasProperty(CrackedJointBlock.PATCHED)) level.setBlock(joint, st.setValue(CrackedJointBlock.PATCHED, true), 3);
		});
		boolean out = pollFor(ctx, 140, () -> world.getServer().computeOnServer(srv -> knocker(srv) != null && !knocker(srv).inPipe()));
		ClickQa.check(!out, "knocker: never comes out of a patched joint");

		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		unpatch(world, joint);
		world.getServer().runOnServer(srv -> srv.getLevel(Level2.LEVEL).getEntities(BackroomsEntities.KNOCKER, e -> true).forEach(Entity::discard));
		heal(world);
	}

	private static void unpatch(TestSingleplayerContext world, BlockPos joint) {
		world.getServer().runOnServer(srv -> {
			ServerLevel level = srv.getLevel(Level2.LEVEL);
			BlockState st = level.getBlockState(joint);
			if (st.hasProperty(CrackedJointBlock.PATCHED)) level.setBlock(joint, st.setValue(CrackedJointBlock.PATCHED, false), 3);
		});
	}

	/** When a mob last hurt the player (changes on every bite). */
	private static int stamp(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(srv -> player(srv).getLastHurtByMobTimestamp());
	}

	/** Skin and muscle lost over every body part (the health system takes hits there, not in hearts). */
	private static float wounds(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(srv -> {
			com.yeyito.backrooms.health.Body b = com.yeyito.backrooms.health.Health.body(player(srv));
			float w = 0;
			for (com.yeyito.backrooms.health.BodyPart bp : com.yeyito.backrooms.health.BodyPart.ALL) w += 200 - b.part(bp).skin - b.part(bp).muscle;
			return w;
		});
	}

	private static void heal(TestSingleplayerContext world) {
		world.getServer().runOnServer(srv -> {
			ServerPlayer pl = player(srv);
			pl.setHealth(pl.getMaxHealth());
		});
	}

	/** Waits for the Knocker to come out; the game time it did, or -1. */
	private static long waitLunge(ClientGameTestContext ctx, TestSingleplayerContext world, int ticks) {
		long[] at = {-1};
		poll1(ctx, ticks, () -> world.getServer().computeOnServer(srv -> {
			Knocker k = knocker(srv);
			if (k != null && k.phase() == Knocker.Phase.LUNGE) {
				at[0] = srv.getLevel(Level2.LEVEL).getGameTime();
				return true;
			}
			return false;
		}));
		return at[0];
	}

	private static void waitPhase(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout.Leak leak, int phase) {
		long time = world.getServer().computeOnServer(srv -> srv.getLevel(Level2.LEVEL).getGameTime());
		int now = (int) ((time + leak.phase()) % Level2Pressure.CYCLE);
		int wait = Math.floorMod(phase - now, Level2Pressure.CYCLE);
		if (wait > 0) ctx.waitTicks(wait);
	}

	private static void waitUntil(ClientGameTestContext ctx, TestSingleplayerContext world, long time) {
		long now = world.getServer().computeOnServer(srv -> srv.getLevel(Level2.LEVEL).getGameTime());
		if (time > now) ctx.waitTicks((int) (time - now));
	}

	private static Knocker knocker(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(KnockerQa::knocker);
	}

	private static Knocker knocker(MinecraftServer srv) {
		ServerLevel level = srv.getLevel(Level2.LEVEL);
		List<? extends Knocker> all = level.getEntities(BackroomsEntities.KNOCKER, e -> e.isAlive());
		return all.isEmpty() ? null : all.get(0);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}

	private static boolean poll1(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i++) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(1);
		}
		return ok.getAsBoolean();
	}

	/** True if {@code ok} held at any check over the ticks. */
	private static boolean pollFor(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		return poll(ctx, ticks, ok);
	}
}
