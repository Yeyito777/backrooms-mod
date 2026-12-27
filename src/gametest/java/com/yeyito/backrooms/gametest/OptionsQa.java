package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.OptionsHostScreen;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.FontOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Lane "options": every options sub-screen as a text column, driven by the real mouse and keyboard (Video and Sound
 * More..., Controls, Mouse, Key Binds, Language, Font, Chat, Skin, Accessibility, Online, F3 + F6 debug options), and
 * vanilla's options screens opened from elsewhere landing on the same columns.
 */
final class OptionsQa {
	private OptionsQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "options: " + what);
	}

	// ---------- input ----------
	private static void moveTo(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, double gx, double gy, int button) {
		moveTo(ctx, gx, gy);
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(3);
	}

	private static void away(ClientGameTestContext ctx) {
		ctx.getInput().setCursorPos(1900, 1060);
		ctx.waitTicks(2);
	}

	private static void key(ClientGameTestContext ctx, int key) {
		ctx.getInput().pressKey(key);
		ctx.waitTicks(2);
	}

	private static String tr(String k) {
		return Component.translatable(k).getString();
	}

	private record M(Function<Minecraft, ColumnMenu> get) {
		ColumnMenu on(Minecraft mc) {
			return get.apply(mc);
		}
	}

	private static final M TITLE = new M(mc -> ((BackroomsTitleScreen) mc.gui.screen()).menu());
	private static final M PAUSE = new M(mc -> ((BackroomsPauseScreen) mc.gui.screen()).menu());
	private static final M HOST = new M(mc -> ((OptionsHostScreen) mc.gui.screen()).menu());

	private static <T> T on(ClientGameTestContext ctx, M m, Function<ColumnMenu, T> f) {
		return ctx.computeOnClient(mc -> f.apply(m.on(mc)));
	}

	/** Index of the item labelled text in column c (-1 if none). */
	private static int find(ClientGameTestContext ctx, M m, int c, String text) {
		return ctx.computeOnClient(mc -> {
			ColumnMenu menu = m.on(mc);
			for (int i = 0; i < menu.size(c); i++) if (menu.label(c, i).equals(text)) return i;
			return -1;
		});
	}

	/** Clicks the item labelled text in column c (scrolling it into view first through the keyboard's reveal). */
	private static void clickItem(ClientGameTestContext ctx, M m, int c, String text) {
		int i = find(ctx, m, c, text);
		if (i < 0) {
			check(false, "no item '" + text + "' in column " + c);
			return;
		}
		clickAt(ctx, m, c, i);
	}

	private static void clickAt(ClientGameTestContext ctx, M m, int c, int i) {
		int[] b = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, c, i));
		int[] span = on(ctx, m, x -> x.columnSpan(c));
		if (b[1] < span[0] - 4 || b[1] + b[3] > span[1]) {
			// out of view: wheel the column toward it, like a player would
			for (int k = 0; k < 300 && (b[1] < span[0] - 4 || b[1] + b[3] > span[1]); k++) {
				moveTo(ctx, b[0] + 10, (span[0] + span[1]) / 2.0);
				ctx.getInput().scroll(b[1] < span[0] ? 1 : -1);
				ctx.waitTicks(1);
				b = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, c, i));
			}
		}
		click(ctx, b[0] + Math.min(b[2], 60) / 2.0 + 2, b[1] + b[3] / 2.0, InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void shot(ClientGameTestContext ctx, String name) {
		away(ctx);
		Qa.shot(ctx, "options-" + name);
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			check(false, name + " threw " + t);
			t.printStackTrace();
		}
	}

	/** The deepest column sits fully on screen. */
	private static void fits(ClientGameTestContext ctx, M m, String what) {
		boolean ok = ctx.computeOnClient(mc -> {
			ColumnMenu menu = m.on(mc);
			int c = menu.depth() - 1;
			int[] b = menu.itemBox(mc.font, c, 0);
			return b[0] >= 0 && b[0] + b[2] <= mc.gui.screen().width;
		});
		check(ok, what + ": the deepest column fits on screen");
	}

	// ---------- title screen ----------
	static void title(ClientGameTestContext ctx) {
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
		M m = TITLE;
		clickItem(ctx, m, 0, tr("menu.backrooms.options"));
		check(on(ctx, m, ColumnMenu::depth) == 2, "clicking Options opens the categories");
		shot(ctx, "1-categories");
		section("video", () -> video(ctx, m));
		section("sound", () -> sound(ctx, m));
		section("controls", () -> controls(ctx, m));
		section("key binds", () -> keyBinds(ctx, m));
		section("language", () -> language(ctx, m));
		section("chat", () -> chat(ctx, m));
		section("skin", () -> skin(ctx, m));
		section("accessibility", () -> accessibility(ctx, m));
		section("online", () -> online(ctx, m));
		section("gui scale 4", () -> scale4(ctx, m));
		section("hosts", () -> hosts(ctx));
		section("narrow translations", () -> narrow(ctx));
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(2);
	}

	private static void category(ClientGameTestContext ctx, M m, String key) {
		clickItem(ctx, m, 1, tr(key));
	}

	private static void video(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.video");
		clickItem(ctx, m, 2, tr("options.backrooms.more"));
		check(on(ctx, m, ColumnMenu::depth) == 4, "Video > More... opens Display / Quality / Preferences");
		clickItem(ctx, m, 3, tr("options.video.display.header"));
		check(on(ctx, m, ColumnMenu::depth) == 5 && find(ctx, m, 4, tr("options.guiScale")) >= 0, "Display holds GUI Scale");
		check(!on(ctx, m, x -> x.shownColumn(0)) && on(ctx, m, x -> x.shownColumn(3)), "deep drill-down slides the first columns off, keeps the parent showing");
		fits(ctx, m, "video display");
		boolean vsync = ctx.computeOnClient(mc -> mc.options.enableVsync().get());
		clickItem(ctx, m, 4, tr("options.vsync"));
		check(ctx.computeOnClient(mc -> mc.options.enableVsync().get()) != vsync, "clicking VSync toggles it");
		clickItem(ctx, m, 4, tr("options.vsync"));
		shot(ctx, "2-video-display");

		clickItem(ctx, m, 3, tr("options.video.quality.header"));
		check(on(ctx, m, ColumnMenu::depth) == 5 && find(ctx, m, 4, tr("options.weatherRadius")) >= 0, "clicking Quality in the parent column switches to Quality");
		shot(ctx, "3-video-quality");
		// keyboard: Down to the last row scrolls it into view
		int n = on(ctx, m, x -> x.size(4));
		for (int k = 0; k < n && on(ctx, m, ColumnMenu::hover) != n - 1; k++) key(ctx, InputConstants.KEY_DOWN);
		int[] b = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, 4, n - 1));
		int[] span = on(ctx, m, x -> x.columnSpan(4));
		check(on(ctx, m, ColumnMenu::hover) == n - 1 && b[1] + b[3] <= span[1] + 2, "Down through Quality reaches the last row and keeps it in view");
		shot(ctx, "3b-video-quality-end");
		// the mouse wheel scrolls it back up
		moveTo(ctx, b[0] + 20, (span[0] + span[1]) / 2.0);
		for (int k = 0; k < 10; k++) {
			ctx.getInput().scroll(1);
			ctx.waitTicks(1);
		}
		int[] b0 = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, 4, 0));
		check(b0[1] >= span[0] - 3, "the wheel scrolls Quality back to its first row");
		// Particles cycles
		var particles = ctx.computeOnClient(mc -> mc.options.particles().get());
		clickItem(ctx, m, 4, tr("options.particles"));
		check(ctx.computeOnClient(mc -> mc.options.particles().get()) != particles, "clicking Particles cycles it");
		ctx.runOnClient(mc -> mc.options.particles().set(particles));
		// render distance applies when the drag ends, not on every step
		int rd0 = ctx.computeOnClient(mc -> mc.options.renderDistance().get());
		int rdRow = find(ctx, m, 4, tr("options.renderDistance"));
		int[] tr = on(ctx, m, x -> x.sliderTrack(4, rdRow));
		click(ctx, tr[0] + 1, tr[2], InputConstants.MOUSE_BUTTON_LEFT);
		int rd = ctx.computeOnClient(mc -> mc.options.renderDistance().get());
		check(rd == 2, "clicking the left end of Render Distance sets it to 2 once released (got " + rd + ")");
		ctx.runOnClient(mc -> mc.options.renderDistance().set(rd0));

		clickItem(ctx, m, 3, tr("options.video.preferences.header"));
		boolean vignette = ctx.computeOnClient(mc -> mc.options.vignette().get());
		clickItem(ctx, m, 4, tr("options.vignette"));
		check(ctx.computeOnClient(mc -> mc.options.vignette().get()) != vignette, "clicking Vignette toggles it");
		clickItem(ctx, m, 4, tr("options.vignette"));
		shot(ctx, "4-video-preferences");
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
		check(on(ctx, m, ColumnMenu::depth) == 3, "Escape twice closes Preferences and More...");
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void sound(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.sound");
		clickItem(ctx, m, 2, tr("options.backrooms.more"));
		check(on(ctx, m, ColumnMenu::depth) == 4 && find(ctx, m, 3, tr("options.showSubtitles")) >= 0, "Sound > More... opens device, subtitles, music");
		boolean subs = ctx.computeOnClient(mc -> mc.options.showSubtitles().get());
		clickItem(ctx, m, 3, tr("options.showSubtitles"));
		check(ctx.computeOnClient(mc -> mc.options.showSubtitles().get()) != subs, "clicking Show Subtitles toggles it");
		clickItem(ctx, m, 3, tr("options.showSubtitles"));
		fits(ctx, m, "sound more");
		shot(ctx, "5-sound-more");
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void controls(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.controls");
		check(on(ctx, m, ColumnMenu::depth) == 3, "clicking Controls opens its column");
		boolean jump = ctx.computeOnClient(mc -> mc.options.autoJump().get());
		clickItem(ctx, m, 2, tr("options.autoJump"));
		check(ctx.computeOnClient(mc -> mc.options.autoJump().get()) != jump, "clicking Auto-Jump toggles it");
		clickItem(ctx, m, 2, tr("options.autoJump"));
		shot(ctx, "6-controls");
		clickItem(ctx, m, 2, tr("menu.backrooms.mouse"));
		check(on(ctx, m, ColumnMenu::depth) == 4, "Controls > Mouse opens the mouse settings");
		boolean inv = ctx.computeOnClient(mc -> mc.options.invertMouseY().get());
		clickItem(ctx, m, 3, tr("options.invertMouseY"));
		check(ctx.computeOnClient(mc -> mc.options.invertMouseY().get()) != inv, "clicking Invert Mouse Y toggles it");
		clickItem(ctx, m, 3, tr("options.invertMouseY"));
		double sens0 = ctx.computeOnClient(mc -> mc.options.sensitivity().get());
		int[] tr = on(ctx, m, x -> x.sliderTrack(3, 0));
		moveTo(ctx, tr[0] + 2, tr[2]);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
		for (int k = 1; k <= 6; k++) moveTo(ctx, tr[0] + 2 + (tr[1] - tr[0] - 4) * k / 6.0, tr[2]);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
		double sens = ctx.computeOnClient(mc -> mc.options.sensitivity().get());
		check(sens > 0.95, "dragging Sensitivity to the right end sets it to max (got " + sens + ")");
		ctx.runOnClient(mc -> mc.options.sensitivity().set(sens0));
		fits(ctx, m, "mouse");
		shot(ctx, "7-mouse");
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static KeyMapping jump(Minecraft mc) {
		return mc.options.keyJump;
	}

	private static void keyBinds(ClientGameTestContext ctx, M m) {
		// Controls is open (depth 3)
		clickItem(ctx, m, 2, tr("menu.backrooms.key_binds"));
		check(on(ctx, m, ColumnMenu::depth) == 4 && find(ctx, m, 3, tr("key.category.minecraft.movement")) >= 0, "Controls > Key Binds lists the categories");
		shot(ctx, "8-keybinds");
		clickItem(ctx, m, 3, tr("key.category.minecraft.movement"));
		check(on(ctx, m, ColumnMenu::depth) == 5, "clicking Movement lists its binds");
		fits(ctx, m, "binds");
		shot(ctx, "9-binds-movement");
		// mouse: click Jump, press K
		clickItem(ctx, m, 4, tr("key.jump"));
		check(on(ctx, m, ColumnMenu::isListening), "clicking Jump waits for a key");
		shot(ctx, "10-binds-listening");
		key(ctx, InputConstants.KEY_K);
		check(ctx.computeOnClient(mc -> jump(mc).saveString().equals("key.keyboard.k")) && !on(ctx, m, ColumnMenu::isListening), "pressing K binds Jump to K");
		// a mouse button binds too
		clickItem(ctx, m, 4, tr("key.jump"));
		int[] b = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, 4, find(ctx, m, 4, tr("key.jump"))));
		click(ctx, b[0] + 20, b[1] + b[3] / 2.0, InputConstants.MOUSE_BUTTON_RIGHT);
		check(ctx.computeOnClient(mc -> jump(mc).saveString().equals("key.mouse.right")), "clicking Jump then right-clicking binds it to the right button");
		// a clash: Jump on W (Walk Forwards)
		clickItem(ctx, m, 4, tr("key.jump"));
		key(ctx, InputConstants.KEY_W);
		check(ctx.computeOnClient(mc -> ColumnMenu.clashes(jump(mc)) && ColumnMenu.clashes(mc.options.keyUp)), "Jump on W clashes with Walk Forwards");
		shot(ctx, "11-binds-clash");
		// Reset (right end of the row, shown once changed)
		int row = find(ctx, m, 4, tr("key.jump"));
		int[] box = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, 4, row));
		click(ctx, box[0] + box[2] - 6, box[1] + box[3] / 2.0, InputConstants.MOUSE_BUTTON_LEFT);
		check(ctx.computeOnClient(mc -> jump(mc).isDefault()) && !on(ctx, m, ColumnMenu::isListening), "clicking Reset puts Jump back on Space");
		// keyboard: Enter listens, Escape unbinds, Backspace resets
		int jumpRow = find(ctx, m, 4, tr("key.jump"));
		ctx.runOnClient(mc -> m.on(mc).currentItem(jumpRow));
		key(ctx, InputConstants.KEY_RETURN);
		check(on(ctx, m, ColumnMenu::isListening), "Enter on Jump waits for a key");
		key(ctx, InputConstants.KEY_ESCAPE);
		check(ctx.computeOnClient(mc -> jump(mc).isUnbound()) && on(ctx, m, ColumnMenu::depth) == 5, "Escape while waiting unbinds Jump and keeps the column open");
		key(ctx, InputConstants.KEY_BACKSPACE);
		check(ctx.computeOnClient(mc -> jump(mc).isDefault()), "Backspace resets Jump");
		// Reset All Keys
		ctx.runOnClient(mc -> mc.options.keySprint.setKey(InputConstants.getKey("key.keyboard.j")));
		clickItem(ctx, m, 3, tr("menu.backrooms.reset_keys"));
		check(ctx.computeOnClient(mc -> mc.options.keySprint.isDefault()), "clicking Reset All Keys resets Sprint");
		check(on(ctx, m, ColumnMenu::depth) == 4, "Reset All Keys closes the binds column (the parent was clicked)");
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void language(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.language");
		check(on(ctx, m, ColumnMenu::depth) == 3 && on(ctx, m, x -> x.size(2)) > 50, "clicking Language lists the languages");
		String sel = ctx.computeOnClient(mc -> mc.getLanguageManager().getLanguage(mc.getLanguageManager().getSelected()).toComponent().getString());
		check(on(ctx, m, x -> x.label(2, x.hover())).equals(sel), "the current language is hovered when the list opens");
		shot(ctx, "12-language");
		ctx.getInput().typeChars("kingdom");
		ctx.waitTicks(2);
		int n = on(ctx, m, x -> x.size(2));
		check(n <= 6, "typing 'kingdom' filters the list (" + n + " rows)");
		int[] first = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, 2, 1));
		int[] lspan = on(ctx, m, x -> x.columnSpan(2));
		check(first[1] >= lspan[0] - 3 && first[1] + first[3] <= lspan[1], "the filtered list scrolls back into view");
		shot(ctx, "13-language-search");
		clickItem(ctx, m, 2, ctx.computeOnClient(mc -> mc.getLanguageManager().getLanguage("en_gb").toComponent().getString()));
		ctx.waitFor(mc -> mc.gui.overlay() == null, 1200);
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> mc.getLanguageManager().getSelected()).equals("en_gb"), "clicking English (UK) switches the language");
		setLanguage(ctx, "en_us");
		ctx.waitTicks(5);
		clickItem(ctx, m, 2, tr("menu.backrooms.font"));
		check(on(ctx, m, ColumnMenu::depth) == 4 && find(ctx, m, 3, tr("options.forceUnicodeFont")) >= 0, "Language > Font opens the font options");
		shot(ctx, "14-font");
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void chat(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.chat");
		check(on(ctx, m, x -> x.columnSpan(2)[0]) < on(ctx, m, x -> x.columnSpan(1)[0]), "the long Chat column rises above the menu line");
		boolean colors = ctx.computeOnClient(mc -> mc.options.chatColors().get());
		clickItem(ctx, m, 2, tr("options.chat.color"));
		check(ctx.computeOnClient(mc -> mc.options.chatColors().get()) != colors, "clicking Colors toggles it");
		clickItem(ctx, m, 2, tr("options.chat.color"));
		shot(ctx, "15-chat");
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void skin(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.skin");
		boolean cape = ctx.computeOnClient(mc -> mc.options.isModelPartEnabled(PlayerModelPart.CAPE));
		clickItem(ctx, m, 2, PlayerModelPart.CAPE.getName().getString());
		check(ctx.computeOnClient(mc -> mc.options.isModelPartEnabled(PlayerModelPart.CAPE)) != cape, "clicking Cape toggles it");
		clickItem(ctx, m, 2, PlayerModelPart.CAPE.getName().getString());
		shot(ctx, "16-skin");
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void accessibility(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.accessibility");
		check(on(ctx, m, x -> x.size(2)) >= 24, "Accessibility lists all its options");
		boolean flash = ctx.computeOnClient(mc -> mc.options.hideLightningFlash().get());
		clickItem(ctx, m, 2, tr("options.hideLightningFlashes"));
		check(ctx.computeOnClient(mc -> mc.options.hideLightningFlash().get()) != flash, "clicking Hide Lightning Flashes (scrolled to) toggles it");
		clickItem(ctx, m, 2, tr("options.hideLightningFlashes"));
		shot(ctx, "17-accessibility");
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void online(ClientGameTestContext ctx, M m) {
		category(ctx, m, "menu.backrooms.online");
		boolean listing = ctx.computeOnClient(mc -> mc.options.allowServerListing().get());
		clickItem(ctx, m, 2, tr("options.allowServerListing"));
		check(ctx.computeOnClient(mc -> mc.options.allowServerListing().get()) != listing, "clicking Allow Server Listings toggles it");
		clickItem(ctx, m, 2, tr("options.allowServerListing"));
		shot(ctx, "18-online");
		key(ctx, InputConstants.KEY_ESCAPE);
	}

	private static void scale4(ClientGameTestContext ctx, M m) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
		category(ctx, m, "menu.backrooms.controls");
		clickItem(ctx, m, 2, tr("menu.backrooms.key_binds"));
		clickItem(ctx, m, 3, tr("key.category.minecraft.movement"));
		fits(ctx, m, "gui scale 4 binds");
		shot(ctx, "19-binds-guiscale4");
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
		category(ctx, m, "menu.backrooms.video");
		clickItem(ctx, m, 2, tr("options.backrooms.more"));
		clickItem(ctx, m, 3, tr("options.video.quality.header"));
		fits(ctx, m, "gui scale 4 quality");
		shot(ctx, "20-quality-guiscale4");
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
		key(ctx, InputConstants.KEY_ESCAPE);
		category(ctx, m, "menu.backrooms.accessibility");
		fits(ctx, m, "gui scale 4 accessibility");
		shot(ctx, "21-accessibility-guiscale4");
		key(ctx, InputConstants.KEY_ESCAPE);
		Qa.mockupWindow(ctx);
		ctx.waitTicks(2);
	}

	/** At the minimum GUI size long translations must leave both the value and a usable slider on screen. */
	private static void narrow(ClientGameTestContext ctx) {
		String language = ctx.computeOnClient(mc -> mc.getLanguageManager().getSelected());
		try {
			ctx.getInput().resizeWindow(960, 720);
			for (String code : List.of("de_de", "ja_jp")) {
				setLanguage(ctx, code);
				ctx.setScreen(() -> BackroomsTitleScreen.openAt(2));
				category(ctx, TITLE, "menu.backrooms.chat");
				fits(ctx, TITLE, code + " chat");
				String delay = tr("options.chat.delay_none").split("[:：]", 2)[0].strip();
				check(find(ctx, TITLE, 2, delay) >= 0, code + " chat delay shows the translated label");
				Qa.shot(ctx, "options-narrow-chat-" + code);
				key(ctx, InputConstants.KEY_ESCAPE);
				category(ctx, TITLE, "menu.backrooms.video");
				clickItem(ctx, TITLE, 2, tr("options.backrooms.more"));
				clickItem(ctx, TITLE, 3, tr("options.video.quality.header"));
				fits(ctx, TITLE, code + " quality");
				int row = find(ctx, TITLE, 4, tr("options.renderDistance"));
				int[] bar = on(ctx, TITLE, m -> m.sliderTrack(4, row));
				check(bar[0] >= 0 && bar[1] <= 320 && bar[1] - bar[0] >= 32, code + " render distance track fits");
				Qa.shot(ctx, "options-narrow-quality-" + code);
			}
		} finally {
			ctx.setScreen(BackroomsTitleScreen::new);
			setLanguage(ctx, language);
			Qa.mockupWindow(ctx);
		}
	}

	private static void setLanguage(ClientGameTestContext ctx, String code) {
		ctx.runOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			mc.options.languageCode = code;
			mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> mc.gui.overlay() == null, 1200);
	}

	/** Vanilla's options screens opened directly become the host screen with the same column, and Back returns. */
	private static void hosts(ClientGameTestContext ctx) {
		List<Supplier<Screen>> screens = List.of(
				() -> new OptionsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new VideoSettingsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance(), Minecraft.getInstance().options),
				() -> new SoundOptionsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new ControlsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new MouseSettingsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new KeyBindsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new LanguageSelectScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options, Minecraft.getInstance().getLanguageManager()),
				() -> new FontOptionsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new ChatOptionsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new SkinCustomizationScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new AccessibilityOptionsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options),
				() -> new OnlineOptionsScreen(Minecraft.getInstance().gui.screen(), Minecraft.getInstance().options));
		for (int k = 0; k < screens.size(); k++) {
			ctx.setScreen(BackroomsTitleScreen::new);
			ctx.waitTicks(2);
			Supplier<Screen> s = screens.get(k);
			String name = ctx.computeOnClient(mc -> s.get().getClass().getSimpleName());
			ctx.runOnClient(mc -> mc.gui.setScreen(s.get()));
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof OptionsHostScreen), name + " opens as our column");
			if (k == 0) shot(ctx, "22-host-options");
			if (k == 11) shot(ctx, "23-host-online");
			int back = find(ctx, HOST, 0, tr("gui.back"));
			check(back >= 0, name + ": the column ends with Back");
			if (back >= 0) clickAt(ctx, HOST, 0, back);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsTitleScreen), name + ": clicking Back returns to the title screen");
		}
	}

	// ---------- in a world ----------
	static void world(ClientGameTestContext ctx) {
		section("pause gui scale 4", () -> {
			M m = PAUSE;
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(4);
				mc.resizeGui();
			});
			ctx.setScreen(() -> new PauseScreen(true));
			ctx.waitTicks(5);
			clickItem(ctx, m, 0, tr("menu.backrooms.options"));
			int[] last = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, 1, x.size(1) - 1));
			check(last[1] + last[3] <= on(ctx, m, x -> x.columnSpan(1))[1], "pause at GUI scale 4: the whole options column shows (Back included)");
			category(ctx, m, "menu.backrooms.sound");
			int n = on(ctx, m, x -> x.size(2));
			int[] more = on(ctx, m, x -> x.itemBox(Minecraft.getInstance().font, 2, n - 1));
			int[] span = on(ctx, m, x -> x.columnSpan(2));
			check(more[1] >= span[0] - 3 && more[1] + more[3] <= span[1], "pause at GUI scale 4: Sound shows every slider and More...");
			shot(ctx, "27-pause-sound-guiscale4");
			Qa.mockupWindow(ctx);
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);
		});
		section("pause", () -> {
			M m = PAUSE;
			ctx.setScreen(() -> new PauseScreen(true));
			ctx.waitTicks(5);
			clickItem(ctx, m, 0, tr("menu.backrooms.options"));
			category(ctx, m, "menu.backrooms.controls");
			clickItem(ctx, m, 2, tr("menu.backrooms.key_binds"));
			clickItem(ctx, m, 3, tr("key.category.minecraft.movement"));
			int row = find(ctx, m, 4, tr("key.jump"));
			ctx.runOnClient(mc -> m.on(mc).currentItem(row));
			key(ctx, InputConstants.KEY_RETURN);
			key(ctx, InputConstants.KEY_ESCAPE);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsPauseScreen && jump(mc).isUnbound()),
					"pause: Escape while a bind waits unbinds it instead of closing the menu");
			key(ctx, InputConstants.KEY_BACKSPACE);
			check(ctx.computeOnClient(mc -> jump(mc).isDefault()), "pause: Backspace resets Jump");
			// the friends key is a global hotkey: while a bind waits it must reach the menu (bind Jump), not open friends
			key(ctx, InputConstants.KEY_RETURN);
			check(ctx.computeOnClient(mc -> mc.gui.screen().isInputCaptured()), "pause: a waiting bind captures input");
			String friends = ctx.computeOnClient(mc -> mc.options.keyFriends.saveString());
			net.minecraft.client.KeyMapping friendsKey = ctx.computeOnClient(mc -> mc.options.keyFriends);
			ctx.getInput().pressKey(friendsKey);
			ctx.waitTicks(2);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsPauseScreen && jump(mc).saveString().equals(friends)),
					"pause: the friends key binds Jump while a bind waits");
			key(ctx, InputConstants.KEY_BACKSPACE);
			check(ctx.computeOnClient(mc -> jump(mc).isDefault() && !mc.gui.screen().isInputCaptured()), "pause: reset again; nothing captures input");
			shot(ctx, "24-pause-binds");
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);
		});
		section("debug", () -> {
			M m = HOST;
			ctx.setScreen(DebugOptionsScreen::new);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof OptionsHostScreen), "F3 + F6 debug options open as our column");
			shot(ctx, "25-debug");
			clickAt(ctx, m, 0, 2);
			check(on(ctx, m, ColumnMenu::depth) == 2, "clicking a debug category lists its entries");
			String label = on(ctx, m, x -> x.label(1, 0));
			Identifier id = ctx.computeOnClient(mc -> {
				for (Identifier i : net.minecraft.client.gui.components.debug.DebugScreenEntries.allEntries().keySet()) if (i.getPath().equals(label)) return i;
				return null;
			});
			DebugScreenEntryStatus st0 = ctx.computeOnClient(mc -> mc.debugEntries.getStatus(id));
			clickAt(ctx, m, 1, 0);
			DebugScreenEntryStatus st1 = ctx.computeOnClient(mc -> mc.debugEntries.getStatus(id));
			check(st1 != st0, "clicking a debug entry cycles it (" + st0 + " -> " + st1 + ")");
			shot(ctx, "26-debug-entries");
			while (ctx.computeOnClient(mc -> mc.debugEntries.getStatus(id)) != st0) clickAt(ctx, m, 1, 0);
			key(ctx, InputConstants.KEY_ESCAPE);
			key(ctx, InputConstants.KEY_ESCAPE);
			check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "Escape closes the debug options back to the game");
		});
	}
}
