package com.yeyito.backrooms.client.menu;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.components.ImageWidget;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.FileFixerAbortedScreen;
import net.minecraft.client.gui.screens.GenericWaitingScreen;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.client.gui.screens.RecoverWorldDataScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.gui.screens.dialog.WaitingForResponseScreen;
import net.minecraft.client.gui.screens.multiplayer.RestrictionsScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.gui.screens.multiplayer.WarningScreen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.gui.screens.worldselection.ConfirmExperimentalFeaturesScreen;
import net.minecraft.client.gui.screens.worldselection.FileFixerProgressScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * Vanilla's system dialogs (confirms, alerts, warnings, world recovery, link / pack / telemetry prompts, server
 * dialogs ...) in the title screen's style, restyled in place: the vanilla screen stays the one shown, so its
 * callbacks and flows are untouched. Its widgets are read after every init: text becomes the heading and grey
 * lines at the menu's spot, buttons / checkboxes / cycle buttons / edit boxes become a text column whose items press
 * the hidden vanilla widget. The dimmed room is behind it out of a world, the pause menu's dim in one.
 * Screens with a control we can't show as text (sliders, multi-line boxes) keep vanilla's look.
 */
public final class DialogStyle {
	private DialogStyle() {}

	/** Exact screen classes styled besides the ConfirmScreen / DialogScreen / WarningScreen families. */
	private static final Set<Class<?>> EXACT = Set.of(AlertScreen.class, BackupConfirmScreen.class, RecoverWorldDataScreen.class,
			DatapackLoadFailureScreen.class, FileFixerProgressScreen.class, FileFixerAbortedScreen.class, ConfirmExperimentalFeaturesScreen.class,
			AccessibilityOnboardingScreen.class, OutOfMemoryScreen.class,
			ErrorScreen.class, GenericWaitingScreen.class, NoticeWithLinkScreen.class, PopupScreen.class, UnsupportedGraphicsWarningScreen.class,
			TelemetryInfoScreen.class, ServerReconfigScreen.class, RestrictionsScreen.class, WaitingForResponseScreen.class);

	/** Message text some screens draw themselves instead of through a text widget: field names per class. */
	private static final Map<Class<?>, String[]> TEXT_FIELDS = Map.of(
			AlertScreen.class, new String[]{"messageText"},
			BackupConfirmScreen.class, new String[]{"description"},
			ErrorScreen.class, new String[]{"messageText"},
			GenericWaitingScreen.class, new String[]{"messageText"},
			UnsupportedGraphicsWarningScreen.class, new String[]{"message"});

	public static boolean styled(Screen s) {
		if (s == null) return false;
		Class<?> c = s.getClass();
		if (WidgetSkin.isRegistered(c)) return false; // the text-screens lane's skin owns it
		for (Class<?> k : EXACT) if (k.isInstance(s)) return true;
		if (c.getName().equals(ConfirmExperimentalFeaturesScreen.class.getName() + "$DetailsScreen")) return true;
		if (s instanceof ConfirmScreen || s instanceof DialogScreen<?>) return true;
		// report screens' DiscardReportWarningScreen is the text-screens lane's
		return s instanceof WarningScreen && !c.getName().contains("Report");
	}

	/** Keep each view on its screen. Even a weak-key map leaks here: the widgets and view point back to the key. */
	public interface Host {
		@Nullable View backrooms$view();
		void backrooms$setView(View view);
	}

	/** Hooks input for styled screens after each init (Fabric clears a screen's listeners on init). */
	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!styled(screen)) return;
			((Host) screen).backrooms$setView(new View(screen));
			// vanilla's widgets stay where vanilla put them, undrawn: no input may reach them
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !view(s).supported || ours(view(s).mouseClicked(e)));
			ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !view(s).supported || ours(view(s).menu.mouseReleased(e)));
			ScreenMouseEvents.allowMouseDrag(screen).register((s, e, dx, dy) -> !view(s).supported || ours(view(s).menu.mouseDragged(e, dx, dy)));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, hx, vy) -> !view(s).supported || ours(view(s).scrolled(x, y, vy)));
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> !view(s).supported || !view(s).keyPressed(e));
			ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> !view(s).supported || ours(view(s).menu.charTyped(e)));
		});
	}

	/** Runs our handler and keeps the event from vanilla's hidden widgets. */
	private static boolean ours(boolean handled) {
		return false;
	}

	/** The screen's current view, rebuilt when its widgets changed (rebuildWidgets, a timer adding a button ...). */
	public static View view(Screen s) {
		Host host = (Host) s;
		View v = host.backrooms$view();
		if (v == null || !v.signature.equals(View.signature(s))) {
			v = new View(s);
			host.backrooms$setView(v);
		}
		return v;
	}

	/** Draws the styled screen; false when it isn't styled (vanilla draws it). */
	public static boolean render(Screen s, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (!styled(s)) return false;
		View v = view(s);
		if (!v.supported) return false;
		v.draw(g, mouseX, mouseY);
		return true;
	}

	public static final class View {
		private final Screen screen;
		private final Minecraft mc = Minecraft.getInstance();
		private final Font font;
		final List<Object> signature;
		final List<Component> text = new ArrayList<>();
		public final ColumnMenu menu;
		private final MenuColumn col;
		boolean supported = true;
		private @Nullable String unsupported;
		private List<FormattedCharSequence> heading = List.of(), lines = List.of();
		private int x, top, textTop, textH, textScroll, menuH;
		private double lastMx = -1, lastMy = -1;

		View(Screen screen) {
			this.screen = screen;
			this.font = Minecraft.getInstance().font;
			this.signature = signature(screen);
			col = new MenuColumn().width(150);
			for (String f : TEXT_FIELDS.getOrDefault(screen.getClass(), new String[0])) addFieldText(f);
			if (screen instanceof DatapackLoadFailureScreen) text.add(Component.translatable("datapackFailure.safeMode.failed.description"));
			walk(screen.children(), col, new IdentityHashMap<>());
			// a server dialog's input labels are separate text widgets: don't show them twice
			for (MenuItem item : col.items) {
				String l = item.label.get().getString();
				text.removeIf(t -> t.getString().equals(l));
			}
			menu = new ColumnMenu(col);
			layout();
		}

		static List<Object> signature(Screen s) {
			List<Object> out = new ArrayList<>(s.children());
			out.add(s.width);
			out.add(s.height);
			return out;
		}

		private void addFieldText(String name) {
			for (Class<?> c = screen.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
				try {
					Field f = c.getDeclaredField(name);
					f.setAccessible(true);
					Object o = f.get(screen);
					if (o instanceof Component comp) text.add(comp);
					else if (o instanceof List<?> l) for (Object e : l) if (e instanceof Component comp) text.add(comp);
					return;
				} catch (ReflectiveOperationException | RuntimeException ignored) {
				}
			}
		}

		private void walk(List<? extends GuiEventListener> children, MenuColumn col, Map<Object, Boolean> seen) {
			for (GuiEventListener w : children) {
				if (seen.put(w, true) != null) continue;
				if (w instanceof AbstractWidget aw && !aw.visible && !(aw instanceof AbstractButton)) continue;
				if (w instanceof AbstractSliderButton || w instanceof MultiLineEditBox) {
					unsupported = w.getClass().getSimpleName();
					supported = false;
				} else if (w instanceof Checkbox box) {
					col.add(MenuItem.value(box.getMessage(), () -> (box.selected() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString(),
							() -> press(box)).enabledIf(() -> box.active && box.visible));
					col.width(Math.max(col.width, font.width(box.getMessage()) + 40));
				} else if (w instanceof CycleButton<?> cycle) {
					col.add(MenuItem.action(() -> cycle.getMessage(), () -> press(cycle)).enabledIf(() -> cycle.active && cycle.visible));
				} else if (w instanceof AbstractButton b) {
					if (b.getMessage().getString().isBlank()) continue; // icon-only buttons (dialog warning, logo)
					MenuItem item = MenuItem.action(() -> b.getMessage(), () -> press(b)).enabledIf(() -> b.active && b.visible);
					// picture buttons (a server dialog's "custom screen" notice) are secondary: set apart below
					col.add(b instanceof net.minecraft.client.gui.components.ImageButton ? item.gap(7) : item);
				} else if (w instanceof EditBox box) {
					col.add(MenuItem.field(box.getMessage(), box, null));
					col.width(Math.max(col.width, 220));
				} else if (w instanceof AbstractStringWidget sw) {
					addText(sw.getMessage());
				} else if (w instanceof FittingMultiLineTextWidget tw) {
					addText(tw.getMessage());
				} else if (w instanceof AbstractSelectionList<?> list) {
					for (Object e : list.children()) entryText(e);
				} else if (w instanceof ContainerEventHandler container) {
					walk(container.children(), col, seen);
				} else if (w instanceof ImageWidget) {
					// pictures (popup images) are left out
				} else if (w instanceof AbstractWidget aw && aw.getClass().getName().contains("TelemetryEventWidget")) {
					// the long event list; the screen's own description says what it is
				}
			}
		}

		/** A list entry as text: its pack id + message fields (experimental features details), else its narration. */
		private void entryText(Object e) {
			Object id = field(e, "packId"), msg = field(e, "message");
			if (id instanceof Component c) {
				addText(c);
				if (msg instanceof Component m) addText(m);
			} else if (e instanceof ObjectSelectionList.Entry<?> entry) {
				addText(entry.getNarration());
			}
		}

		private static @Nullable Object field(Object o, String name) {
			for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
				try {
					Field f = c.getDeclaredField(name);
					f.setAccessible(true);
					return f.get(o);
				} catch (NoSuchFieldException ignored) {
				} catch (ReflectiveOperationException | RuntimeException e) {
					return null;
				}
			}
			return null;
		}

		private void addText(Component c) {
			String s = c.getString();
			if (s.isBlank() || s.equals(screen.getTitle().getString())) return;
			for (Component t : text) if (t.getString().equals(s)) return;
			text.add(c);
		}

		private static void press(AbstractButton b) {
			b.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
		}

		void layout() {
			int w = screen.width, h = screen.height;
			x = Math.round(w * 40 / 640f);
			int tw = Math.max(120, Math.min(340, w - x - 20));
			Component title = screen.getTitle();
			// plain text in the menu's colours: vanilla's greens / reds / bold headings would break the look
			heading = title.getString().isBlank() ? List.of() : font.split(Component.literal(title.getString()), tw);
			List<FormattedCharSequence> out = new ArrayList<>();
			for (int i = 0; i < text.size(); i++) {
				if (i > 0) out.add(FormattedCharSequence.EMPTY);
				out.addAll(font.split(Component.literal(text.get(i).getString()), tw));
			}
			lines = out;
			menuH = 0;
			for (MenuItem item : col.items) menuH += item.gapBefore + (item.sub != null ? ROW + SUB : ROW);
			int headH = heading.size() * 11 + (heading.isEmpty() ? 0 : 7);
			int linesH = lines.size() * 11;
			int gap = lines.isEmpty() ? 0 : 14;
			int bottom = h - 22;
			top = Math.round(h * 150 / 360f);
			int total = headH + linesH + gap + menuH;
			if (top + total > bottom) top = Math.max(12, bottom - total);
			textTop = top + headH;
			textH = Math.max(11, Math.min(linesH, (bottom - menuH - gap - textTop) / 11 * 11));
			textScroll = 0;
			menu.layout(x, textTop + textH + gap, h - 8);
		}

		void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
			int w = screen.width, h = screen.height;
			if (mc.level != null) {
				g.fill(0, 0, w, h, 0xC8000000);
				int span = Math.round(w * 0.45f);
				for (int xx = 0; xx < span; xx += 2) g.fill(xx, 0, Math.min(span, xx + 2), h, Math.round(0.5f * (1 - xx / (float) span) * 255) << 24);
			} else {
				BackroomsTitleScreen.room(g, w, h, 0.55f);
			}
			if (mouseX != lastMx || mouseY != lastMy) {
				lastMx = mouseX;
				lastMy = mouseY;
				menu.mouseMoved(font, mouseX, mouseY);
			}
			if (screen instanceof AccessibilityOnboardingScreen) onboardingClose();
			int y = top;
			for (FormattedCharSequence line : heading) {
				g.text(font, line, x, y, LIT, true);
				y += 11;
			}
			if (screen instanceof GenericWaitingScreen && Boolean.TRUE.equals(field(screen, "showLoadingDots")) && !heading.isEmpty()) {
				g.text(font, net.minecraft.client.gui.screens.LoadingDotsText.get(net.minecraft.util.Util.getMillis()),
						x + font.width(heading.getLast()) + 6, top + (heading.size() - 1) * 11, GRAY, true);
			}
			g.enableScissor(x - 4, textTop, w, textTop + textH);
			y = textTop - textScroll;
			for (FormattedCharSequence line : lines) {
				if (y > textTop - 11 && y < textTop + textH) g.text(font, line, x, y, GRAY, true);
				y += 11;
			}
			g.disableScissor();
			if (lines.size() * 11 > textH) {
				// a thin scroll mark left of the text when it doesn't fit
				int track = textH, thumb = Math.max(8, track * textH / (lines.size() * 11));
				int ty = textTop + (track - thumb) * textScroll / Math.max(1, lines.size() * 11 - textH);
				g.fill(x - 8, textTop, x - 7, textTop + track, DIM);
				g.fill(x - 8, ty, x - 7, ty + thumb, GRAY);
			}
			if (screen instanceof FileFixerProgressScreen) fileFixerProgress(g, x, textTop);
			menu.extract(g, font);
		}

		boolean mouseClicked(MouseButtonEvent e) {
			return menu.mouseClicked(font, e, false);
		}

		boolean scrolled(double mx, double my, double dy) {
			if (my >= textTop && my < textTop + textH && lines.size() * 11 > textH) {
				textScroll = Math.max(0, Math.min(lines.size() * 11 - textH, textScroll - (int) Math.round(dy * 11 * 3)));
				return true;
			}
			return menu.mouseScrolled(font, mx, my, dy);
		}

		/** True when the key was ours; only Esc (outside a text row) goes on to vanilla (its No / Back / close). */
		boolean keyPressed(KeyEvent e) {
			if (e.isEscape() && !menu.isEditing()) return false;
			if (!menu.isEditing() && (e.key() == InputConstants.KEY_PAGEDOWN || e.key() == InputConstants.KEY_PAGEUP)) {
				int d = e.key() == InputConstants.KEY_PAGEDOWN ? textH : -textH;
				textScroll = Math.max(0, Math.min(Math.max(0, lines.size() * 11 - textH), textScroll + d));
				return true;
			}
			if (e.isLeft() && !menu.isEditing()) return true; // the root column has nothing to go back to
			menu.keyPressed(e);
			return true;
		}

		/**
		 * The onboarding screen's Continue / Esc only start vanilla's fade-out, which its own (skipped) drawing
		 * finishes; finish it here at once, the way vanilla does when the fade ends.
		 */
		private void onboardingClose() {
			Object start = field(screen, "fadeOutStart");
			if (!(start instanceof Float f) || f <= 0) return;
			try {
				Field fo = AccessibilityOnboardingScreen.class.getDeclaredField("fadeOutStart");
				fo.setAccessible(true);
				fo.setFloat(screen, 0f);
				Object onClose = field(screen, "onClose");
				var close = AccessibilityOnboardingScreen.class.getDeclaredMethod("close", boolean.class, Runnable.class);
				close.setAccessible(true);
				close.invoke(screen, true, onClose);
			} catch (ReflectiveOperationException | RuntimeException ignored) {
			}
		}

		/** Upgrading an old world: the overall share done as a thin bar under the heading (vanilla's green bars). */
		private void fileFixerProgress(GuiGraphicsExtractor g, int x, int y) {
			try {
				Field f = FileFixerProgressScreen.class.getDeclaredField("upgradeProgress");
				f.setAccessible(true);
				Object p = f.get(screen);
				Object stats = p.getClass().getMethod("getTotalFileFixStats").invoke(p);
				int done = (int) stats.getClass().getMethod("finishedOperations").invoke(stats);
				int total = (int) stats.getClass().getMethod("totalOperations").invoke(stats);
				int bw = 160;
				g.fill(x, y + 4, x + bw, y + 5, DIM);
				if (total > 0) {
					g.fill(x, y + 4, x + Math.round(bw * done / (float) total), y + 5, LIT);
					String n = done + " / " + total;
					g.text(font, n, x + bw + 8, y, GRAY, true);
				}
			} catch (ReflectiveOperationException | RuntimeException ignored) {
			}
		}

		/** Tests: what the view shows. */
		public List<Component> text() {
			return text;
		}

		public int textScroll() {
			return textScroll;
		}

		/** Tests: the message area, {x, y, h}. */
		public int[] textArea() {
			return new int[]{x, textTop, textH};
		}

		public boolean supported() {
			return supported;
		}

		public @Nullable String unsupported() {
			return unsupported;
		}
	}
}
