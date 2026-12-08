package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.curio.TimeStopFx;
import com.yeyito.backrooms.client.curio.WalkieFx;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.curio.Backpack;
import com.yeyito.backrooms.curio.NoclipCompass;
import com.yeyito.backrooms.curio.Walkie;
import com.yeyito.backrooms.world.Level0ExitFinder;
import com.yeyito.backrooms.world.Level0Landmarks;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Levels;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import com.yeyito.backrooms.curio.Charms;
import com.yeyito.backrooms.curio.TimeStop;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * BACKROOMS_QA=curios: the curios do what they say in the running game. Charm slot (a worn totem saves a lethal
 * hit, Echo Shard slows sanity loss, Heart of the Sea slows breath loss); the Stopped Clock freezes creatures for
 * its duration, then lets them go, with its cooldown on the clock; the Noclip Compass points at the nearest exit in
 * the layout and spins without one; the Walkie-Talkie's static rises as a Sop comes closer; the Backpack's 13 x 7 grid
 * holds items on the backpack through taking it off, putting it on and a relog; a Crafting Backpack is made at a
 * crafting table (not from a backpack with things in it), and worn it opens the inventory as a workbench.
 */
final class CuriosQa {
	private CuriosQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] spawn = Level0.spawnColumn(seed);
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		Body body0 = server.computeOnServer(s -> Health.body(player(s)).copy());
		try {
			section("charms", () -> charms(ctx, world));
			restore(server, body0);
			section("clock", () -> clock(ctx, world, props, spawn));
			restore(server, body0);
			section("compass", () -> compass(ctx, world, props, spawn));
			section("compass levels", () -> compassLevels(ctx, world, spawn));
			section("walkie", () -> walkie(ctx, world, props, spawn));
			section("backpack", () -> backpack(ctx, world));
			section("crafting backpack", () -> craftingPack(ctx, world));
		} finally {
			restore(server, body0);
			server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
			server.runCommand("difficulty peaceful");
		}
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			ClickQa.check(false, "curios: " + name + " threw " + t);
			t.printStackTrace();
		}
	}

	private static void restore(TestServerContext server, Body body0) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setAttached(Health.BODY, body0.copy());
			p.setHealth(p.getMaxHealth());
			p.removeAllEffects();
			p.setAirSupply(p.getMaxAirSupply());
		});
	}

	// ---- charm slot ----

	private static void charms(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		// a totem in the charm slot saves a lethal hit
		server.runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.CHARM, new ItemStack(Items.TOTEM_OF_UNDYING)));
		ctx.waitTicks(5);
		float[] after = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel level = p.level();
			p.hurtServer(level, level.damageSources().generic(), 400f);
			Body b = Health.body(p);
			return new float[] {p.isAlive() ? 1 : 0, b.blood, p.getInventory().getItem(PlayerStorage.CHARM).isEmpty() ? 1 : 0};
		});
		ClickQa.check(after[0] == 1 && after[2] == 1, "curios: a totem in the charm slot is spent and saves a lethal hit (alive " + after[0] + ", blood " + after[1] + " L)");
		ClickQa.check(after[1] > Body.BLOOD_LETHAL, "curios: the totem leaves blood above the lethal line (" + after[1] + " L)");
		ctx.waitTicks(40);
		ClickQa.check(server.computeOnServer(s -> player(s).isAlive()), "curios: still alive 2 s after the totem fired (the body was mended, not just the hearts)");
		Qa.shot(ctx, "curios-1-totem");

		// the health system's own deaths go through the totem too
		server.runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.CHARM, new ItemStack(Items.TOTEM_OF_UNDYING)));
		ctx.waitTicks(5);
		server.runOnServer(s -> Health.body(player(s)).blood = Body.BLOOD_LETHAL - 0.1f);
		ctx.waitTicks(10);
		boolean saved = server.computeOnServer(s -> player(s).isAlive() && Health.body(player(s)).blood > Body.BLOOD_LETHAL
				&& player(s).getInventory().getItem(PlayerStorage.CHARM).isEmpty());
		ClickQa.check(saved, "curios: bleeding out with a charm totem: the totem fires and the blood comes back");

		// Echo Shard: sanity drains slower
		float plain = drain(server, ItemStack.EMPTY), echo = drain(server, new ItemStack(Items.ECHO_SHARD));
		ClickQa.check(plain > 0 && echo > 0 && echo < plain * 0.8f, "curios: an Echo Shard charm slows sanity loss (" + plain + " -> " + echo + " over 2 min)");

		// Heart of the Sea: breath lasts longer under water
		int plainAir = underwater(ctx, server, ItemStack.EMPTY), heartAir = underwater(ctx, server, new ItemStack(Items.HEART_OF_THE_SEA));
		ClickQa.check(plainAir > 0 && heartAir > 0 && heartAir <= plainAir * 0.6f, "curios: a Heart of the Sea charm halves breath loss (air lost in 3 s: " + plainAir + " -> " + heartAir + ")");
		server.runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.CHARM, ItemStack.EMPTY));
	}

	/** Sanity lost over 2 minutes of server ticks in Level 0's light with this charm. */
	private static float drain(TestServerContext server, ItemStack charm) {
		return server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().setItem(PlayerStorage.CHARM, charm.copy());
			Vitals.setSanity(p, 1f);
			for (int i = 0; i < 2400; i++) Vitals.tick(p);
			return 1f - Vitals.sanity(p);
		});
	}

	/** Air lost in 60 ticks with the head under water. */
	private static int underwater(ClientGameTestContext ctx, TestServerContext server, ItemStack charm) {
		int[] at = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockY(), player(s).getBlockZ()});
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().setItem(PlayerStorage.CHARM, charm.copy());
			p.setAirSupply(p.getMaxAirSupply());
		});
		server.runCommand("execute in backrooms:level_0 run fill " + at[0] + " " + at[1] + " " + at[2] + " " + at[0] + " " + (at[1] + 1) + " " + at[2] + " minecraft:water");
		ctx.waitTicks(5);
		int start = server.computeOnServer(s -> player(s).getAirSupply());
		ctx.waitTicks(60);
		int end = server.computeOnServer(s -> player(s).getAirSupply());
		server.runCommand("execute in backrooms:level_0 run fill " + at[0] + " " + at[1] + " " + at[2] + " " + at[0] + " " + (at[1] + 1) + " " + at[2] + " minecraft:air");
		ctx.waitTicks(5);
		server.runOnServer(s -> player(s).setAirSupply(player(s).getMaxAirSupply()));
		return start - end;
	}

	// ---- Stopped Clock ----

	private static void clock(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		TestServerContext server = world.getServer();
		int[] open = lineOfSight(props, spawn, 5);
		if (open == null) open = openColumn(props, spawn, 4, 7);
		ClickQa.check(open != null, "curios: an open spot near the spawn for the creatures (" + (open == null ? "none" : open[0] + "," + open[1]) + ", spawn " + spawn[0] + "," + spawn[1] + ")");
		if (open == null) return;
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		server.runCommand("effect give @p minecraft:resistance 60 4 true");
		server.runCommand("execute in backrooms:level_0 run summon minecraft:zombie " + (open[0] + 0.5) + " 1 " + (open[1] + 0.5));
		int sideX = open[1] != spawn[1] ? 1 : 0, sideZ = 1 - sideX;
		server.runCommand("execute in backrooms:level_0 run summon backrooms:tenant " + (open[0] + 0.5 + sideX) + " 1 " + (open[1] + 0.5 + sideZ));
		server.runCommand("execute in backrooms:level_0 run summon backrooms:sop " + (open[0] + 0.5 - sideX) + " 1 " + (open[1] + 0.5 - sideZ));
		// an arrow already in flight toward the player, from 10 blocks up the line
		server.runCommand("execute in backrooms:level_0 run summon minecraft:arrow " + (open[0] + 0.5) + " 2.5 " + (open[1] + 0.5) + " {Motion:[0.0d,0.0d,0.0d],NoGravity:1b,Tags:[\"curios_qa\"]}");
		// look at them
		double lx = open[0] + 0.5 - (spawn[0] + 0.5), lz = open[1] + 0.5 - (spawn[1] + 0.5);
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, (float) Math.toDegrees(Math.atan2(-lx, lz)), 10);
		List<Integer> ids = server.computeOnServer(s -> s.getLevel(Level0.LEVEL).getEntities((Entity) null, player(s).getBoundingBox().inflate(20),
				e -> !(e instanceof ServerPlayer)).stream().map(Entity::getId).toList());
		ClickQa.check(ids.size() >= 4, "curios: zombie, Tenant, Sop and an arrow are there (" + ids.size() + ")");
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:stopped_clock");
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
		ctx.waitTicks(4);
		long[] t0 = ticks(server, ids);
		ClickQa.check(server.computeOnServer(s -> ids.stream().allMatch(id -> TimeStop.frozen(s.getLevel(Level0.LEVEL).getEntity(id)))),
				"curios: using the clock freezes every creature (and the arrow) within " + TimeStop.RADIUS + " blocks");
		ClickQa.check(ctx.computeOnClient(mc -> ids.stream().allMatch(id -> mc.level.getEntity(id) != null && TimeStop.frozen(mc.level.getEntity(id)))),
				"curios: the client sees them frozen too");
		ClickQa.check(server.computeOnServer(s -> player(s).getCooldowns().isOnCooldown(player(s).getMainHandItem())
				&& player(s).getMainHandItem().get(TimeStop.READY_AT) != null), "curios: the clock goes on cooldown, kept on the item");
		ClickQa.check(ctx.computeOnClient(mc -> mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem())), "curios: the cooldown shows on the client");
		ctx.waitTicks(40);
		long[] t1 = ticks(server, ids);
		ClickQa.check(java.util.Arrays.equals(t0, t1), "curios: 2 s later the creatures haven't ticked at all");
		ClickQa.check(ctx.computeOnClient(mc -> TimeStopFx.strength() >= 1f && TimeStopFx.post() != null), "curios: inside the field the screen takes the frozen look");
		Qa.shot(ctx, "curios-2-clock-frozen");
		ctx.runOnClient(mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
		ctx.waitTicks(4);
		boolean ended = poll(ctx, TimeStop.DURATION, () -> server.computeOnServer(s -> ids.stream().noneMatch(id -> {
			Entity e = s.getLevel(Level0.LEVEL).getEntity(id);
			return e != null && TimeStop.frozen(e);
		})));
		ClickQa.check(ended, "curios: after " + TimeStop.DURATION / 20 + " s the creatures move again");
		ctx.waitTicks(20);
		long[] t2 = ticks(server, ids);
		ClickQa.check(java.util.stream.IntStream.range(0, t2.length).allMatch(i -> t2[i] > t1[i]), "curios: they all tick again (" + java.util.Arrays.toString(t1) + " -> " + java.util.Arrays.toString(t2) + ")");
		ClickQa.check(!server.computeOnServer(s -> TimeStop.active(player(s))), "curios: using the clock again on cooldown does nothing");
		boolean faded = poll(ctx, 40, () -> ctx.computeOnClient(mc -> TimeStopFx.strength() == 0f));
		ClickQa.check(faded, "curios: the colour comes back after the field ends");
		Qa.shot(ctx, "curios-3-clock-after");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
	}

	// ---- Noclip Compass ----

	private static void compass(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		TestServerContext server = world.getServer();
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:noclip_compass");
		boolean got = poll(ctx, 100, () -> server.computeOnServer(s -> player(s).getMainHandItem().has(DataComponents.LODESTONE_TRACKER)));
		ClickQa.check(got, "curios: the compass finds a target in Level 0");
		if (!got) return;
		BlockPos target = server.computeOnServer(s -> player(s).getMainHandItem().get(DataComponents.LODESTONE_TRACKER).target().orElseThrow().pos());
		int[] expect = nearestExit(props, spawn[0], spawn[1], NoclipCompass.RADIUS);
		ClickQa.check(expect != null && expect[0] == target.getX() && expect[1] == target.getZ(),
				"curios: the compass target " + target.toShortString() + " is the nearest exit in the layout " + (expect == null ? "none" : expect[0] + "," + expect[1]));
		String what = server.computeOnServer(s -> {
			BlockState st = s.getLevel(Level0.LEVEL).getBlockState(target);
			return st.is(com.yeyito.backrooms.block.level0.Level0Exits.THIN_WALL) ? "thin wall"
					: st.is(com.yeyito.backrooms.block.level0.Level0Fixtures.LOCKED_DOOR) && com.yeyito.backrooms.block.level0.LockedDoorBlock.signedExit(s.getLevel(Level0.LEVEL), target) ? "exit door" : st.toString();
		});
		ClickQa.check(what.equals("thin wall") || what.equals("exit door"), "curios: the world has an exit there (" + what + ")");
		// face the exit: the needle reads straight ahead (vanilla's compass property 0 = up on the dial)
		double dx = target.getX() + 0.5 - (spawn[0] + 0.5), dz = target.getZ() + 0.5 - (spawn[1] + 0.5);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, yaw, 20);
		float ahead = needle(ctx);
		ClickQa.check(ahead < 0.02f || ahead > 0.98f, "curios: facing the exit, the needle points straight ahead (" + ahead + ")");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, yaw + 90, 20);
		float right = needle(ctx);
		ClickQa.check(Math.abs(right - 0.75f) < 0.03f, "curios: turned right a quarter, the needle points to the left (" + right + ")");
		// stand a few blocks in front of the exit, facing it, for the picture
		int[] front = null;
		for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			boolean clear = true;
			for (int k = 1; k <= 3 && clear; k++) clear = !props.layout().wall(target.getX() + d[0] * k, target.getZ() + d[1] * k) && props.clear(target.getX() + d[0] * k, target.getZ() + d[1] * k);
			if (clear) { front = d; break; }
		}
		if (front != null) {
			float face = (float) Math.toDegrees(Math.atan2(front[0], -front[1]));
			Level0Qa.tp(ctx, world, target.getX() + front[0] * 3 + 0.5, target.getZ() + front[1] * 3 + 0.5, face, 5);
		} else Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, yaw, 20);
		ctx.waitTicks(10);
		float there = needle(ctx);
		ClickQa.check(there < 0.03f || there > 0.97f, "curios: in front of the exit, facing it, the needle points ahead (" + there + ")");
		Qa.shot(ctx, "curios-4-compass-in-hand");
		// walked a long way: the target follows to the nearest one from there
		int[] far = {spawn[0] + 150, spawn[1] - 90};
		server.runCommand("execute in backrooms:level_0 run tp @p " + (far[0] + 0.5) + " 1 " + (far[1] + 0.5));
		int[] expect2 = nearestExit(props, far[0], far[1], NoclipCompass.RADIUS);
		boolean moved = poll(ctx, 100, () -> server.computeOnServer(s -> {
			var t = player(s).getMainHandItem().get(DataComponents.LODESTONE_TRACKER);
			return t != null && expect2 != null && t.target().orElseThrow().pos().getX() == expect2[0] && t.target().orElseThrow().pos().getZ() == expect2[1];
		}));
		ClickQa.check(moved, "curios: 170 blocks away the compass retargets to the nearest exit from there");
		// at a stairwell: the needle points down its well
		Level0Landmarks.Site site = props.landmarks().find(Level0Landmarks.Kind.STAIRWELL, spawn[0], spawn[1], 6);
		ClickQa.check(site != null, "curios: a stairwell within 1500 blocks");
		if (site != null) {
			int[] view = site.view(), well = site.world(Level0Landmarks.CORE_U / 2, Level0Landmarks.CORE_V / 2);
			int[] want = nearestExit(props, view[0], view[1], NoclipCompass.RADIUS);
			server.runCommand("execute in backrooms:level_0 run tp @p " + (view[0] + 0.5) + " " + (props.layout().floorY(view[0], view[1]) + 1) + " " + (view[1] + 0.5)
					+ " " + (float) Math.toDegrees(Math.atan2(-Level0Landmarks.DIRS[view[2]][0], Level0Landmarks.DIRS[view[2]][1])) + " 25");
			boolean down = poll(ctx, 100, () -> server.computeOnServer(s -> {
				var t = player(s).getMainHandItem().get(DataComponents.LODESTONE_TRACKER);
				return t != null && t.target().orElseThrow().pos().getX() == well[0] && t.target().orElseThrow().pos().getZ() == well[1];
			}));
			ClickQa.check(down && want != null && want[0] == well[0] && want[1] == well[1], "curios: at the stairwell the needle points down its well (" + well[0] + "," + well[1] + ")");
			world.getConnection().waitForChunksRender();
			ctx.waitTicks(20);
			Qa.shot(ctx, "curios-4b-compass-stairwell");
		}
		// a level with no known exit: no target, the needle spins
		server.runCommand("execute in minecraft:overworld run tp @p 0 200 0");
		server.runCommand("effect give @p minecraft:slow_falling 30 0 true");
		boolean lost = poll(ctx, 100, () -> server.computeOnServer(s -> player(s).level().dimension() == net.minecraft.world.level.Level.OVERWORLD
				&& !player(s).getMainHandItem().has(DataComponents.LODESTONE_TRACKER)));
		ClickQa.check(lost, "curios: where a level has no known exit the compass has no target");
		float a0 = needle(ctx);
		ctx.waitTicks(20);
		float a1 = needle(ctx);
		ClickQa.check(Math.abs(a0 - a1) > 0.001f, "curios: and the needle spins (" + a0 + " -> " + a1 + ")");
		server.runOnServer(s -> player(s).setPortalCooldown(0));
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
	}

	/** Levels 1 and 2: the needle finds the freight lift, then the boiler room. */
	private static void compassLevels(ClientGameTestContext ctx, TestSingleplayerContext world, int[] spawn) {
		TestServerContext server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		for (int n = 1; n <= 2; n++) {
			int number = n;
			server.runOnServer(s -> {
				player(s).setPortalCooldown(0);
				Levels.travel(player(s), number);
			});
			ctx.waitTicks(40);
			world.getConnection().waitForChunksRender();
			server.runCommand("item replace entity @p weapon.mainhand with backrooms:noclip_compass");
			boolean got = poll(ctx, 100, () -> server.computeOnServer(s -> Levels.number(player(s).level().dimension()) == number
					&& player(s).getMainHandItem().has(DataComponents.LODESTONE_TRACKER)));
			ClickQa.check(got, "curios: in Level " + number + " the compass finds a target");
			if (!got) continue;
			int[] at = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
			BlockPos t = server.computeOnServer(s -> player(s).getMainHandItem().get(DataComponents.LODESTONE_TRACKER).target().orElseThrow().pos());
			int[] want = null;
			long best = Long.MAX_VALUE;
			if (number == 1) {
				Level1Layout l = new Level1Layout(seed);
				int d0x = Math.floorDiv(at[0], Level1Layout.DISTRICT), d0z = Math.floorDiv(at[1], Level1Layout.DISTRICT);
				for (int dx = d0x - 10; dx <= d0x + 10; dx++) for (int dz = d0z - 10; dz <= d0z + 10; dz++) {
					if (!l.lift(dx, dz)) continue;
					int[] c = {dx * Level1Layout.DISTRICT + Level1Layout.LIFT_CENTRE, dz * Level1Layout.DISTRICT + Level1Layout.LIFT_CENTRE};
					long d = (long) (c[0] - at[0]) * (c[0] - at[0]) + (long) (c[1] - at[1]) * (c[1] - at[1]);
					if (d < best) { best = d; want = c; }
				}
			} else {
				int s0x = Math.floorDiv(at[0], Level2Layout.SECTOR), s0z = Math.floorDiv(at[1], Level2Layout.SECTOR);
				for (int sx = s0x - 3; sx <= s0x + 3; sx++) for (int sz = s0z - 3; sz <= s0z + 3; sz++) {
					int[] c = new Level2Layout(seed).sector(sx, sz).boilerCentre();
					long d = (long) (c[0] - at[0]) * (c[0] - at[0]) + (long) (c[1] - at[1]) * (c[1] - at[1]);
					if (d < best) { best = d; want = c; }
				}
			}
			ClickQa.check(want != null && want[0] == t.getX() && want[1] == t.getZ(), "curios: Level " + number + ": the target " + t.toShortString() + " is the nearest "
					+ (number == 1 ? "freight lift" : "boiler room") + " (" + (want == null ? "none" : want[0] + "," + want[1]) + ")");
			Qa.shot(ctx, "curios-level" + number + "-compass");
		}
		server.runOnServer(s -> {
			player(s).setPortalCooldown(0);
			player(s).setAttached(com.yeyito.backrooms.player.Run.DEEPEST, 0);
		});
		server.runCommand("execute in backrooms:level_0 run tp @p " + (spawn[0] + 0.5) + " 1 " + (spawn[1] + 0.5));
		ctx.waitTicks(40);
		world.getConnection().waitForChunksRender();
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
	}

	/** The compass property for the held compass, as the item model reads it (no wobble). */
	private static float needle(ClientGameTestContext ctx) {
		ctx.waitTicks(2);
		return ctx.computeOnClient(mc -> new CompassAngleState(false, CompassAngleState.CompassTarget.LODESTONE)
				.get(mc.player.getMainHandItem(), mc.level, mc.player, 0));
	}

	/** The nearest exit column the slow way: every column in rings out from (x, z). */
	static int[] nearestExit(Level0Props props, int x, int z, int radius) {
		int[] best = null;
		long bestD = Long.MAX_VALUE;
		for (int r = 0; r <= radius; r++) {
			if ((long) (r - 1) * (r - 1) > bestD) break;
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{x + i, z - r}, {x + i, z + r}, {x - r, z + i}, {x + r, z + i}};
				for (int[] c : cs) {
					long d = (long) (c[0] - x) * (c[0] - x) + (long) (c[1] - z) * (c[1] - z);
					if (d >= bestD || d > (long) radius * radius) continue;
					if (props.thin(c[0], c[1]) || props.layout().doorway(c[0], c[1]) != null && Level0ExitFinder.exitDoor(props, c[0], c[1])
							|| Level0ExitFinder.hallExit(props, c[0], c[1])) {
						best = c;
						bestD = d;
					}
				}
			}
		}
		int[] well = Level0ExitFinder.stairwell(props, x, z, radius);
		if (well != null && (long) (well[0] - x) * (well[0] - x) + (long) (well[1] - z) * (well[1] - z) < bestD) best = well;
		return best;
	}

	// ---- Walkie-Talkie ----

	private static void walkie(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		TestServerContext server = world.getServer();
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		server.runCommand("item replace entity @p hotbar.4 with backrooms:walkie_talkie");
		ctx.waitTicks(30);
		ClickQa.check(ctx.computeOnClient(mc -> WalkieFx.signal() == 0f && WalkieFx.staticVolume() == 0f), "curios: walkie in the hotbar, nothing near: silent");
		server.runCommand("execute in backrooms:level_0 run summon backrooms:sop " + (spawn[0] + 0.5) + " 1 " + (spawn[1] + 22.5) + " {NoAI:1b,Invulnerable:1b,PersistenceRequired:1b}");
		float[] sig = new float[3], vol = new float[3];
		int[] dist = {22, 12, 4};
		for (int i = 0; i < 3; i++) {
			server.runCommand("execute in backrooms:level_0 run tp @e[type=backrooms:sop] " + (spawn[0] + 0.5) + " 1 " + (spawn[1] + dist[i] + 0.5));
			ctx.waitTicks(30);
			float[] sv = ctx.computeOnClient(mc -> new float[] {WalkieFx.signal(), WalkieFx.staticVolume()});
			sig[i] = sv[0];
			vol[i] = sv[1];
		}
		ClickQa.check(sig[0] > 0 && sig[0] < sig[1] && sig[1] < sig[2], "curios: the static rises as a Sop comes closer (" + dist[0] + "/" + dist[1] + "/" + dist[2] + " blocks: "
				+ sig[0] + " / " + sig[1] + " / " + sig[2] + ")");
		ClickQa.check(vol[0] > 0 && vol[2] > vol[0], "curios: and plays louder (" + vol[0] + " -> " + vol[2] + ")");
		server.runCommand("execute in backrooms:level_0 run tp @e[type=backrooms:sop] " + (spawn[0] + 0.5) + " 1 " + (spawn[1] + 40.5));
		boolean quiet = poll(ctx, 60, () -> ctx.computeOnClient(mc -> WalkieFx.signal() == 0f));
		ClickQa.check(quiet, "curios: out of range, quiet again");
		// keying it: a chirp; a voice comes through for everyone near
		List<String> heard = new java.util.concurrent.CopyOnWriteArrayList<>();
		net.minecraft.client.sounds.SoundEventListener listener = (sound, events, range) -> heard.add(sound.getIdentifier().getPath());
		ctx.runOnClient(mc -> mc.getSoundManager().addListener(listener));
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:walkie_talkie");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
		ctx.waitTicks(10);
		server.runOnServer(s -> Walkie.voice(player(s)));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.getSoundManager().removeListener(listener));
		ClickQa.check(heard.contains("item.walkie_talkie.key"), "curios: keying the walkie chirps");
		ClickQa.check(heard.contains("item.walkie_talkie.voice"), "curios: a voice on the radio is heard");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=backrooms:sop]");
		server.runCommand("item replace entity @p hotbar.4 with minecraft:air");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
		ctx.waitTicks(5);
	}

	// ---- Backpack ----

	private static void backpack(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		server.runOnServer(s -> {
			Inventory inv = player(s).getInventory();
			inv.setItem(PlayerStorage.BACKPACK, new ItemStack(BackroomsItems.BACKPACK));
			inv.setItem(9, new ItemStack(BackroomsItems.BOTTLED_WATER, 5));
			inv.setItem(10, new ItemStack(BackroomsItems.BANDAGE, 3));
			inv.setItem(11, new ItemStack(BackroomsItems.CANNED_FOOD, 2));
		});
		ctx.waitTicks(5);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(5);
		int pack = PlayerStorage.MENU_END, last = pack + Backpack.SIZE - 1;
		ClickQa.check(ctx.computeOnClient(mc -> Backpack.shown(mc.player.inventoryMenu) && mc.player.inventoryMenu.slots.get(pack).isActive()
						&& mc.player.inventoryMenu.slots.size() == last + 1 && mc.player.inventoryMenu.slots.get(last).isActive()),
				"curios: wearing a backpack shows its 13 x 7 grid in the Inventory tab");
		ClickQa.check(ctx.computeOnClient(mc -> {
			var a = mc.player.inventoryMenu.slots.get(pack);
			var b = mc.player.inventoryMenu.slots.get(last);
			return a.y >= com.yeyito.backrooms.inventory.DollLayout.INNER_Y && b.y + 18 == com.yeyito.backrooms.inventory.StorageLayout.CONTAINER_BOTTOM
					&& b.x == a.x + 12 * 18;
		}), "curios: the grid fills the free space, bottom row over the divider");
		// pick up the water and put it in the backpack; shift-click the bandages in; the food into the far corner
		click(ctx, 9, 0, ContainerInput.PICKUP);
		click(ctx, pack, 0, ContainerInput.PICKUP);
		click(ctx, 10, 0, ContainerInput.QUICK_MOVE);
		click(ctx, 11, 0, ContainerInput.PICKUP);
		click(ctx, last, 0, ContainerInput.PICKUP);
		Qa.hoverMenuSlot(ctx, pack + 6);
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		ctx.waitTicks(2);
		Qa.shot(ctx, "curios-5-backpack-grid");
		int stored = server.computeOnServer(s -> packCount(player(s).getInventory().getItem(PlayerStorage.BACKPACK)));
		ClickQa.check(stored == 10, "curios: the water, bandages and food are in the backpack, on the item (" + stored + " items)");
		ClickQa.check(server.computeOnServer(s -> player(s).getInventory().getItem(9).isEmpty() && player(s).getInventory().getItem(10).isEmpty()
						&& player(s).getInventory().getItem(11).isEmpty()), "curios: and gone from the grid");
		// take it off into the grid: the grid goes away, the items stay inside
		int gear = PlayerStorage.MENU_GEAR_START + 1;
		click(ctx, gear, 0, ContainerInput.PICKUP);
		click(ctx, 12, 0, ContainerInput.PICKUP);
		ClickQa.check(ctx.computeOnClient(mc -> !Backpack.shown(mc.player.inventoryMenu)), "curios: taken off, its grid is gone");
		ClickQa.check(server.computeOnServer(s -> packCount(player(s).getInventory().getItem(12))) == 10, "curios: the taken-off backpack still holds its 10 items");
		Qa.shot(ctx, "curios-6-backpack-off");
		// shift-click it back on: the items are back in the grid
		click(ctx, 12, 0, ContainerInput.QUICK_MOVE);
		ClickQa.check(ctx.computeOnClient(mc -> Backpack.shown(mc.player.inventoryMenu)
				&& mc.player.inventoryMenu.slots.get(pack).getItem().is(BackroomsItems.BOTTLED_WATER)
				&& mc.player.inventoryMenu.slots.get(last).getItem().is(BackroomsItems.CANNED_FOOD)), "curios: worn again, the grid shows the same items");
		// out of the backpack by shift-click
		click(ctx, pack + 1, 0, ContainerInput.QUICK_MOVE);
		ClickQa.check(server.computeOnServer(s -> packCount(player(s).getInventory().getItem(PlayerStorage.BACKPACK))) == 7,
				"curios: shift-clicking a stack out of the grid moves it to your grid");
		click(ctx, 9, 0, ContainerInput.QUICK_MOVE);
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		// a stopped clock with its cooldown, for the relog check
		server.runCommand("item replace entity @p hotbar.7 with backrooms:stopped_clock");
		ctx.waitTicks(3);
		server.runOnServer(s -> {
			ItemStack clock = player(s).getInventory().getItem(7);
			clock.set(TimeStop.READY_AT, s.overworld().getGameTime() + 6000);
		});
		ctx.waitTicks(10);
	}

	// ---- Crafting Backpack ----

	private static void craftingPack(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		java.util.concurrent.atomic.AtomicReference<ItemStack> kept = new java.util.concurrent.atomic.AtomicReference<>();
		// the worn backpack (with its items) waits aside; a full and an empty backpack, a table and string to craft with
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			Inventory inv = p.getInventory();
			kept.set(inv.getItem(PlayerStorage.BACKPACK).copy());
			inv.setItem(PlayerStorage.BACKPACK, ItemStack.EMPTY);
			for (int i = 9; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
			ItemStack full = new ItemStack(BackroomsItems.BACKPACK);
			full.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(BackroomsItems.DUCT_TAPE))));
			inv.setItem(9, full);
			inv.setItem(10, new ItemStack(Items.CRAFTING_TABLE));
			inv.setItem(11, new ItemStack(BackroomsItems.BACKPACK));
			inv.setItem(12, new ItemStack(Items.STRING, 3));
			BlockPos pos = p.blockPosition().relative(p.getDirection().getClockWise(), 2);
			p.level().setBlockAndUpdate(pos, Blocks.CRAFTING_TABLE.defaultBlockState());
			p.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(p.level(), pos));
		});
		ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen d && d.bench() != null, 100);
		// crafting menu: 0 result, 1-9 grid, 10-36 your grid's vanilla rows (inventory 9-35)
		menuClick(ctx, 10, 0, ContainerInput.PICKUP);
		menuClick(ctx, 1, 0, ContainerInput.PICKUP);
		menuClick(ctx, 11, 0, ContainerInput.PICKUP);
		menuClick(ctx, 2, 0, ContainerInput.PICKUP);
		ClickQa.check(server.computeOnServer(s -> !player(s).containerMenu.slots.get(0).hasItem() && player(s).containerMenu.slots.get(1).getItem().is(BackroomsItems.BACKPACK)),
				"curios: a backpack with things in it doesn't make a Crafting Backpack");
		// swap in the empty backpack, put the full one back
		menuClick(ctx, 12, 0, ContainerInput.PICKUP);
		menuClick(ctx, 1, 0, ContainerInput.PICKUP);
		menuClick(ctx, 10, 0, ContainerInput.PICKUP);
		ClickQa.check(server.computeOnServer(s -> player(s).containerMenu.slots.get(0).getItem().is(BackroomsItems.CRAFTING_BACKPACK)),
				"curios: an empty backpack and a crafting table make a Crafting Backpack");
		ctx.runOnClient(mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, 0));
		ctx.waitTicks(5);
		ClickQa.check(server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			boolean gridEmpty = true;
			for (int i = 1; i <= 9; i++) gridEmpty &= !p.containerMenu.slots.get(i).hasItem();
			return gridEmpty && p.getInventory().countItem(BackroomsItems.CRAFTING_BACKPACK) == 1 && packCount(p.getInventory().getItem(9)) == 1;
		}), "curios: Craft made it, used the table and the empty backpack, and the full one kept its tape");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(3);

		// put it on by shift-click, then open the inventory: a workbench
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(5);
		int at = ctx.computeOnClient(mc -> {
			for (var sl : mc.player.inventoryMenu.slots) if (sl.container == mc.player.getInventory() && sl.getItem().is(BackroomsItems.CRAFTING_BACKPACK)) return sl.index;
			return -1;
		});
		click(ctx, at, 0, ContainerInput.QUICK_MOVE);
		ClickQa.check(server.computeOnServer(s -> com.yeyito.backrooms.curio.CraftingPack.worn(player(s))), "curios: the Crafting Backpack goes on in the Backpack slot");
		ClickQa.check(ctx.computeOnClient(mc -> !Backpack.shown(mc.player.inventoryMenu)), "curios: and adds no storage grid");
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
		ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
		ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen d && d.bench() != null, 60);
		ClickQa.check(ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu
				&& mc.gui.screen() instanceof PaperDollScreen d && d.tab() == PaperDollScreen.Tab.INVENTORY), "curios: worn, the inventory key opens the workbench in the Inventory tab");
		List<String> shown = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).bench().shown());
		ClickQa.check(shown.contains("[Level 0]") && shown.contains("Rope") && shown.contains("Crafting Backpack"), "curios: it lists General and Level 0 recipes " + shown);
		// a Level 0 recipe from the inventory: rope from three string, by hand
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).bench().pin("Rope"));
		menuClick(ctx, 13, 0, ContainerInput.PICKUP);
		menuClick(ctx, 2, 1, ContainerInput.PICKUP);
		menuClick(ctx, 13, 0, ContainerInput.PICKUP);
		double[] row = ctx.computeOnClient(mc -> {
			PaperDollScreen d = (PaperDollScreen) mc.gui.screen();
			int[] p = d.toScreen(d.bench().recipeCenter("Rope"));
			double scale = mc.getWindow().getGuiScale();
			return new double[]{p[0] * scale, p[1] * scale};
		});
		ctx.getInput().setCursorPos(row[0], row[1]);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		ctx.waitTicks(2);
		Qa.shot(ctx, "curios-8-crafting-backpack");
		menuClick(ctx, 13, 0, ContainerInput.PICKUP);
		menuClick(ctx, 5, 1, ContainerInput.PICKUP);
		menuClick(ctx, 8, 1, ContainerInput.PICKUP);
		ClickQa.check(server.computeOnServer(s -> player(s).containerMenu.slots.get(0).getItem().is(BackroomsItems.ROPE)), "curios: three string in the pack's grid make rope");
		ctx.runOnClient(mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, 0));
		ctx.waitTicks(5);
		ClickQa.check(server.computeOnServer(s -> player(s).getInventory().countItem(BackroomsItems.ROPE) == 1 && player(s).getInventory().countItem(Items.STRING) == 0),
				"curios: Craft puts the rope in your inventory, anywhere");
		// what's left in the grid comes back on close; taking the pack off closes the workbench
		server.runOnServer(s -> {
			player(s).getInventory().setItem(14, new ItemStack(Items.STRING, 2));
			player(s).containerMenu.broadcastChanges();
		});
		ctx.waitTicks(3);
		menuClick(ctx, 15, 0, ContainerInput.PICKUP);
		menuClick(ctx, 1, 0, ContainerInput.PICKUP);
		server.runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.BACKPACK, ItemStack.EMPTY));
		ctx.waitTicks(5);
		ClickQa.check(server.computeOnServer(s -> player(s).containerMenu == player(s).inventoryMenu && player(s).getInventory().countItem(Items.STRING) == 2),
				"curios: taking it off closes the workbench and gives back what was in its grid");
		ClickQa.check(ctx.computeOnClient(mc -> !(mc.gui.screen() instanceof PaperDollScreen d && d.bench() != null)), "curios: and the screen goes with it");
		ctx.setScreen(() -> null);
		server.runOnServer(s -> {
			Inventory inv = player(s).getInventory();
			for (int i = 9; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
			inv.setItem(PlayerStorage.BACKPACK, kept.get());
		});
		ctx.waitTicks(5);
	}

	private static void menuClick(ClientGameTestContext ctx, int slot, int button, ContainerInput input) {
		ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, button, input, mc.player));
		ctx.waitTicks(4);
	}

	/** After saving and loading the world again. */
	static void relog(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		ctx.waitTicks(20);
		int stored = server.computeOnServer(s -> packCount(player(s).getInventory().getItem(PlayerStorage.BACKPACK)));
		ClickQa.check(stored == 10, "curios: after a relog the worn backpack still holds its items (" + stored + ")");
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(5);
		ClickQa.check(ctx.computeOnClient(mc -> Backpack.shown(mc.player.inventoryMenu)
				&& mc.player.inventoryMenu.slots.get(PlayerStorage.MENU_END).getItem().is(BackroomsItems.BOTTLED_WATER)), "curios: and its grid shows them");
		ctx.setScreen(() -> null);
		ClickQa.check(server.computeOnServer(s -> player(s).getCooldowns().isOnCooldown(player(s).getInventory().getItem(7))),
				"curios: after a relog the stopped clock is still cooling down");
	}

	private static int packCount(ItemStack backpack) {
		ItemContainerContents c = backpack.get(DataComponents.CONTAINER);
		if (c == null) return 0;
		int n = 0;
		for (var t : c.nonEmptyItems()) n += t.count();
		return n;
	}

	private static void click(ClientGameTestContext ctx, int slot, int button, ContainerInput input) {
		ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, slot, button, input, mc.player));
		ctx.waitTicks(4);
	}

	private static long[] ticks(TestServerContext server, List<Integer> ids) {
		return server.computeOnServer(s -> ids.stream().mapToLong(id -> {
			Entity e = s.getLevel(Level0.LEVEL).getEntity(id);
			return e == null ? -1 : e.tickCount;
		}).toArray());
	}

	/** A column {@code dist} blocks straight out from (x, z) with nothing in between and room either side, or null. */
	static int[] lineOfSight(Level0Props props, int[] from, int dist) {
		for (int[] d : new int[][] {{0, 1}, {1, 0}, {0, -1}, {-1, 0}}) {
			boolean ok = true;
			for (int k = 1; k <= dist + 1 && ok; k++) {
				for (int side = -1; side <= 1 && ok; side++) {
					int x = from[0] + d[0] * k + d[1] * side, z = from[1] + d[1] * k + d[0] * side;
					ok = !props.layout().wall(x, z) && props.clear(x, z);
				}
			}
			if (ok) return new int[] {from[0] + d[0] * dist, from[1] + d[1] * dist};
		}
		return null;
	}

	/** An open column between rmin and rmax blocks from (x, z) with open neighbours. */
	static int[] openColumn(Level0Props props, int[] from, int rmin, int rmax) {
		for (int r = rmin; r <= rmax; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) {
					boolean ok = true;
					for (int dx = -1; dx <= 1 && ok; dx++) for (int dz = -1; dz <= 1 && ok; dz++) ok = !props.layout().wall(c[0] + dx, c[1] + dz) && props.clear(c[0] + dx, c[1] + dz);
					if (ok) return c;
				}
			}
		}
		return null;
	}

	static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}
}
