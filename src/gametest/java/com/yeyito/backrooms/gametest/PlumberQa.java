package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Plumber;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Plumber in the running game (BACKROOMS_QA=plumber), on a line of the arrival's sector in Level 2. Its behaviour
 * and spawning are headless (PlumberTests); this keeps what needs a screen: it walking its line down the tunnel, hand
 * on the pipe; listening with its head to the pipe when it hears you; close up as it comes; its drop (the Plumber's
 * Wrench) knocked on the line's pipe in first person turning the line; and its Codex page.
 */
final class PlumberQa {
	private PlumberQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "plumber: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("difficulty normal");
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level2Layout l = new Level2Layout(seed);
		try {
			Level2Qa.arrive(ctx, world, l);
			run(ctx, world, l);
		} catch (Throwable t) {
			check(false, "threw " + t);
			t.printStackTrace();
		} finally {
			ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
			server.runCommand("gamemode creative @a");
		}
	}

	private static void run(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l) {
		TestServerContext server = world.getServer();
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		Level2Layout.Sector s = l.sectorAt(here[0], here[1]);
		// every line dead: no steam in the pictures
		server.runOnServer(srv -> {
			Level2Pressure p = Level2Pressure.get(level(srv));
			for (int i = 0; i < 3; i++) p.set(s, i, false, 0);
		});
		// the longest straight stretch of any line: the Plumber at its start, the camera 14 blocks down it
		int line = -1;
		int[] best = null;
		for (int i = 0; i < 3; i++) {
			int[][] r = Level2Layout.route(s, i);
			for (int a = 0; a + 1 < r.length; a++) {
				int b = a + 1;
				while (b + 1 < r.length && (r[b + 1][0] == r[a][0] || r[b + 1][1] == r[a][1])) b++;
				int len = Math.abs(r[b][0] - r[a][0]) + Math.abs(r[b][1] - r[a][1]);
				if (best == null || len > best[2]) {
					best = new int[] {a, b, len};
					line = i;
				}
			}
		}
		check(best != null && best[2] >= 16, "a straight stretch of line 16+ blocks long (" + (best == null ? 0 : best[2]) + ")");
		if (best == null || best[2] < 16) return;
		int[][] r = Level2Layout.route(s, line);
		int[] a = r[best[0]], b = r[best[1]];
		double ux = Math.signum(b[0] - a[0]), uz = Math.signum(b[1] - a[1]);
		float yawToA = (float) Math.toDegrees(Math.atan2(ux, -uz));   // facing back from b toward a
		double camX = a[0] + 0.5 + ux * 15, camZ = a[1] + 0.5 + uz * 15;
		Level2Qa.tp(ctx, world, camX, camZ, yawToA, 6);
		clear(server);
		final int L = line;
		UUID id = summon(server, s, L, a[0] + 0.5 + ux * 1, a[1] + 0.5 + uz * 1, best[0] < best[1] == true);

		// ---- walking its line down the tunnel, hand on the pipe ----
		boolean walked = poll(ctx, 300, () -> dist(server, id) < 8.5);
		check(walked, "it walks its line toward the camera (" + String.format("%.1f", dist(server, id)) + " blocks)");
		ctx.waitTicks(3);
		Qa.shot(ctx, "plumber-0-walking");

		// ---- it hears you: the tapping stops, its head to the pipe ----
		server.runCommand("gamemode survival @a");
		boolean heard = false;
		for (int t = 0; t < 60 && !heard; t += 2) {
			double k = (t / 2) * 0.3;
			Level2Qa.tpQuick(world, camX + ux * k, camZ + uz * k, yawToA, 6);
			ctx.waitTicks(2);
			heard = state(server, id) == Plumber.LISTENING;
		}
		check(heard, "it hears the player walking under its line and goes still to listen");
		ctx.waitTicks(Plumber.LISTEN - 6);
		Qa.shot(ctx, "plumber-1-listening");

		// ---- close up as it comes ----
		boolean close = poll(ctx, 240, () -> dist(server, id) < 4.0);
		face(ctx, server, id);
		check(close, "it comes for the player (" + String.format("%.1f", dist(server, id)) + " blocks)");
		Qa.shot(ctx, "plumber-2-close");
		check(poll(ctx, 40, () -> server.computeOnServer(srv -> Codex.has(player(srv), "entities/plumber"))), "meeting it close up adds it to the Codex");

		// ---- killed by the player, it drops its wrench ----
		String drop = server.computeOnServer(srv -> {
			Plumber e = get(srv, id);
			if (e == null) return "gone";
			ServerPlayer p = player(srv);
			e.hurtServer(level(srv), p.damageSources().playerAttack(p), 1000);
			return "ok";
		});
		ctx.waitTicks(10);
		boolean dropped = server.computeOnServer(srv -> {
			for (ItemEntity it : level(srv).getEntitiesOfClass(ItemEntity.class, player(srv).getBoundingBox().inflate(16))) {
				if (it.getItem().is(BackroomsItems.PLUMBERS_WRENCH)) {
					it.discard();
					return true;
				}
			}
			return false;
		});
		check(drop.equals("ok") && dropped, "killed by the player, it drops the Plumber's Wrench");
		clear(server);
		server.runCommand("gamemode creative @a");

		// ---- the wrench, knocked on the line's pipe overhead, turns the line ----
		double mx = (a[0] + b[0]) / 2.0 + 0.5, mz = (a[1] + b[1]) / 2.0 + 0.5;
		Level2Qa.tp(ctx, world, mx - ux * 1.6, mz - uz * 1.6, yawToA + 180, -32);
		server.runOnServer(srv -> player(srv).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.PLUMBERS_WRENCH)));
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(5);
		boolean before = server.computeOnServer(srv -> Level2Pressure.get(level(srv)).live(s, L));
		BlockPos pipe = BlockPos.containing(mx, Level2Layout.PIPE_Y, mz);
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pipe), Direction.DOWN, pipe, false)));
		ctx.waitTicks(10);
		boolean after = server.computeOnServer(srv -> Level2Pressure.get(level(srv)).live(s, L));
		check(after != before, "knocked on the line's pipe, the wrench turns the line (" + before + " -> " + after + ")");
		Qa.shot(ctx, "plumber-3-wrench");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });

		// ---- its Codex page ----
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.CODEX));
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(1));
		ctx.runOnClient(mc -> CodexTab.select(1, "entities/plumber"));
		ctx.getInput().setCursorPos(1500, 1000);
		ctx.waitTicks(5);
		Qa.shot(ctx, "plumber-4-codex");
		ctx.setScreen(() -> null);
		server.runOnServer(srv -> {
			player(srv).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			Level2Pressure p = Level2Pressure.get(level(srv));
			p.set(s, L, before, p.pressure(s, L));
		});
	}

	// ---- helpers ----

	private static UUID summon(TestServerContext server, Level2Layout.Sector s, int line, double x, double z, boolean towardValve) {
		return server.computeOnServer(srv -> {
			Plumber p = BackroomsEntities.PLUMBER.create(level(srv), EntitySpawnReason.COMMAND);
			p.setPos(x, Level2Layout.FLOOR_Y + 1, z);
			p.setLine(s, line, towardValve);
			p.setPersistenceRequired();
			level(srv).addFreshEntity(p);
			return p.getUUID();
		});
	}

	private static void clear(TestServerContext server) {
		server.computeOnServer(srv -> {
			for (Plumber p : level(srv).getEntities(BackroomsEntities.PLUMBER, e -> true)) p.discard();
			return true;
		});
	}

	private static @Nullable Plumber get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof Plumber p ? p : null;
	}

	private static byte state(TestServerContext server, UUID id) {
		return server.computeOnServer(s -> get(s, id) == null ? (byte) -1 : get(s, id).state());
	}

	private static double dist(TestServerContext server, UUID id) {
		return server.computeOnServer(s -> get(s, id) == null ? -1.0 : get(s, id).distanceTo(player(s)));
	}

	/** Turns the player's camera to its dial. */
	private static void face(ClientGameTestContext ctx, TestServerContext server, UUID id) {
		float[] yp = server.computeOnServer(s -> {
			Plumber w = get(s, id);
			ServerPlayer p = player(s);
			if (w == null) return new float[] {p.getYRot(), 0};
			Vec3 to = w.position().add(0, 1.7, 0).subtract(p.getEyePosition());
			float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
			float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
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
		return s.getLevel(Level2.LEVEL);
	}
}
