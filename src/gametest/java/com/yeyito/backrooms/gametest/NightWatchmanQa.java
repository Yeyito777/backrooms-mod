package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.entity.Level1Spawner;
import com.yeyito.backrooms.entity.NightWatchman;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Levels;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Night Watchman in the running game (BACKROOMS_QA=night_watchman), in a dark open district of Level 1. Its
 * behaviour and spawning are headless (NightWatchmanTests); this keeps what needs a screen: its light reaching the
 * client and seen down the dark, the lantern lifted at you when the beam finds you, close up, its drop (the
 * Watchman's Lantern) lighting the dark round you in first person, and its Codex page.
 */
final class NightWatchmanQa {
	private NightWatchmanQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "night watchman: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level1Layout l = Level1.props(seed).layout();
		boolean down = server.computeOnServer(s -> Levels.descend(player(s)));
		check(down, "down into Level 1");
		if (!down) return;
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		server.runCommand("difficulty normal");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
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
		int y = server.computeOnServer(s -> Level1Spawner.floorY(level(s), x0 + 24, z0 + 18));
		// a clear strip across the district between the pillar rows, so nothing stands between it and the camera
		server.runCommand("execute in backrooms:level_1 run fill " + (x0 + 2) + " " + y + " " + (z0 + 14) + " " + (x0 + 46) + " " + (y + 6) + " " + (z0 + 22) + " air");
		Level1Qa.tp(ctx, world, x0 + 40.5, z0 + 18.5, 90, 4);
		ctx.waitTicks(20);
		clear(server);

		// ---- its light down the dark: on its round 26 blocks off, walking across ----
		UUID w = summon(server, x0 + 14.5, y, z0 + 16.5, 0, ddx, ddz);
		ctx.waitTicks(30);
		int lit = ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) {
				if (e instanceof NightWatchman n && n.getUUID().equals(w)) return mc.level.getBrightness(LightLayer.BLOCK, BlockPos.containing(n.lanternPos()));
			}
			return -1;
		});
		check(lit >= NightWatchman.GLOW_LEVEL - 2, "its lantern's light reaches the client (block light " + lit + " at the lantern)");
		Qa.shot(ctx, "night-watchman-0-far");

		// ---- the beam finds you: it stops and lifts the lantern at you ----
		discard(server, w);
		server.runCommand("gamemode survival @a");
		Level1Qa.tp(ctx, world, x0 + 24.5, z0 + 18.5, 90, 2);
		UUID w2 = summon(server, x0 + 12.5, y, z0 + 18.5, -90, ddx, ddz);
		boolean found = poll(ctx, 80, () -> state(server, w2) == NightWatchman.FOUND_YOU);
		check(found, "its beam finds the player and it lifts the lantern at them");
		ctx.waitTicks(12);
		Qa.shot(ctx, "night-watchman-1-found");
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/night_watchman")), "meeting it adds it to the Codex");

		// ---- close up as it comes ----
		boolean close = poll(ctx, 200, () -> dist(server, w2) < 5.0);
		face(ctx, server, w2);
		ctx.waitTicks(2);
		check(close, "it comes for the player (" + String.format("%.1f", dist(server, w2)) + " blocks)");
		Qa.shot(ctx, "night-watchman-2-close");

		// ---- killed by the player, it drops its lantern; held, the lantern lights the dark round you ----
		String drop = server.computeOnServer(s -> {
			NightWatchman e = get(s, w2);
			if (e == null) return "gone";
			ServerPlayer p = player(s);
			e.hurtServer(level(s), p.damageSources().playerAttack(p), 1000);
			return "ok";
		});
		ctx.waitTicks(10);
		boolean dropped = server.computeOnServer(s -> {
			for (ItemEntity it : level(s).getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(16))) {
				if (it.getItem().is(BackroomsItems.WATCHMANS_LANTERN)) {
					it.discard();
					return true;
				}
			}
			return false;
		});
		check(drop.equals("ok") && dropped, "killed by the player, it drops the Watchman's Lantern");
		clear(server);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.WATCHMANS_LANTERN));
		});
		Level1Qa.tp(ctx, world, x0 + 30.5, z0 + 18.5, 90, 20);
		ctx.waitTicks(10);
		int[] glow = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos head = BlockPos.containing(p.getEyePosition());
			int best = 0;
			for (BlockPos c : Lights.cells(level(s))) if (c.distSqr(head) <= 4) best = Math.max(best, level(s).getBrightness(LightLayer.BLOCK, c));
			return new int[] {best, Lights.lit(p.getMainHandItem()) ? 1 : 0};
		});
		check(glow[1] == 1 && glow[0] >= Lights.WATCHMANS_LEVEL, "held open, the lantern lights round its holder at " + glow[0]);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(5);
		Qa.shot(ctx, "night-watchman-3-lantern");
		// the shutter: closed, no light
		server.runOnServer(s -> player(s).getMainHandItem().use(level(s), player(s), InteractionHand.MAIN_HAND));
		ctx.waitTicks(5);
		int shut = server.computeOnServer(s -> {
			BlockPos head = BlockPos.containing(player(s).getEyePosition());
			int best = 0;
			for (BlockPos c : Lights.cells(level(s))) if (c.distSqr(head) <= 4) best = Math.max(best, level(s).getBrightness(LightLayer.BLOCK, c));
			return best;
		});
		check(shut == 0, "with its shutter closed it gives no light (" + shut + ")");

		// ---- its Codex page ----
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.CODEX));
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(1));
		ctx.runOnClient(mc -> CodexTab.select(1, "entities/night_watchman"));
		ctx.getInput().setCursorPos(1500, 1000);
		ctx.waitTicks(5);
		Qa.shot(ctx, "night-watchman-4-codex");
		ctx.setScreen(() -> null);
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		server.runCommand("gamemode creative @a");
	}

	// ---- helpers ----

	private static UUID summon(TestServerContext server, double x, int y, double z, float yaw, int dx, int dz) {
		return server.computeOnServer(s -> {
			NightWatchman w = BackroomsEntities.NIGHT_WATCHMAN.create(level(s), EntitySpawnReason.COMMAND);
			w.setPos(x, y, z);
			w.setYRot(yaw);
			w.setYBodyRot(yaw);
			w.setYHeadRot(yaw);
			w.setPersistenceRequired();
			w.setRound(dx, dz);
			level(s).addFreshEntity(w);
			return w.getUUID();
		});
	}

	private static void clear(TestServerContext server) {
		server.computeOnServer(s -> {
			for (NightWatchman w : level(s).getEntities(BackroomsEntities.NIGHT_WATCHMAN, e -> true)) w.discard();
			for (Burnout b : level(s).getEntities(BackroomsEntities.BURNOUT, e -> true)) b.discard();
			return true;
		});
	}

	private static void discard(TestServerContext server, UUID id) {
		server.computeOnServer(s -> {
			NightWatchman w = get(s, id);
			if (w != null) w.discard();
			return true;
		});
	}

	private static @Nullable NightWatchman get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof NightWatchman w ? w : null;
	}

	private static byte state(TestServerContext server, UUID id) {
		return server.computeOnServer(s -> get(s, id) == null ? (byte) -1 : get(s, id).state());
	}

	private static double dist(TestServerContext server, UUID id) {
		return server.computeOnServer(s -> get(s, id) == null ? -1.0 : get(s, id).distanceTo(player(s)));
	}

	/** Turns the player's camera to its hood. */
	private static void face(ClientGameTestContext ctx, TestServerContext server, UUID id) {
		float[] yp = server.computeOnServer(s -> {
			NightWatchman w = get(s, id);
			ServerPlayer p = player(s);
			if (w == null) return new float[] {p.getYRot(), 0};
			Vec3 to = w.position().add(0, 1.8, 0).subtract(p.getEyePosition());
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
		return s.getLevel(Level1.LEVEL);
	}
}
