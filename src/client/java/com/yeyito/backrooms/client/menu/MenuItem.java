package com.yeyito.backrooms.client.menu;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.EditBox;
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
	/** Value rows: the value drawn on the right; clicking runs the action (cycles it). */
	@Nullable Supplier<String> value;
	/** Text rows: an edit box drawn as plain text with a caret; hint shows while it is empty. */
	@Nullable EditBox field;
	@Nullable Component hint;
	/** Key bind rows: the bound key on the right; clicking listens for the next key or mouse button. */
	net.minecraft.client.@Nullable KeyMapping key;
	/** Text rows: runs when typing stops (Enter, Escape, clicking away, closing the column). */
	@Nullable Runnable onCommit;
	/** Text rows: runs after onCommit when typing was ended with Enter. */
	@Nullable Runnable onEnter;
	/** Runs instead of the click's usual action on a double-click (a world's Play, a server's Join). */
	@Nullable Runnable onDoubleClick;
	int gapBefore;
	boolean enabled = true;
	BooleanSupplier enabledIf = () -> true;

	private MenuItem(Supplier<Component> label) {
		this.label = label;
	}

	public static MenuItem action(Component label, Runnable action) {
		MenuItem i = new MenuItem(() -> label);
		i.action = action;
		return i;
	}

	/** An action whose label is read every frame (a vanilla button whose text changes). */
	public static MenuItem action(Supplier<Component> label, Runnable action) {
		MenuItem i = new MenuItem(label);
		i.action = action;
		return i;
	}

	public static MenuItem drill(Supplier<Component> label, Supplier<MenuColumn> child) {
		MenuItem i = new MenuItem(label);
		i.child = child;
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

	public static MenuItem value(Component label, Supplier<String> value, Runnable onClick) {
		MenuItem i = new MenuItem(() -> label);
		i.value = value;
		i.action = onClick;
		return i;
	}

	public static MenuItem field(Component label, EditBox box, @Nullable Component hint) {
		MenuItem i = new MenuItem(() -> label);
		i.field = box;
		i.hint = hint;
		return i;
	}

	public static MenuItem bind(net.minecraft.client.KeyMapping key) {
		Component name = Component.translatable(key.getName());
		MenuItem i = new MenuItem(() -> name);
		i.key = key;
		return i;
	}

	/** A dim, unselectable line naming the rows under it (Selected / Available packs). */
	public static MenuItem label(Component label) {
		return new MenuItem(() -> label).enabled(false);
	}

	/** Also drills into a column (a value row naming the current choice, a search row opening its results). */
	public MenuItem opens(Supplier<MenuColumn> child) {
		this.child = child;
		return this;
	}

	/** Enabled while the condition holds (checked every frame). */
	public MenuItem enabledIf(BooleanSupplier condition) {
		this.enabledIf = condition;
		return this;
	}

	boolean enabled() {
		return enabled && enabledIf.getAsBoolean();
	}

	public MenuItem onCommit(Runnable onCommit) {
		this.onCommit = onCommit;
		return this;
	}

	public MenuItem onEnter(Runnable onEnter) {
		this.onEnter = onEnter;
		return this;
	}

	public MenuItem onDoubleClick(Runnable onDoubleClick) {
		this.onDoubleClick = onDoubleClick;
		return this;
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
