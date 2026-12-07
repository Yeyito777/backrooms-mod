package com.yeyito.backrooms.client.menu;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** A column of the drill-down menu. Option columns are wider (label, slider, value). */
public final class MenuColumn {
	final List<MenuItem> items = new ArrayList<>();
	int width = 90;
	boolean dimsBackground;
	@Nullable Runnable onClose;
	int scroll;

	public MenuColumn add(MenuItem item) {
		items.add(item);
		return this;
	}

	public MenuColumn width(int width) {
		this.width = width;
		return this;
	}

	/** The backdrop dims while this column (or one opened from it) is showing (Options). */
	public MenuColumn dimsBackground() {
		this.dimsBackground = true;
		return this;
	}

	public MenuColumn onClose(Runnable onClose) {
		this.onClose = onClose;
		return this;
	}

	public List<MenuItem> items() {
		return items;
	}
}
