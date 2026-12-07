package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.StyledCreateWorld;
import com.yeyito.backrooms.client.sound.MenuAmbience;
import com.yeyito.backrooms.client.sound.UiSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Musics;

/**
 * The mod's UI sounds and menu hum, checked through the sound manager: a listener records every sound the engine
 * plays while the real mouse and keyboard drive the menus, and each check looks for the right event (and the file it
 * resolved to). Logged as "[click-qa] PASS/FAIL sounds: ...".
 */
final class SoundsQa {
	private SoundsQa() {}

	/** "event -> file" for every sound played since the last clear(). */
	private static final List<String> HEARD = new ArrayList<>();
	private static final SoundEventListener LISTENER = (sound, event, range) -> {
		Sound s = sound.getSound();
		synchronized (HEARD) {
			HEARD.add(sound.getIdentifier() + " -> " + (s == null ? "?" : s.getLocation()));
		}
	};

	private static void listen(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			mc.getSoundManager().removeListener(LISTENER);
			mc.getSoundManager().addListener(LISTENER);
		});
		clear();
	}

	private static void clear() {
		synchronized (HEARD) {
			HEARD.clear();
		}
	}

	private static boolean heard(Identifier event) {
		synchronized (HEARD) {
			return HEARD.stream().anyMatch(h -> h.startsWith(event + " -> "));
		}
	}

	private static String heard() {
		synchronized (HEARD) {
			return HEARD.toString();
		}
	}

	/** Runs an input step and checks it played this event (and nothing else of ours over it, if exclusive). */
	private static void expect(ClientGameTestContext ctx, Identifier event, String what, Runnable step) {
		clear();
		step.run();
		ctx.waitTicks(2);
		ClickQa.check(heard(event), "sounds: " + what + " plays " + event.getPath() + " (heard " + heard() + ")");
	}

	// ---------- input ----------
	private static void moveTo(ClientGameTestContext ctx, int[] gui) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gui[0] * s, gui[1] * s);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, int[] gui) {
		moveTo(ctx, gui);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static int[] item(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		return ctx.computeOnClient(mc -> {
			int[] b = menu.apply(mc).itemBox(mc.font, c, i);
			return new int[]{b[0] + b[2] / 2, b[1] + b[3] / 2};
		});
	}

	// ---------- title and menus ----------
	static void title(ClientGameTestContext ctx) {
		listen(ctx);
		Function<Minecraft, ColumnMenu> m = mc -> ((BackroomsTitleScreen) mc.gui.screen()).menu();
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.getInput().setCursorPos(1800, 1000);
		ctx.waitTicks(40);

		// the hum instead of vanilla's menu music
		ClickQa.check(ctx.computeOnClient(MenuAmbience::playing), "sounds: the menu hum plays on the title screen");
		ClickQa.check(ctx.computeOnClient(mc -> mc.getSituationalMusic() == null && !mc.getMusicManager().isPlayingMusic(Musics.MENU)),
				"sounds: vanilla's menu music is not chosen or playing on the title screen");
		float lo = 1, hi = 0;
		for (int k = 0; k < 100; k++) {
			float v = ctx.computeOnClient(mc -> MenuAmbience.volumeNow());
			lo = Math.min(lo, v);
			hi = Math.max(hi, v);
			ctx.waitTicks(1);
		}
		ClickQa.check(hi > 0.9f && lo < 0.5f * hi, "sounds: the hum is up and dips when the title room's light cuts out (volume " + lo + ".." + hi + ")");

		expect(ctx, UiSounds.HOVER, "hovering Multiplayer", () -> moveTo(ctx, item(ctx, m, 0, 1)));
		expect(ctx, UiSounds.HOVER, "Down arrow", () -> {
			ctx.getInput().pressKey(InputConstants.KEY_DOWN);
			ctx.waitTicks(2);
		});
		expect(ctx, UiSounds.DRILL, "clicking Singleplayer (drill-down)", () -> click(ctx, item(ctx, m, 0, 0)));
		int back = ctx.computeOnClient(mc -> m.apply(mc).size(1) - 1);
		expect(ctx, UiSounds.BACK, "clicking Back in the worlds column", () -> click(ctx, item(ctx, m, 1, back)));
		ClickQa.check(!heard(UiSounds.SELECT), "sounds: Back plays only the back sound, not the click too (heard " + heard() + ")");
		expect(ctx, UiSounds.DRILL, "Enter on Options", () -> {
			ctx.runOnClient(mc -> m.apply(mc).currentItem(2));
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			ctx.waitTicks(2);
		});
		expect(ctx, UiSounds.DRILL, "clicking Video", () -> click(ctx, item(ctx, m, 1, 0)));
		// option rows click their hidden vanilla widget, whose ui.button.click is replaced with ours
		expect(ctx, Identifier.withDefaultNamespace("ui.button.click"), "clicking View Bobbing (vanilla widget)", () -> click(ctx, item(ctx, m, 2, 5)));
		synchronized (HEARD) {
			ClickQa.check(HEARD.stream().anyMatch(h -> h.equals("minecraft:ui.button.click -> backrooms:ui/select")),
					"sounds: vanilla's button click plays our switch file (heard " + HEARD + ")");
		}
		click(ctx, item(ctx, m, 2, 5)); // toggle it back
		expect(ctx, UiSounds.BACK, "Escape out of Video", () -> {
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);
		});
		expect(ctx, UiSounds.BACK, "Left arrow out of Options", () -> {
			ctx.getInput().pressKey(InputConstants.KEY_LEFT);
			ctx.waitTicks(2);
		});

		// Create World: typing, cycling value rows; the hum carries on under it
		click(ctx, item(ctx, m, 0, 0));
		ctx.waitFor(mc -> m.apply(mc).depth() == 2 && m.apply(mc).size(1) >= 2, 200);
		int newWorld = ctx.computeOnClient(mc -> m.apply(mc).size(1) - 2);
		click(ctx, item(ctx, m, 1, newWorld));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 600);
		ctx.waitTicks(5);
		Function<Minecraft, ColumnMenu> cw = mc -> ((StyledCreateWorld) mc.gui.screen()).backrooms$createMenu();
		expect(ctx, UiSounds.TYPE, "typing the world name", () -> {
			ctx.getInput().typeChars("Hum");
			ctx.waitTicks(2);
		});
		expect(ctx, UiSounds.TYPE, "Backspace in the world name", () -> {
			ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
			ctx.waitTicks(2);
		});
		expect(ctx, UiSounds.TOGGLE, "clicking Game Mode (cycles)", () -> click(ctx, item(ctx, cw, 0, 1)));
		click(ctx, item(ctx, cw, 0, 1));
		click(ctx, item(ctx, cw, 0, 1)); // back round to Survival
		ClickQa.check(ctx.computeOnClient(MenuAmbience::playing) && ctx.computeOnClient(mc -> MenuAmbience.volumeNow()) > 0.1f,
				"sounds: the hum carries on behind Create World");
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
		ClickQa.check(!heard(Identifier.withDefaultNamespace("music.menu")), "sounds: no vanilla menu music started during the menus");
	}

	// ---------- in a world ----------
	static void world(ClientGameTestContext ctx, TestSingleplayerContext world) {
		listen(ctx);
		ctx.setScreen(() -> null);
		ctx.waitTicks(20);
		ClickQa.check(!ctx.computeOnClient(MenuAmbience::playing), "sounds: the menu hum has faded out in the world");

		world.getServer().runCommand("clear @p");
		world.getServer().runCommand("give @p bread 5");
		ctx.waitTicks(5);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		int[] tab = ctx.computeOnClient(mc -> {
			PaperDollScreen s = (PaperDollScreen) mc.gui.screen();
			return s.tabCenter(PaperDollScreen.Tab.HEALTH);
		});
		expect(ctx, UiSounds.TAB, "clicking an inventory tab", () -> click(ctx, tab));
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.INVENTORY));
		ctx.waitTicks(2);
		expect(ctx, UiSounds.PICKUP, "picking up a stack", () -> {
			Qa.hoverInventorySlot(ctx, 0);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
		});
		expect(ctx, UiSounds.PLACE, "setting the stack down", () -> {
			Qa.hoverInventorySlot(ctx, 20);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(3);
		});
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);

		Function<Minecraft, ColumnMenu> p = mc -> ((BackroomsPauseScreen) mc.gui.screen()).menu();
		ctx.setScreen(() -> new PauseScreen(true));
		ctx.waitTicks(5);
		expect(ctx, UiSounds.HOVER, "hovering in the pause menu", () -> {
			moveTo(ctx, item(ctx, p, 0, 0));
			moveTo(ctx, item(ctx, p, 0, 1));
		});
		ClickQa.check(!ctx.computeOnClient(MenuAmbience::playing), "sounds: the pause menu keeps the world's sound, no menu hum");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> mc.getSoundManager().removeListener(LISTENER));
	}
}
