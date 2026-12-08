package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Levels;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import org.jspecify.annotations.Nullable;

/**
 * The Burnout in the running game (BACKROOMS_QA=burnout), in a dark open district of Level 1: natural spawning puts
 * it in the dark out of sight; it stalks a player through the dark, winds up and strikes; backing out of reach makes
 * it miss; it stops at the edge of a pool of light (an invisible light block, which is how carried lights work) and
 * waits there; light on its body burns it out; and throwing a district's breaker burns out every Burnout in it.
 */
final class BurnoutQa {
	private BurnoutQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "burnout: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level1Layout l = Level1.props(seed).layout();
		boolean down = server.computeOnServer(s -> Levels.descend(player(s)));
		check(down, "down into Level 1");
		if (!down) return;
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});

		// a dark open district near the landing
		int[] d = null;
		int hx = Level1Layout.district(here[0]), hz = Level1Layout.district(here[1]);
		search:
		for (int r = 1; r <= 4; r++) {
			for (int dx = hx - r; dx <= hx + r; dx++) {
				for (int dz = hz - r; dz <= hz + r; dz++) {
					if (l.kind(dx, dz) == Level1Layout.Kind.OPEN && !l.litAtStart(dx, dz) && !l.lift(dx, dz) && !l.landing(dx, dz)) {
						d = new int[] {dx, dz};
						break search;
					}
				}
			}
		}
		check(d != null, "a dark open district near the landing");
		if (d == null) return;
		final int ddx = d[0], ddz = d[1];
		int x0 = ddx * Level1Layout.DISTRICT, z0 = ddz * Level1Layout.DISTRICT;
		BlockPos stand = server.computeOnServer(s -> open(level(s), x0 + 14, z0 + 30));
		Level1Qa.tp(ctx, world, stand.getX() + 0.5, stand.getZ() + 0.5, -90, 0);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(40);
		clear(server);

		// natural spawning: in the dark, 18-34 blocks off, out of sight
		String spawned = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			for (int i = 0; i < 20; i++) {
				Burnout b = Burnout.spawnNear(level(s), p, level(s).getRandom());
				if (b == null) continue;
				double dist = b.distanceTo(p);
				int light = Burnout.light(level(s), b.blockPosition());
				boolean seen = Burnout.seen(p, b.blockPosition());
				b.discard();
				return dist >= 17.5 && dist <= 35 && light <= 2 && !seen ? "ok" : "bad: " + dist + " light " + light + " seen " + seen;
			}
			return "none placed";
		});
		check(spawned.equals("ok"), "natural spawning puts one in the dark, out of the player's view, 18-34 blocks off (" + spawned + ")");

		// stalk: from 14 blocks off through the dark, then wind up and strike
		BlockPos far = server.computeOnServer(s -> open(level(s), x0 + 28, z0 + 30));
		UUID a = summon(server, far);
		ctx.waitTicks(2);
		boolean closed = poll(ctx, 300, () -> dist(server, a) < Burnout.REACH + 0.5);
		check(closed, "it comes through the dark to the player (" + String.format("%.1f", dist(server, a)) + " blocks)");
		face(ctx, world, server, a);
		boolean winding = poll(ctx, 100, () -> state(server, a) == Burnout.WINDING);
		check(winding, "within reach it winds up (the bulb flares)");
		if (winding) Qa.shot(ctx, "burnout-0-windup");
		boolean struck = poll(ctx, 40, () -> server.computeOnServer(s -> {
			Burnout b = get(s, a);
			return b != null && b.strikes > 0;
		}));
		check(struck && server.computeOnServer(s -> player(s).isAlive()), "it strikes, and one hit doesn't kill");
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/burnout")), "meeting it adds it to the Codex");
		kill(server, a);
		server.runCommand("effect give @p minecraft:instant_health 1 3");

		// backing out of reach during the wind-up makes it miss
		Level1Qa.tp(ctx, world, stand.getX() + 0.5, stand.getZ() + 0.5, -90, 0);
		UUID b2 = summon(server, stand.east(2));
		boolean w2 = poll(ctx, 100, () -> state(server, b2) == Burnout.WINDING);
		Level1Qa.tp(ctx, world, stand.getX() - 5.5, stand.getZ() + 0.5, -90, 0);
		ctx.waitTicks(Burnout.WINDUP + 4);
		int strikes = server.computeOnServer(s -> get(s, b2) == null ? -1 : get(s, b2).strikes);
		check(w2 && strikes == 0, "stepping back out of reach during the wind-up makes it miss (" + strikes + " hits)");
		kill(server, b2);

		// the edge of the light: a pool of light (a light block, as a carried light makes) at the player
		server.computeOnServer(s -> level(s).setBlock(stand.above(), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3));
		Level1Qa.tp(ctx, world, stand.getX() + 0.5, stand.getZ() + 0.5, -90, 0);
		BlockPos start = server.computeOnServer(s -> open(level(s), stand.getX() + 20, stand.getZ()));
		UUID c = summon(server, start);
		double startD = dist(server, c);
		ctx.waitTicks(200);
		double[] r = server.computeOnServer(s -> {
			Burnout b = get(s, c);
			if (b == null) return new double[] {-1, 0, 0, 0};
			return new double[] {b.distanceTo(player(s)), b.exposure(), Burnout.dark(level(s), b.blockPosition()) ? 1 : 0, b.state()};
		});
		check(r[0] > 0 && r[0] < startD - 4 && r[0] > 6 && r[1] <= Vitals.DARK_LIGHT && r[2] == 1 && r[3] == Burnout.CALM,
				String.format("it comes to the edge of the light and waits there in the dark (%.1f -> %.1f blocks, light on it %.0f)", startD, r[0], r[1]));
		face(ctx, world, server, c);
		Qa.shot(ctx, "burnout-1-edge-of-light");
		ctx.waitTicks(100);
		double still = dist(server, c);
		int lightNow = server.computeOnServer(s -> get(s, c) == null ? 99 : get(s, c).exposure());
		check(still > 6 && lightNow <= Vitals.DARK_LIGHT && state(server, c) == Burnout.CALM,
				String.format("five seconds on it is still out there, unburnt (%.1f blocks, light on it %d)", still, lightNow));

		// light on its body burns it out
		int burned = Burnout.burnedOut;
		server.computeOnServer(s -> {
			Burnout b = get(s, c);
			if (b != null) level(s).setBlock(b.blockPosition().above().west(), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
			return true;
		});
		boolean burning = poll(ctx, 20, () -> state(server, c) == Burnout.BURNING);
		check(burning, "light on its body: it burns");
		if (burning) {
			ctx.waitTicks(10);
			Qa.shot(ctx, "burnout-2-burning");
		}
		boolean gone = poll(ctx, Burnout.BURN + 40, () -> server.computeOnServer(s -> get(s, c) == null || !get(s, c).isAlive()));
		check(gone && Burnout.burnedOut == burned + 1, "and burns out (" + (Burnout.burnedOut - burned) + ")");
		server.computeOnServer(s -> {
			for (int dx = -24; dx <= 24; dx++) for (int dy = 1; dy <= 3; dy++) for (int dz = -2; dz <= 2; dz++) {
				BlockPos p = stand.offset(dx, dy - 1, dz);
				if (level(s).getBlockState(p).is(Blocks.LIGHT)) level(s).removeBlock(p, false);
			}
			return true;
		});

		// the breaker: power the district and every Burnout in it burns out as the lamps reach it
		server.runCommand("gamemode creative @a");
		clear(server);
		ctx.waitTicks(10);
		BlockPos p1 = server.computeOnServer(s -> open(level(s), x0 + 30, z0 + 16));
		BlockPos p2 = server.computeOnServer(s -> open(level(s), x0 + 34, z0 + 22));
		UUID e1 = summon(server, p1), e2 = summon(server, p2);
		ctx.waitTicks(10);
		check(state(server, e1) == Burnout.CALM && state(server, e2) == Burnout.CALM, "two Burnouts stand in the dark district");
		Level1Qa.tp(ctx, world, x0 + 20.5, z0 + 16.5, -90, 0);
		face(ctx, world, server, e1);
		int before = Burnout.burnedOut;
		server.computeOnServer(s -> {
			Level1Power.get(level(s)).set(level(s), ddx, ddz, true, new BlockPos(x0 + 24, 2, z0 + 24));
			return true;
		});
		boolean sweepShot = poll(ctx, 120, () -> state(server, e1) == Burnout.BURNING || state(server, e2) == Burnout.BURNING);
		if (sweepShot) Qa.shot(ctx, "burnout-3-breaker-thrown");
		boolean both = poll(ctx, 400, () -> Burnout.burnedOut >= before + 2);
		check(both, "throwing the district's breaker burns out both (" + (Burnout.burnedOut - before) + " of 2)");
		server.computeOnServer(s -> {
			Level1Power.get(level(s)).set(level(s), ddx, ddz, false, new BlockPos(x0 + 24, 2, z0 + 24));
			return true;
		});
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	// ---- helpers ----

	/** The standable dark-or-not floor cell nearest (x, z) at the floor. */
	private static BlockPos open(ServerLevel level, int x, int z) {
		int y = Level1Layout.FLOOR_Y + 1;
		for (int r = 0; r < 8; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					BlockPos c = new BlockPos(x + dx, y, z + dz);
					if (Burnout.standable(level, c) && Burnout.standable(level, c.east()) && Burnout.standable(level, c.west())) return c;
				}
			}
		}
		return new BlockPos(x, y, z);
	}

	private static UUID summon(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, BlockPos at) {
		return server.computeOnServer(s -> {
			Burnout b = BackroomsEntities.BURNOUT.create(level(s), EntitySpawnReason.COMMAND);
			b.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			b.setPersistenceRequired();
			level(s).addFreshEntity(b);
			return b.getUUID();
		});
	}

	private static void clear(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
		server.computeOnServer(s -> {
			for (Burnout b : level(s).getEntities(BackroomsEntities.BURNOUT, e -> true)) b.discard();
			return true;
		});
	}

	private static void kill(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, UUID id) {
		server.computeOnServer(s -> {
			Burnout b = get(s, id);
			if (b != null) b.discard();
			return true;
		});
	}

	private static @Nullable Burnout get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof Burnout b ? b : null;
	}

	private static byte state(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, UUID id) {
		return server.computeOnServer(s -> get(s, id) == null ? (byte) -1 : get(s, id).state());
	}

	private static double dist(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, UUID id) {
		return server.computeOnServer(s -> get(s, id) == null ? -1.0 : get(s, id).distanceTo(player(s)));
	}

	/** Turns the player's camera to the Burnout's head (server tp, the player stays where they are). */
	private static void face(ClientGameTestContext ctx, TestSingleplayerContext world, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, UUID id) {
		float[] yp = server.computeOnServer(s -> {
			Burnout b = get(s, id);
			ServerPlayer p = player(s);
			if (b == null) return new float[] {p.getYRot(), 0};
			double dx = b.getX() - p.getX(), dz = b.getZ() - p.getZ(), dy = b.getY() + 2.1 - p.getEyeY();
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
			return new float[] {yaw, pitch};
		});
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ " + yp[0] + " " + yp[1]);
		ctx.waitTicks(2);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 2) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(2);
		}
		return ok.getAsBoolean();
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level1.LEVEL);
	}
}
