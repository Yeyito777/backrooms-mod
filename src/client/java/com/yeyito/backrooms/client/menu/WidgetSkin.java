package com.yeyito.backrooms.client.menu;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * A plain restyle for vanilla screens that keep their own layout and widgets: buttons become title-screen text items
 * (gray, lit with the dash while hovered or focused, dim while inactive), edit boxes are text over a thin underline
 * (like Create World's fields), checkboxes and sliders are drawn in the same thin lines, lists lose vanilla's dirt
 * separators, and the backdrop is the pause menu's dim in a world or the title screen's room outside one.
 * <p>
 * Strictly opt-in, by EXACT screen class: {@code WidgetSkin.register(SomeScreen.class)}. A subclass is not skinned
 * unless it is registered itself, so a screen another lane styles can never pick this up by accident. The skin
 * applies while a registered screen is the current screen (the mixins in client/mixin/skin check {@link #on()}).
 */
public final class WidgetSkin {
	private static final Set<Class<?>> SCREENS = ConcurrentHashMap.newKeySet();
	/** The graphics of the widget being drawn (set by the widget mixins; drawing is single-threaded). */
	public static @Nullable GuiGraphicsExtractor graphics;

	private WidgetSkin() {}

	@SafeVarargs
	public static void register(Class<? extends Screen>... classes) {
		SCREENS.addAll(Set.of(classes));
	}

	/** Registered by name, for vanilla classes that are package-private or nested. */
	public static void register(String... classNames) {
		for (String name : classNames) {
			try {
				SCREENS.add(Class.forName(name));
			} catch (ClassNotFoundException e) {
				throw new IllegalArgumentException("WidgetSkin: no screen class " + name, e);
			}
		}
	}

	public static boolean isRegistered(Class<?> c) {
		return SCREENS.contains(c);
	}

	public static boolean on(@Nullable Screen screen) {
		return screen != null && SCREENS.contains(screen.getClass());
	}

	/** True while the current screen is skinned. */
	public static boolean on() {
		return on(Minecraft.getInstance().gui.screen());
	}

	// ---------- drawing ----------

	/** Dash + label centred in a button's box. */
	public static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component label, boolean active, boolean lit) {
		int color = !active ? DIM : lit ? LIT : GRAY;
		String s = label.getString();
		int max = Math.max(8, w - 14);
		if (font.width(s) > max) s = font.plainSubstrByWidth(s, max - font.width("...")) + "...";
		int tw = font.width(s), tx = x + (w - tw) / 2, ty = y + (h - 8) / 2;
		if (active && lit) g.fill(tx - 8, ty + 3, tx - 4, ty + 5, LIT);
		g.text(font, s, tx, ty, color, true);
	}

	/** An edit box's frame: a faint well with an underline, brighter while focused. */
	public static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean focused) {
		g.fill(x, y, x + w, y + h, 0x40000000);
		g.fill(x, y + h - 1, x + w, y + h, !active ? DIM : focused ? GRAY : FOOT);
	}

	/** A multi-line text area's frame. */
	public static void area(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused) {
		g.fill(x, y, x + w, y + h, 0x70000000);
		ring(g, x, y, w, h, focused ? GRAY : DIM);
	}

	public static void ring(GuiGraphicsExtractor g, int x, int y, int w, int h, int col) {
		g.fill(x, y, x + w, y + 1, col);
		g.fill(x, y + h - 1, x + w, y + h, col);
		g.fill(x, y + 1, x + 1, y + h - 1, col);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, col);
	}

	/** A checkbox's box: a thin ring, filled while checked. */
	public static void checkbox(GuiGraphicsExtractor g, int x, int y, int size, boolean checked, boolean lit) {
		ring(g, x, y + 1, size - 2, size - 2, lit ? LIT : GRAY);
		if (checked) g.fill(x + 2, y + 3, x + size - 4, y + size - 3, lit ? LIT : MID);
	}

	/** Slider: label over a thin track with a knob at t. */
	public static void slider(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component label, double t, boolean active, boolean lit) {
		int color = !active ? DIM : lit ? LIT : GRAY;
		String s = font.plainSubstrByWidth(label.getString(), w - 4);
		g.text(font, s, x + (w - font.width(s)) / 2, y + (h - 8) / 2 - 2, color, true);
		int a0 = x + 4, a1 = x + w - 4, ty = y + h - 4;
		int kx = a0 + (int) ((a1 - a0) * Math.max(0, Math.min(1, t)));
		g.fill(a0, ty, a1, ty + 1, DIM);
		g.fill(a0, ty, kx, ty + 1, active ? GRAY : DIM);
		g.fill(kx - 1, ty - 2, kx + 2, ty + 3, active ? LIT : GRAY);
	}

	/** Scrollbar: a 1 px track with a 2 px thumb. */
	public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int w, int h, int thumbY, int thumbH, boolean lit) {
		int cx = x + w / 2;
		g.fill(cx, y, cx + 1, y + h, DIM);
		g.fill(cx - 1, thumbY, cx + 1, thumbY + thumbH, lit ? LIT : GRAY);
	}

	/** Tab label: lit and underlined while selected. */
	public static void tab(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component label, boolean selected, boolean active, boolean lit) {
		int color = !active ? DIM : selected || lit ? LIT : GRAY;
		String s = font.plainSubstrByWidth(label.getString(), w - 4);
		int tw = font.width(s), tx = x + (w - tw) / 2, ty = y + (h - 8) / 2;
		g.text(font, s, tx, ty, color, true);
		if (selected) g.fill(tx, ty + 10, tx + tw, ty + 11, active ? LIT : DIM);
	}

	/** Selected list row. */
	public static void selection(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean focused) {
		g.fill(x0, y0, x1, y1, 0x22ECE8D6);
		ring(g, x0, y0, x1 - x0, y1 - y0, focused ? GRAY : DIM);
	}

	/**
	 * The screen's backdrop: the pause menu's dim over the world (deeper for full-screen menus, so the HUD under
	 * them doesn't show through), the title screen's room outside one.
	 */
	public static void backdrop(Screen screen, GuiGraphicsExtractor g, int width, int height) {
		if (Minecraft.getInstance().level != null) {
			g.fill(0, 0, width, height, screen.isInGameUi() ? 0xC0000000 : 0xE8000000);
		} else {
			BackroomsTitleScreen.room(g, width, height, 0.55f);
		}
	}
}
