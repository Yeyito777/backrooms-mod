package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.PauseScreen;

/** Pause menu P1 (design/pause/1-pause.png, 2-options.png): overlay on the live game. */
final class PauseQa {
	private PauseQa() {}

	static void run(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new PauseScreen(true));
		ctx.getInput().setCursorPos(1800, 900);
		ctx.waitTicks(10);
		if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsPauseScreen)) throw new AssertionError("pause menu not replaced");
		Qa.shot(ctx, "pause-1");
		ctx.runOnClient(mc -> {
			ColumnMenu m = ((BackroomsPauseScreen) mc.gui.screen()).menu();
			m.activate(m.rootItem(1));
			m.activate(m.currentItem(0));
		});
		ctx.waitTicks(10);
		Qa.shot(ctx, "pause-2-options");
		ctx.setScreen(() -> null);
	}
}
