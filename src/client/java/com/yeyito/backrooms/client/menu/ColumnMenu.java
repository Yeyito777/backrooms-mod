package com.yeyito.backrooms.client.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.util.Util;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.yeyito.backrooms.client.sound.UiSounds;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * The title screen's text menu: columns that drill down to the right. The deepest column is active (hovered item
 * lit with a dash); parent columns dim with the picked item kept lit. Option rows draw as label, slider and value,
 * and hand their input to a hidden vanilla widget so every option behaves exactly as in vanilla.
 */
public final class ColumnMenu {
	private final Minecraft mc = Minecraft.getInstance();
	private final List<MenuColumn> stack = new ArrayList<>();
	private final List<Integer> picked = new ArrayList<>();
	private final Map<MenuItem, AbstractWidget> widgets = new HashMap<>();
	private int hover;
	private int x0, y0, bottom;
	private @Nullable AbstractWidget dragging;
	private @Nullable MenuItem editing;

	public ColumnMenu(MenuColumn root) {
		stack.add(root);
		hover = firstEnabled(root);
	}

	public void layout(int x0, int y0, int bottom) {
		this.x0 = x0;
		this.y0 = y0;
		this.bottom = bottom;
	}

	private static int step(int c) {
		return c == 0 ? 0 : c == 1 ? 96 : 196 + (c - 2) * 100;
	}

	/** A column's x from the menu's left; a column of value or text rows (Create World) pushes the next past its width. */
	private int columnX(int c) {
		if (c == 0) return 0;
		int x = columnX(c - 1) + step(c) - step(c - 1);
		MenuColumn prev = stack.get(c - 1);
		for (MenuItem item : prev.items) {
			if (item.value != null || item.field != null) return Math.max(x, columnX(c - 1) + prev.width + 16);
		}
		return x;
	}

	public boolean dimsBackground() {
		for (MenuColumn c : stack) if (c.dimsBackground) return true;
		return false;
	}

	public int depth() {
		return stack.size();
	}

	private record Row(int index, int y, int h) {}

	private List<Row> rows(int c) {
		MenuColumn col = stack.get(c);
		List<Row> out = new ArrayList<>();
		int y = y0 - col.scroll;
		for (int i = 0; i < col.items.size(); i++) {
			MenuItem item = col.items.get(i);
			y += item.gapBefore;
			// Rows with a sub-line keep its space even when it isn't shown, so hovering never moves the rows below
			// out from under the cursor (a click aimed at Add Server used to land on Direct Connect).
			int h = item.sub != null ? ROW + SUB : ROW;
			out.add(new Row(i, y, h));
			y += h;
		}
		return out;
	}

	private int contentHeight(int c) {
		MenuColumn col = stack.get(c);
		int h = 0;
		for (MenuItem item : col.items) h += item.gapBefore + (item.sub != null ? ROW + SUB : ROW);
		return h;
	}

	private int rowWidth(Font font, MenuColumn col, MenuItem item) {
		return item.option != null || item.value != null || item.field != null ? col.width : Math.max(col.width, font.width(item.label.get()) + 12);
	}

	// ---------- drawing ----------
	/** Whole-menu opacity, for screens that fade the list in. */
	public float alpha = 1f;

	private int f(int color) {
		if (alpha >= 1f) return color;
		return Math.round((color >>> 24) * Math.max(0f, alpha)) << 24 | color & 0xFFFFFF;
	}

	public void extract(GuiGraphicsExtractor g, Font font) {
		for (int c = 0; c < stack.size(); c++) {
			MenuColumn col = stack.get(c);
			boolean active = c == stack.size() - 1;
			int x = x0 + columnX(c);
			g.enableScissor(x - 12, y0 - 4, x + Math.max(col.width, 200) + 40, bottom);
			for (Row row : rows(c)) {
				MenuItem item = col.items.get(row.index);
				boolean hov = active ? row.index == hover : row.index == picked.get(c);
				if (item.option != null) {
					option(g, font, item, col, x, row.y, active && hov);
					continue;
				}
				if (item.value != null || item.field != null) {
					valueRow(g, font, item, col, x, row.y, active, hov);
					continue;
				}
				int xx = x, color;
				if (active) {
					color = !item.enabled() ? DIM : hov ? LIT : GRAY;
					if (hov && item.enabled()) {
						g.fill(x, row.y + 3, x + 4, row.y + 5, f(LIT));
						xx += 8;
					}
				} else {
					color = hov ? MID : DIM;
				}
				g.text(font, item.label.get(), xx, row.y, f(color), true);
				if (active && item.right != null) item.right.draw(g, font, x, row.y, hov);
				if (active && hov && item.sub != null) {
					String sub = item.sub.get();
					if (!sub.isEmpty()) g.text(font, sub, xx, row.y + ROW - 3, f(FOOT), true);
				}
			}
			g.disableScissor();
		}
	}

	private void option(GuiGraphicsExtractor g, Font font, MenuItem item, MenuColumn col, int x, int y, boolean hov) {
		AbstractWidget w = widget(item);
		int xx = x;
		if (hov) {
			g.fill(x, y + 3, x + 4, y + 5, f(LIT));
			xx += 8;
		}
		g.text(font, item.option.toString(), xx, y, f(hov ? LIT : GRAY), true);
		String value = valueText(item.option, w);
		if (w instanceof AbstractSliderButton) {
			int a0 = x + 96, a1 = x + col.width - 54;
			int kx = a0 + (int) ((a1 - a0) * sliderValue(item.option));
			g.fill(a0, y + 4, a1, y + 5, f(DIM));
			g.fill(a0, y + 4, kx, y + 5, f(GRAY));
			g.fill(kx - 1, y + 2, kx + 2, y + 7, f(LIT));
			w.setX(a0 - 4);
			w.setWidth(a1 - a0 + 8);
		} else {
			w.setX(x);
			w.setWidth(col.width);
		}
		w.setY(y - 2);
		w.setHeight(12);
		g.text(font, value, x + col.width - font.width(value), y, f(GRAY), true);
	}

	/** label on the left; a value on the right, or an edit box's text from x + 96 with a caret while editing. */
	private void valueRow(GuiGraphicsExtractor g, Font font, MenuItem item, MenuColumn col, int x, int y, boolean active, boolean hov) {
		boolean on = item.enabled();
		int xx = x, color;
		if (active) {
			color = !on ? DIM : hov ? LIT : GRAY;
			if (hov && on) {
				g.fill(x, y + 3, x + 4, y + 5, f(LIT));
				xx += 8;
			}
		} else {
			color = hov ? MID : DIM;
		}
		g.text(font, item.label.get(), xx, y, f(color), true);
		int valueColor = !active || !on ? DIM : GRAY;
		if (item.value != null) {
			String v = item.value.get();
			g.text(font, v, x + col.width - font.width(v), y, f(valueColor), true);
			return;
		}
		EditBox box = item.field;
		int fx = x + 104, fw = col.width - 104;
		String text = box.getValue();
		boolean editingThis = editing == item;
		if (text.isEmpty() && !editingThis && item.hint != null) {
			g.text(font, font.plainSubstrByWidth(item.hint.getString(), fw), fx, y, f(FOOT), true);
		} else {
			int cursor = Math.min(box.getCursorPosition(), text.length());
			// keep the caret in view: drop characters from the left while the text before it is too wide
			int from = 0;
			while (from < cursor && font.width(text.substring(from, cursor)) > fw - 4) from++;
			String shown = font.plainSubstrByWidth(text.substring(from), fw);
			if (editingThis) {
				int hl = Math.max(from, Math.min(((com.yeyito.backrooms.client.mixin.EditBoxAccessor) box).backrooms$highlightPos(), text.length()));
				int a0 = Math.min(cursor, hl), a1 = Math.min(Math.max(cursor, hl), from + shown.length());
				if (a1 > a0) {
					int sx = fx + font.width(text.substring(from, a0)), ex = fx + font.width(text.substring(from, a1));
					g.fill(sx, y - 1, ex, y + 9, f(0x80706C64));
				}
			}
			g.text(font, shown, fx, y, f(editingThis ? LIT : valueColor), true);
			if (editingThis && Util.getMillis() / 500 % 2 == 0) {
				int cx = fx + font.width(text.substring(from, cursor));
				g.fill(cx, y - 1, cx + 1, y + 9, f(LIT));
			}
		}
		g.fill(fx, y + 10, x + col.width, y + 11, f(editingThis ? GRAY : DIM));
	}

	private AbstractWidget widget(MenuItem item) {
		return widgets.computeIfAbsent(item, i -> i.option.createButton(mc.options, 0, 0, 100));
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static double sliderValue(OptionInstance<?> option) {
		if (option.values() instanceof OptionInstance.SliderableValueSet s) {
			return Math.max(0, Math.min(1, s.toSliderValue(((OptionInstance) option).get())));
		}
		return 0;
	}

	private static String valueText(OptionInstance<?> option, AbstractWidget w) {
		String msg = w.getMessage().getString(), caption = option.toString();
		if (msg.startsWith(caption)) msg = msg.substring(caption.length());
		return msg.replaceFirst("^[\\s:]+", "");
	}

	// ---------- input ----------
	private @Nullable int[] hit(Font font, double mx, double my) {
		for (int c = stack.size() - 1; c >= 0; c--) {
			MenuColumn col = stack.get(c);
			int x = x0 + columnX(c);
			if (my < y0 - 4 || my >= bottom) continue;
			for (Row row : rows(c)) {
				MenuItem item = col.items.get(row.index);
				if (mx >= x - 2 && mx < x + rowWidth(font, col, item) && my >= row.y - 2 && my < row.y + row.h - 2) return new int[]{c, row.index};
			}
		}
		return null;
	}

	public void mouseMoved(Font font, double mx, double my) {
		int[] h = hit(font, mx, my);
		if (h != null && h[0] == stack.size() - 1 && stack.get(h[0]).items.get(h[1]).enabled() && hover != h[1]) {
			hover = h[1];
			UiSounds.hover();
		}
	}

	public boolean mouseClicked(Font font, MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		int[] h = hit(font, event.x(), event.y());
		if (h == null) {
			stopEditing();
			return false;
		}
		int c = h[0];
		MenuItem item = stack.get(c).items.get(h[1]);
		if (!item.enabled()) return true;
		if (item.field != null && c == stack.size() - 1) {
			hover = h[1];
			if (editing != item) UiSounds.play(UiSounds.SELECT);
			edit(item);
			return true;
		}
		stopEditing();
		if (c < stack.size() - 1) {
			while (stack.size() > c + 1) pop();
			hover = h[1];
			if (item.child != null || item.action != null) press(item);
			else UiSounds.play(UiSounds.BACK); // the columns right of it closed
			return true;
		}
		hover = h[1];
		if (item.option != null) {
			AbstractWidget w = widget(item);
			if (w.isMouseOver(event.x(), event.y()) && w.mouseClicked(event, doubleClick)) dragging = w;
			return true;
		}
		press(item);
		return true;
	}

	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return dragging != null && dragging.mouseDragged(event, dx, dy);
	}

	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging == null) return false;
		AbstractWidget w = dragging;
		dragging = null;
		return w.mouseReleased(event);
	}

	public boolean mouseScrolled(Font font, double mx, double my, double dy) {
		for (int c = stack.size() - 1; c >= 0; c--) {
			int x = x0 + columnX(c);
			MenuColumn col = stack.get(c);
			if (mx >= x - 2 && mx < x + Math.max(col.width, 120)) {
				int max = Math.max(0, contentHeight(c) - (bottom - y0));
				col.scroll = Math.max(0, Math.min(max, col.scroll - (int) Math.round(dy * ROW)));
				return true;
			}
		}
		return false;
	}

	public boolean keyPressed(KeyEvent event) {
		MenuColumn col = stack.getLast();
		if (editing != null) {
			if (event.isEscape() || event.isConfirmation()) {
				stopEditing();
				return true;
			}
			if (!event.isUp() && !event.isDown()) {
				String before = editing.field.getValue();
				editing.field.keyPressed(event);
				if (!editing.field.getValue().equals(before)) UiSounds.play(UiSounds.TYPE);
				return true; // typing must not move the menu
			}
			stopEditing();
		}
		if (hover >= 0 && hover < col.items.size() && col.items.get(hover).field != null && event.isConfirmation()) {
			UiSounds.play(UiSounds.SELECT);
			edit(col.items.get(hover));
			return true;
		}
		if (event.isUp() || event.isDown()) {
			int n = col.items.size(), step = event.isUp() ? -1 : 1, i = hover;
			for (int k = 0; k < n; k++) {
				i = Math.floorMod(i + step, n);
				if (col.items.get(i).enabled()) break;
			}
			if (hover != i) UiSounds.play(UiSounds.HOVER);
			hover = i;
			return true;
		}
		if (hover >= 0 && hover < col.items.size()) {
			MenuItem item = col.items.get(hover);
			if (item.option != null && (event.isLeft() || event.isRight() || event.isConfirmation())) {
				return widget(item).keyPressed(event);
			}
			if (event.isConfirmation() || (event.isRight() && item.child != null)) {
				press(item);
				return true;
			}
		}
		if (event.isLeft() || event.isEscape()) return back();
		return false;
	}

	public boolean charTyped(CharacterEvent event) {
		if (editing == null) return false;
		String before = editing.field.getValue();
		boolean used = editing.field.charTyped(event);
		if (!editing.field.getValue().equals(before)) UiSounds.play(UiSounds.TYPE);
		return used;
	}

	/** Starts typing into a text row (and puts the caret at its end). */
	public void edit(MenuItem item) {
		if (editing == item) return;
		stopEditing();
		editing = item;
		item.field.setFocused(true);
		// select the whole text, so typing replaces it (like a fresh name box)
		item.field.moveCursorToEnd(false);
		item.field.setHighlightPos(0);
		int i = stack.getLast().items.indexOf(item);
		if (i >= 0) hover = i;
	}

	public void stopEditing() {
		if (editing != null) editing.field.setFocused(false);
		editing = null;
	}

	public boolean isEditing() {
		return editing != null;
	}

	// ---------- navigation ----------
	public void activate(MenuItem item) {
		if (!item.enabled()) return;
		if (item.child != null) {
			MenuColumn child = item.child.get();
			picked.add(hover);
			stack.add(child);
			hover = firstEnabled(child);
		} else if (item.action != null) {
			item.action.run();
		}
	}

	/** Closes the deepest column; false at the root. */
	public boolean back() {
		if (stack.size() <= 1) return false;
		pop();
		if (inAction) backedInAction = true;
		else UiSounds.play(UiSounds.BACK);
		return true;
	}

	public void closeAll() {
		while (stack.size() > 1) pop();
	}

	private void pop() {
		MenuColumn col = stack.removeLast();
		if (editing != null && col.items.contains(editing)) stopEditing();
		for (MenuItem item : col.items) widgets.remove(item);
		if (col.onClose != null) col.onClose.run();
		hover = picked.removeLast();
	}

	/** Replaces the deepest column's items (async lists: worlds, servers) keeping the hover in range. */
	public void refresh(MenuColumn col) {
		if (hover >= col.items.size()) hover = firstEnabled(col);
	}

	/** Item i of the root column (to re-open a drill-down after its list changed). */
	public MenuItem rootItem(int i) {
		hover = i;
		return stack.getFirst().items.get(i);
	}

	/** Item i of the deepest column, hovered. */
	public MenuItem currentItem(int i) {
		hover = i;
		return stack.getLast().items.get(i);
	}

	/** Tests: the hit box of item i in column c, {x, y, w, h} in GUI pixels. */
	public int[] itemBox(Font font, int c, int i) {
		MenuColumn col = stack.get(c);
		for (Row row : rows(c)) {
			if (row.index == i) return new int[]{x0 + columnX(c) - 2, row.y - 2, rowWidth(font, col, col.items.get(i)) + 2, row.h};
		}
		throw new IndexOutOfBoundsException("no item " + i + " in column " + c);
	}

	/** Tests: where an option row's slider track runs, {x0, x1, y} in GUI pixels. */
	public int[] sliderTrack(int c, int i) {
		MenuColumn col = stack.get(c);
		int x = x0 + columnX(c);
		for (Row row : rows(c)) if (row.index == i) return new int[]{x + 96, x + col.width - 54, row.y + 4};
		throw new IndexOutOfBoundsException("no item " + i + " in column " + c);
	}

	/** Tests: the hovered item of the deepest column, and an item's label. */
	public int hover() {
		return hover;
	}

	public int size(int c) {
		return stack.get(c).items.size();
	}

	public String label(int c, int i) {
		return stack.get(c).items.get(i).label.get().getString();
	}

	public boolean isShowing(MenuColumn col) {
		return stack.contains(col);
	}

	private static int firstEnabled(MenuColumn col) {
		for (int i = 0; i < col.items.size(); i++) if (col.items.get(i).enabled()) return i;
		return 0;
	}

	private boolean inAction, backedInAction;

	/** Activates an item with its sound: paper sliding out for a drill-down, a rocker switch for a value row that
	 * cycles, the paper drawn back for an action that closes a column (Back), else the plastic switch. */
	private void press(MenuItem item) {
		if (item.child != null || item.action == null) {
			UiSounds.play(item.child != null ? UiSounds.DRILL : UiSounds.SELECT);
			activate(item);
			return;
		}
		inAction = true;
		backedInAction = false;
		try {
			activate(item);
		} finally {
			inAction = false;
		}
		UiSounds.play(backedInAction ? UiSounds.BACK : item.value != null ? UiSounds.TOGGLE : UiSounds.SELECT);
	}
}
