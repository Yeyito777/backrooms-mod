package com.yeyito.backrooms.client.menu;

import org.jspecify.annotations.Nullable;

/** Vanilla's ConnectScreen, restyled by ConnectScreenMixin: its text menu (Cancel), for tests. */
public interface StyledConnect {
	@Nullable ColumnMenu backrooms$connectMenu();
}
