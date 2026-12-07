package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.moodle.MoodleRender;
import com.yeyito.backrooms.player.Vitals;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/** Status effects E1 (design/effects/): the corner row in game, then the inventory with one moodle hovered. */
final class MoodleQa {
	private MoodleQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a backrooms:bleeding 600 2");
		server.runCommand("effect give @a backrooms:fracture 600 2");
		server.runCommand("effect give @a backrooms:calm 10 1");
		server.runCommand("effect give @a minecraft:jump_boost 600 0");
		server.runOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			p.setHealth(11);
			com.yeyito.backrooms.health.Health.body(p).blood = 2.5f + 2.5f * 11 / 20f;   // hearts mirror blood
			p.getFoodData().setFoodLevel(12);   // peckish: low importance, inventory only
			Vitals.setSanity(p, 0.45f);         // paranoid
			Vitals.setThirst(p, 9);             // thirsty
		});
		ctx.waitTicks(80);                       // calm's ring drains to 60%
		Qa.shot(ctx, "moodles-1-hud");
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		double[] pos = ctx.computeOnClient(mc -> {
			double scale = mc.getWindow().getGuiScale();
			int x = MoodleRender.LEFT + MoodleRender.STRIDE + 9, y = mc.getWindow().getGuiScaledHeight() - 21 + 9;
			return new double[] {x * scale, y * scale};
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(2);
		Qa.shot(ctx, "moodles-2-inventory-hover");
		ctx.setScreen(() -> null);
		server.runCommand("effect clear @a");
	}
}
