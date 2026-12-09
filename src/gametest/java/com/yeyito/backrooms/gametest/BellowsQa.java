package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Bellows;
import com.yeyito.backrooms.entity.Level2Spawner;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Levels;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The Bellows in the running game (BACKROOMS_QA=bellows): the pictures and what only a client shows. Behaviour (the
 * draw, the blast's burns, out of line, the choke, the drop) and natural spawning are headless (BellowsTests). Here:
 * seated at the end of its dead end (picture down the run); a player in its line: the draw reaches the client
 * (picture), then the blast (picture), survived from range; meeting it puts it in the Codex; a pipe patch in its mouth:
 * the choke reaches the client (picture), it dies and drops the air bladder.
 */
final class BellowsQa {
	private BellowsQa() {}

	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "bellows: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		boolean down = server.computeOnServer(s -> player(s).level().dimension() == Level2.LEVEL || Levels.travel(player(s), 2));
		check(down, "down into Level 2");
		if (!down) return;
		poll(ctx, 200, () -> server.computeOnServer(s -> player(s).level().dimension() == Level2.LEVEL));
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(40);
		server.runCommand("difficulty normal");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		clear(server);

		// the nearest dead end with a long run
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		Bellows.Seat seat = server.computeOnServer(s -> {
			Bellows.Seat best = null;
			double bd = Double.MAX_VALUE;
			for (Bellows.Seat t : Bellows.seats(level(s), Level2.layout(level(s)), here[0], here[1], 14)) {
				double d = Math.hypot(t.x() - here[0], t.z() - here[1]);
				if (t.reach() >= 24 && d < bd) {
					bd = d;
					best = t;
				}
			}
			return best;
		});
		check(seat != null, "a dead end with a long run near the arrival");
		if (seat == null) return;
		int fx = STEP[seat.facing()][0], fz = STEP[seat.facing()][1];

		// ---- seated at the end of its run (looked at from down the tunnel) ----
		tp(ctx, world, seat.x() + 0.5 + fx * 7, seat.z() + 0.5 + fz * 7);
		Integer idBox = server.computeOnServer(s -> {
			Bellows b = Bellows.place(level(s), seat);
			return b == null ? null : b.getId();
		});
		check(idBox != null, "it seats in the dead end");
		if (idBox == null) return;
		final int id = idBox;
		lookAtMouth(server, id);
		boolean seen = poll(ctx, 60, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Bellows b && b.idleAnimationState.isStarted()));
		check(seen, "it reaches the client, breathing");
		ctx.waitTicks(20);
		Qa.shot(ctx, "bellows-1-dead-end");

		// ---- in its line: the draw, then the blast, survived from down the run ----
		tp(ctx, world, seat.x() + 0.5 + fx * 12, seat.z() + 0.5 + fz * 12);
		lookAtMouth(server, id);
		server.runCommand("gamemode survival @a");
		boolean draw = poll(ctx, 60, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Bellows b && b.drawAnimationState.isStarted()));
		check(draw, "in its line, the draw reaches the client");
		ctx.waitTicks(40);
		Qa.shot(ctx, "bellows-2-draw");
		boolean blast = poll(ctx, 80, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Bellows b && b.blastAnimationState.isStarted()));
		check(blast, "then the blast reaches the client");
		ctx.waitTicks(4);
		Qa.shot(ctx, "bellows-3-blast");
		boolean burned = poll(ctx, 40, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).hits > 0));
		ctx.waitTicks(20);
		boolean alive = server.computeOnServer(s -> player(s).isAlive());
		check(burned && alive, "the blast catches the player 12 blocks down the run, who lives through it");

		// ---- slack: walk up to it (meeting it puts it in the Codex), stop its mouth with a pipe patch ----
		boolean slack = poll(ctx, 60, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).mode() == Bellows.SPENT_MODE));
		check(slack, "after the blast it hangs slack");
		tp(ctx, world, seat.x() + 0.5 + fx * 2.6, seat.z() + 0.5 + fz * 2.6);
		lookAtMouth(server, id);
		boolean codex = poll(ctx, 60, () -> server.computeOnServer(s -> Codex.has(player(s), "entities/bellows")));
		check(codex, "meeting it adds it to the Codex");
		server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.PIPE_PATCH));
			Bellows b = get(s, id);
			if (b != null) p.interactOn(b, InteractionHand.MAIN_HAND, b.mouth().subtract(b.position()));
			return true;
		});
		boolean choke = poll(ctx, 40, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Bellows b && b.chokeAnimationState.isStarted()));
		check(choke, "a pipe patch in its mouth: the choke reaches the client");
		tp(ctx, world, seat.x() + 0.5 + fx * 5.5, seat.z() + 0.5 + fz * 5.5);
		lookAtMouth(server, id);
		ctx.waitTicks(2);
		Qa.shot(ctx, "bellows-4-choke");
		boolean dead = poll(ctx, Bellows.CHOKE + 60, () -> server.computeOnServer(s -> get(s, id) == null || !get(s, id).isAlive()));
		ctx.waitTicks(10);
		int bladders = server.computeOnServer(s -> {
			int n = 0;
			for (ItemEntity e : level(s).getEntitiesOfClass(ItemEntity.class, new AABB(seat.x() - 6, 0, seat.z() - 6, seat.x() + 7, 8, seat.z() + 7)))
				if (e.getItem().is(BackroomsItems.AIR_BLADDER)) n += e.getItem().getCount();
			return n;
		});
		check(dead && bladders == 1, "choked, it dies and drops its air bladder (" + bladders + ")");

		server.runCommand("gamemode creative @a");
		server.computeOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			for (ItemEntity e : level(s).getEntitiesOfClass(ItemEntity.class, new AABB(seat.x() - 6, 0, seat.z() - 6, seat.x() + 7, 8, seat.z() + 7))) e.discard();
			player(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			return true;
		});
		clear(server);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	// ---- helpers ----

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z) {
		int y = world.getServer().computeOnServer(s -> Level2Spawner.floorY(level(s), (int) Math.floor(x), (int) Math.floor(z)));
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + x + " " + y + " " + z);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	private static void lookAtMouth(TestServerContext server, int id) {
		double[] at = server.computeOnServer(s -> {
			Bellows b = get(s, id);
			return b == null ? null : new double[] {b.mouth().x, b.mouth().y - 0.1, b.mouth().z};
		});
		if (at != null) server.runCommand("execute as @p at @s run tp @s ~ ~ ~ facing " + at[0] + " " + at[1] + " " + at[2]);
	}

	private static void clear(TestServerContext server) {
		server.computeOnServer(s -> {
			for (Bellows b : level(s).getEntities(BackroomsEntities.BELLOWS, e -> true)) b.discard();
			return true;
		});
	}

	private static @Nullable Bellows get(MinecraftServer s, int id) {
		return level(s).getEntity(id) instanceof Bellows b ? b : null;
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level2.LEVEL);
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
}
