package com.yeyito.backrooms.client.menu;

import org.jspecify.annotations.Nullable;

/** Vanilla's WorldOptionsScreen (Open to LAN), restyled by WorldOptionsScreenMixin: its text menu, for tests. */
public interface StyledWorldOptions {
	@Nullable ColumnMenu backrooms$worldOptionsMenu();
}
