package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.Level2Things;
import com.yeyito.backrooms.block.level2.ReliefValveBlock;
import com.yeyito.backrooms.block.level2.ShowerBlock;
import com.yeyito.backrooms.block.level2.SumpPumpBlock;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2DetailStates;
import com.yeyito.backrooms.world.Level2Details;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import com.yeyito.backrooms.world.Levels;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BACKROOMS_QA=level2things: Level 2's details, furnishings and items in the running game (behaviour is checked
 * headless in Level2ThingsTests). A picture of each furnishing and each detail kind where the generator put it, then
 * the fixtures working: a relief valve blowing down, a shower running, a hatch opened onto its cubby, a sump pump
 * draining a flooded stretch, a taped joint, and the steam mask's view through its lenses at a jetting joint.
 */
final class Level2ThingsQa {
	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
	private static final float[] YAW = {90, 180, -90, 0};
	private static final net.minecraft.core.Direction[] DIR = {net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH};

	private Level2ThingsQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "level2things: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamerule spawn_mobs false");
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level2Layout l = new Level2Layout(seed);
		boolean went = server.computeOnServer(s -> Levels.travel(player(s), 2));
		check(went, "travel to Level 2");
		ctx.waitTicks(200);
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});

		// the as-it-plays look first: a stretch near the landing with a detail in it, no help with the light
		Map<Level2Details.Furnishing, int[]> rooms = furnishings(ctx, world, l, here);
		Map<Level2Details.Thing, int[]> at = details(ctx, world, l, here);
		fixtures(ctx, world, l, here, rooms, at);
	}

	/** Each furnishing kind: the nearest node holding it, seen from across the node, night vision on so it shows. */
	private static Map<Level2Details.Furnishing, int[]> furnishings(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, int[] here) {
		Map<Level2Details.Furnishing, int[]> first = new EnumMap<>(Level2Details.Furnishing.class);
		int I0 = Math.floorDiv(here[0], 8), J0 = Math.floorDiv(here[1], 8);
		for (int r = 0; r < 40 && first.size() < Level2Details.Furnishing.values().length - 1; r++)
			for (int dI = -r; dI <= r; dI++) for (int dJ = -r; dJ <= r; dJ++) {
				if (Math.max(Math.abs(dI), Math.abs(dJ)) != r) continue;
				Level2Details.Furnishing f = Level2Details.furnishing(l, I0 + dI, J0 + dJ);
				if (f != Level2Details.Furnishing.NONE) first.putIfAbsent(f, new int[] {I0 + dI, J0 + dJ});
			}
		check(first.size() == Level2Details.Furnishing.values().length - 1, "every furnishing within reach (" + first.keySet() + ")");
		world.getServer().runCommand("effect give @p night_vision infinite 0 true");
		for (var e : first.entrySet()) {
			int I = e.getValue()[0], J = e.getValue()[1];
			int cx = I * 8 + 4, cz = J * 8 + 4;
			int d = Level2Details.blindSide(l, I, J);
			// stand on the open side, two out from the centre, looking at the blind wall
			double sx = cx + 0.5 - STEP[d][0] * 2, sz = cz + 0.5 - STEP[d][1] * 2;
			if (!l.open((int) Math.floor(sx), (int) Math.floor(sz))) { sx = cx + 0.5; sz = cz + 0.5; }
			tp(ctx, world, l, sx, sz, YAW[d], switch (e.getKey()) { case HATCH -> 45; case SHOWERS -> -25; default -> 15; });
			ctx.waitTicks(20);
			Qa.shot(ctx, "level2things-" + e.getKey().name().toLowerCase());
		}
		world.getServer().runCommand("effect clear @p night_vision");
		return first;
	}

	/** Each detail kind in the tunnels: the nearest one, from three blocks off. */
	private static Map<Level2Details.Thing, int[]> details(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, int[] here) {
		Level2Details.Thing[] kinds = {Level2Details.Thing.GATE_VALVE, Level2Details.Thing.RELIEF_VALVE, Level2Details.Thing.FALLEN_PIPE,
				Level2Details.Thing.JUNCTION_BOX, Level2Details.Thing.PUDDLE, Level2Details.Thing.SOOT, Level2Details.Thing.RAG_PILE, Level2Details.Thing.DRAIN_GRATE};
		Map<Level2Details.Thing, int[]> at = new EnumMap<>(Level2Details.Thing.class);
		for (int r = 0; r < 200 && at.size() < kinds.length; r++)
			for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
				for (var p : Level2Details.column(l, here[0] + dx, here[1] + dz)) {
					if (Level2Details.furnishing(l, Math.floorDiv(here[0] + dx, 8), Math.floorDiv(here[1] + dz, 8)) != Level2Details.Furnishing.NONE) continue;
					at.putIfAbsent(p.thing(), new int[] {here[0] + dx, here[1] + dz, p.dy(), p.facing()});
				}
			}
		for (Level2Details.Thing t : kinds) {
			int[] p = at.get(t);
			check(p != null, t + " found near the landing");
			if (p == null) continue;
			BlockState want = Level2DetailStates.state(new Level2Details.Placed(t, p[2], p[3], 0, 0));
			boolean there = world.getServer().computeOnServer(s -> level(s).getBlockState(new BlockPos(p[0], l.floorY(p[0], p[1]) + p[2], p[1])).is(want.getBlock()));
			// a spot back along the tunnel, looking at it (closer under things up on the pipe)
			int back = p[2] >= 3 ? 2 : 3;
			double bx = p[0] + 0.5, bz = p[1] + 0.5;
			float yaw = 0;
			for (int d = 0; d < 4; d++) {
				int x = p[0] + STEP[d][0] * back, z = p[1] + STEP[d][1] * back;
				if (l.open(x, z) && l.open(p[0] + STEP[d][0], p[1] + STEP[d][1])) { bx = x + 0.5; bz = z + 0.5; yaw = YAW[d ^ 2]; break; }
			}
			tp(ctx, world, l, bx, bz, yaw, p[2] == 0 ? 40 : p[2] >= 3 ? -40 : 10);
			ctx.waitTicks(20);
			check(there, t + " generated at " + p[0] + ", " + p[1]);
			world.getServer().runCommand("effect give @p night_vision infinite 0 true");
			ctx.waitTicks(5);
			Qa.shot(ctx, "level2things-detail-" + t.name().toLowerCase());
			world.getServer().runCommand("effect clear @p night_vision");
		}
		return at;
	}

	/** The generated fixtures doing their thing: a jetting joint bare and through the mask, tape on it, the nearest relief valve blowing, a shower room's shower running, a pump set's pump draining its flooded room. */
	private static void fixtures(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, int[] here,
			Map<Level2Details.Furnishing, int[]> rooms, Map<Level2Details.Thing, int[]> at) {
		var server = world.getServer();
		Level2Layout.Sector s = l.sectorAt(here[0], here[1]);
		// a live line's joint: the steam mask's view of it jetting
		Level2Layout.Leak leak = s.leaks.get(0);
		BlockPos joint = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
		check(server.computeOnServer(sv -> level(sv).getBlockState(joint).getBlock() instanceof CrackedJointBlock), "a cracked joint at the sector's first leak");
		server.runOnServer(sv -> Level2Pressure.get(level(sv)).set(s, leak.line(), true, Level2Pressure.FULL));
		double lx = leak.x() + 0.5 + (leak.alongX() ? 3 : 0), lz = leak.z() + 0.5 + (leak.alongX() ? 0 : 3);
		tp(ctx, world, l, lx, lz, leak.alongX() ? 90 : 180, -10);
		server.runCommand("effect give @p night_vision infinite 0 true");
		long phase = server.computeOnServer(sv -> (level(sv).getGameTime() + leak.phase()) % Level2Pressure.CYCLE);
		ctx.waitTicks((int) ((Level2Pressure.JET + 10 - phase + 2 * Level2Pressure.CYCLE) % Level2Pressure.CYCLE));
		Qa.shot(ctx, "level2things-jet-bare");
		server.runCommand("item replace entity @p armor.head with backrooms:steam_mask");
		ctx.waitTicks(Level2Pressure.CYCLE);
		// the lenses are a camera overlay, drawn with the HUD
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(2);
		Qa.shot(ctx, "level2things-jet-mask");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		server.runCommand("item replace entity @p armor.head with air");
		// tape on it
		server.runOnServer(sv -> level(sv).setBlock(joint, level(sv).getBlockState(joint).setValue(CrackedJointBlock.TAPED, true).setValue(CrackedJointBlock.LIVE, false), Block.UPDATE_ALL));
		tp(ctx, world, l, leak.x() + 0.5 + (leak.alongX() ? 0 : 1), leak.z() + 0.5 + (leak.alongX() ? 1 : 0), leak.alongX() ? 180 : 90, -50);
		ctx.waitTicks(10);
		Qa.shot(ctx, "level2things-joint-taped");
		check(server.computeOnServer(sv -> CrackedJointBlock.sealed(level(sv).getBlockState(joint))), "the taped joint is sealed");

		// the nearest generated relief valve, its line brought up, the cord pulled
		int[] rv = at.get(Level2Details.Thing.RELIEF_VALVE);
		if (rv != null) {
			BlockPos v = new BlockPos(rv[0], l.floorY(rv[0], rv[1]) + rv[2], rv[1]);
			Level2Layout.Sector vs = l.sectorAt(rv[0], rv[1]);
			BlockState st = server.computeOnServer(sv -> level(sv).getBlockState(v));
			check(st.getBlock() instanceof ReliefValveBlock, "a relief valve where the generator put it");
			if (st.getBlock() instanceof ReliefValveBlock) {
				int line = Level2Pressure.lineOfColour(vs, st.getValue(com.yeyito.backrooms.block.level2.LineColour.LINES).ordinal());
				server.runOnServer(sv -> Level2Pressure.get(level(sv)).set(vs, line, true, Level2Pressure.FULL));
				net.minecraft.core.Direction f = st.getValue(ReliefValveBlock.FACING);
				// across the tunnel from it, looking back
				tp(ctx, world, l, v.getX() + 0.5 + f.getStepX() * 1.6, v.getZ() + 0.5 + f.getStepZ() * 1.6, f.getOpposite().toYRot(), 10);
				Qa.shot(ctx, "level2things-relief-valve");
				boolean blew = server.computeOnServer(sv -> ReliefValveBlock.pull(level(sv), v, st));
				ctx.waitTicks(8);
				Qa.shot(ctx, "level2things-relief-blowing");
				check(blew && server.computeOnServer(sv -> Level2Pressure.venting(level(sv), vs, line)), "the relief valve vents its line");
			}
		}

		// a shower room: the nearest shower started
		int[] sr = rooms.get(Level2Details.Furnishing.SHOWERS);
		BlockPos sh = sr == null ? null : find(world, l, sr, Level2Things.SHOWER);
		check(sh != null, "a shower in the shower room");
		if (sh != null) {
			BlockState ss = server.computeOnServer(sv -> level(sv).getBlockState(sh));
			net.minecraft.core.Direction f = ss.getValue(ShowerBlock.FACING);
			server.runOnServer(sv -> ShowerBlock.start(level(sv), sh, ss));
			tp(ctx, world, l, sh.getX() + 0.5 + f.getStepX() * 2.5, sh.getZ() + 0.5 + f.getStepZ() * 2.5, f.getOpposite().toYRot(), -15);
			ctx.waitTicks(30);
			Qa.shot(ctx, "level2things-shower-running");
			check(server.computeOnServer(sv -> level(sv).getBlockState(sh).getValue(ShowerBlock.RUNNING) > 0), "the shower runs");
		}

		// a pump set's room flooded ankle deep, then the cord pulled
		int[] pr = rooms.get(Level2Details.Furnishing.PUMP_SET);
		BlockPos pump = pr == null ? null : find(world, l, pr, Level2Things.SUMP_PUMP);
		check(pump != null, "a sump pump in the pump room");
		if (pump != null) {
			int cx = pr[0] * 8 + 4, cz = pr[1] * 8 + 4;
			server.runOnServer(sv -> {
				ServerLevel lv = level(sv);
				for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
					BlockPos w = new BlockPos(cx + dx, l.floorY(cx + dx, cz + dz) + 1, cz + dz);
					if (lv.getBlockState(w).isAir() && l.open(w.getX(), w.getZ())) lv.setBlock(w, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
				}
			});
			int d = Level2Details.blindSide(l, pr[0], pr[1]);
			double sx = cx + 0.5 - STEP[d][0] * 1.5, sz = cz + 0.5 - STEP[d][1] * 1.5;
			tp(ctx, world, l, sx, sz, YAW[d], 30);
			ctx.waitTicks(20);
			Qa.shot(ctx, "level2things-pump-flooded");
			int before = server.computeOnServer(sv -> SumpPumpBlock.reach(level(sv), pump).size());
			server.runOnServer(sv -> SumpPumpBlock.pull(level(sv), pump, level(sv).getBlockState(pump), true));
			ctx.waitTicks(240);
			int after = server.computeOnServer(sv -> SumpPumpBlock.reach(level(sv), pump).size());
			Qa.shot(ctx, "level2things-pump-drained");
			check(before > 0 && after == 0, "the pump drains its room (" + before + " -> " + after + ")");
		}
		server.runCommand("effect clear @p night_vision");
		// the items in the hotbar
		String[] items = {"pipe_wrench", "rag", "wet_rag", "plumbers_tape", "pressure_gauge", "heat_suit", "steam_mask", "portable_valve_handle", "master_valve_key"};
		for (int i = 0; i < items.length; i++) server.runCommand("item replace entity @p hotbar." + i + " with backrooms:" + items[i]);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(10);
		Qa.shot(ctx, "level2things-hotbar");
	}

	/** The block of kind {@code b} in node (I, J), searched floor to ceiling round its centre, or null. */
	private static BlockPos find(TestSingleplayerContext world, Level2Layout l, int[] node, Block b) {
		int cx = node[0] * 8 + 4, cz = node[1] * 8 + 4;
		return world.getServer().computeOnServer(sv -> {
			for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
				int fy = l.floorY(cx + dx, cz + dz);
				for (int y = fy; y <= fy + 4; y++) {
					BlockPos p = new BlockPos(cx + dx, y, cz + dz);
					if (level(sv).getBlockState(p).is(b)) return p;
				}
			}
			return null;
		});
	}

	/** Stand on the floor at (x, z): Level 2's floor height varies by region now. */
	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, double x, double z, float yaw, float pitch) {
		int y = l.floorY((int) Math.floor(x), (int) Math.floor(z)) + 1;
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level2.LEVEL);
	}
}
