package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Overlays lane: plain tooltips in the dark panel frame (rarity tiers keep theirs), toasts, boss bars, the chat HUD and
 * chat input, titles. Driven by the real keyboard and mouse; each check logs "[click-qa] PASS/FAIL overlays: ...".
 */
final class OverlaysQa {
	private OverlaysQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		try {
			sprites(ctx);
			tooltips(ctx, world);
			toasts(ctx, world);
			bossBars(ctx, world);
			chat(ctx, world);
			titles(ctx, world);
			guiScale4(ctx, world);
		} catch (Throwable t) {
			ClickQa.check(false, "overlays: threw " + t);
		} finally {
			Qa.mockupWindow(ctx);
			ctx.setScreen(() -> null);
			world.getServer().runCommand("bossbar remove qa:hum");
			world.getServer().runCommand("bossbar remove qa:door");
			world.getServer().runCommand("title @a clear");
			ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		}
	}

	// ---------- helpers ----------
	private static Object get(Object o, String name) {
		try {
			for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
				try {
					Field f = c.getDeclaredField(name);
					f.setAccessible(true);
					return f.get(o);
				} catch (NoSuchFieldException e) {
					// keep walking up
				}
			}
			throw new IllegalStateException("no field " + name + " on " + o.getClass());
		} catch (IllegalAccessException e) {
			throw new RuntimeException(e);
		}
	}

	private static void moveTo(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, double gx, double gy) {
		moveTo(ctx, gx, gy);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static String input(Minecraft mc) {
		return mc.gui.screen() instanceof ChatScreen chat ? ((EditBox) get(chat, "input")).getValue() : null;
	}

	@SuppressWarnings("unchecked")
	private static String lastChat(Minecraft mc) {
		List<Object> all = (List<Object>) get(mc.gui.hud.getChat(), "allMessages");
		return all.isEmpty() ? "" : ((net.minecraft.client.multiplayer.chat.GuiMessage) all.getFirst()).content().getString();
	}

	private static void openChat(ClientGameTestContext ctx) {
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.getInput().pressKey(o -> o.keyChat);
		ctx.waitTicks(3);
	}

	// ---------- sprites ----------
	/** The panel-style sprites must come from the mod, not vanilla. */
	private static void sprites(ClientGameTestContext ctx) {
		String[] names = {"tooltip/background", "tooltip/frame", "toast/advancement", "toast/recipe", "toast/system", "toast/tutorial",
				"toast/now_playing", "boss_bar/red_background", "boss_bar/red_progress", "boss_bar/notched_10_background"};
		for (String n : names) {
			String pack = ctx.computeOnClient(mc -> mc.getResourceManager()
					.getResource(Identifier.withDefaultNamespace("textures/gui/sprites/" + n + ".png"))
					.map(r -> r.sourcePackId()).orElse("missing"));
			ClickQa.check(!"vanilla".equals(pack) && !"missing".equals(pack), "overlays: sprite " + n + " comes from the mod pack (" + pack + ")");
		}
	}

	// ---------- tooltips ----------
	private static void tooltips(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("clear @p");
		world.getServer().runCommand("give @p bread 14");
		world.getServer().runCommand("give @p " + BackroomsQa.LADDER[3]);
		world.getServer().runCommand("give @p stick 3");
		ctx.waitTicks(5);
		ctx.setScreen(() -> null);
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitTicks(4);
		boolean doll = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen);
		ClickQa.check(doll, "overlays: E opens the inventory for the tooltip checks");
		if (!doll) return;
		Qa.hoverInventorySlot(ctx, 0);
		boolean hovered = ctx.computeOnClient(mc -> {
			var s = (PaperDollScreen) mc.gui.screen();
			var slot = (net.minecraft.world.inventory.Slot) get(s, "hoveredSlot");
			return slot != null && slot.getItem().is(net.minecraft.world.item.Items.BREAD);
		});
		ClickQa.check(hovered, "overlays: the mouse hovers the plain (common) bread for its tooltip");
		Qa.shot(ctx, "overlays-1-tooltip-plain");
		Qa.hoverInventorySlot(ctx, 1);
		Qa.shot(ctx, "overlays-2-tooltip-epic");
		Qa.hoverInventorySlot(ctx, 2);
		Qa.shot(ctx, "overlays-3-tooltip-stick");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "overlays: Escape closes the inventory");
	}

	// ---------- toasts ----------
	private static void toasts(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		world.getServer().runCommand("advancement revoke @a only minecraft:story/mine_stone");
		world.getServer().runCommand("recipe take @a minecraft:torch");
		ctx.waitTicks(3);
		world.getServer().runCommand("advancement grant @a only minecraft:story/mine_stone");
		world.getServer().runCommand("recipe give @a minecraft:torch");
		ctx.runOnClient(mc -> {
			SystemToast.add(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
					Component.literal("World backed up"), Component.literal("Saved to backups/Level 0.zip"));
			mc.gui.toastManager().addToast(new TutorialToast(mc.font, TutorialToast.Icons.MOVEMENT_KEYS,
					Component.literal("Move"), Component.literal("Walk the halls"), true));
		});
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> {
			TutorialToast t = mc.gui.toastManager().getToast(TutorialToast.class, Toast.NO_TOKEN);
			if (t != null) t.updateProgress(0.6f);
		});
		ctx.waitTicks(10);
		for (Class<? extends Toast> k : List.of(AdvancementToast.class, RecipeToast.class, TutorialToast.class)) {
			boolean shown = ctx.computeOnClient(mc -> mc.gui.toastManager().getToast(k, Toast.NO_TOKEN) != null);
			ClickQa.check(shown, "overlays: " + k.getSimpleName() + " is on screen");
		}
		boolean sys = ctx.computeOnClient(mc -> mc.gui.toastManager().getToast(SystemToast.class, SystemToast.SystemToastId.PERIODIC_NOTIFICATION) != null);
		ClickQa.check(sys, "overlays: SystemToast is on screen");
		Qa.shot(ctx, "overlays-4-toasts");
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
	}

	// ---------- boss bars ----------
	private static void bossBars(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var s = world.getServer();
		s.runCommand("bossbar add qa:hum {text:\"The Hum\"}");
		s.runCommand("bossbar set qa:hum color red");
		s.runCommand("bossbar set qa:hum value 62");
		s.runCommand("bossbar set qa:hum players @a");
		s.runCommand("bossbar add qa:door {text:\"Exit Door\"}");
		s.runCommand("bossbar set qa:door color yellow");
		s.runCommand("bossbar set qa:door style notched_10");
		s.runCommand("bossbar set qa:door value 30");
		s.runCommand("bossbar set qa:door players @a");
		ctx.waitTicks(30);
		int bars = ctx.computeOnClient(mc -> ((Map<?, ?>) get(mc.gui.hud.getBossOverlay(), "events")).size());
		ClickQa.check(bars == 2, "overlays: two boss bars on screen (" + bars + ")");
		Qa.shot(ctx, "overlays-5-bossbars");
	}

	// ---------- chat ----------
	private static void chat(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var s = world.getServer();
		for (int i = 1; i <= 24; i++) s.runCommand("say Hum check " + i);
		ctx.waitTicks(5);
		Qa.shot(ctx, "overlays-6-chat-hud");

		// T opens chat; type and send with Enter
		openChat(ctx);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof ChatScreen), "overlays: T opens the chat input");
		ctx.getInput().typeChars("is anyone else here");
		ctx.waitTicks(2);
		ClickQa.check("is anyone else here".equals(ctx.computeOnClient(OverlaysQa::input)), "overlays: typing fills the chat input");
		Qa.shot(ctx, "overlays-7-chat-input");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		ctx.waitTicks(5);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "overlays: Enter sends and closes the chat");
		String last = ctx.computeOnClient(OverlaysQa::lastChat);
		ClickQa.check(last.contains("is anyone else here"), "overlays: the sent message shows in chat (" + last + ")");

		// history: Up recalls the last line
		openChat(ctx);
		ctx.getInput().pressKey(InputConstants.KEY_UP);
		ctx.waitTicks(2);
		ClickQa.check("is anyone else here".equals(ctx.computeOnClient(OverlaysQa::input)), "overlays: Up recalls the last sent line");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "overlays: Escape closes the chat");

		// mouse: hover the clickable note (newest line) for its tooltip, click it to suggest its command
		s.runCommand("tellraw @a {text:\"[Note on the wall]\",color:\"gold\",click_event:{action:\"suggest_command\",command:\"/me reads the note\"},"
				+ "hover_event:{action:\"show_text\",value:\"It says: don't stop walking.\"}}");
		ctx.waitTicks(3);
		openChat(ctx);
		int h = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		moveTo(ctx, 20, h - 44);
		Qa.shot(ctx, "overlays-8-chat-hover");
		click(ctx, 20, h - 44);
		String suggested = ctx.computeOnClient(OverlaysQa::input);
		ClickQa.check("/me reads the note".equals(suggested), "overlays: clicking the chat note puts its command in the input (" + suggested + ")");

		// wheel scrolls chat history
		ctx.getInput().scroll(3);
		ctx.waitTicks(2);
		int pos = ctx.computeOnClient(mc -> Qa.field(mc.gui.hud.getChat(), "chatScrollbarPos"));
		ClickQa.check(pos > 0, "overlays: the wheel scrolls chat history (" + pos + ")");
		Qa.shot(ctx, "overlays-9-chat-scrolled");
		ctx.getInput().scroll(-10);
		ctx.waitTicks(2);

		// command suggestions: type "/", click one with the mouse
		ctx.runOnClient(mc -> ((EditBox) get(mc.gui.screen(), "input")).setValue(""));
		ctx.getInput().typeChars("/");
		ctx.waitTicks(4);
		Qa.shot(ctx, "overlays-10-chat-suggestions");
		int[] row = ctx.computeOnClient(mc -> {
			Object sug = get(get(mc.gui.screen(), "commandSuggestions"), "suggestions");
			if (sug == null) return null;
			Rect2i r = (Rect2i) get(sug, "rect");
			return new int[] {r.getX() + 10, r.getY() + 12 + 6};
		});
		ClickQa.check(row != null, "overlays: typing / shows command suggestions");
		if (row != null) {
			moveTo(ctx, row[0], row[1]);
			Qa.shot(ctx, "overlays-11-chat-suggestion-hover");
			click(ctx, row[0], row[1]);
			String picked = ctx.computeOnClient(OverlaysQa::input);
			ClickQa.check(picked != null && picked.length() > 1 && picked.startsWith("/"), "overlays: clicking a suggestion completes the command (" + picked + ")");
		}
		// Tab completes with the keyboard too
		ctx.runOnClient(mc -> ((EditBox) get(mc.gui.screen(), "input")).setValue(""));
		ctx.getInput().typeChars("/he");
		ctx.waitTicks(3);
		ctx.getInput().pressKey(InputConstants.KEY_TAB);
		ctx.waitTicks(3);
		String tabbed = ctx.computeOnClient(OverlaysQa::input);
		ClickQa.check(tabbed != null && tabbed.startsWith("/help"), "overlays: Tab completes a command (" + tabbed + ")");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "overlays: Escape closes the chat after suggestions");
	}

	// ---------- titles ----------
	private static void titles(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var s = world.getServer();
		s.runCommand("title @a times 0 200 0");
		s.runCommand("title @a subtitle {text:\"the lights are humming\"}");
		s.runCommand("title @a title {text:\"Level 0\"}");
		s.runCommand("title @a actionbar {text:\"You hear footsteps\"}");
		ctx.waitTicks(10);
		Qa.shot(ctx, "overlays-12-titles");
		s.runCommand("title @a clear");
		s.runCommand("title @a reset");
	}

	// ---------- GUI scale 4 ----------
	private static void guiScale4(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
		world.getServer().runCommand("advancement revoke @a only minecraft:story/mine_stone");
		ctx.waitTicks(2);
		world.getServer().runCommand("advancement grant @a only minecraft:story/mine_stone");
		ctx.runOnClient(mc -> SystemToast.add(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
				Component.literal("World backed up"), Component.literal("Saved to backups/Level 0.zip")));
		openChat(ctx);
		ctx.getInput().typeChars("/");
		ctx.waitTicks(25);
		Qa.shot(ctx, "overlays-13-scale4-chat-toasts");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		// a plain tooltip at scale 4 (the inventory keeps its own scale, so hover the chat note)
		world.getServer().runCommand("tellraw @a {text:\"[Note on the wall]\",color:\"gold\",hover_event:{action:\"show_text\",value:\"It says: don't stop walking.\"}}");
		ctx.waitTicks(3);
		openChat(ctx);
		int h = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		moveTo(ctx, 20, h - 44);
		Qa.shot(ctx, "overlays-14-scale4-tooltip");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		ctx.setScreen(() -> null);
	}
}
