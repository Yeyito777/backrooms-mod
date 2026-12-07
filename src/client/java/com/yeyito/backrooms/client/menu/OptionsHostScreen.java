package com.yeyito.backrooms.client.menu;

import java.util.function.BiFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * An options column on its own screen, for vanilla options screens opened from outside our menus (the accessibility
 * onboarding, F3 + F6, other mods): the same text column at the menu's spot, over the dimmed room on the title
 * screen or the deeper pause dim in a world. Back (or Escape) returns to the screen that opened it.
 */
public class OptionsHostScreen extends Screen {
	private final @Nullable Screen last;
	private final ColumnMenu menu;
	private final MenuColumn root;

	/** root gets this screen (to come back to) and the Back action that closes it. */
	public OptionsHostScreen(@Nullable Screen last, Component title, BiFunction<Screen, Runnable, MenuColumn> root) {
		super(title);
		this.last = last;
		this.root = root.apply(this, this::onClose);
		this.menu = new ColumnMenu(this.root);
	}

	public ColumnMenu menu() {
		return menu;
	}

	public @Nullable Screen last() {
		return last;
	}

	@Override
	protected void init() {
		menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), minecraft.level != null ? height - 48 : height - 22); // above the hotbar and hearts in a world
	}

	@Override
	public void onClose() {
		menu.finish();
		minecraft.options.save();
		minecraft.gui.setScreen(last);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (minecraft.level == null) {
			BackroomsTitleScreen.room(g, width, height, 0.55f);
			return;
		}
		// the pause menu's dim with Options open (BackroomsPauseScreen)
		g.fill(0, 0, width, height, alpha(0.88f));
		int span = Math.round(width * 0.45f);
		for (int x = 0; x < span; x += 2) g.fill(x, 0, Math.min(span, x + 2), height, alpha(0.6f * (1 - x / (float) span)));
		minecraft.gui.hud.extractDeferredSubtitles();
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

	@Override
	public boolean charTyped(CharacterEvent event) {
		return menu.charTyped(event) || super.charTyped(event);
	}
}
