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

	/** Each creature's own QA, in order. A new creature adds one line here; its id is then a quick mode. */
	private static final java.util.Map<String, java.util.function.BiConsumer<ClientGameTestContext, TestSingleplayerContext>> EACH = new java.util.LinkedHashMap<>();
	static {
		EACH.put("tenant", TenantQa::run);
		EACH.put("sop", SopQa::run);
		EACH.put("dangler", DanglerQa::run);
		EACH.put("hummer", HummerQa::run);
		EACH.put("custodian", CustodianQa::run);
		EACH.put("vacancy", VacancyQa::run);
		EACH.put("lookalike", LookalikeQa::run);
		EACH.put("night_watchman", NightWatchmanQa::run);
		EACH.put("stowaway", StowawayQa::run);
		EACH.put("hauler", HaulerQa::run);
		EACH.put("linesman", LinesmanQa::run);
		EACH.put("shipment", ShipmentQa::run);
		EACH.put("shelf_crawler", ShelfCrawlerQa::run);
		EACH.put("lagger", LaggerQa::run);
		EACH.put("plumber", PlumberQa::run);
		EACH.put("undertow", UndertowQa::run);
		EACH.put("stoker", StokerQa::run);
		EACH.put("boilerman", BoilermanQa::run);
		EACH.put("bellows", BellowsQa::run);
	}

	/** The lineup and every creature (mode creatures), or one creature (its id as the mode). */
	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String only = Qa.mode();
		boolean all = only == null || only.equals("creatures");
		if (all) lineup(ctx, world);
		for (var e : EACH.entrySet()) if (all || only.equals(e.getKey())) e.getValue().accept(ctx, world);
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
	}

	/** The creature ids, in order (each is a mode of its own in a full run). */
	static java.util.List<String> ids() {
		return java.util.List.copyOf(EACH.keySet());
	}

	static boolean quickMode(String mode) {
		return mode != null && (mode.equals("creatures") || EACH.containsKey(mode));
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
