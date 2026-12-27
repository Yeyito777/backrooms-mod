package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.curio.TimeStopFx;
import com.yeyito.backrooms.client.hud.AfflictionFx;
import com.yeyito.backrooms.client.inventory.ClientCodex;
import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.level.ExploredMap;
import com.yeyito.backrooms.client.level.WakingScreen;
import com.yeyito.backrooms.client.moodle.Moodles;
import com.yeyito.backrooms.curio.TimeStop;
import com.yeyito.backrooms.effect.Moodle;
import com.yeyito.backrooms.health.Afflictions;
import com.yeyito.backrooms.world.Level1;
import java.io.File;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;

/** Closing screens, changing dimensions and leaving the game must release the old screen, level and server. */
final class ClientCleanupQa {
	private ClientCleanupQa() {}

	private static Object field(Object owner, String name) {
		try {
			Class<?> c = owner instanceof Class<?> type ? type : owner.getClass();
			var f = c.getDeclaredField(name);
			f.setAccessible(true);
			return f.get(owner);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static boolean remembersDoll(Minecraft mc) {
		Object click = field(mc.mouseHandler, "lastClick");
		return click != null && field(click, "screen") instanceof PaperDollScreen;
	}

	private static boolean noModels() {
		return field(CodexTab.class, "modelsLevel") == null && ((Map<?, ?>) field(CodexTab.class, "MODELS")).isEmpty();
	}

	private static void stopTime(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(server -> TimeStop.start(server.getPlayerList().getPlayers().getFirst()));
		ctx.waitFor(mc -> TimeStopFx.inside() && TimeStopFx.strength() > 0, 40);
	}

	static void run(ClientGameTestContext ctx) {
		File map;
		long previousSave;
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			ctx.runOnClient(mc -> ClientCodex.add("entities/tenant"));
			ctx.setScreen(() -> {
				var doll = new PaperDollScreen(Qa.mc().player);
				doll.setCodexCategory(1);
				return doll;
			});
			// A real, handled GUI click keeps the screen available for vanilla double clicks.
			int[] tab = ctx.computeOnClient(mc -> {
				int[] p = ((PaperDollScreen) mc.gui.screen()).tabCenter(PaperDollScreen.Tab.CODEX);
				int scale = mc.getWindow().getGuiScale();
				return new int[] {p[0] * scale, p[1] * scale};
			});
			ctx.getInput().setCursorPos(tab[0], tab[1]);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.tab() == PaperDollScreen.Tab.CODEX, 40);
			ClickQa.check(ctx.computeOnClient(ClientCleanupQa::remembersDoll), "cleanup: the active inventory can still receive double clicks");
			Qa.shot(ctx, "cleanup-creatures");
			ClickQa.check(ctx.computeOnClient(mc -> field(CodexTab.class, "modelsLevel") == mc.level
					&& !((Map<?, ?>) field(CodexTab.class, "MODELS")).isEmpty()), "cleanup: rendered a creature in the current level");
			ctx.setScreen(() -> null);
			stopTime(ctx, world);
			world.getServer().runCommand("execute in backrooms:level_1 run tp @p 0 2 0");
			ctx.waitFor(mc -> mc.level != null && mc.level.dimension() == Level1.LEVEL && mc.gui.screen() == null, 600);
			ClickQa.check(!ctx.computeOnClient(ClientCleanupQa::remembersDoll), "cleanup: a GUI click no longer retains a closed inventory and its player");
			ClickQa.check(ctx.computeOnClient(mc -> noModels()), "cleanup: changing dimension releases the creature previews and their level");
			ClickQa.check(ctx.computeOnClient(mc -> !TimeStopFx.inside()), "cleanup: stopped time ends when leaving the dimension");
			// Move even if a previous test visited this same column (test saves can share a folder name).
			map = ctx.computeOnClient(mc -> ExploredMap.fileForTests().toFile());
			previousSave = map.lastModified();
			world.getServer().runCommand("execute in backrooms:level_1 run tp @p 1 2 0");
			ctx.waitFor(mc -> mc.player.getBlockX() == 1, 60);
			world.getServer().runCommand("execute at @p run setblock ~ ~ ~ water");
			ctx.waitFor(mc -> mc.player.isInWater(), 120);
			ClickQa.check(ctx.computeOnClient(mc -> Moodles.current(mc.player).stream().anyMatch(m -> m.kind() == Moodle.WET)), "cleanup: wet before leaving");
			stopTime(ctx, world);
			world.getServer().runOnServer(server -> ServerPlayNetworking.send(server.getPlayerList().getPlayers().getFirst(),
					new Afflictions.Hurt(0, 0, 5, Afflictions.CONCUSS)));
			ctx.waitFor(mc -> TimeStopFx.strength() > 0 && AfflictionFx.blur() > 0, 40);
		}
		ctx.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null, 200);
		ClickQa.check(ctx.computeOnClient(mc -> field(ExploredMap.class, "keyOf") == null), "cleanup: map releases the stopped server");
		ClickQa.check(ctx.computeOnClient(mc -> field(WakingScreen.class, "last") == null), "cleanup: drops the previous world's captured frame");
		ClickQa.check(map.lastModified() > previousSave, "cleanup: disconnect saved the last map");
		ClickQa.check(ctx.computeOnClient(mc -> Level1.knownSeed() == null), "cleanup: forgot the previous server's seed");
		ClickQa.check(ctx.computeOnClient(mc -> TimeStopFx.strength() == 0), "cleanup: no stopped clock at the title");
		try (TestSingleplayerContext next = ctx.worldBuilder().create()) {
			ctx.waitFor(mc -> mc.player != null && mc.level != null, 200);
			ClickQa.check(ctx.computeOnClient(mc -> Moodles.current(mc.player).stream().noneMatch(m -> m.kind() == Moodle.WET)), "cleanup: dry in the new world");
			ClickQa.check(ctx.computeOnClient(mc -> AfflictionFx.blur() == 0), "cleanup: no concussion blur in the new world");
		}
	}
}
