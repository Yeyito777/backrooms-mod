package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Stowaway;
import com.yeyito.backrooms.gametest.server.StowawayTests;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;

/**
 * The Stowaway in the running game (BACKROOMS_QA=stowaway): a nest by the pallets of a dark district, as a player
 * meets it in the dark (two dull eyes each) and under a light, then the nest bolting from the light. Behaviour and
 * natural nests are checked headless (StowawayTests); this keeps the pictures and the Codex entry.
 */
final class StowawayQa {
	private StowawayQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "stowaway: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		boolean down = server.computeOnServer(s -> Levels.descend(player(s)));
		check(down, "down into Level 1");
		if (!down) return;
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		server.runCommand("gamerule spawn_mobs false");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level1Layout l = Level1.props(seed).layout();
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		int[] d = StowawayTests.darkOpen(l, here[0], here[1], 0);
		check(d != null, "a dark open district near the landing");
		if (d == null) return;
		// go there first so its chunks load, then find a nest spot by a heap
		tp(ctx, world, l, d[0] * 48 + 24.5, d[1] * 48 + 20.5, 0, 0);
		BlockPos spot = server.computeOnServer(s -> StowawayTests.nestIn(level(s), d[0], d[1]));
		check(spot != null, "a nest spot by the pallets");
		if (spot == null) return;
		List<UUID> nest = server.computeOnServer(s -> {
			List<UUID> out = new ArrayList<>();
			level(s).getEntities(BackroomsEntities.STOWAWAY, e -> true).forEach(Entity::discard);
			for (BlockPos n : BlockPos.betweenClosed(spot.offset(-2, 0, -2), spot.offset(2, 0, 2))) {
				if (out.size() >= 3) break;
				if (!Stowaway.nestSpot(level(s), n)) continue;
				Stowaway st = Stowaway.place(level(s), n.immutable(), level(s).getRandom());
				if (st != null) {
					st.setPersistenceRequired();
					st.setNoAi(true);
					out.add(st.getUUID());
				}
			}
			return out;
		});
		check(nest.size() >= 2, "a nest of " + nest.size() + " placed");
		if (nest.isEmpty()) return;

		// stand 4.5 blocks off in front of the first one (it faces out from its heap), looking at it
		double[] view = server.computeOnServer(s -> {
			Stowaway st = get(s, nest.get(0));
			double yaw = Math.toRadians(st.getYRot());
			double fx = -Math.sin(yaw), fz = Math.cos(yaw);
			double px = st.getX() + fx * 4.5, pz = st.getZ() + fz * 4.5;
			return new double[] {px, pz, st.getX(), st.getZ()};
		});
		float yaw = (float) Math.toDegrees(Math.atan2(-(view[2] - view[0]), view[3] - view[1]));
		tp(ctx, world, l, view[0], view[1], yaw, 22);
		ctx.waitTicks(40);
		Qa.shot(ctx, "stowaway-0-nest-dark");
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/stowaway")), "meeting one adds it to the Codex");

		// a light over the nest: the boxes, the flaps up, the knuckles of the folded legs (AI off for the picture)
		BlockPos lamp = server.computeOnServer(s -> {
			BlockPos at = get(s, nest.get(0)).blockPosition().above(2);
			level(s).setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13), 3);
			return at;
		});
		ctx.waitTicks(10);
		Qa.shot(ctx, "stowaway-1-nest-lit");

		// with the light on them they bolt, the whole nest
		server.computeOnServer(s -> {
			for (UUID id : nest) if (get(s, id) != null) get(s, id).setNoAi(false);
			return true;
		});
		boolean bolted = poll(ctx, 40, () -> server.computeOnServer(s -> nest.stream().allMatch(id -> get(s, id) != null && !get(s, id).nested())));
		check(bolted, "under the light the whole nest gets up and runs");
		ctx.waitTicks(8);
		Qa.shot(ctx, "stowaway-2-scatter");
		boolean away = poll(ctx, 600, () -> server.computeOnServer(s -> nest.stream().allMatch(id -> get(s, id) == null
				|| get(s, id).nested() && get(s, id).distanceToSqr(lamp.getX() + 0.5, lamp.getY(), lamp.getZ() + 0.5) > 36)));
		String where = server.computeOnServer(s -> {
			StringBuilder b = new StringBuilder();
			for (UUID id : nest) {
				Stowaway st = get(s, id);
				if (st == null) b.append(" gone");
				else b.append(String.format(" [%s %.1f from the light, light %d, leaving %b, player %.1f]", st.nested() ? "nested" : "running",
						Math.sqrt(st.distanceToSqr(lamp.getX() + 0.5, lamp.getY(), lamp.getZ() + 0.5)), level(s).getMaxLocalRawBrightness(st.blockPosition()),
						st.leaving(), st.distanceTo(player(s))));
				if (st != null && !st.nested()) {
					var nav = st.getNavigation();
					BlockPos at = st.blockPosition();
					b.append(String.format(" {at %.2f %.2f %.2f, in %s, below %s, ground %b, hcol %b, wall %b, nav done %b, path %s, motion %s}",
							st.getX(), st.getY(), st.getZ(), level(s).getBlockState(at).getBlock(), level(s).getBlockState(at.below()).getBlock(),
							st.onGround(), st.horizontalCollision, st.isInWall(), nav.isDone(),
							nav.getPath() == null ? "none" : nav.getPath().getTarget() + " " + nav.getPath().getNextNodeIndex() + "/" + nav.getPath().getNodeCount(),
							st.getDeltaMovement()));
				}
			}
			return b.toString();
		});
		check(away, "they nest again away from the light" + (away ? "" : where));
		server.computeOnServer(s -> {
			level(s).removeBlock(lamp, false);
			level(s).getEntities(BackroomsEntities.STOWAWAY, e -> true).forEach(Entity::discard);
			return true;
		});
		// the Codex entry: portrait and grid icon
		ctx.runOnClient(mc -> com.yeyito.backrooms.client.inventory.PaperDollScreen.openCodex(mc.player, "entities/stowaway"));
		ctx.waitTicks(5);
		String sel = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.yeyito.backrooms.client.inventory.PaperDollScreen doll ? doll.codexSelected() : null);
		check("entities/stowaway".equals(sel), "its Codex entry opens (" + sel + ")");
		Qa.shot(ctx, "stowaway-3-codex");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Layout l, double x, double z, float yaw, float pitch) {
		int y = l.floorY((int) Math.floor(x), (int) Math.floor(z)) + 1;
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 2) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(2);
		}
		return ok.getAsBoolean();
	}

	private static Stowaway get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof Stowaway st ? st : null;
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level1.LEVEL);
	}
}
