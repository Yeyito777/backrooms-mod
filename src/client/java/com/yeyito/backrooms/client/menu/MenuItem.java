package com.yeyito.backrooms.client.menu;

import java.util.function.Supplier;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** One line of a menu column: an action, a drill-down into another column, or an option row. */
public final class MenuItem {
	@FunctionalInterface
	public interface Right {
		/** Extra drawing on the row (server players / ping). x, y is the row's text origin. */
		void draw(GuiGraphicsExtractor g, Font font, int x, int y, boolean hovered);
	}

	final Supplier<Component> label;
	@Nullable Supplier<String> sub;
	@Nullable Right right;
	@Nullable Runnable action;
	@Nullable Supplier<MenuColumn> child;
	@Nullable OptionInstance<?> option;
	int gapBefore;
	boolean enabled = true;

	private MenuItem(Supplier<Component> label) {
		this.label = label;
	}

	public static MenuItem action(Component label, Runnable action) {
		MenuItem i = new MenuItem(() -> label);
		i.action = action;
		return i;
	}

	public static MenuItem drill(Component label, Supplier<MenuColumn> child) {
		MenuItem i = new MenuItem(() -> label);
		i.child = child;
		return i;
	}

	public static MenuItem option(OptionInstance<?> option) {
		MenuItem i = new MenuItem(() -> Component.literal(option.toString()));
		i.option = option;
		return i;
	}

	public MenuItem sub(Supplier<String> sub) {
		this.sub = sub;
		return this;
	}

	public MenuItem right(Right right) {
		this.right = right;
		return this;
	}

	public MenuItem gap(int px) {
		this.gapBefore = px;
		return this;
	}

	public MenuItem enabled(boolean enabled) {
		this.enabled = enabled;
		return this;
	}
}
