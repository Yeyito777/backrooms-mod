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
	/** Long columns (options lists) rise above the menu's top line to use the screen's height before they scroll. */
	boolean tall;
	/** Item hovered when the column opens (-1: the first enabled one). */
	int startAt = -1;
	/** Typing while not editing starts this text row (a search box). */
	@Nullable MenuItem typeTo;
	/** Where text rows' edit boxes start, from the column's left. */
	int fieldX = 104;
	@Nullable MenuItem editOnOpen;

	public MenuColumn add(MenuItem item) {
		items.add(item);
		return this;
	}

	public MenuColumn width(int width) {
		this.width = width;
		return this;
	}

	public MenuColumn fieldX(int fieldX) {
		this.fieldX = fieldX;
		return this;
	}

	public int width() {
		return width;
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

	public MenuColumn tall() {
		this.tall = true;
		return this;
	}

	public MenuColumn startAt(int i) {
		this.startAt = i;
		return this;
	}

	public MenuColumn typeTo(MenuItem field) {
		this.typeTo = field;
		return this;
	}

	/** Starts typing into this text row as soon as the column opens (Add Server's name, Direct Connect's address). */
	public MenuColumn editOnOpen(MenuItem item) {
		this.editOnOpen = item;
		return this;
	}

	public List<MenuItem> items() {
		return items;
	}
}
