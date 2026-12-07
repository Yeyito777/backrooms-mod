package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.level.WakingScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Entering a level, L3 Waking (design/level-entry/L3-waking.png): smear, black, eyes open, HUD back. */
final class LevelQa {
	private LevelQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("effect give @p slow_falling 60 0 true");
		world.getServer().runCommand("execute in minecraft:the_end run tp @p 12 80 12");
		ctx.waitFor(mc -> mc.gui.screen() instanceof WakingScreen w && w.hasLastFrame(), 200);
		shotAt(ctx, 50, "level-1-smear1");
		shotAt(ctx, 150, "level-2-smear2");
		shotAt(ctx, 600, "level-3-black");
		ctx.runOnClient(mc -> waking(mc).pin(-1));
		ctx.waitFor(mc -> mc.gui.screen() instanceof WakingScreen w && w.openStartMs() >= 0, 600);
		long open = ctx.computeOnClient(mc -> waking(mc).openStartMs());
		for (int i : new int[]{1, 4, 6, 8}) shotAt(ctx, open + i * 100L, "level-4-open" + i);
		ctx.runOnClient(mc -> waking(mc).pin(-1));
		ctx.waitFor(mc -> mc.gui.screen() == null, 200);
		ctx.waitTicks(20);
		Qa.shot(ctx, "level-5-awake");
	}

	private static WakingScreen waking(net.minecraft.client.Minecraft mc) {
		return (WakingScreen) mc.gui.screen();
	}

	private static void shotAt(ClientGameTestContext ctx, long ms, String name) {
		ctx.runOnClient(mc -> waking(mc).pin(ms));
		ctx.waitTicks(2);
		ctx.takeScreenshot(name);
	}
}
