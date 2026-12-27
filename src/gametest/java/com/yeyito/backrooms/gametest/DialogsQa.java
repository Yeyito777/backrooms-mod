package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.DialogStyle;
import java.lang.ref.WeakReference;
import java.net.URI;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.FileFixerAbortedScreen;
import net.minecraft.client.gui.screens.GenericWaitingScreen;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.client.gui.screens.multiplayer.RestrictionsScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.gui.screens.worldselection.ConfirmExperimentalFeaturesScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

/**
 * Lane 3 "dialogs": every system dialog in the title screen's text style (DialogStyle) plus the F3+F4 switcher, driven
 * by the real mouse and keyboard. Each check is a "[click-qa] PASS/FAIL dialogs: ..." line; shots are dialogs-*.png.
 */
final class DialogsQa {
	private DialogsQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "dialogs: " + what);
	}

	// ---------- input ----------
	private static void moveTo(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, int[] p) {
		moveTo(ctx, p[0], p[1]);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static void key(ClientGameTestContext ctx, int key) {
		ctx.getInput().pressKey(key);
		ctx.waitTicks(3);
	}

	private static DialogStyle.View view(Minecraft mc) {
		return DialogStyle.view(mc.gui.screen());
	}

	/** Centre of item i of the dialog's column. */
	private static int[] item(ClientGameTestContext ctx, int i) {
		return ctx.computeOnClient(mc -> {
			int[] b = view(mc).menu.itemBox(mc.font, 0, i);
			return new int[]{b[0] + Math.min(b[2], 40) / 2 + 2, b[1] + b[3] / 2};
		});
	}

	private static int index(ClientGameTestContext ctx, String key) {
		String label = Component.translatable(key).getString();
		return ctx.computeOnClient(mc -> {
			var m = view(mc).menu;
			for (int i = 0; i < m.size(0); i++) if (m.label(0, i).equals(label)) return i;
			return -1;
		});
	}

	private static String screenName(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName());
	}

	/** Opens a screen, checks it is restyled and shows its text, takes a shot. */
	private static void open(ClientGameTestContext ctx, String name, Supplier<Screen> screen, String expectText) {
		ctx.setScreen(screen::get);
		ctx.getInput().setCursorPos(1900, 1060);
		ctx.waitTicks(4);
		boolean styled = ctx.computeOnClient(mc -> mc.gui.screen() != null && DialogStyle.styled(mc.gui.screen()) && view(mc).supported());
		check(styled, name + ": restyled (" + screenName(ctx) + ")");
		if (expectText != null) {
			String want = Component.translatable(expectText).getString();
			boolean has = ctx.computeOnClient(mc -> view(mc).text().stream().anyMatch(c -> c.getString().contains(want.length() > 30 ? want.substring(0, 30) : want)));
			check(has, name + ": shows its message");
		}
		Qa.shot(ctx, "dialogs-" + name);
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			check(false, name + " threw " + t);
			t.printStackTrace();
		}
	}

	// ---------- out of a world: the dimmed room behind ----------
	static void title(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new ConfirmScreen(answer -> {}, Component.literal("QA"), Component.literal("Close")));
		var oldView = ctx.computeOnClient(mc -> new WeakReference<>(view(mc)));
		section("confirm", () -> {
			AtomicReference<Boolean> result = new AtomicReference<>();
			Supplier<Screen> confirm = () -> new ConfirmScreen(result::set, Component.literal("Delete this world?"),
					Component.literal("'New World' will be lost forever! (A long time!)"));
			open(ctx, "confirm", confirm, null);
			int[] yes = item(ctx, 0), no = item(ctx, 1);
			moveTo(ctx, no[0], no[1]);
			check(ctx.computeOnClient(mc -> view(mc).menu.hover()) == 1, "confirm: hovering No moves the highlight to it");
			Qa.shot(ctx, "dialogs-confirm-hover-no");
			// a click on blank space must not reach vanilla's hidden buttons (centred, where Yes/No used to be)
			ctx.computeOnClient(mc -> { result.set(null); return 0; });
			int[] centre = ctx.computeOnClient(mc -> new int[]{mc.gui.screen().width / 2 - 40, mc.gui.screen().height / 2 + 30});
			for (int dy = -40; dy <= 40; dy += 10) click(ctx, new int[]{centre[0], centre[1] + dy});
			check(result.get() == null && screenName(ctx).equals("ConfirmScreen"), "confirm: clicks off the column do nothing");
			click(ctx, no);
			check(Boolean.FALSE.equals(result.get()), "confirm: clicking No answers no");
			ctx.setScreen(confirm::get);
			ctx.waitTicks(3);
			click(ctx, item(ctx, 0));
			check(Boolean.TRUE.equals(result.get()), "confirm: clicking Yes answers yes");
			result.set(null);
			ctx.setScreen(confirm::get);
			ctx.waitTicks(3);
			key(ctx, InputConstants.KEY_DOWN);
			key(ctx, InputConstants.KEY_RETURN);
			check(Boolean.FALSE.equals(result.get()), "confirm: Down then Enter answers no");
			result.set(null);
			ctx.setScreen(confirm::get);
			ctx.waitTicks(3);
			key(ctx, InputConstants.KEY_RETURN);
			check(Boolean.TRUE.equals(result.get()), "confirm: Enter on the first item answers yes");
			result.set(null);
			ctx.setScreen(confirm::get);
			ctx.waitTicks(3);
			key(ctx, InputConstants.KEY_ESCAPE);
			check(Boolean.FALSE.equals(result.get()), "confirm: Esc answers no (vanilla's Esc)");
			// delayed buttons stay dim until vanilla enables them
			ctx.setScreen(() -> {
				ConfirmScreen s = (ConfirmScreen) confirm.get();
				return s;
			});
			ctx.waitTicks(2);
			ctx.runOnClient(mc -> ((ConfirmScreen) mc.gui.screen()).setDelay(30));
			result.set(null);
			click(ctx, item(ctx, 0));
			check(result.get() == null, "confirm: a delayed Yes can't be clicked yet");
			ctx.waitTicks(32);
			click(ctx, item(ctx, 0));
			check(Boolean.TRUE.equals(result.get()), "confirm: the delayed Yes works once enabled");
		});

		// The view holds the dialog, its widgets and their callbacks. A static map can keep all of them alive.
		var control = new WeakReference<>(new Object());
		for (int i = 0; i < 3 && !oldView.refersTo(null); i++) {
			System.gc();
			ctx.waitTick();
		}
		if (oldView.refersTo(null) || control.refersTo(null)) check(oldView.refersTo(null), "closed dialog is collectible");

		section("link", () -> {
			AtomicReference<Boolean> result = new AtomicReference<>();
			String url = "https://www.minecraft.net/en-us/eula";
			Supplier<Screen> link = () -> new ConfirmLinkScreen(result::set, URI.create(url), false);
			open(ctx, "link", link, null);
			int copy = index(ctx, "chat.copy");
			check(copy >= 0, "link: has Copy to Clipboard");
			ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard(""));
			click(ctx, item(ctx, copy));
			check(url.equals(ctx.computeOnClient(mc -> mc.keyboardHandler.getClipboard())), "link: Copy to Clipboard copies the link");
			ctx.setScreen(link::get);
			ctx.waitTicks(3);
			int no = index(ctx, "gui.no");
			click(ctx, item(ctx, no));
			check(Boolean.FALSE.equals(result.get()), "link: No answers no");
		});

		section("alert", () -> {
			AtomicInteger ran = new AtomicInteger();
			open(ctx, "alert", () -> new AlertScreen(ran::incrementAndGet, Component.translatable("selectWorld.unable_to_load"),
					Component.translatable("multiplayer.socialInteractions.not_available")), "multiplayer.socialInteractions.not_available");
			click(ctx, item(ctx, 0));
			check(ran.get() == 1, "alert: clicking Ok runs it");
		});

		section("backup", () -> {
			AtomicReference<String> result = new AtomicReference<>();
			AtomicInteger cancelled = new AtomicInteger();
			Supplier<Screen> backup = () -> new BackupConfirmScreen(cancelled::incrementAndGet, (b, erase) -> result.set(b + "/" + erase),
					Component.translatable("selectWorld.backupQuestion.customized"), Component.translatable("selectWorld.backupWarning.customized"), true);
			open(ctx, "backup", backup, "selectWorld.backupWarning.customized");
			int erase = index(ctx, "selectWorld.backupEraseCache");
			check(erase >= 0, "backup: has the Erase cache row");
			String before = ctx.computeOnClient(mc -> ((net.minecraft.client.gui.components.Checkbox) findChild(mc.gui.screen(), net.minecraft.client.gui.components.Checkbox.class)).selected() + "");
			click(ctx, item(ctx, erase));
			String after = ctx.computeOnClient(mc -> ((net.minecraft.client.gui.components.Checkbox) findChild(mc.gui.screen(), net.minecraft.client.gui.components.Checkbox.class)).selected() + "");
			check(!before.equals(after), "backup: clicking Erase cache toggles it");
			Qa.shot(ctx, "dialogs-backup-erase-on");
			click(ctx, item(ctx, index(ctx, "selectWorld.backupJoinSkipButton")));
			check("false/true".equals(result.get()), "backup: Load Without Backup proceeds without backup, erase on (" + result.get() + ")");
			ctx.setScreen(backup::get);
			ctx.waitTicks(3);
			key(ctx, InputConstants.KEY_ESCAPE);
			check(cancelled.get() == 1, "backup: Esc cancels");
		});

		section("experimental", () -> {
			AtomicReference<Boolean> result = new AtomicReference<>();
			Supplier<Screen> exp = () -> new ConfirmExperimentalFeaturesScreen(
					List.copyOf(Minecraft.getInstance().getResourcePackRepository().getAvailablePacks()).subList(0, 1), result::set);
			open(ctx, "experimental", exp, "selectWorld.experimental.message");
			click(ctx, item(ctx, index(ctx, "selectWorld.experimental.details")));
			check(screenName(ctx).equals("DetailsScreen"), "experimental: Details opens the details");
			boolean styled = ctx.computeOnClient(mc -> DialogStyle.styled(mc.gui.screen()) && view(mc).supported());
			check(styled, "experimental: details restyled");
			Qa.shot(ctx, "dialogs-experimental-details");
			key(ctx, InputConstants.KEY_ESCAPE);
			check(screenName(ctx).equals("ConfirmExperimentalFeaturesScreen"), "experimental: Esc in details goes back");
			click(ctx, item(ctx, index(ctx, "gui.proceed")));
			check(Boolean.TRUE.equals(result.get()), "experimental: Proceed answers yes");
		});

		section("onboarding", () -> {
			AtomicInteger closed = new AtomicInteger();
			open(ctx, "onboarding", () -> new AccessibilityOnboardingScreen(Minecraft.getInstance().options, closed::incrementAndGet), null);
			int cont = index(ctx, "gui.continue");
			check(cont >= 0, "onboarding: has Continue");
			click(ctx, item(ctx, cont));
			check(closed.get() == 1, "onboarding: Continue closes it");
		});

		section("safety", () -> {
			open(ctx, "safety", () -> new SafetyScreen(null), "multiplayerWarning.message");
			check(ctx.computeOnClient(mc -> view(mc).menu.size(0)) >= 3, "safety: checkbox and both buttons are rows");
		});

		section("code of conduct", () -> {
			StringBuilder rules = new StringBuilder();
			for (int i = 1; i <= 40; i++) rules.append(i).append(". Do not wander off alone past the yellow rooms; stay where the lights hum.\n");
			AtomicReference<Boolean> result = new AtomicReference<>();
			open(ctx, "code-of-conduct", () -> new net.minecraft.client.gui.screens.multiplayer.CodeOfConductScreen(null, null, rules.toString(), result::set), null);
			int[] area = ctx.computeOnClient(mc -> view(mc).textArea());
			moveTo(ctx, area[0] + 40, area[1] + area[2] / 2);
			ctx.getInput().scroll(-3);
			ctx.waitTicks(3);
			int scrolled = ctx.computeOnClient(mc -> view(mc).textScroll());
			check(scrolled > 0, "code of conduct: the wheel scrolls the long text (" + scrolled + ")");
			Qa.shot(ctx, "dialogs-code-of-conduct-scrolled");
			boolean fits = ctx.computeOnClient(mc -> {
				int[] b = view(mc).menu.itemBox(mc.font, 0, view(mc).menu.size(0) - 1);
				return b[1] + b[3] <= mc.gui.screen().height;
			});
			check(fits, "code of conduct: every button stays on screen under the long text");
			ctx.runOnClient(mc -> mc.options.guiScale().set(4));
			ctx.runOnClient(Minecraft::resizeGui);
			ctx.waitTicks(3);
			boolean fits4 = ctx.computeOnClient(mc -> {
				int[] b = view(mc).menu.itemBox(mc.font, 0, view(mc).menu.size(0) - 1);
				return b[1] + b[3] <= mc.gui.screen().height;
			});
			check(fits4, "code of conduct: buttons stay on screen at GUI scale 4");
			Qa.shot(ctx, "dialogs-code-of-conduct-scale4");
			ctx.runOnClient(mc -> mc.options.guiScale().set(3));
			ctx.runOnClient(Minecraft::resizeGui);
			ctx.waitTicks(2);
			click(ctx, item(ctx, index(ctx, "gui.acknowledge")));
			check(Boolean.TRUE.equals(result.get()), "code of conduct: Acknowledge answers yes");
		});

		section("telemetry", () -> {
			open(ctx, "telemetry", () -> new TelemetryInfoScreen(null, Minecraft.getInstance().options), "telemetry_info.screen.description");
			ctx.runOnClient(mc -> mc.options.guiScale().set(4));
			ctx.runOnClient(Minecraft::resizeGui);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> view(mc).supported()), "telemetry: still restyled at GUI scale 4");
			Qa.shot(ctx, "dialogs-telemetry-scale4");
			ctx.runOnClient(mc -> mc.options.guiScale().set(3));
			ctx.runOnClient(Minecraft::resizeGui);
			ctx.waitTicks(2);
		});

		section("misc", () -> {
			open(ctx, "out-of-memory", OutOfMemoryScreen::new, "outOfMemory.message");
			open(ctx, "error", () -> new ErrorScreen(Component.translatable("selectWorld.unable_to_load"), Component.literal("Level is corrupted.")), null);
			AtomicInteger cancelled = new AtomicInteger();
			open(ctx, "waiting", () -> GenericWaitingScreen.createWaiting(Component.translatable("gui.chatReport.title"),
					Component.translatable("gui.cancel"), cancelled::incrementAndGet), null);
			click(ctx, item(ctx, 0));
			check(cancelled.get() == 1, "waiting: Cancel runs it");
			open(ctx, "notice", () -> NoticeWithLinkScreen.createWorldSymlinkWarningScreen(() -> {}), "symlink_warning.message.world");
			open(ctx, "popup", () -> new PopupScreen.Builder(null, Component.literal("Server links"))
					.addMessage(Component.literal("This world has a code of conduct."))
					.addButton(Component.translatable("gui.done"), PopupScreen::onClose).build(), null);
			AtomicInteger safe = new AtomicInteger();
			open(ctx, "datapack-failure", () -> new DatapackLoadFailureScreen(() -> {}, safe::incrementAndGet), null);
			click(ctx, item(ctx, index(ctx, "datapackFailure.safeMode")));
			check(safe.get() == 1, "datapack-failure: Safe Mode runs it");
			open(ctx, "waiting-for-response", () -> new net.minecraft.client.gui.screens.dialog.WaitingForResponseScreen(null), null);
			var access = ctx.computeOnClient(mc -> {
				try {
					return mc.getLevelSource().createAccess("qa-recover");
				} catch (java.io.IOException e) {
					throw new RuntimeException(e);
				}
			});
			open(ctx, "recover-world", () -> new net.minecraft.client.gui.screens.RecoverWorldDataScreen(Minecraft.getInstance(), b -> {}, access), null);
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> access.safeClose());
			open(ctx, "filefixer-aborted", () -> new FileFixerAbortedScreen(() -> {}, Component.translatable("upgradeWorld.aborted.message")), null);
		});

		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
	}

	private static Object findChild(Screen s, Class<?> type) {
		for (var c : s.children()) if (type.isInstance(c)) return c;
		throw new IllegalStateException("no " + type.getSimpleName());
	}

	// ---------- in a world: the pause dim behind ----------
	static void world(ClientGameTestContext ctx, TestSingleplayerContext world) {
		section("in-world link", () -> {
			AtomicReference<Boolean> result = new AtomicReference<>();
			open(ctx, "link-in-world", () -> new ConfirmLinkScreen(result::set, URI.create("https://example.com/a-very/long/link"), true), null);
			key(ctx, InputConstants.KEY_ESCAPE);
			check(Boolean.FALSE.equals(result.get()), "link-in-world: Esc answers no");
		});

		section("restrictions", () -> {
			open(ctx, "restrictions", () -> new RestrictionsScreen(null, Minecraft.getInstance().player.chatAbilities()), null);
		});

		section("server dialog", () -> {
			world.getServer().runCommand("dialog show @a {type:\"minecraft:confirmation\",title:\"A note under the door\","
					+ "body:{type:\"minecraft:plain_message\",contents:\"Someone slid this under the door. Read it?\"},"
					+ "inputs:[{type:\"minecraft:text\",key:\"name\",label:\"Sign it\"},{type:\"minecraft:boolean\",key:\"keep\",label:\"Keep it\"}],"
					+ "yes:{label:\"Read\"},no:{label:\"Leave it\"}}");
			ctx.waitTicks(10);
			check(ctx.computeOnClient(mc -> mc.gui.screen() != null && DialogStyle.styled(mc.gui.screen()) && view(mc).supported()),
					"server dialog: shown restyled (" + screenName(ctx) + ")");
			Qa.shot(ctx, "dialogs-server-dialog");
			// type into the text row with the real keyboard
			int field = ctx.computeOnClient(mc -> {
				var m = view(mc).menu;
				for (int i = 0; i < m.size(0); i++) if (m.label(0, i).equals("Sign it")) return i;
				return -1;
			});
			check(field >= 0, "server dialog: text input is a row");
			if (field >= 0) {
				click(ctx, item(ctx, field));
				ctx.getInput().typeChars("Ana");
				ctx.waitTicks(2);
				String typed = ctx.computeOnClient(mc -> {
					for (var c : allChildren(mc.gui.screen())) if (c instanceof net.minecraft.client.gui.components.EditBox b) return b.getValue();
					return "";
				});
				check(typed.equals("Ana"), "server dialog: typing fills the text input (" + typed + ")");
				Qa.shot(ctx, "dialogs-server-dialog-typed");
				key(ctx, InputConstants.KEY_RETURN); // stop editing
			}
			int leave = ctx.computeOnClient(mc -> {
				var m = view(mc).menu;
				for (int i = 0; i < m.size(0); i++) if (m.label(0, i).equals("Leave it")) return i;
				return -1;
			});
			click(ctx, item(ctx, leave));
			check(!ctx.computeOnClient(mc -> mc.gui.screen() != null && mc.gui.screen().getClass().getSimpleName().contains("Dialog")),
					"server dialog: Leave it closes it (" + screenName(ctx) + ")");
			ctx.setScreen(() -> null);
		});

		section("gamemode switcher", () -> {
			world.getServer().runCommand("gamemode creative @a");
			ctx.waitTicks(5);
			ctx.setScreen(GameModeSwitcherScreen::new);
			ctx.waitTicks(4);
			Qa.shot(ctx, "dialogs-gamemode");
			ctx.getInput().holdKey(InputConstants.KEY_F3);
			ctx.waitTicks(1);
			key(ctx, InputConstants.KEY_F4); // survival -> adventure (default pick is survival from creative)
			String picked = ctx.computeOnClient(mc -> {
				try {
					var f = GameModeSwitcherScreen.class.getDeclaredField("currentlyHovered");
					f.setAccessible(true);
					return String.valueOf(f.get(mc.gui.screen()));
				} catch (ReflectiveOperationException e) {
					return "?";
				}
			});
			check(picked.equals("ADVENTURE"), "gamemode: F4 moves the pick to the next mode (" + picked + ")");
			Qa.shot(ctx, "dialogs-gamemode-next");
			boolean allowed = ctx.computeOnClient(mc -> mc.canSwitchGameMode()
					&& net.minecraft.server.commands.GameModeCommand.PERMISSION_CHECK.check(mc.player.permissions()));
			ctx.getInput().releaseKey(InputConstants.KEY_F3);
			ctx.waitTicks(8);
			GameType mode = ctx.computeOnClient(mc -> mc.gameMode.getPlayerMode());
			check(screenName(ctx).equals("none"), "gamemode: releasing F3 closes the switcher");
			if (allowed) check(mode == GameType.ADVENTURE, "gamemode: releasing F3 switches to the picked mode (" + mode + ")");
			else System.out.println("[dialogs] gamemode switch itself not checked: the test player may not switch modes");
			world.getServer().runCommand("gamemode survival @a");
			ctx.waitTicks(3);
			ctx.setScreen(() -> null);
		});
	}

	private static List<Object> allChildren(Screen s) {
		List<Object> out = new java.util.ArrayList<>();
		java.util.ArrayDeque<Object> q = new java.util.ArrayDeque<>(s.children());
		while (!q.isEmpty()) {
			Object o = q.poll();
			out.add(o);
			if (o instanceof net.minecraft.client.gui.components.events.ContainerEventHandler c) q.addAll(c.children());
		}
		return out;
	}
}
