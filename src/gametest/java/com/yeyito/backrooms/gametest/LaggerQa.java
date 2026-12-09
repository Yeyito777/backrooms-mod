package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Lagger;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import com.yeyito.backrooms.world.Levels;
import java.util.ArrayList;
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

/**
 * The Lagger in the running game (BACKROOMS_QA=lagger): three hanging under a live line's pipe, seen from the tunnel
 * floor; the line shut and them dropping to the floor. Behaviour and natural placement are checked headless
 * (LaggerTests); this keeps the pictures and the Codex entry.
 */
final class LaggerQa {
	private LaggerQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "lagger: " + what);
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
		// a straight run of line 0's pipe: four cells along a route edge, midway, the line live
		int[] run = server.computeOnServer(s -> {
			ServerLevel level = level(s);
			Level2Layout l = Level2Pressure.layout(level);
			Level2Layout.Sector sec = l.sectorAt(player(s).getBlockX(), player(s).getBlockZ());
			Level2Pressure p = Level2Pressure.get(level);
			for (int i = 0; i < 3; i++) p.set(sec, i, i == 0, i == 0 ? Level2Pressure.FULL : 0);
			int[][] route = Level2Layout.route(sec, 0);
			int k = route.length / 2;
			int ax = Integer.signum(route[k + 1][0] - route[k][0]), az = Integer.signum(route[k + 1][1] - route[k][1]);
			return new int[] {route[k][0] + ax * 2, route[k][1] + az * 2, ax, az};
		});
		// stand back along the tunnel so its chunks load
		Level2Qa.tp(ctx, world, run[0] - run[2] * 3 + 0.5, run[1] - run[3] * 3 + 0.5, 0, 0);
		List<UUID> hung = server.computeOnServer(s -> {
			ServerLevel level = level(s);
			level.getEntities(BackroomsEntities.LAGGER, e -> true).forEach(Entity::discard);
			List<UUID> out = new ArrayList<>();
			for (int t : new int[] {1, 3, 4}) {
				BlockPos pipe = Lagger.pipeIn(level, run[0] + run[2] * t, run[1] + run[3] * t);
				Lagger g = pipe == null ? null : Lagger.place(level, pipe, level.getRandom());
				if (g != null) {
					g.setPersistenceRequired();
					g.setNoAi(true);
					out.add(g.getUUID());
				}
			}
			return out;
		});
		check(hung.size() == 3, "three hung under the live pipe (" + hung.size() + ")");
		if (hung.isEmpty()) return;
		// looking along the tunnel and up at them
		float yaw = (float) Math.toDegrees(Math.atan2(-run[2], run[3]));
		Level2Qa.tp(ctx, world, run[0] - run[2] * 1.5 + 0.5, run[1] - run[3] * 1.5 + 0.5, yaw, -30);
		ctx.waitTicks(30);
		Qa.shot(ctx, "lagger-0-hanging");
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/lagger")), "meeting one adds it to the Codex");
		// right under the first one
		Level2Qa.tp(ctx, world, run[0] + run[2] * 0.2 + 0.5, run[1] + run[3] * 0.2 + 0.5, yaw, -70);
		ctx.waitTicks(10);
		Qa.shot(ctx, "lagger-1-under");

		// the line shut: they peel off and drop
		server.computeOnServer(s -> {
			for (UUID id : hung) if (get(s, id) != null) get(s, id).setNoAi(false);
			ServerLevel level = level(s);
			Level2Layout l = Level2Pressure.layout(level);
			Level2Layout.Sector sec = l.sectorAt(run[0], run[1]);
			Level2Pressure.get(level).set(sec, 0, false, Level2Pressure.FULL);
			return true;
		});
		Level2Qa.tp(ctx, world, run[0] - run[2] * 2.5 + 0.5, run[1] - run[3] * 2.5 + 0.5, yaw, -12);
		boolean peeling = poll(ctx, 200, () -> server.computeOnServer(s -> hung.stream().anyMatch(id -> get(s, id) != null && get(s, id).letGos > 0)));
		check(peeling, "with the line shut they let go");
		ctx.waitTicks(6);
		Qa.shot(ctx, "lagger-2-peeling");
		boolean dropped = poll(ctx, 200, () -> server.computeOnServer(s -> hung.stream().allMatch(id -> get(s, id) == null || get(s, id).fallen() && get(s, id).onGround())));
		check(dropped, "they drop to the floor");
		Level2Qa.tp(ctx, world, run[0] - run[2] * 2.5 + 0.5, run[1] - run[3] * 2.5 + 0.5, yaw, 30);
		ctx.waitTicks(10);
		Qa.shot(ctx, "lagger-3-dropped");
		server.computeOnServer(s -> {
			level(s).getEntities(BackroomsEntities.LAGGER, e -> true).forEach(Entity::discard);
			ServerLevel level = level(s);
			Level2Layout.Sector sec = Level2Pressure.layout(level).sectorAt(run[0], run[1]);
			for (int i = 0; i < 3; i++) Level2Pressure.get(level).set(sec, i, sec.lines[i].startsLive, sec.lines[i].startsLive ? Level2Pressure.FULL : 0);
			return true;
		});
		// the Codex entry: portrait and grid icon
		ctx.runOnClient(mc -> com.yeyito.backrooms.client.inventory.PaperDollScreen.openCodex(mc.player, "entities/lagger"));
		ctx.waitTicks(5);
		String sel = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.yeyito.backrooms.client.inventory.PaperDollScreen doll ? doll.codexSelected() : null);
		check("entities/lagger".equals(sel), "its Codex entry opens (" + sel + ")");
		Qa.shot(ctx, "lagger-4-codex");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level2.LEVEL);
	}

	private static Lagger get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof Lagger g ? g : null;
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}
}
