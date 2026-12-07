package com.yeyito.backrooms.client.menu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Pause menu P1 "Dim" (design/pause/): an overlay on whatever is happening, darkened to the title screen's level and
 * a little more behind the list, deeper while Options is open. The title screen's text list sits at the main menu's
 * spot. Extends vanilla's so pause checks still find it.
 */
public class BackroomsPauseScreen extends PauseScreen {
	private static final long FADE_MS = 350;
	private final ColumnMenu menu;
	private long openedAt = -1;
	private float level = 0.22f;

	public BackroomsPauseScreen() {
		super(true);
		menu = new ColumnMenu(new MenuColumn()
				.add(MenuItem.action(Component.translatable("menu.returnToGame"), () -> {
					minecraft.gui.setScreen(null);
					minecraft.mouseHandler.grabMouse();
				}))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.options"), () -> OptionsColumns.categories(this, this::back)))
				.add(lanItem())
				.add(MenuItem.action(Component.translatable("menu.backrooms.save_and_quit"), this::quit).gap(7)));
	}

	private MenuItem lanItem() {
		// 26.3 moved LAN sharing into World Options.
		MenuItem item = MenuItem.action(Component.translatable("menu.backrooms.open_to_lan"), () -> minecraft.gui.setScreen(new WorldOptionsScreen(this, minecraft.level)));
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		IntegratedServer server = mc.getSingleplayerServer();
		return item.enabled(server != null && !server.isPublished() && mc.level != null);
	}

	private void back() {
		menu.back();
	}

	private void quit() {
		minecraft.getReportingContext().draftReportHandled(minecraft, this, () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
	}

	public ColumnMenu menu() {
		return menu;
	}

	@Override
	protected void init() {
		menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), height - 48); // long option lists stop above the hotbar and hearts
	}

	@Override
	public void tick() {
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (openedAt < 0) openedAt = Util.getMillis();
		float t = Math.min(1, (Util.getMillis() - openedAt) / (float) FADE_MS);
		float target = menu.dimsBackground() ? 0.12f : 0.22f;
		level += (target - level) * 0.25f;
		dim(g, width, height, t, level);
		minecraft.gui.hud.extractDeferredSubtitles();
	}

	/** The overlay: the game darkened to this light level (faded in by t), a bit more behind the list. Also World Options. */
	public static void dim(GuiGraphicsExtractor g, int width, int height, float t, float level) {
		g.fill(0, 0, width, height, alpha(t * (1 - level)));
		// a bit darker behind the list: up to 60% more at the left edge, gone by 45% of the width
		int span = Math.round(width * 0.45f);
		for (int x = 0; x < span; x += 2) {
			float left = 1 - x / (float) span;
			g.fill(x, 0, Math.min(span, x + 2), height, alpha(t * 0.6f * left));
		}
	}

	private static int alpha(float a) {
		return Math.round(Math.max(0, Math.min(1, a)) * 255) << 24;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		menu.extract(g, font);
	}

	@Override
	public void mouseMoved(double x, double y) {
		menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return menu.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return menu.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return menu.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return menu.keyPressed(event) || super.keyPressed(event);
	}

	// while typing or binding a key, the friends key (O) must reach the menu instead of opening the friends list
	@Override
	public boolean isInputCaptured() {
		return menu.capturesInput() || super.isInputCaptured();
	}

	@Override
	public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
		return menu.charTyped(event) || super.charTyped(event);
	}
}
