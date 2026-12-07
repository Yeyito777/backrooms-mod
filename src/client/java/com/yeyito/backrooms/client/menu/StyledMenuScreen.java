package com.yeyito.backrooms.client.menu;

import org.jspecify.annotations.Nullable;

/** A vanilla screen restyled in place as a text column (MenuHost): its menu, for tests. Null until it has content. */
public interface StyledMenuScreen {
	@Nullable MenuHost backrooms$host();
}
