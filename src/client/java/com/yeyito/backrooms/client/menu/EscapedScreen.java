package com.yeyito.backrooms.client.menu;

import com.yeyito.backrooms.player.Run;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * The ending (design/LOOP.md): the Key to the Exit opened a door. The view floods with daylight over a few seconds,
 * "You got out." comes up like the death screen's cause, then Go outside / Title Screen as the title screen's text list.
 * Go outside wakes you in the overworld.
 */
public class EscapedScreen extends Screen {
	private static final long FLOOD_MS = 3500, WORDS_MS = 4300, LIST_MS = 5300, FADE_MS = 700;
	private static final int DAY = 0xF4EEDC, INK = 0x2A2418;

	private final ColumnMenu menu;
	/** The Go outside row. */
	public final MenuItem outside = MenuItem.action(Component.translatable("menu.backrooms.go_outside"), this::goOutside);
	private long openedAt = -1;
	private boolean leaving;

	public EscapedScreen() {
		super(Component.translatable("menu.backrooms.got_out"));
		menu = new ColumnMenu(new MenuColumn()
				.add(outside)
				.add(MenuItem.action(Component.translatable("deathScreen.titleScreen"), this::quit)));
		// dark ink on daylight: the lit (hovered) row darkest, the rest a warm grey
		menu.recolor = c -> (c & 0xFF000000) | (c == MenuStyle.LIT ? INK : c == MenuStyle.GRAY ? 0x5E5644 : 0x9A917C);
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Run.Escaped.TYPE, (payload, ctx) -> ctx.client().gui.setScreen(new EscapedScreen()));
	}

	public ColumnMenu menu() {
		return menu;
	}

	/** Jump the timeline to the menu, for QA. */
	public void skip() {
		openedAt = Util.getMillis() - LIST_MS - FADE_MS;
	}

	private void goOutside() {
		if (leaving) return;
		leaving = true;
		ClientPlayNetworking.send(new Run.GoOutside());
		onClose();
	}

	private void quit() {
		minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
	}

	private long age() {
		if (openedAt < 0) openedAt = Util.getMillis();
		return Util.getMillis() - openedAt;
	}

	private static float fade(long age, long at) {
		return Math.max(0, Math.min(1, (age - at) / (float) FADE_MS));
	}

	@Override
	protected void init() {
		menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), height - 22);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float t = Math.min(1, age() / (float) FLOOD_MS);
		float light = t * t * (3 - 2 * t);
		g.fill(0, 0, width, height, Math.round(light * 255) << 24 | DAY);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractRenderState(g, mouseX, mouseY, a);
		long age = age();
		float words = fade(age, WORDS_MS), list = fade(age, LIST_MS);
		if (words <= 0) return;
		int x = Math.round(width * 40 / 640f), y = Math.round(height * 112 / 360f);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(2, 2);
		g.text(font, title, 0, 0, Math.round(words * 255) << 24 | INK, false);
		g.pose().popMatrix();
		if (list <= 0) return;
		menu.alpha = list;
		menu.extract(g, font);
	}

	private boolean live() {
		return age() >= LIST_MS + FADE_MS;
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (live()) menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return live() && menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return live() && menu.keyPressed(event);
	}

}
