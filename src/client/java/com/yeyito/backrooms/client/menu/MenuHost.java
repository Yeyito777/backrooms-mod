package com.yeyito.backrooms.client.menu;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * A vanilla screen restyled in place as the title screen's text column (Create World's sub-screens, pack selection,
 * game rules): the dimmed room behind (or the pause menu's dim in a world), the screen's title over the column at
 * the menu's spot, and the hovered row's description along the bottom. The restyling mixins keep vanilla's screen and
 * logic and hand drawing and input to this.
 */
public final class MenuHost {
	public final ColumnMenu menu;
	private final MenuColumn root;
	private final Component heading;
	private final Map<MenuItem, Supplier<List<Component>>> notes = new HashMap<>();
	private @Nullable Supplier<List<Component>> fallbackNote;
	private @Nullable Supplier<?> signature;
	private @Nullable Runnable onChange;
	private @Nullable Object last;
	private int x0, y0, width, height;

	public MenuHost(Component heading, MenuColumn root) {
		this.heading = heading;
		this.root = root;
		this.menu = new ColumnMenu(root);
	}

	/** Lines shown along the bottom while item is hovered: the first in gray, the rest dimmer. */
	public MenuItem note(MenuItem item, Supplier<List<Component>> lines) {
		notes.put(item, lines);
		return item;
	}

	/** Shown when the hovered item has no note of its own. */
	public void fallbackNote(Supplier<List<Component>> lines) {
		this.fallbackNote = lines;
	}

	/** Rebuilds the columns whenever the watched value changes (lists vanilla changes underneath: packs, layers). */
	public void watch(Supplier<?> signature, Runnable onChange) {
		this.signature = signature;
		this.onChange = onChange;
		this.last = signature.get();
	}

	public void forgetNotes() {
		notes.clear();
	}

	public static int left(int width) {
		return Math.round(width * 40 / 640f);
	}

	public void layout(int width, int height) {
		this.width = width;
		this.height = height;
		x0 = left(width);
		// the menu's spot, raised (down to a third higher) when the first column would run past the bottom
		int bottom = height - 22 - 22, spot = Math.round(height * 150 / 360f), rootHeight = 0;
		for (MenuItem item : root.items) rootHeight += item.gapBefore + (item.sub != null ? ROW + SUB : ROW);
		y0 = Math.max(Math.round(height * 100 / 360f), Math.min(spot, bottom - rootHeight));
		menu.layout(x0, y0, bottom);
	}

	/** Room for columns right of x (GUI px), keeping a margin at the screen's edge. */
	public int roomRightOf(int x) {
		return width - x - 12;
	}

	public void background(GuiGraphicsExtractor g) {
		backdrop(g, width, height);
	}

	/** The dimmed room, or in a world the pause menu's dim with Options open, darker toward the list. */
	public static void backdrop(GuiGraphicsExtractor g, int width, int height) {
		if (Minecraft.getInstance().level == null) {
			BackroomsTitleScreen.room(g, width, height, 0.55f);
			return;
		}
		g.fill(0, 0, width, height, Math.round(0.88f * 255) << 24);
		int span = Math.round(width * 0.45f);
		for (int x = 0; x < span; x += 2) {
			float a = 0.6f * (1 - x / (float) span);
			g.fill(x, 0, Math.min(span, x + 2), height, Math.round(a * 255) << 24);
		}
	}

	public void extract(GuiGraphicsExtractor g, Font font) {
		if (signature != null) {
			Object now = signature.get();
			if (!Objects.equals(now, last)) {
				last = now;
				onChange.run();
				layout(width, height);
			}
		}
		g.text(font, heading, x0, y0 - 22, MID, true);
		menu.extract(g, font);
		MenuItem hovered = menu.hovered();
		Supplier<List<Component>> note = hovered != null ? notes.get(hovered) : null;
		if (note == null) note = fallbackNote;
		if (note == null) return;
		List<Component> lines = note.get();
		int y = height - 14, w = width - x0 - 16;
		for (int i = lines.size() - 1; i >= 0; i--) {
			List<FormattedCharSequence> split = font.split(lines.get(i), w);
			for (int k = split.size() - 1; k >= 0 && y > height - 44; k--) {
				g.text(font, split.get(k), x0, y, i == 0 ? GRAY : FOOT, true);
				y -= 10;
			}
		}
	}

	// ---------- input ----------
	public void mouseMoved(Font font, double x, double y) {
		menu.mouseMoved(font, x, y);
	}

	public boolean mouseClicked(Font font, MouseButtonEvent event, boolean doubleClick) {
		return menu.mouseClicked(font, event, doubleClick);
	}

	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return menu.mouseDragged(event, dx, dy);
	}

	public boolean mouseReleased(MouseButtonEvent event) {
		return menu.mouseReleased(event);
	}

	public boolean mouseScrolled(Font font, double x, double y, double dy) {
		return menu.mouseScrolled(font, x, y, dy);
	}

	/** Keys go to the column; Escape at the root column runs onEscape (vanilla's close/cancel). */
	public boolean keyPressed(KeyEvent event, Runnable onEscape) {
		if (menu.keyPressed(event)) return true;
		if (event.isEscape()) {
			onEscape.run();
			return true;
		}
		return false;
	}

	public boolean charTyped(CharacterEvent event) {
		return menu.charTyped(event);
	}

	/** Cuts a label to fit max px, with an ellipsis. */
	public static Component fit(Font font, Component label, int max) {
		String s = label.getString();
		if (font.width(s) <= max) return label;
		return Component.literal(font.plainSubstrByWidth(s, max - font.width("...")) + "...");
	}
}
