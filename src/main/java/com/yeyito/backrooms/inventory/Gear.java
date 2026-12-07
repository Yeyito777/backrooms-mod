package com.yeyito.backrooms.inventory;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class Gear {
	public static final TagKey<Item> LIGHT = tag("gear/light");
	public static final TagKey<Item> BACKPACK = tag("gear/backpack");
	public static final TagKey<Item> CHARM = tag("gear/charm");
	public static final Identifier LIGHT_ICON = Identifier.fromNamespaceAndPath("backrooms", "container/slot/light");
	public static final Identifier BACKPACK_ICON = Identifier.fromNamespaceAndPath("backrooms", "container/slot/backpack");
	public static final Identifier CHARM_ICON = Identifier.fromNamespaceAndPath("backrooms", "container/slot/charm");

	private Gear() {}

	private static TagKey<Item> tag(String path) {
		return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("backrooms", path));
	}
}
