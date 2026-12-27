package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The body's view stays put when a screen opens and through death (owner Dec 8: it used to snap off). */
final class HealthViewQa {
	private HealthViewQa() {}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		ctx.waitTicks(5);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Body b = Health.body(p);
			b.blood = 3.1f;
			b.part(BodyPart.HEAD).bleed = 0.1f;
			b.part(BodyPart.LEFT_ARM).infection = 85;
			b.adrenaline = 3000;
			b.conscious = 0.45f;
			Health.markDirty(p);
		});
		ctx.waitTicks(40);
		Qa.shot(ctx, "view-0-world");
		ctx.setScreen(() -> {
			PaperDollScreen s = new PaperDollScreen(Qa.mc().player);
			s.setTab(PaperDollScreen.Tab.HEALTH);
			return s;
		});
		ctx.waitTicks(5);
		Qa.shot(ctx, "view-1-inventory");
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
		ctx.waitTicks(5);
		Qa.shot(ctx, "view-2-pause");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);

		// passed out: the dark says whether you are coming to, glimpses come as you near waking, the lids open slowly
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Body b = Health.body(p);
			b.blood = 3.0f;
			b.part(BodyPart.HEAD).bleed = 0;
			b.adrenaline = 0;
			b.conscious = 0.01f;
			b.unconscious = true;
			b.organs[Body.BRAIN] = 30;   // with the blood this low: nothing lets go, out and slipping
			Health.markDirty(p);
		});
		ctx.waitTicks(25);
		if (ctx.computeOnClient(mc -> com.yeyito.backrooms.client.hud.HealthFx.risingNow())) throw new AssertionError("a hurt brain should read as fading");
		Qa.shot(ctx, "view-out-0-fading");
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Health.body(p).organs[Body.BRAIN] = 100;
			Health.body(p).blood = 4.6f;
			Health.body(p).conscious = 0.24f;
			Health.markDirty(p);
		});
		// The first glimpse can start 12 ticks after recovery starts and fade during the coming-to screenshot.
		ctx.waitFor(mc -> com.yeyito.backrooms.client.hud.HealthFx.risingNow(), 12);
		Qa.shot(ctx, "view-out-1-coming-to");
		boolean glimpsed = false;
		for (int i = 0; i < 60 && !glimpsed && ctx.computeOnClient(mc -> mc.player.getAttached(Health.BODY).unconscious); i++) {
			ctx.waitTick();
			if (ctx.computeOnClient(mc -> com.yeyito.backrooms.client.hud.HealthFx.glimpseNow()) > 0.6f) {
				Qa.shot(ctx, "view-out-2-glimpse");
				glimpsed = true;
			}
		}
		if (!glimpsed) throw new AssertionError("no glimpse through the lids while coming to");
		for (int i = 0; i < 200 && ctx.computeOnClient(mc -> mc.player.getAttached(Health.BODY).unconscious); i++) ctx.waitTick();
		ctx.waitTicks(10);
		Qa.shot(ctx, "view-out-3-waking");
		ctx.waitTicks(50);
		Qa.shot(ctx, "view-out-4-awake");

		// death: the view must not snap clean
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Health.body(p).organs[Body.HEART] = 0;
			Health.markDirty(p);
		});
		for (int i = 0; i < 40; i++) {
			if (ctx.computeOnClient(mc -> !mc.player.isAlive())) break;
			ctx.waitTick();
		}
		Qa.shot(ctx, "view-3-death-0");
		ctx.waitTicks(10);
		Qa.shot(ctx, "view-4-death-10");
		ctx.waitTicks(30);
		Qa.shot(ctx, "view-5-death-40");
	}
}
