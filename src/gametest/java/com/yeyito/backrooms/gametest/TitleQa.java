package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.CalibrationScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;

/** Title screen and its drill-down columns (design/titlescreen/menus/1-4). */
final class TitleQa {
	private TitleQa() {}

	static void run(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			ServerList list = new ServerList(mc);
			list.load();
			if (list.get("127.0.0.1:1") == null) {
				list.add(new ServerData("Survivors", "127.0.0.1:1", ServerData.Type.OTHER), false);
				list.save();
			}
		});
		for (int notch : new int[]{2, 13}) {
			ctx.setScreen(() -> {
				CalibrationScreen c = new CalibrationScreen(() -> {});
				return c;
			});
			ctx.runOnClient(mc -> ((CalibrationScreen) mc.gui.screen()).setNotch(notch));
			ctx.getInput().setCursorPos(1800, 900);
			Qa.shot(ctx, "calibration-notch-" + (notch + 1));
		}
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.getInput().setCursorPos(1800, 900);
		ctx.waitTicks(10);
		Qa.shot(ctx, "title-1-main");
		step(ctx, 0, "title-2-singleplayer");
		step(ctx, 1, "title-3-multiplayer");
		ctx.runOnClient(mc -> {
			ColumnMenu m = menu(mc);
			m.closeAll();
			m.activate(m.rootItem(2));
			m.activate(m.currentItem(0));
		});
		Qa.shot(ctx, "title-4-options-video");
		ctx.runOnClient(mc -> menu(mc).closeAll());
	}

	private static void step(ClientGameTestContext ctx, int root, String name) {
		ctx.runOnClient(mc -> {
			ColumnMenu m = menu(mc);
			m.closeAll();
			m.activate(m.rootItem(root));
		});
		ctx.waitTicks(20);
		Qa.shot(ctx, name);
	}

	private static ColumnMenu menu(net.minecraft.client.Minecraft mc) {
		return ((BackroomsTitleScreen) mc.gui.screen()).menu();
	}
}
