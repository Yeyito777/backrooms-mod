package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.GaugePanelBlock;
import com.yeyito.backrooms.block.level2.KeyCageBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.PressureDoorBlock;
import com.yeyito.backrooms.client.level.KnownExits;
import com.yeyito.backrooms.client.level.WakingScreen;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Boiler;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Loot;
import com.yeyito.backrooms.world.Level2Pressure;
import com.yeyito.backrooms.world.Levels;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=level2: Level 2 in the running game. Coming down from Level 1 lands you at a lift landing whose crate
 * holds a valve key and patches; the tunnels hum and rumble; a live line's cracked joint hisses, then jets steam that
 * scalds; a pipe patch seals it; a valve key turns lines live and dead; with all three lines full the boiler room's
 * door lifts and the key cage opens; the Key to the Exit on the boiler room's exit door gets you out.
 */
final class Level2Qa {
	private static final int[] YAW = {90, 180, -90, 0};
	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};

	private Level2Qa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> {
			try (var files = java.nio.file.Files.walk(mc.gameDirectory.toPath().resolve("backrooms").resolve("exits"))) {
				files.filter(java.nio.file.Files::isRegularFile).forEach(f -> f.toFile().delete());
			} catch (java.io.IOException ignored) {
			}
		});
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty easy");
		world.getServer().runCommand("gamerule spawn_mobs false");
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level2Layout l = new Level2Layout(seed);
		try {
			arrive(ctx, world, l);
			ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
			Level2Layout.Sector s = l.sectorAt(here(world)[0], here(world)[1]);
			views(ctx, world, l, s);
			leak(ctx, world, l, s);
			boilerShut(ctx, world, s);
			valves(ctx, world, s);
			boiler(ctx, world, s);
			KnockerQa.run(ctx, world, l, l.sectorAt(here(world)[0], here(world)[1]));
		} catch (Throwable t) {
			ClickQa.check(false, "level2: threw " + t);
			t.printStackTrace();
		} finally {
			ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		}
	}

	// ---- arriving ----

	private static void arrive(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l) {
		int[] from = here(world);
		boolean went = world.getServer().computeOnServer(s -> Levels.travel(player(s), 2));
		ClickQa.check(went, "level2: Levels.travel(2) takes a player down into Level 2");
		boolean in = poll(ctx, 200, () -> world.getServer().computeOnServer(s -> player(s).level().dimension() == Level2.LEVEL));
		ClickQa.check(in, "level2: the player is in backrooms:level_2");
		poll(ctx, 400, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null || !(mc.gui.screen() instanceof WakingScreen)));
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(120);
		int[] spot = l.sectorAt(from[0], from[1]).landingSpot();
		int[] at = here(world);
		ClickQa.check(at[0] == spot[0] && at[1] == spot[1], "level2: arrival at the landing of the sector under the column left (" + at[0] + "," + at[1] + " vs " + spot[0] + "," + spot[1] + ")");
		boolean footing = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos feet = p.blockPosition();
			return p.level().getBlockState(feet).isAir() && p.level().getBlockState(feet.above()).isAir() && !p.level().getBlockState(feet.below()).isAir();
		});
		ClickQa.check(footing, "level2: the landing is open with a floor underfoot");
		ClickQa.check(world.getServer().computeOnServer(s -> Run.deepest(player(s))) >= 2, "level2: the run records level 2 reached");
		String loop = ctx.computeOnClient(mc -> {
			var sound = mc.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, mc.player.position()).loop();
			return sound.isPresent() ? sound.get().value().location().toString() : "none";
		});
		ClickQa.check(loop.equals(Level2.RUMBLE_ID.toString()), "level2: the ambient loop is the rumble (" + loop + ")");
		ClickQa.check(Vitals.thirstScale(Level2.LEVEL) == Level2.THIRST_SCALE, "level2: thirst drains " + Level2.THIRST_SCALE + "x here");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		Qa.shot(ctx, "level2-0-landing");
		tp(ctx, world, spot[0] + 0.5, spot[1] + 0.5, spot[2] + 180, 5);
		Qa.shot(ctx, "level2-1-lift-gate");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });

		// the landing's crate: a valve key and patches, always
		Level2Layout.Sector sec = l.sectorAt(spot[0], spot[1]);
		BlockPos crate = null;
		for (int dx = -4; dx <= 4 && crate == null; dx++) for (int dz = -4; dz <= 4 && crate == null; dz++) {
			int[] st = l.storage(spot[0] + dx, spot[1] + dz);
			if (st != null && st[2] == Level2Loot.LANDING) crate = new BlockPos(spot[0] + dx, Level2Layout.FLOOR_Y + 1, spot[1] + dz);
		}
		ClickQa.check(crate != null, "level2: a crate stands at the landing (sector " + sec.sx + "," + sec.sz + ")");
		if (crate != null) {
			BlockPos c = crate;
			String held = world.getServer().computeOnServer(s -> {
				ServerLevel lv = s.getLevel(Level2.LEVEL);
				if (!(lv.getBlockEntity(c) instanceof StorageBlockEntity box)) return "no container at " + c;
				box.unpackLootTable(player(s));
				boolean key = false;
				int patches = 0;
				for (int i = 0; i < box.getContainerSize(); i++) {
					ItemStack it = box.getItem(i);
					if (it.is(BackroomsItems.VALVE_KEY)) key = true;
					if (it.is(BackroomsItems.PIPE_PATCH)) patches += it.getCount();
				}
				return key && patches >= 2 ? null : "key " + key + ", patches " + patches;
			});
			ClickQa.check(held == null, "level2: the landing crate holds a valve key and 2+ pipe patches" + (held == null ? "" : " (" + held + ")"));
		}
	}

	// ---- looking around ----

	private static void views(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, Level2Layout.Sector s) {
		// down a line's tunnel: stand on its pipe two nodes out from the inlet, looking along it
		Level2Layout.Line line = s.lines[0];
		int[] in = Level2Boiler.inlet(s, line);
		int[] out = STEP[line.side];
		int x = in[0] + out[0] * 6, z = in[1] + out[1] * 6;
		tp(ctx, world, x + 0.5, z + 0.5, YAW[line.side ^ 2], 0);
		Qa.shot(ctx, "level2-2-inlet");
		for (Level2Layout.Line ln : s.lines) {
			int[] f = STEP[ln.valveFacing];
			tp(ctx, world, ln.valveX + f[0] * 2 + 0.5, ln.valveZ + f[1] * 2 + 0.5, YAW[ln.valveFacing ^ 2], 15);
			Qa.shot(ctx, "level2-3-valve-" + ln.colour);
			if (ln == s.lines[0]) {
				tp(ctx, world, ln.valveX + f[0] * 2 + 0.5, ln.valveZ + f[1] * 2 + 0.5, YAW[ln.valveFacing], 0);
				Qa.shot(ctx, "level2-3-valve-room-out");
			}
		}
	}

	// ---- a cracked joint ----

	private static void leak(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, Level2Layout.Sector s) {
		int li = -1;
		for (int i = 0; i < 3; i++) if (s.lines[i].startsLive && hasLeak(s, i)) li = i;
		ClickQa.check(li >= 0, "level2: a line starts live and has cracked joints");
		if (li < 0) return;
		Level2Layout.Leak leak = null;
		for (Level2Layout.Leak k : s.leaks) if (k.line() == li) { leak = k; break; }
		Level2Layout.Leak lk = leak;
		BlockPos pos = new BlockPos(lk.x(), Level2Layout.PIPE_Y, lk.z());
		double sx = lk.alongX() ? lk.x() - 2.5 : lk.x() + 0.5, sz = lk.alongX() ? lk.z() + 0.5 : lk.z() - 2.5;
		tp(ctx, world, sx, sz, lk.alongX() ? -90 : 0, -10);
		boolean live = poll(ctx, 60, () -> state(world, pos).is(Level2Blocks.CRACKED_JOINT) && state(world, pos).getValue(CrackedJointBlock.LIVE));
		ClickQa.check(live, "level2: the live line's cracked joint is live");
		// wait for the hiss, then the jet
		waitPhase(ctx, world, lk, 4);
		Qa.shot(ctx, "level2-4-joint-hiss");
		waitPhase(ctx, world, lk, Level2Pressure.JET + 12);
		Qa.shot(ctx, "level2-5-joint-jet");
		// step into the curtain mid-jet
		waitPhase(ctx, world, lk, Level2Pressure.JET + 2);
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + (lk.x() + 0.5) + " " + (Level2Layout.FLOOR_Y + 1) + " " + (lk.z() + 0.5));
		ctx.waitTicks(14);
		String src = world.getServer().computeOnServer(s2 -> {
			var d = player(s2).getLastDamageSource();
			return d == null ? "none" : d.typeHolder().unwrapKey().map(k -> k.identifier().toString()).orElse("?");
		});
		ClickQa.check(src.equals("backrooms:scalded"), "level2: standing in the jet scalds (last damage " + src + ")");
		ClickQa.check(world.getServer().computeOnServer(s2 -> player(s2).isAlive()), "level2: one jet doesn't kill from full health");
		tp(ctx, world, sx, sz, lk.alongX() ? -90 : 0, -10);
		world.getServer().runCommand("effect give @p instant_health 1 3 true");

		// a patch seals it for good
		world.getServer().runCommand("item replace entity @p weapon.mainhand with backrooms:pipe_patch 2");
		ctx.waitTicks(5);
		tp(ctx, world, lk.alongX() ? lk.x() - 1.5 : lk.x() + 0.5, lk.alongX() ? lk.z() + 0.5 : lk.z() - 1.5, lk.alongX() ? -90 : 0, -40);
		use(ctx, pos);
		boolean patched = poll(ctx, 20, () -> state(world, pos).getValue(CrackedJointBlock.PATCHED) && !state(world, pos).getValue(CrackedJointBlock.LIVE));
		ClickQa.check(patched, "level2: a pipe patch seals the joint");
		ClickQa.check(world.getServer().computeOnServer(s2 -> player(s2).getMainHandItem().getCount()) == 1, "level2: the patch is used up");
		ctx.waitTicks(Level2Pressure.CYCLE);
		ClickQa.check(!state(world, pos).getValue(CrackedJointBlock.LIVE), "level2: the patched joint stays quiet through a cycle");
		tp(ctx, world, sx, sz, lk.alongX() ? -90 : 0, -10);
		Qa.shot(ctx, "level2-6-joint-patched");
	}

	private static boolean hasLeak(Level2Layout.Sector s, int line) {
		for (Level2Layout.Leak k : s.leaks) if (k.line() == line) return true;
		return false;
	}

	private static void waitPhase(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout.Leak leak, int phase) {
		long time = world.getServer().computeOnServer(s -> s.getLevel(Level2.LEVEL).getGameTime());
		int now = (int) ((time + leak.phase()) % Level2Pressure.CYCLE);
		int wait = Math.floorMod(phase - now, Level2Pressure.CYCLE);
		if (wait > 0) ctx.waitTicks(wait);
	}

	// ---- the boiler room, shut ----

	private static void boilerShut(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout.Sector s) {
		Level2Layout.Door door = boilerDoor(s);
		int[] in = STEP[s.doorSide ^ 2];
		tp(ctx, world, door.x() - in[0] * 4 + 0.5, door.z() - in[1] * 4 + 0.5, YAW[s.doorSide ^ 2], 0);
		ctx.waitTicks(30);
		BlockPos centre = new BlockPos(door.x(), Level2Layout.FLOOR_Y + 1, door.z());
		ClickQa.check(state(world, centre).is(Level2Blocks.PRESSURE_DOOR) && state(world, centre).getValue(PressureDoorBlock.LIFT) == 0,
				"level2: the boiler room's door is shut while a line is dead");
		Qa.shot(ctx, "level2-7-boiler-door-shut");
		boolean listed = poll(ctx, 200, () -> ctx.computeOnClient(mc -> KnownExits.rows(mc.level.dimension().identifier()).stream().anyMatch(e -> e.name().equals("Boiler room"))));
		ClickQa.check(listed, "level2: the Level tab lists the boiler room once its door has been seen");
	}

	private static Level2Layout.Door boilerDoor(Level2Layout.Sector s) {
		for (Level2Layout.Door d : s.doors) if (d.line() < 0) return d;
		throw new AssertionError("no boiler door");
	}

	// ---- valves ----

	private static void valves(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout.Sector s) {
		world.getServer().runCommand("item replace entity @p weapon.mainhand with backrooms:valve_key");
		ctx.waitTicks(5);
		// bare hands can't shift a wheel; turning a live line off and on again works; then every line goes live
		for (int i = 0; i < 3; i++) {
			Level2Layout.Line ln = s.lines[i];
			int[] f = STEP[ln.valveFacing];
			tp(ctx, world, ln.valveX + f[0] * 2 + 0.5, ln.valveZ + f[1] * 2 + 0.5, YAW[ln.valveFacing ^ 2], 20);
			BlockPos valve = new BlockPos(ln.valveX, Level2Layout.PIPE_Y - 1, ln.valveZ);
			ClickQa.check(state(world, valve).is(Level2Blocks.VALVE_WHEEL), "level2: line " + i + "'s valve wheel stands where the layout says");
			int li = i;
			boolean was = live(world, s, li);
			use(ctx, valve);
			ClickQa.check(live(world, s, li) != was, "level2: a valve key turns line " + i + (was ? " dead" : " live"));
			if (was) {
				boolean drained = poll(ctx, 80, () -> pressure(world, s, li) == 0);
				ClickQa.check(drained, "level2: a dead line's pressure falls to nothing");
				use(ctx, valve);
				ClickQa.check(live(world, s, li), "level2: and back live");
			}
		}
		for (int i = 0; i < 3; i++) {
			int li = i;
			ClickQa.check(poll(ctx, 100, () -> pressure(world, s, li) == Level2Pressure.FULL), "level2: line " + i + " comes up to full pressure");
		}
	}

	// ---- the boiler room, open ----

	private static void boiler(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout.Sector s) {
		Level2Layout.Door door = boilerDoor(s);
		int[] in = STEP[s.doorSide ^ 2];
		tp(ctx, world, door.x() - in[0] * 4 + 0.5, door.z() - in[1] * 4 + 0.5, YAW[s.doorSide ^ 2], 0);
		BlockPos centre = new BlockPos(door.x(), Level2Layout.FLOOR_Y + 1, door.z());
		boolean open = poll(ctx, 120, () -> state(world, centre).getValue(PressureDoorBlock.LIFT) == 3);
		ClickQa.check(open, "level2: with all three lines full the boiler room's door lifts");
		boolean needles = true;
		for (int[] g : s.gauges) {
			BlockState st = state(world, new BlockPos(g[0], Level2Layout.FLOOR_Y + 2, g[1]));
			needles &= st.is(Level2Blocks.GAUGE_PANEL) && st.getValue(GaugePanelBlock.RED) == 4 && st.getValue(GaugePanelBlock.YELLOW) == 4 && st.getValue(GaugePanelBlock.BLUE) == 4;
		}
		ClickQa.check(needles, "level2: the door's gauges read full on all three lines");
		Qa.shot(ctx, "level2-8-boiler-door-open");

		int[] cage = s.cage();
		int east = Level2Boiler.facing(s, Level2Layout.EAST);
		int[] stand = Level2Boiler.toWorld(s, Level2Boiler.CAGE_X - 3, Level2Boiler.CAGE_Z);
		tp(ctx, world, stand[0] + 0.5, stand[1] + 0.5, YAW[east], 10);
		ctx.waitTicks(20);
		Qa.shot(ctx, "level2-9-boiler-room");
		BlockPos cagePos = new BlockPos(cage[0], Level2Layout.FLOOR_Y + 1, cage[1]);
		boolean unlatched = poll(ctx, 60, () -> state(world, cagePos).getValue(KeyCageBlock.STATE) == KeyCageBlock.State.OPEN);
		ClickQa.check(unlatched, "level2: at full pressure the key cage's latch blows");
		int[] near = Level2Boiler.toWorld(s, Level2Boiler.CAGE_X - 2, Level2Boiler.CAGE_Z);
		tp(ctx, world, near[0] + 0.5, near[1] + 0.5, YAW[east], 35);
		Qa.shot(ctx, "level2-10-key-cage");
		world.getServer().runCommand("item replace entity @p weapon.mainhand with air");
		ctx.waitTicks(3);
		use(ctx, cagePos);
		boolean key = world.getServer().computeOnServer(srv -> player(srv).getInventory().contains(new ItemStack(BackroomsItems.EXIT_KEY)));
		ClickQa.check(key, "level2: the cage gives the Key to the Exit");
		ClickQa.check(state(world, cagePos).getValue(KeyCageBlock.STATE) == KeyCageBlock.State.EMPTY, "level2: and stays empty");
		int[] back = Level2Boiler.toWorld(s, Level2Boiler.EXIT_X - 2, Level2Boiler.EXIT_Z);
		int[] exit = Level2Boiler.toWorld(s, Level2Boiler.EXIT_X, Level2Boiler.EXIT_Z);
		tp(ctx, world, back[0] + 0.5, back[1] + 0.5, YAW[east], 10);
		Qa.shot(ctx, "level2-11-exit-door");
		world.getServer().runCommand("clear @p backrooms:exit_key");
		world.getServer().runCommand("item replace entity @p weapon.mainhand with backrooms:exit_key");
		ctx.waitTicks(5);
		use(ctx, new BlockPos(exit[0], Level2Layout.FLOOR_Y + 1, exit[1]));
		boolean out = poll(ctx, 40, () -> world.getServer().computeOnServer(srv -> Run.escaped(player(srv))));
		ClickQa.check(out, "level2: the Key to the Exit on the boiler room's door gets you out");
		world.getServer().runOnServer(srv -> {
			ServerPlayer p = player(srv);
			p.setAttached(Run.ESCAPED, 0);
			p.getAbilities().invulnerable = false;
			p.onUpdateAbilities();
		});
		ctx.waitTicks(10);
		ctx.setScreen(() -> null);
	}

	// ---- helpers ----

	private static boolean live(TestSingleplayerContext world, Level2Layout.Sector s, int line) {
		return world.getServer().computeOnServer(srv -> Level2Pressure.get(srv.getLevel(Level2.LEVEL)).live(s, line));
	}

	private static int pressure(TestSingleplayerContext world, Level2Layout.Sector s, int line) {
		return world.getServer().computeOnServer(srv -> Level2Pressure.get(srv.getLevel(Level2.LEVEL)).pressure(s, line));
	}

	private static BlockState state(TestSingleplayerContext world, BlockPos pos) {
		return world.getServer().computeOnServer(s -> s.getLevel(Level2.LEVEL).getBlockState(pos));
	}

	private static int[] here(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
	}

	private static void use(ClientGameTestContext ctx, BlockPos pos) {
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
		ctx.waitTicks(10);
	}

	/** Only the Knocker part, after arriving (BACKROOMS_QA=knocker). */
	static void runKnocker(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("gamerule spawn_mobs false");
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level2Layout l = new Level2Layout(seed);
		try {
			arrive(ctx, world, l);
			KnockerQa.run(ctx, world, l, l.sectorAt(here(world)[0], here(world)[1]));
		} catch (Throwable t) {
			ClickQa.check(false, "knocker: threw " + t);
			t.printStackTrace();
		} finally {
			ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		}
	}

	static void tpQuick(TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + x + " " + (Level2Layout.FLOOR_Y + 1) + " " + z + " " + yaw + " " + pitch);
	}

	static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + x + " " + (Level2Layout.FLOOR_Y + 1) + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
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
