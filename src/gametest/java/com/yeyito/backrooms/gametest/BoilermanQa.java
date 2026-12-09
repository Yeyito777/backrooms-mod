package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Boilerman;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Boiler;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Boilerman in the running game (BACKROOMS_QA=boilerman), put in the boiler room of the arrival's sector in Level 2.
 * Its behaviour, its site and its heart's ride are headless (BoilermanTests); this keeps what needs a screen: asleep
 * in front of the firebox, passing for more of the boiler; woken and drawing breath, port and heart lit; the breath
 * from the side; spent and sagging close up; its drop (the heart) in hand at a line's pipe, and the ride; its Codex page.
 */
final class BoilermanQa {
	private BoilermanQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "boilerman: " + what);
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
		server.runOnServer(srv -> {
			Level2Pressure p = Level2Pressure.get(level(srv));
			for (int i = 0; i < 3; i++) p.set(s, i, false, 0);
		});
		Vec3 front = room(s, 51.5, 64.5), side = room(s, 55.5, 56.5), near = room(s, 54.5, 64.5);
		Level2Qa.tp(ctx, world, front.x, front.z, 0, 0);
		clear(server);
		UUID id = server.computeOnServer(srv -> {
			Boilerman b = Boilerman.place(level(srv), s, false);
			return b == null ? null : b.getUUID();
		});
		check(id != null, "put in the boiler room in front of the firebox");
		if (id == null) return;
		ctx.waitTicks(20);

		// ---- asleep, passing for the boiler ----
		look(ctx, world, server, id, front, 1.6);
		ctx.waitTicks(4);
		check(state(server, id) == Boilerman.SLEEP, "asleep with only a creative player in the room");
		Qa.shot(ctx, "boilerman-0-asleep");

		// ---- woken: it heaves up, then draws breath, port and heart lit ----
		server.runCommand("gamemode survival @a");
		boolean woke = poll(ctx, 40, () -> state(server, id) == Boilerman.WAKING);
		check(woke, "a survival player in its sight wakes it");
		boolean inhaling = poll(ctx, Boilerman.WAKING_TICKS + Boilerman.WATCH + 40, () -> state(server, id) == Boilerman.INHALING);
		check(inhaling, "then draws breath");
		ctx.waitTicks(Boilerman.INHALE - Boilerman.LOCK - 6);
		look(ctx, world, server, id, front, 2.4);
		Qa.shot(ctx, "boilerman-1-inhale");

		// ---- the breath, from the side as the aim locks ----
		look(ctx, world, server, id, side, 2.6);
		boolean breathing = poll(ctx, 40, () -> state(server, id) == Boilerman.BREATHING);
		check(breathing, "then breathes");
		ctx.waitTicks(14);
		Qa.shot(ctx, "boilerman-2-breath");

		// ---- spent, close up ----
		boolean spent = poll(ctx, Boilerman.BREATH + 20, () -> state(server, id) == Boilerman.SPENT_STATE);
		check(spent, "then sags, spent");
		look(ctx, world, server, id, near, 2.2);
		ctx.waitTicks(12);
		Qa.shot(ctx, "boilerman-3-spent");
		check(poll(ctx, 40, () -> server.computeOnServer(srv -> Codex.has(player(srv), "entities/boilerman"))), "meeting it close up adds it to the Codex");

		// ---- killed by the player, it drops its heart ----
		String drop = server.computeOnServer(srv -> {
			Boilerman e = get(srv, id);
			if (e == null) return "gone";
			ServerPlayer p = player(srv);
			e.hurtServer(level(srv), p.damageSources().playerAttack(p), 1000);
			return "ok";
		});
		ctx.waitTicks(10);
		boolean dropped = server.computeOnServer(srv -> {
			for (ItemEntity it : level(srv).getEntitiesOfClass(ItemEntity.class, player(srv).getBoundingBox().inflate(16))) {
				if (it.getItem().is(BackroomsItems.BOILERMANS_HEART)) {
					it.discard();
					return true;
				}
			}
			return false;
		});
		check(drop.equals("ok") && dropped, "killed by the player, it drops the Boilerman's Heart");
		clear(server);
		server.runCommand("gamemode creative @a");
		server.runCommand("effect clear @a");

		// ---- the heart, pressed to a live line's pipe: out at the line's far end ----
		int line = 0;
		int[][] r = Level2Layout.route(s, line);
		int k = Math.max(1, r.length / 3);
		double px = r[k][0] + 0.5, pz = r[k][1] + 0.5, ux = Math.signum(r[k + 1][0] - r[k][0]), uz = Math.signum(r[k + 1][1] - r[k][1]);
		float yaw = (float) Math.toDegrees(Math.atan2(-ux, uz));
		Level2Qa.tp(ctx, world, px - ux * 1.6, pz - uz * 1.6, yaw, -32);
		server.runOnServer(srv -> {
			Level2Pressure.get(level(srv)).set(s, 0, true, Level2Pressure.FULL);
			player(srv).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.BOILERMANS_HEART));
		});
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(5);
		Qa.shot(ctx, "boilerman-4-heart");
		Vec3 before = server.computeOnServer(srv -> player(srv).position());
		BlockPos pipe = BlockPos.containing(px, Level2Layout.PIPE_Y, pz);
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pipe), Direction.DOWN, pipe, false)));
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
		Vec3 after = server.computeOnServer(srv -> player(srv).position());
		boolean dead = server.computeOnServer(srv -> !Level2Pressure.get(level(srv)).live(s, 0));
		check(after.distanceTo(before) > 10 && dead, "pressed to the live line's pipe, it takes the player to the line's far end ("
				+ (int) after.distanceTo(before) + " blocks) and leaves the line dead");
		Qa.shot(ctx, "boilerman-5-ridden");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });

		// ---- its Codex page ----
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.CODEX));
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(1));
		ctx.runOnClient(mc -> CodexTab.select(1, "entities/boilerman"));
		ctx.getInput().setCursorPos(1500, 1000);
		ctx.waitTicks(5);
		Qa.shot(ctx, "boilerman-6-codex");
		ctx.setScreen(() -> null);
		server.runOnServer(srv -> player(srv).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
	}

	// ---- helpers ----

	/** World position at canonical (cx, cz) of sector S's boiler room, on its floor. */
	private static Vec3 room(Level2Layout.Sector s, double cx, double cz) {
		int[] w = Level2Boiler.toWorld(s, (int) Math.floor(cx), (int) Math.floor(cz));
		return new Vec3(w[0] + 0.5, Level2Layout.FLOOR_Y + 1, w[1] + 0.5);
	}

	/** Stands the player at {@code at}, looking at it {@code height} blocks above its feet. */
	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, TestServerContext server, UUID id, Vec3 at, double height) {
		float[] yp = server.computeOnServer(s -> {
			Boilerman b = get(s, id);
			Vec3 target = b == null ? at : b.position().add(0, height, 0);
			Vec3 to = target.subtract(at.add(0, 1.62, 0));
			float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
			float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
			return new float[] {yaw, pitch};
		});
		Level2Qa.tpQuick(world, at.x, at.z, yp[0], yp[1]);
		ctx.waitTicks(3);
	}

	private static void clear(TestServerContext server) {
		server.computeOnServer(srv -> {
			for (Boilerman b : level(srv).getEntities(BackroomsEntities.BOILERMAN, e -> true)) b.discard();
			return true;
		});
	}

	private static @Nullable Boilerman get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof Boilerman b ? b : null;
	}

	private static byte state(TestServerContext server, UUID id) {
		return server.computeOnServer(s -> get(s, id) == null ? (byte) -1 : get(s, id).state());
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
