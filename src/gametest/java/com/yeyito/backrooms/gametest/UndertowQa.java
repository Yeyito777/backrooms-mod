package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Undertow;
import com.yeyito.backrooms.gametest.server.UndertowTests;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Levels;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;

/**
 * The Undertow in the running game (BACKROOMS_QA=undertow), in a tunnel flooded one deep for the test: the bubbles
 * coming along the water, then held flat under it (the client's own pose and camera under the water), kicking free
 * with the jump key, and the Codex entry. Behaviour, drowning and natural placement are checked headless (UndertowTests).
 */
final class UndertowQa {
	private UndertowQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "undertow: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		boolean down = server.computeOnServer(s -> Levels.travel(player(s), 2) && player(s).level().dimension() == Level2.LEVEL);
		check(down, "down into Level 2");
		if (!down) return;
		ctx.waitTicks(20);
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		server.runCommand("gamerule spawn_mobs false");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		// a stretch of line 2's tunnel, midway: stand at one node, it lies at the next, 8 blocks along
		int[] run = server.computeOnServer(s -> {
			Level2Layout l = Level2.layout(level(s));
			Level2Layout.Sector sec = l.sectorAt(player(s).getBlockX(), player(s).getBlockZ());
			int[][] route = Level2Layout.route(sec, 2);
			int k = route.length / 2;
			return new int[] {route[k][0], route[k][1], route[k + 1][0], route[k + 1][1]};
		});
		float yaw = (float) Math.toDegrees(Math.atan2(-(run[2] - run[0]), run[3] - run[1]));
		Level2Qa.tp(ctx, world, run[0] + 0.5, run[1] + 0.5, yaw, 8);
		List<BlockPos> water = server.computeOnServer(s -> UndertowTests.flood(level(s), Level2.layout(level(s)), run[0], run[1], 14));
		ctx.waitTicks(20);
		UUID id = server.computeOnServer(s -> {
			level(s).getEntities(BackroomsEntities.UNDERTOW, e -> true).forEach(Entity::discard);
			Level2Layout l = Level2.layout(level(s));
			Undertow u = Undertow.place(level(s), new BlockPos(run[2], l.floorY(run[2], run[3]) + 1, run[3]), level(s).getRandom());
			if (u == null) return null;
			u.setPersistenceRequired();
			return u.getUUID();
		});
		check(id != null, "one lies under the water 8 blocks along the tunnel");
		if (id == null) return;
		ctx.waitTicks(10);
		Qa.shot(ctx, "undertow-0-still-water");
		boolean coming = poll(ctx, 400, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).stalking()));
		check(coming, "wading draws it");
		ctx.waitTicks(50);
		Qa.shot(ctx, "undertow-1-bubbles-coming");
		boolean held = poll(ctx, 600, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).holding()));
		check(held, "it grabs and holds the player under");
		ctx.waitTicks(25);
		boolean flat = ctx.computeOnClient(mc -> mc.player.getPose() == Pose.SWIMMING);
		boolean under = ctx.computeOnClient(mc -> mc.player.isUnderWater());
		check(flat, "the client's own player lies flat while held");
		check(under, "the client's camera is under the water");
		Qa.shot(ctx, "undertow-2-held-under");
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/undertow")), "being taken adds it to the Codex");
		// kicking free: the jump key, pressed again and again
		for (int i = 0; i < 12 && server.computeOnServer(s -> Undertow.heldUnder(player(s))); i++) {
			ctx.getInput().holdKey(o -> o.keyJump);
			ctx.waitTicks(3);
			ctx.getInput().releaseKey(o -> o.keyJump);
			ctx.waitTicks(3);
		}
		boolean free = poll(ctx, 60, () -> server.computeOnServer(s -> !Undertow.heldUnder(player(s))));
		check(free, "pressing jump kicks free");
		ctx.waitTicks(30);
		check(ctx.computeOnClient(mc -> mc.player.getPose() != Pose.SWIMMING), "free, the player stands again");
		Qa.shot(ctx, "undertow-3-kicked-free");
		server.computeOnServer(s -> {
			level(s).getEntities(BackroomsEntities.UNDERTOW, e -> true).forEach(Entity::discard);
			player(s).removeAttached(Undertow.HELD);
			UndertowTests.drain(level(s), water);
			return true;
		});
		// the Codex entry: portrait and grid icon
		ctx.runOnClient(mc -> com.yeyito.backrooms.client.inventory.PaperDollScreen.openCodex(mc.player, "entities/undertow"));
		ctx.waitTicks(5);
		String sel = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.yeyito.backrooms.client.inventory.PaperDollScreen doll ? doll.codexSelected() : null);
		check("entities/undertow".equals(sel), "its Codex entry opens (" + sel + ")");
		Qa.shot(ctx, "undertow-4-codex");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level2.LEVEL);
	}

	private static Undertow get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof Undertow u ? u : null;
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}
}
