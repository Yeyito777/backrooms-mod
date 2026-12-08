package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The Level 0 creatures in the game: a lineup at the spawn (each one summons, reaches the client and draws), then
 * each creature's own QA (TenantQa, SopQa, DanglerQa, HummerQa). Quick modes: BACKROOMS_QA=creatures for all,
 * or tenant / sop / dangler / hummer for one.
 */
final class CreaturesQa {
	static final String[] IDS = {"tenant", "sop", "dangler", "hummer"};

	private CreaturesQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String only = System.getenv("BACKROOMS_QA");
		if (only == null || only.equals("creatures")) lineup(ctx, world);
		if (only == null || only.equals("creatures") || only.equals("tenant")) TenantQa.run(ctx, world);
		if (only == null || only.equals("creatures") || only.equals("sop")) SopQa.run(ctx, world);
		if (only == null || only.equals("creatures") || only.equals("dangler")) DanglerQa.run(ctx, world);
		if (only == null || only.equals("creatures") || only.equals("hummer")) HummerQa.run(ctx, world);
		if (only == null || only.equals("creatures") || only.equals("custodian")) CustodianQa.run(ctx, world);
		if (only == null || only.equals("creatures") || only.equals("vacancy")) VacancyQa.run(ctx, world);
		if (only == null || only.equals("creatures") || only.equals("lookalike")) LookalikeQa.run(ctx, world);
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
	}

	static boolean quickMode(String mode) {
		return mode != null && (mode.equals("creatures") || mode.equals("custodian") || mode.equals("vacancy") || mode.equals("lookalike")
				|| java.util.Arrays.asList(IDS).contains(mode));
	}

	/** All four in a row in front of the player at the spawn, AI off, then a check each reached the client. */
	static void lineup(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		int y = Level0Layout.FLOOR_Y + 1;
		world.getServer().runCommand("gamerule spawn_mobs false");
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] - 1.5, 0, 8);
		// nearest first, so the tall ones stand behind: hummer, sop, dangler, tenant
		String[] order = {"hummer", "sop", "dangler", "tenant"};
		for (int i = 0; i < order.length; i++) summon(world, order[i], spawn[0] + 0.5 + (i % 2 == 0 ? -0.7 : 0.7), Level0Qa.standY(world, spawn[0] + 0.5 + (i % 2 == 0 ? -0.7 : 0.7), spawn[1] + 2.5 + i * 1.8), spawn[1] + 2.5 + i * 1.8, 180);
		ctx.waitTicks(20);
		for (String id : IDS) {
			boolean seen = ctx.computeOnClient(mc -> {
				for (var e : mc.level.entitiesForRendering()) if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals(id)) return true;
				return false;
			});
			ClickQa.check(seen, "creatures: " + id + " summons and reaches the client");
		}
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		Qa.shot(ctx, "creatures-0-lineup");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
	}

	/** Summons backrooms:ID at x y z facing YAW (0 = south) with its AI off, so it stays put for a picture. */
	static void summon(TestSingleplayerContext world, String id, double x, double y, double z, float yaw) {
		world.getServer().runCommand("execute in backrooms:level_0 run summon backrooms:" + id + " " + x + " " + y + " " + z
				+ " {NoAI:1b,PersistenceRequired:1b,Rotation:[" + yaw + "f,0f]}");
	}
}
