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
	/** A key bind row waiting for its new key or mouse button. */
	private @Nullable MenuItem listening;
	private double mouseX, mouseY;
	/** Space kept above a tall column. */
	private static final int TOP = 22;
	private @Nullable MenuItem lastClicked;

	public ColumnMenu(MenuColumn root) {
		stack.add(root);
		hover = firstEnabled(root);
	}

	public void layout(int x0, int y0, int bottom) {
		layouts.clear();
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
		int previous = columnX(c - 1);
		int x = previous + step(c) - step(c - 1);
		MenuColumn prev = stack.get(c - 1);
		for (MenuItem item : prev.items) {
			if (item.value != null || item.field != null || item.option != null || item.key != null) return Math.max(x, previous + width(prev) + 16);
		}
		// a narrow column with long labels (Quality & Performance) pushes the next one past them
		int widest = 0;
		for (MenuItem item : prev.items) widest = Math.max(widest, mc.font.width(item.label.get()) + 8);
		return Math.max(x, previous + widest + 16);
	}

	public boolean dimsBackground() {
		for (MenuColumn c : stack) if (c.dimsBackground) return true;
		return false;
	}

	public int depth() {
		return stack.size();
	}

	/**
	 * How far the columns slide left so the deepest one fits on screen (deep option drill-downs); columns left of the
	 * menu's edge then hide. Slides by whole columns, so the first visible one sits where the root column does.
	 */
	private int shift() {
		int last = stack.size() - 1;
		int end = columnX(last) + width(stack.get(last)), room = mc.getWindow().getGuiScaledWidth() - 12 - x0;
		for (int c = 0; c < last; c++) if (end - columnX(c) <= room) return columnX(c);
		return columnX(last);
	}

	private boolean shown(int c) {
		return columnX(c) >= shift();
	}

	/** Screen x of column c. */
	private int colX(int c) {
		return x0 + columnX(c) - shift();
	}

	/** A column's top: the menu's line, or higher for a tall column that would not fit below it. */
	private int top(int c) {
		MenuColumn col = stack.get(c);
		if (!col.tall) return y0;
		return Math.min(y0, Math.max(TOP, bottom - contentHeight(c)));
	}

	private record Row(int index, int y, int h) {}

	private List<Row> rows(int c) {
		MenuColumn col = stack.get(c);
		List<Row> out = new ArrayList<>();
		int y = top(c) - col.scroll;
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

	/** Rows half cut by a scrolled column's top or bottom are not drawn (nor hit). */
	private boolean inView(int c, Row row) {
		return row.y >= top(c) - 3 && row.y + 10 <= bottom;
	}

	private int contentHeight(int c) {
		MenuColumn col = stack.get(c);
		int h = 0;
		for (MenuItem item : col.items) h += item.gapBefore + (item.sub != null ? ROW + SUB : ROW);
		return h;
	}

	private int rowWidth(Font font, MenuColumn col, MenuItem item) {
		return item.option != null || item.value != null || item.field != null || item.key != null ? width(col) : Math.max(col.width, font.width(item.label.get()) + 12);
	}

	// ---------- drawing ----------
	/** The label and value widths include the gaps either side of the slider. */
	private record OptionLayout(int width, int labelEnd, int valueArea) {}
	private final Map<MenuColumn, OptionLayout> layouts = new HashMap<>();

	private OptionLayout options(MenuColumn col) {
		return layouts.computeIfAbsent(col, k -> {
			int labels = 96, values = 54;
			for (MenuItem item : k.items) if (item.option != null) {
				AbstractWidget w = widget(item);
				labels = Math.max(labels, mc.font.width(optionLabel(item.option, w)) + 16);
				values = Math.max(values, mc.font.width(valueText(item.option, w)) + 8);
			}
			int width = Math.max(k.width, labels + 64 + values);
			// Sliding the parents away isn't enough when a translation makes even the last column too wide.
			// Shorten the track first, then share the remaining room between the two texts.
			width = Math.min(width, Math.max(72, mc.getWindow().getGuiScaledWidth() - x0 - 2));
			if (labels + values > width - 32) {
				labels = Math.clamp(Math.round((width - 32) * (float) labels / (labels + values)), 20, width - 48);
				values = width - 32 - labels;
			}
			return new OptionLayout(width, labels, values);
		});
	}

	private int width(MenuColumn col) {
		for (MenuItem item : col.items) if (item.option != null) return options(col).width;
		return col.width;
	}

	/** Whole-menu opacity, for screens that fade the list in. */
	public float alpha = 1f;
	/** Maps the menu's colours, e.g. dark ink on a bright screen (EscapedScreen); with it set, text drops its shadow. */
	public java.util.function.@org.jspecify.annotations.Nullable IntUnaryOperator recolor;

	private int f(int color) {
		if (recolor != null) color = recolor.applyAsInt(color);
		if (alpha >= 1f) return color;
		return Math.round((color >>> 24) * Math.max(0f, alpha)) << 24 | color & 0xFFFFFF;
	}

	public void extract(GuiGraphicsExtractor g, Font font) {
		layouts.clear(); // labels follow the language and the chat delay's value; measured once a frame
		for (int c = 0; c < stack.size(); c++) {
			// lists that change under the menu (a search filter) keep their scroll and hover in range
			MenuColumn sc = stack.get(c);
			sc.scroll = Math.max(0, Math.min(sc.scroll, contentHeight(c) - (bottom - top(c))));
		}
		if (hover >= stack.getLast().items.size()) hover = firstEnabled(stack.getLast());
		for (int c = 0; c < stack.size(); c++) {
			if (!shown(c)) continue;
			MenuColumn col = stack.get(c);
			boolean active = c == stack.size() - 1;
			int x = colX(c);
			g.enableScissor(x - 12, top(c) - 4, x + Math.max(width(col), 200) + 40, bottom);
			for (Row row : rows(c)) {
				if (!inView(c, row)) continue;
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
				if (item.key != null) {
					bindRow(g, font, item, col, x, row.y, active, hov);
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
				g.text(font, item.label.get(), xx, row.y, f(color), recolor == null);
				if (active && item.right != null) item.right.draw(g, font, x, row.y, hov);
				if (active && hov && item.sub != null) {
					String sub = item.sub.get();
					if (!sub.isEmpty()) g.text(font, sub, xx, row.y + ROW - 3, f(FOOT), recolor == null);
				}
			}
			g.disableScissor();
		}
	}

	private void option(GuiGraphicsExtractor g, Font font, MenuItem item, MenuColumn col, int x, int y, boolean hov) {
		AbstractWidget w = widget(item);
		boolean on = item.enabled();
		w.active = on;
		hov &= on;
		int xx = x;
		if (hov) {
			g.fill(x, y + 3, x + 4, y + 5, f(LIT));
			xx += 8;
		}
		OptionLayout layout = options(col);
		int cw = layout.width;
		String value = valueText(item.option, w);
		int labelRoom = layout.labelEnd - 16;
		if (!(w instanceof AbstractSliderButton)) labelRoom += cw - layout.labelEnd - layout.valueArea;
		optionText(g, font, optionLabel(item.option, w), xx, y, labelRoom, !on ? DIM : hov ? LIT : GRAY);
		if (w instanceof AbstractSliderButton slider) {
			int a0 = x + layout.labelEnd, a1 = x + cw - layout.valueArea;
			// the widget's own value: sliders that apply late (render distance) move before the option changes
			double v = Math.max(0, Math.min(1, ((com.yeyito.backrooms.client.mixin.AbstractSliderButtonAccessor) slider).backrooms$value()));
			int kx = a0 + (int) ((a1 - a0) * v);
			g.fill(a0, y + 4, a1, y + 5, f(DIM));
			g.fill(a0, y + 4, kx, y + 5, f(GRAY));
			g.fill(kx - 1, y + 2, kx + 2, y + 7, f(LIT));
			w.setX(a0 - 4);
			w.setWidth(a1 - a0 + 8);
		} else {
			w.setX(x);
			w.setWidth(cw);
		}
		w.setY(y - 2);
		w.setHeight(12);
		int room = layout.valueArea - 8;
		optionText(g, font, value, x + cw - Math.min(room, font.width(value)), y, room, on ? GRAY : DIM);
	}

	private void optionText(GuiGraphicsExtractor g, Font font, String text, int x, int y, int room, int color) {
		int length = font.width(text);
		if (length <= room) {
			g.text(font, text, x, y, f(color), recolor == null);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale((float) room / length, 1);
		g.text(font, text, 0, 0, f(color), recolor == null);
		g.pose().popMatrix();
	}

	/** Key bind row: name on the left, the bound key on the right (amber when it clashes), Reset after a changed one. */
	private void bindRow(GuiGraphicsExtractor g, Font font, MenuItem item, MenuColumn col, int x, int y, boolean active, boolean hov) {
		int xx = x, color;
		if (active) {
			color = hov ? LIT : GRAY;
			if (hov) {
				g.fill(x, y + 3, x + 4, y + 5, f(LIT));
				xx += 8;
			}
		} else {
			color = hov ? MID : DIM;
		}
		net.minecraft.client.KeyMapping key = item.key;
		int resetW = font.width(RESET);
		int keyRight = x + col.width - resetW - 10;
		g.text(font, font.plainSubstrByWidth(item.label.get().getString(), keyRight - xx - 64), xx, y, f(color), recolor == null);
		String k = key.getTranslatedKeyMessage().getString();
		int kc = !active ? DIM : clashes(key) ? CLASH : GRAY;
		if (listening == item) {
			k = "> " + k + " <";
			kc = LIT;
		}
		g.text(font, k, keyRight - font.width(k), y, f(kc), recolor == null);
		if (active && !key.isDefault()) {
			boolean over = overReset(font, col, x, y, mouseX, mouseY);
			g.text(font, RESET, x + col.width - resetW, y, f(over ? LIT : FOOT), recolor == null);
		}
	}

	// Resolve the label and its click target in the current language, even after reloading resources.
	private static final net.minecraft.network.chat.Component RESET = net.minecraft.network.chat.Component.translatable("controls.reset");
	private static final int CLASH = 0xFFD8A040;

	private static boolean overReset(Font font, MenuColumn col, int x, int y, double mx, double my) {
		int w = font.width(RESET);
		return mx >= x + col.width - w - 3 && mx < x + col.width + 3 && my >= y - 2 && my < y + ROW - 2;
	}

	/** Same rule as vanilla's key binds list: bound to the same key as another, and one of them changed. */
	public static boolean clashes(net.minecraft.client.KeyMapping key) {
		if (key.isUnbound()) return false;
		for (net.minecraft.client.KeyMapping other : Minecraft.getInstance().options.keyMappings) {
			if (other != key && key.same(other) && (!other.isDefault() || !key.isDefault())) return true;
		}
		return false;
	}

	private void bind(com.mojang.blaze3d.platform.InputConstants.Key k) {
		MenuItem item = listening;
		listening = null;
		if (item == null) return;
		item.key.setKey(k);
		net.minecraft.client.KeyMapping.resetMapping();
		mc.options.save();
		UiSounds.play(UiSounds.TOGGLE);
	}

	/** Tests: the key bind row waiting for a key, if any. */
	public boolean isListening() {
		return listening != null;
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
		g.text(font, item.label.get(), xx, y, f(color), recolor == null);
		int valueColor = !active || !on ? DIM : GRAY;
		if (item.value != null) {
			String v = item.value.get();
			g.text(font, v, x + width(col) - font.width(v), y, f(valueColor), recolor == null);
			return;
		}
		EditBox box = item.field;
		int fx = x + col.fieldX, fw = width(col) - col.fieldX;
		String text = box.getValue();
		boolean editingThis = editing == item;
		net.minecraft.network.chat.Component hint = item.hint != null ? item.hint : ((com.yeyito.backrooms.client.mixin.EditBoxAccessor) box).backrooms$hint();
		if (text.isEmpty() && !editingThis && hint != null) {
			g.text(font, font.plainSubstrByWidth(hint.getString(), fw), fx, y, f(FOOT), recolor == null);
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
			g.text(font, shown, fx, y, f(editingThis ? LIT : valueColor), recolor == null);
			if (editingThis && Util.getMillis() / 500 % 2 == 0) {
				int cx = fx + font.width(text.substring(from, cursor));
				g.fill(cx, y - 1, cx + 1, y + 9, f(LIT));
			}
		}
		g.fill(fx, y + 10, x + width(col), y + 11, f(editingThis ? GRAY : DIM));
	}

	private AbstractWidget widget(MenuItem item) {
		return widgets.computeIfAbsent(item, i -> i.option.createButton(mc.options, 0, 0, 100));
	}

	private static String valueText(OptionInstance<?> option, AbstractWidget w) {
		String msg = w.getMessage().getString(), caption = option.toString();
		if (msg.startsWith(caption)) msg = msg.substring(caption.length());
		else {
			int split = separator(msg);
			if (split >= 0) msg = msg.substring(split + 1);
		}
		int first = 0;
		while (first < msg.length()) {
			char ch = msg.charAt(first);
			if (ch != ':' && ch != '：' && !Character.isSpaceChar(ch)) break;
			first++;
		}
		return msg.substring(first);
	}

	/** The option's caption; vanilla's chat delay has an untranslated one and puts its name in the message instead. */
	private static String optionLabel(OptionInstance<?> option, AbstractWidget w) {
		String msg = w.getMessage().getString(), caption = option.toString();
		if (!msg.startsWith(caption)) {
			int split = separator(msg);
			if (split >= 0) return msg.substring(0, split).stripTrailing();
		}
		return caption;
	}

	private static int separator(String msg) {
		int colon = msg.indexOf(": ");
		return colon >= 0 ? colon : msg.indexOf('：');
	}

	// ---------- input ----------
	private @Nullable int[] hit(Font font, double mx, double my) {
		for (int c = stack.size() - 1; c >= 0; c--) {
			if (!shown(c)) continue;
			MenuColumn col = stack.get(c);
			int x = colX(c);
			if (my < top(c) - 4 || my >= bottom) continue;
			for (Row row : rows(c)) {
				if (!inView(c, row)) continue;
				MenuItem item = col.items.get(row.index);
				if (mx >= x - 2 && mx < x + rowWidth(font, col, item) && my >= row.y - 2 && my < row.y + row.h - 2) return new int[]{c, row.index};
			}
		}
		return null;
	}

	public void mouseMoved(Font font, double mx, double my) {
		mouseX = mx;
		mouseY = my;
		int[] h = hit(font, mx, my);
		if (h != null && h[0] == stack.size() - 1 && stack.get(h[0]).items.get(h[1]).enabled() && hover != h[1]) {
			hover = h[1];
			UiSounds.hover();
		}
	}

	public boolean mouseClicked(Font font, MouseButtonEvent event, boolean doubleClick) {
		if (listening != null) {
			bind(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		int[] h = hit(font, event.x(), event.y());
		if (h == null) {
			stopEditing();
			return false;
		}
		int c = h[0];
		MenuItem item = stack.get(c).items.get(h[1]);
		// vanilla calls any two clicks within 250 ms a double-click; only the same row twice counts here
		boolean again = doubleClick && item == lastClicked;
		lastClicked = item;
		if (!item.enabled()) return true;
		if (again && item.onDoubleClick != null) {
			stopEditing();
			while (stack.size() > c + 1) pop();
			hover = h[1];
			UiSounds.play(UiSounds.SELECT);
			item.onDoubleClick.run();
			return true;
		}
		if (item.field != null) {
			// a text row in a parent column closes the columns right of it and takes the typing
			while (stack.size() > c + 1) pop();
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
		if (item.key != null) {
			if (!item.key.isDefault() && overReset(font, stack.get(c), colX(c), rowY(c, h[1]), event.x(), event.y())) {
				item.key.setKey(item.key.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
				mc.options.save();
			} else {
				listening = item;
			}
			UiSounds.play(UiSounds.SELECT);
			return true;
		}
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
		boolean r = w.mouseReleased(event);
		applySlider(w);
		return r;
	}

	/** Sliders that apply late (render distance waits for the drag to end) apply now. */
	private static void applySlider(AbstractWidget w) {
		if (w instanceof OptionInstance.OptionInstanceSliderButton<?> s) s.applyUnsavedValue();
	}

	private int rowY(int c, int i) {
		for (Row row : rows(c)) if (row.index == i) return row.y;
		return 0;
	}

	public boolean mouseScrolled(Font font, double mx, double my, double dy) {
		for (int c = stack.size() - 1; c >= 0; c--) {
			if (!shown(c)) continue;
			int x = colX(c);
			MenuColumn col = stack.get(c);
			if (mx >= x - 2 && mx < x + Math.max(width(col), 120)) {
				int max = Math.max(0, contentHeight(c) - (bottom - top(c)));
				col.scroll = Math.max(0, Math.min(max, col.scroll - (int) Math.round(dy * ROW)));
				return true;
			}
		}
		return false;
	}

	public boolean keyPressed(KeyEvent event) {
		if (listening != null) {
			// Escape clears the bind, like vanilla's list
			bind(event.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			return true;
		}
		MenuColumn col = stack.getLast();
		if (editing != null) {
			if (event.isEscape() || event.isConfirmation()) {
				MenuItem was = editing;
				stopEditing();
				if (event.isConfirmation() && was.onEnter != null) was.onEnter.run();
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
			reveal();
			return true;
		}
		if (hover >= 0 && hover < col.items.size()) {
			MenuItem item = col.items.get(hover);
			if (item.option != null && (event.isLeft() || event.isRight() || event.isConfirmation())) {
				AbstractWidget w = widget(item);
				boolean r = w.keyPressed(event);
				applySlider(w);
				return r;
			}
			if (item.key != null) {
				if (event.isConfirmation()) {
					listening = item;
					UiSounds.play(UiSounds.SELECT);
					return true;
				}
				if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
					item.key.setKey(item.key.getDefaultKey());
					net.minecraft.client.KeyMapping.resetMapping();
					mc.options.save();
					return true;
				}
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
		MenuColumn col = stack.getLast();
		if (editing == null && listening == null && col.typeTo != null && col.typeTo.field != null) edit(col.typeTo);
		if (editing == null) return false;
		String before = editing.field.getValue();
		boolean used = editing.field.charTyped(event);
		if (!editing.field.getValue().equals(before)) UiSounds.play(UiSounds.TYPE);
		return used;
	}

	/** Scrolls the deepest column so the hovered row is in view. */
	public void reveal() {
		int c = stack.size() - 1;
		MenuColumn col = stack.get(c);
		for (Row row : rows(c)) {
			if (row.index != hover) continue;
			int t = top(c);
			if (row.y < t) col.scroll -= t - row.y;
			else if (row.y + row.h > bottom) col.scroll += row.y + row.h - bottom;
			col.scroll = Math.max(0, Math.min(Math.max(0, contentHeight(c) - (bottom - t)), col.scroll));
		}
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
		MenuItem was = editing;
		if (was == null) return;
		was.field.setFocused(false);
		editing = null;
		if (was.onCommit != null) was.onCommit.run();
	}

	public boolean isEditing() {
		return editing != null;
	}

	/** Keys go to the menu (a text row, a key bind waiting, or a column whose typing searches), not to global hotkeys. */
	public boolean capturesInput() {
		return editing != null || listening != null || stack.get(stack.size() - 1).typeTo != null;
	}

	// ---------- navigation ----------
	public void activate(MenuItem item) {
		if (!item.enabled()) return;
		if (item.child != null) {
			MenuColumn child = item.child.get();
			picked.add(hover);
			stack.add(child);
			hover = child.startAt >= 0 && child.startAt < child.items.size() ? child.startAt : firstEnabled(child);
			reveal();
			if (child.editOnOpen != null) edit(child.editOnOpen);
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

	/** Closing the screen: every column closes, the root's onClose runs and its late sliders apply. */
	public void finish() {
		closeAll();
		stopEditing();
		listening = null;
		for (MenuItem item : stack.getFirst().items) {
			AbstractWidget w = widgets.get(item);
			if (w != null) applySlider(w);
		}
		if (stack.getFirst().onClose != null) stack.getFirst().onClose.run();
	}

	private void pop() {
		MenuColumn col = stack.removeLast();
		if (editing != null && col.items.contains(editing)) stopEditing();
		if (listening != null && col.items.contains(listening)) listening = null;
		for (MenuItem item : col.items) {
			AbstractWidget w = widgets.remove(item);
			if (w != null) applySlider(w);
		}
		if (col.onClose != null) col.onClose.run();
		hover = picked.removeLast();
	}

	/** Replaces the deepest column's items (async lists: worlds, servers) keeping the hover in range. */
	public void refresh(MenuColumn col) {
		int c = stack.indexOf(col);
		if (c >= 0) col.scroll = Math.max(0, Math.min(Math.max(0, contentHeight(c) - (bottom - top(c))), col.scroll));
		if (c == stack.size() - 1 && (hover >= col.items.size() || !col.items.get(hover).enabled())) hover = firstEnabled(col);
		for (int k = 0; k < stack.size() - 1; k++) {
			if (stack.get(k) == col && picked.get(k) >= col.items.size()) picked.set(k, Math.max(0, col.items.size() - 1));
		}
	}

	/** The hovered item of the deepest column, if any. */
	public @Nullable MenuItem hovered() {
		MenuColumn col = stack.getLast();
		return hover >= 0 && hover < col.items.size() ? col.items.get(hover) : null;
	}

	/** Item i of the root column (to re-open a drill-down after its list changed). */
	public MenuItem rootItem(int i) {
		hover = i;
		return stack.getFirst().items.get(i);
	}

	/** Item i of the deepest column, hovered. */
	public MenuItem currentItem(int i) {
		hover = i;
		reveal();
		return stack.getLast().items.get(i);
	}

	/** Tests: the hit box of item i in column c, {x, y, w, h} in GUI pixels. */
	public int[] itemBox(Font font, int c, int i) {
		MenuColumn col = stack.get(c);
		for (Row row : rows(c)) {
			if (row.index == i) return new int[]{colX(c) - 2, row.y - 2, rowWidth(font, col, col.items.get(i)) + 2, row.h};
		}
		throw new IndexOutOfBoundsException("no item " + i + " in column " + c);
	}

	/** Tests: where an option row's slider track runs, {x0, x1, y} in GUI pixels. */
	public int[] sliderTrack(int c, int i) {
		MenuColumn col = stack.get(c);
		int x = colX(c);
		for (Row row : rows(c)) if (row.index == i) return new int[]{x + options(col).labelEnd, x + width(col) - options(col).valueArea, row.y + 4};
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
		MenuItem item = stack.get(c).items.get(i);
		return item.option != null ? optionLabel(item.option, widget(item)) : item.label.get().getString();
	}

	/** Tests: whether column c is on screen (deep drill-downs slide the first ones off to the left). */
	public boolean shownColumn(int c) {
		return shown(c);
	}

	/** Tests: the top line of column c and its bottom bound (rows outside are scrolled away). */
	public int[] columnSpan(int c) {
		return new int[]{top(c), bottom};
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
