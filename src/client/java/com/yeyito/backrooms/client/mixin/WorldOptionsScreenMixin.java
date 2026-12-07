package com.yeyito.backrooms.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.BackroomsPauseScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledWorldOptions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.LockIconButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * World Options (the pause menu's Open to LAN) in the pause menu's style: the dimmed game behind, and every setting as
 * a text row at the menu's spot (cycle buttons as label / value rows, the port as a text row, buttons as plain items),
 * General and Multiplayer split by a gap, then Apply Changes / Cancel. The rows are read off vanilla's own widgets,
 * which stay built but undrawn, so every rule (what is greyed out when, the lock prompt, publishing) is vanilla's.
 */
@Mixin(WorldOptionsScreen.class)
public abstract class WorldOptionsScreenMixin extends Screen implements StyledWorldOptions {
	@Unique private @Nullable ColumnMenu backrooms$menu;
	@Unique private @Nullable MenuColumn backrooms$column;

	protected WorldOptionsScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable ColumnMenu backrooms$worldOptionsMenu() {
		return backrooms$menu;
	}

	@Unique
	private static void backrooms$walk(GuiEventListener l, boolean inner, List<AbstractWidget> out, List<Boolean> inside) {
		if (l instanceof ContainerEventHandler c && !(l instanceof AbstractButton) && !(l instanceof EditBox)) {
			for (GuiEventListener child : c.children()) backrooms$walk(child, true, out, inside);
			return;
		}
		if (l instanceof AbstractWidget w) {
			out.add(w);
			inside.add(inner);
		}
	}

	@Unique
	private static void backrooms$press(AbstractButton b) {
		if (b.active) b.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
	}

	@Unique
	private static Component backrooms$plain(Component c) {
		String s = c.getString();
		return s.endsWith("...") ? Component.literal(s.substring(0, s.length() - 3)) : c;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$build(CallbackInfo ci) {
		List<AbstractWidget> widgets = new ArrayList<>();
		List<Boolean> inside = new ArrayList<>();
		for (GuiEventListener l : children()) backrooms$walk(l, false, widgets, inside);
		MenuColumn col = new MenuColumn();
		int gap = 0;
		boolean footer = false;
		for (int i = 0; i < widgets.size(); i++) {
			AbstractWidget w = widgets.get(i);
			MenuItem item;
			if (w instanceof AbstractStringWidget) {
				// the title (skipped) and the General / Multiplayer headers: a gap instead of a header
				if (!col.items().isEmpty()) gap = 7;
				continue;
			} else if (w instanceof CycleButton<?> cb) {
				Component label = cb.getMessage();
				if (label.getContents() instanceof TranslatableContents tc && tc.getArgs().length == 2 && tc.getArgs()[0] instanceof Component name) label = name;
				item = MenuItem.value(label, () -> {
					Component m = cb.getMessage();
					if (m.getContents() instanceof TranslatableContents tc && tc.getArgs().length == 2) {
						Object v = tc.getArgs()[1];
						return v instanceof Component c ? c.getString() : String.valueOf(v);
					}
					return m.getString();
				}, () -> backrooms$press(cb));
			} else if (w instanceof LockIconButton lock) {
				item = MenuItem.value(Component.translatableWithFallback("menu.backrooms.lock_difficulty", "Lock Difficulty"),
						() -> (lock.isLocked() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString(), () -> backrooms$press(lock));
			} else if (w instanceof EditBox box) {
				item = MenuItem.field(w.getMessage(), box, null);
			} else if (w instanceof AbstractButton b) {
				item = MenuItem.action(backrooms$plain(b.getMessage()), () -> backrooms$press(b));
				if (!inside.get(i) && !footer) {
					footer = true;
					gap = 7;
				}
			} else {
				continue;
			}
			col.add(item.enabledIf(() -> w.active).gap(gap));
			gap = 0;
		}
		backrooms$column = col;
		backrooms$menu = new ColumnMenu(col);
		backrooms$layout();
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void backrooms$reposition(CallbackInfo ci) {
		if (backrooms$menu != null) backrooms$layout();
	}

	@Unique
	private void backrooms$layout() {
		int x0 = Math.round(width * 40 / 640f);
		backrooms$column.width(Math.max(170, Math.min(220, width - x0 - 16)));
		// as high as the pause list sits, raised until every row fits above the bottom edge
		int rows = 0;
		for (MenuItem item : backrooms$column.items()) rows += 14;
		int y0 = Math.max(16, Math.min(Math.round(height * 150 / 360f), height - 22 - rows - 24));
		backrooms$menu.layout(x0, y0, height - 8);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		if (backrooms$menu != null) backrooms$menu.extract(g, font);
	}

	@Inject(method = "extractMenuBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$menuBackground(GuiGraphicsExtractor g, CallbackInfo ci) {
		ci.cancel();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		BackroomsPauseScreen.dim(g, width, height, 1f, 0.12f);
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (backrooms$menu != null) backrooms$menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return backrooms$menu != null && backrooms$menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return backrooms$menu != null && backrooms$menu.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return backrooms$menu != null && backrooms$menu.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return backrooms$menu != null && backrooms$menu.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (backrooms$menu != null && backrooms$menu.keyPressed(event)) return true;
		if (event.isEscape()) {
			onClose();
			return true;
		}
		return false;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return backrooms$menu != null && backrooms$menu.charTyped(event);
	}
}
