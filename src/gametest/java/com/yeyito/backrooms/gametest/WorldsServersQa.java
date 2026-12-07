package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.BackroomsCreditsScreen;
import com.yeyito.backrooms.client.menu.BackroomsDisconnectedScreen;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.StyledCreateWorld;
import com.yeyito.backrooms.client.menu.StyledWorldOptions;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestSingleplayerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;

/**
 * Lane "worlds-servers": the per-world and per-server columns of the title screen, Add Server / Direct Connect as text
 * rows, Credits (and the credits roll), Optimize's progress, and World Options (Open to LAN), all driven by the real
 * mouse and keyboard. Quick run: BACKROOMS_QA=worlds.
 */
final class WorldsServersQa {
	private WorldsServersQa() {}

	private static final Function<Minecraft, ColumnMenu> TITLE = mc -> ((BackroomsTitleScreen) mc.gui.screen()).menu();

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "worlds: " + what);
	}

	private static void moveTo(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(2);
	}

	private static double[] centre(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		return ctx.computeOnClient(mc -> {
			int[] b = menu.apply(mc).itemBox(mc.font, c, i);
			return new double[]{b[0] + Math.min(b[2], 40) / 2.0, b[1] + b[3] / 2.0};
		});
	}

	private static void click(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		double[] p = centre(ctx, menu, c, i);
		moveTo(ctx, p[0], p[1]);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static void doubleClick(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		double[] p = centre(ctx, menu, c, i);
		moveTo(ctx, p[0], p[1]);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static void key(ClientGameTestContext ctx, int key) {
		ctx.getInput().pressKey(key);
		ctx.waitTicks(2);
	}

	private static String label(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		return ctx.computeOnClient(mc -> menu.apply(mc).label(c, i));
	}

	private static int find(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, String text) {
		return ctx.computeOnClient(mc -> {
			ColumnMenu m = menu.apply(mc);
			for (int i = 0; i < m.size(c); i++) if (m.label(c, i).equals(text)) return i;
			return -1;
		});
	}

	private static int depth(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsTitleScreen t ? t.menu().depth() : -1);
	}

	private static void restCursor(ClientGameTestContext ctx) {
		ctx.getInput().setCursorPos(1900, 1060);
		ctx.waitTicks(2);
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			check(false, name + " threw " + t);
			t.printStackTrace();
		}
	}

	private static String t(String key) {
		return Component.translatable(key).getString();
	}

	/** BACKROOMS_QA=worlds: a world for the LAN screen, then the title screen parts. */
	static void quick(ClientGameTestContext ctx) {
		Qa.mockupWindow(ctx);
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			lan(ctx, world);
		}
		title(ctx);
		ClickQa.finish();
	}

	// ---------- in a world: Open to LAN ----------
	static void lan(ClientGameTestContext ctx, TestSingleplayerContext world) {
		section("lan", () -> {
			Function<Minecraft, ColumnMenu> pause = mc -> ((BackroomsPauseScreen) mc.gui.screen()).menu();
			Function<Minecraft, ColumnMenu> opts = mc -> ((StyledWorldOptions) mc.gui.screen()).backrooms$worldOptionsMenu();
			ctx.setScreen(() -> new PauseScreen(true));
			ctx.waitTicks(10);
			click(ctx, pause, 0, 2);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof WorldOptionsScreen && opts.apply(mc) != null),
					"clicking Open to LAN opens World Options as a text column");
			restCursor(ctx);
			Qa.shot(ctx, "ws-lan-1");
			int lanRow = find(ctx, opts, 0, t("menu.multiplayerOptions.lan"));
			int port = find(ctx, opts, 0, t("lanServer.port"));
			int apply = find(ctx, opts, 0, t("menu.multiplayerOptions.applyChanges"));
			check(lanRow >= 0 && port >= 0 && apply >= 0, "World Options lists LAN, Port Number and Apply Changes (" + lanRow + "," + port + "," + apply + ")");
			int mode = find(ctx, opts, 0, t("options.worldOptions.game_mode"));
			check(mode >= 0, "World Options lists Default Game Mode");
			// keyboard: the column starts on its first row; Down moves, Enter cycles a value row
			int h0 = ctx.computeOnClient(mc -> opts.apply(mc).hover());
			key(ctx, InputConstants.KEY_DOWN);
			check(ctx.computeOnClient(mc -> opts.apply(mc).hover()) != h0, "World Options: Down moves the highlight");
			check(!ctx.computeOnClient(mc -> opts.apply(mc).isEditing()), "World Options: the port is not typed into while LAN is off");
			click(ctx, opts, 0, lanRow);
			check(ctx.computeOnClient(mc -> mc.getSingleplayerServer().isPublished()) == false, "clicking LAN alone does not publish yet");
			click(ctx, opts, 0, port);
			check(ctx.computeOnClient(mc -> opts.apply(mc).isEditing()), "with LAN on, clicking Port Number types into it");
			ctx.getInput().typeChars("25601");
			key(ctx, InputConstants.KEY_RETURN);
			restCursor(ctx);
			Qa.shot(ctx, "ws-lan-2-on");
			click(ctx, opts, 0, apply);
			ctx.waitTicks(10);
			check(ctx.computeOnClient(mc -> mc.getSingleplayerServer().isPublished() && mc.getSingleplayerServer().getPort() == 25601),
					"Apply Changes opens the world to LAN on the typed port");
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsPauseScreen), "Apply Changes returns to the pause menu");
			// Escape from World Options goes back to the pause menu too
			ctx.setScreen(() -> new WorldOptionsScreen(new PauseScreen(true), Qa.mc().level));
			ctx.waitTicks(3);
			key(ctx, InputConstants.KEY_ESCAPE);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsPauseScreen), "Escape in World Options returns to the pause menu");
			ctx.runOnClient(mc -> mc.getSingleplayerServer().unpublishServer());
			ctx.setScreen(() -> null);
			ctx.waitTicks(3);
		});
	}

	// ---------- title screen ----------
	static void title(ClientGameTestContext ctx) {
		worlds(ctx);
		servers(ctx);
		credits(ctx);
		vanillaLists(ctx);
		guiScale4(ctx);
	}

	private static void openTitle(ClientGameTestContext ctx) {
		// a resource reload left by the previous step (packs) ignores clicks until it is done
		ctx.waitFor(mc -> mc.gui.overlay() == null, 1200);
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
	}

	private static void openWorlds(ClientGameTestContext ctx) {
		click(ctx, TITLE, 0, 0);
		ctx.waitFor(mc -> TITLE.apply(mc).depth() == 2 && TITLE.apply(mc).size(1) >= 3, 400);
	}

	private static void worlds(ClientGameTestContext ctx) {
		section("worlds", () -> {
			openTitle(ctx);
			openWorlds(ctx);
			restCursor(ctx);
			Qa.shot(ctx, "ws-1-worlds");
			String original = label(ctx, TITLE, 1, 0);

			// double-click plays the world
			doubleClick(ctx, TITLE, 1, 0);
			ctx.waitFor(mc -> mc.level != null && mc.gui.screen() == null, 2400);
			check(ctx.computeOnClient(mc -> mc.level != null), "double-clicking a world plays it");
			String folder = ctx.computeOnClient(mc -> mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString());
			Path dir = ctx.computeOnClient(mc -> mc.getLevelSource().getBaseDir().resolve(folder));
			new TestSingleplayerContextImpl(ctx, new TestWorldSaveImpl(ctx, dir), ctx.computeOnClient(mc -> mc.getSingleplayerServer())).close();
			ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen && mc.level == null, 600);

			openTitle(ctx);
			openWorlds(ctx);
			int w = find(ctx, TITLE, 1, original);
			click(ctx, TITLE, 1, w);
			check(depth(ctx) == 3 && label(ctx, TITLE, 2, 0).equals("Play"), "clicking a world opens its column (Play first)");
			restCursor(ctx);
			Qa.shot(ctx, "ws-2-world");

			// rename: click the Name row, type (the old name is all selected), Enter
			click(ctx, TITLE, 2, 1);
			check(ctx.computeOnClient(mc -> TITLE.apply(mc).isEditing()), "clicking Name types into it");
			ctx.getInput().typeChars("Renamed World");
			key(ctx, InputConstants.KEY_RETURN);
			ctx.waitFor(mc -> TITLE.apply(mc).label(1, 0).equals("Renamed World") || TITLE.apply(mc).label(1, w).equals("Renamed World"), 200);
			boolean renamed = ctx.computeOnClient(mc -> {
				try {
					return mc.getLevelSource().loadLevelSummaries(mc.getLevelSource().findLevelCandidates()).join().stream()
							.anyMatch(s -> s.getLevelId().equals(folder) && s.getLevelName().equals("Renamed World"));
				} catch (Exception e) {
					return false;
				}
			});
			check(renamed && find(ctx, TITLE, 1, "Renamed World") >= 0, "typing a new name and Enter renames the world (list and level.dat)");
			check(depth(ctx) == 3, "renaming keeps the world's column open");

			// back up
			Path backups = ctx.computeOnClient(mc -> mc.getLevelSource().getBackupPath());
			long before = count(backups, folder);
			click(ctx, TITLE, 2, 2);
			ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen, 1200);
			ctx.waitTicks(5);
			check(count(backups, folder) == before + 1, "Back Up writes a backup zip and comes back to the title screen");
			check(depth(ctx) == 3, "after Back Up the world's column is still open");

			// optimize: the column, then Optimize Only runs and comes back
			click(ctx, TITLE, 2, 4);
			check(depth(ctx) == 4, "clicking Optimize opens its column");
			restCursor(ctx);
			Qa.shot(ctx, "ws-3-optimize");
			int optimizeOnly = find(ctx, TITLE, 3, "Optimize Only");
			click(ctx, TITLE, 3, optimizeOnly);
			ctx.waitFor(mc -> mc.gui.screen() instanceof OptimizeWorldScreen || mc.gui.screen() instanceof BackroomsTitleScreen && TITLE.apply(mc).depth() == 3, 1200);
			ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen, 2400);
			check(depth(ctx) == 3, "Optimize Only optimizes and returns to the world's column");
			// the progress screen, held open after it finishes (a test world optimizes faster than a frame)
			Object[] held = new Object[1];
			ctx.runOnClient(mc -> {
				try {
					var access = mc.getLevelSource().validateAndCreateAccess(folder);
					held[0] = access;
					mc.gui.setScreen(OptimizeWorldScreen.create(mc, ok -> {}, mc.getFixerUpper(), access, false));
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
			ctx.waitTicks(20);
			restCursor(ctx);
			Qa.shot(ctx, "ws-4-optimizing");
			ctx.setScreen(BackroomsTitleScreen::new);
			ctx.runOnClient(mc -> ((net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess) held[0]).safeClose());
			openWorlds(ctx);
			click(ctx, TITLE, 1, find(ctx, TITLE, 1, "Renamed World"));
			check(depth(ctx) == 3, "back in the world's column after the progress screen");

			// re-create opens Create World (restyled) filled in from the world; Escape comes back
			int recreate = find(ctx, TITLE, 2, t("selectWorld.recreate"));
			click(ctx, TITLE, 2, recreate);
			ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 600);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateWorldScreen c && ((StyledCreateWorld) c).backrooms$createMenu() != null
					&& c.getUiState().getName().contains("Renamed World")), "Re-Create opens the restyled Create World with the world's settings");
			key(ctx, InputConstants.KEY_ESCAPE); // stop typing into the name
			key(ctx, InputConstants.KEY_ESCAPE);
			ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen, 200);
			check(depth(ctx) == 3, "leaving Re-Create returns to the world's column");

			// delete: confirm column (also at GUI scale 4, where the parent columns slide off the left), Cancel, then Delete Forever
			int del = find(ctx, TITLE, 2, t("selectWorld.delete"));
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(4);
				mc.resizeGui();
			});
			ctx.waitTicks(3);
			click(ctx, TITLE, 2, del);
			int[] f = ctx.computeOnClient(mc -> {
				int[] b = TITLE.apply(mc).itemBox(mc.font, 3, 0);
				return new int[]{b[0], b[0] + b[2], mc.gui.screen().width};
			});
			check(f[0] >= 0 && f[1] <= f[2], "at GUI scale 4 the Delete confirm column fits on screen " + java.util.Arrays.toString(f));
			restCursor(ctx);
			Qa.shot(ctx, "ws-5b-delete-guiscale4");
			click(ctx, TITLE, 3, 1);
			check(depth(ctx) == 3, "at GUI scale 4, clicking Cancel closes the confirm column");
			Qa.mockupWindow(ctx);
			click(ctx, TITLE, 2, del);
			check(depth(ctx) == 4 && label(ctx, TITLE, 3, 0).equals("Delete Forever"), "clicking Delete asks in a confirm column");
			restCursor(ctx);
			Qa.shot(ctx, "ws-5-delete");
			click(ctx, TITLE, 3, 1);
			check(depth(ctx) == 3 && Files.isDirectory(dir), "Cancel keeps the world");
			click(ctx, TITLE, 2, del);
			click(ctx, TITLE, 3, 0);
			ctx.waitFor(mc -> TITLE.apply(mc).depth() == 2 && find(mc, "Renamed World") < 0, 200);
			check(depth(ctx) == 2 && !Files.exists(dir), "Delete Forever deletes the world folder and drops it from the list");

			// keyboard: Up/Down through the list, Right on a world opens it, Left closes it
			int h = ctx.computeOnClient(mc -> TITLE.apply(mc).hover());
			key(ctx, InputConstants.KEY_DOWN);
			check(ctx.computeOnClient(mc -> TITLE.apply(mc).hover()) != h, "Down moves through the worlds column");
			if (!label(ctx, TITLE, 1, 0).equals(t("menu.backrooms.new_world"))) {
				ctx.runOnClient(mc -> TITLE.apply(mc).currentItem(0));
				key(ctx, InputConstants.KEY_RIGHT);
				check(depth(ctx) == 3, "Right on a world opens its column");
				key(ctx, InputConstants.KEY_LEFT);
				check(depth(ctx) == 2, "Left closes the world's column");
			}
		});
	}

	private static int find(Minecraft mc, String text) {
		ColumnMenu m = TITLE.apply(mc);
		for (int i = 0; i < m.size(1); i++) if (m.label(1, i).equals(text)) return i;
		return -1;
	}

	private static long count(Path backups, String folder) {
		if (!Files.isDirectory(backups)) return 0;
		try (Stream<Path> s = Files.list(backups)) {
			return s.filter(p -> p.getFileName().toString().contains(folder)).count();
		} catch (Exception e) {
			return -1;
		}
	}

	private static ServerData saved(ClientGameTestContext ctx, String ip) {
		return ctx.computeOnClient(mc -> {
			ServerList list = new ServerList(mc);
			list.load();
			for (int i = 0; i < list.size(); i++) if (list.get(i).ip.equals(ip)) return list.get(i);
			return null;
		});
	}

	private static void servers(ClientGameTestContext ctx) {
		section("servers", () -> {
			openTitle(ctx);
			click(ctx, TITLE, 0, 1);
			check(depth(ctx) == 2, "clicking Multiplayer opens the servers column");
			int add = find(ctx, TITLE, 1, t("menu.backrooms.add_server"));
			click(ctx, TITLE, 1, add);
			check(depth(ctx) == 3 && ctx.computeOnClient(mc -> TITLE.apply(mc).isEditing()), "Add Server opens text rows, typing into Name");
			ctx.getInput().typeChars("Test Server");
			key(ctx, InputConstants.KEY_RETURN);
			check(ctx.computeOnClient(mc -> TITLE.apply(mc).isEditing() && TITLE.apply(mc).hover() == 1), "Enter on Name moves on to typing the Address");
			ctx.getInput().typeChars("127.0.0.1:25599");
			restCursor(ctx);
			Qa.shot(ctx, "ws-6-add-server");
			key(ctx, InputConstants.KEY_RETURN);
			ServerData d = saved(ctx, "127.0.0.1:25599");
			check(d != null && d.name.equals("Test Server") && depth(ctx) == 2, "Enter on Address adds the server and closes Add Server");
			int row = find(ctx, TITLE, 1, "Test Server");
			check(row >= 0, "the new server is in the servers column");

			click(ctx, TITLE, 1, row);
			check(depth(ctx) == 3 && label(ctx, TITLE, 2, 0).equals("Join"), "clicking a server opens its column (Join first)");
			restCursor(ctx);
			Qa.shot(ctx, "ws-7-server");
			click(ctx, TITLE, 2, 1);
			ctx.getInput().typeChars("Renamed Server");
			key(ctx, InputConstants.KEY_RETURN);
			check("Renamed Server".equals(saved(ctx, "127.0.0.1:25599").name) && label(ctx, TITLE, 1, row).equals("Renamed Server"),
					"typing a new name renames the server (saved, and in the list)");
			click(ctx, TITLE, 2, 2);
			ctx.getInput().typeChars("127.0.0.1:25598");
			click(ctx, TITLE, 2, 3); // clicking another row ends typing (and cycles Resource Packs)
			ServerData moved = saved(ctx, "127.0.0.1:25598");
			check(moved != null && moved.name.equals("Renamed Server"), "typing a new address and clicking away saves it");
			check(moved != null && moved.getResourcePackStatus() != ServerData.ServerPackStatus.PROMPT, "clicking Resource Packs cycles it");

			int remove = find(ctx, TITLE, 2, "Remove");
			click(ctx, TITLE, 2, remove);
			check(depth(ctx) == 4, "clicking Remove asks in a confirm column");
			restCursor(ctx);
			Qa.shot(ctx, "ws-8-remove");
			click(ctx, TITLE, 3, 0);
			check(saved(ctx, "127.0.0.1:25598") == null && depth(ctx) == 2 && find(ctx, TITLE, 1, "Renamed Server") < 0,
					"Remove deletes the server and returns to the list");

			// Direct Connect: typing into the address at once; Enter connects (nothing listens: the failure screen, then back)
			int direct = find(ctx, TITLE, 1, t("menu.backrooms.direct_connect"));
			click(ctx, TITLE, 1, direct);
			check(depth(ctx) == 3 && ctx.computeOnClient(mc -> TITLE.apply(mc).isEditing()), "Direct Connect opens with the address being typed");
			ctx.getInput().typeChars("127.0.0.1:1");
			restCursor(ctx);
			Qa.shot(ctx, "ws-9-direct");
			key(ctx, InputConstants.KEY_RETURN);
			ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsDisconnectedScreen, 1200);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsDisconnectedScreen && "127.0.0.1:1".equals(mc.options.lastMpIp)),
					"Enter in Direct Connect connects to the address (and remembers it)");
			ctx.waitTicks(3);
			ctx.runOnClient(mc -> {
				ColumnMenu m = ((BackroomsDisconnectedScreen) mc.gui.screen()).menu();
				m.activate(m.currentItem(m.size(0) - 1));
			});
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsTitleScreen), "back from the failed connection lands on the title screen");
		});
	}

	private static void credits(ClientGameTestContext ctx) {
		section("credits", () -> {
			openTitle(ctx);
			int[] at = ctx.computeOnClient(mc -> {
				var s = mc.gui.screen();
				int w = mc.font.width(Component.translatable("title.credits"));
				return new int[]{s.width - 8 - w / 2, s.height - 6};
			});
			moveTo(ctx, at[0], at[1]);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsCreditsScreen), "the credits line opens the restyled Credits");
			Function<Minecraft, ColumnMenu> m = mc -> ((BackroomsCreditsScreen) mc.gui.screen()).menu();
			restCursor(ctx);
			Qa.shot(ctx, "ws-10-credits");
			click(ctx, m, 0, 0);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof WinScreen), "clicking Credits rolls the credits");
			ctx.waitTicks(200);
			Qa.shot(ctx, "ws-11-roll");
			key(ctx, InputConstants.KEY_ESCAPE);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsCreditsScreen), "Escape ends the roll back at Credits");
			click(ctx, m, 0, 3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsTitleScreen), "Back returns to the title screen");
		});
	}

	private static void vanillaLists(ClientGameTestContext ctx) {
		section("vanilla lists", () -> {
			ctx.setScreen(() -> new JoinMultiplayerScreen(new BackroomsTitleScreen()));
			ctx.waitTicks(3);
			check(depth(ctx) == 2 && label(ctx, TITLE, 0, 1).equals(t("menu.multiplayer")) && find(ctx, TITLE, 1, t("menu.backrooms.direct_connect")) >= 0,
					"vanilla's server list (leaving a server) opens the title screen at Multiplayer");
			ctx.setScreen(() -> new SelectWorldScreen(new BackroomsTitleScreen()));
			ctx.waitTicks(3);
			check(depth(ctx) == 2 && find(ctx, TITLE, 1, t("menu.backrooms.new_world")) >= 0, "vanilla's world list opens the title screen at Singleplayer");
			ctx.setScreen(() -> new CreditsAndAttributionScreen(new BackroomsTitleScreen()));
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsCreditsScreen), "vanilla's Credits and Attribution is replaced");
		});
	}

	/** GUI scale 4 (480x270): the deepest column stays on screen; parent columns slide off the left. */
	private static void guiScale4(ClientGameTestContext ctx) {
		section("gui scale 4", () -> {
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(4);
				mc.resizeGui();
			});
			ctx.waitTicks(3);
			openTitle(ctx);
			click(ctx, TITLE, 0, 1);
			int add = find(ctx, TITLE, 1, t("menu.backrooms.add_server"));
			click(ctx, TITLE, 1, add);
			int[] fit = ctx.computeOnClient(mc -> {
				int[] b = TITLE.apply(mc).itemBox(mc.font, 2, 0);
				return new int[]{b[0], b[0] + 210, mc.gui.screen().width};
			});
			check(fit[0] >= 0 && fit[1] <= fit[2], "at GUI scale 4 Add Server's rows fit on screen " + java.util.Arrays.toString(fit));
			restCursor(ctx);
			Qa.shot(ctx, "ws-12-add-server-guiscale4");
			key(ctx, InputConstants.KEY_ESCAPE);
			key(ctx, InputConstants.KEY_ESCAPE);
			check(depth(ctx) == 2, "Escape stops typing, then closes Add Server");
			Qa.mockupWindow(ctx);
			openTitle(ctx);
		});
	}
}
