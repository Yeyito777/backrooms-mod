package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.level.WakingScreen;
import com.yeyito.backrooms.client.menu.BackroomsDisconnectedScreen;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.BlackScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.StyledConnect;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;

/**
 * The way into a world and a server from the title screen, clicked with the mouse: every screen that opens on the way is
 * recorded and must be one of ours (black, waking, our menus); vanilla's loading screens must not show.
 */
final class LoadingQa {
	private LoadingQa() {}

	private static final List<String> SEEN = new ArrayList<>();
	private static boolean hooked;
	private static final Set<Class<?>> OURS = Set.of(BlackScreen.class, WakingScreen.class, BackroomsTitleScreen.class, BackroomsPauseScreen.class,
			BackroomsDisconnectedScreen.class, ConnectScreen.class);

	private static void record(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			if (!hooked) {
				hooked = true;
				ScreenEvents.BEFORE_INIT.register((client, screen, w, h) -> SEEN.add(screen.getClass().getName()));
			}
			SEEN.clear();
		});
	}

	private static List<String> seen(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> List.copyOf(SEEN));
	}

	private static boolean allOurs(List<String> seen) {
		for (String name : seen) {
			boolean ok = false;
			for (Class<?> c : OURS) ok |= c.getName().equals(name);
			if (!ok) return false;
		}
		return true;
	}

	private static ColumnMenu title(net.minecraft.client.Minecraft mc) {
		return ((BackroomsTitleScreen) mc.gui.screen()).menu();
	}

	private static void clickItem(ClientGameTestContext ctx, java.util.function.Function<net.minecraft.client.Minecraft, ColumnMenu> menu, int c, int i) {
		double[] p = ctx.computeOnClient(mc -> {
			int[] b = menu.apply(mc).itemBox(mc.font, c, i);
			double s = mc.getWindow().getGuiScale();
			return new double[]{(b[0] + b[2] / 2.0) * s, (b[1] + b[3] / 2.0) * s};
		});
		ctx.getInput().setCursorPos(p[0], p[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}

	/** Runs from the title screen, after the walkthrough's world is closed (its save stays in the list). */
	static void run(ClientGameTestContext ctx, net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save) {
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen, 200);
		ctx.waitTicks(5);

		// Singleplayer -> the world -> in game
		clickItem(ctx, LoadingQa::title, 0, 0);
		ctx.waitFor(mc -> title(mc).depth() == 2 && title(mc).size(1) > 2, 200);
		record(ctx);
		clickItem(ctx, LoadingQa::title, 1, 0);
		clickItem(ctx, LoadingQa::title, 2, 0); // the world's column: Play
		ctx.waitFor(mc -> mc.gui.screen() instanceof WakingScreen, 600);
		Qa.shot(ctx, "load-1-waking-black");
		ctx.waitFor(mc -> mc.gui.screen() instanceof WakingScreen w && w.openStartMs() >= 0, 600);
		ctx.waitTicks(6);
		Qa.shot(ctx, "load-2-eyes-opening");
		ctx.waitFor(mc -> mc.gui.screen() == null && mc.level != null, 600);
		List<String> in = seen(ctx);
		ClickQa.check(allOurs(in), "loading: Singleplayer world entry shows only our screens " + in);

		// Leaving: the harness drives the server's ticks, so quitting a world it didn't open would deadlock the test;
		// hand the running server to its context and let it disconnect (the same disconnect Save and Quit runs).
		record(ctx);
		net.minecraft.server.MinecraftServer server = ctx.computeOnClient(mc -> mc.getSingleplayerServer());
		new net.fabricmc.fabric.impl.client.gametest.context.TestSingleplayerContextImpl(ctx, save, server).close();
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen && mc.level == null, 600);
		List<String> out = seen(ctx);
		ClickQa.check(allOurs(out), "loading: leaving the world shows only our screens " + out);
		ctx.waitTicks(5);

		// Multiplayer, a server that never answers: black, then status + Cancel; Cancel by mouse goes back
		ctx.runOnClient(mc -> {
			ServerList list = new ServerList(mc);
			list.load();
			// Its own entries under known names (other modes in this game directory add, rename and delete servers):
			// one that never answers and a port nothing listens on.
			for (String ip : new String[]{"10.255.255.1", "127.0.0.1:1"}) {
				for (ServerData d; (d = list.get(ip)) != null; ) list.remove(d);
			}
			list.add(new ServerData("Silent", "10.255.255.1", ServerData.Type.OTHER), false);
			list.add(new ServerData("Survivors", "127.0.0.1:1", ServerData.Type.OTHER), false);
			list.save();
		});
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
		clickItem(ctx, LoadingQa::title, 0, 1);
		int silent = ctx.computeOnClient(mc -> {
			ColumnMenu m = title(mc);
			for (int i = 0; i < m.size(1); i++) if (m.label(1, i).equals("Silent")) return i;
			return -1;
		});
		record(ctx);
		clickItem(ctx, LoadingQa::title, 1, silent);
		clickItem(ctx, LoadingQa::title, 2, 0); // the server's column: Join
		ctx.waitFor(mc -> mc.gui.screen() instanceof ConnectScreen, 100);
		Qa.shot(ctx, "load-3-connect-quiet");
		ctx.waitTicks(40);
		Qa.shot(ctx, "load-4-connect-status");
		clickItem(ctx, mc -> ((StyledConnect) mc.gui.screen()).backrooms$connectMenu(), 0, 0);
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen, 100);
		ClickQa.check(true, "loading: Cancel while connecting goes back to the title screen");

		// a refused connection: the failure screen in our style, Back by mouse
		record(ctx);
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
		clickItem(ctx, LoadingQa::title, 0, 1);
		int refused = ctx.computeOnClient(mc -> {
			ColumnMenu m = title(mc);
			for (int i = 0; i < m.size(1); i++) if (m.label(1, i).equals("Survivors")) return i;
			return -1;
		});
		clickItem(ctx, LoadingQa::title, 1, refused);
		clickItem(ctx, LoadingQa::title, 2, 0); // the server's column: Join
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsDisconnectedScreen, 400);
		ctx.getInput().setCursorPos(1800, 900);
		Qa.shot(ctx, "load-5-connect-failed");
		clickItem(ctx, mc -> ((BackroomsDisconnectedScreen) mc.gui.screen()).menu(), 0, 0);
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen, 100);
		List<String> mp = seen(ctx);
		ClickQa.check(allOurs(mp), "loading: a failed connection shows only our screens " + mp);
		ctx.runOnClient(mc -> {
			ServerList list = new ServerList(mc);
			list.load();
			ServerData s = list.get("10.255.255.1");
			if (s != null) {
				list.remove(s);
				list.save();
			}
		});
	}
}
