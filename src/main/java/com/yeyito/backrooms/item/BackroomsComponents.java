package com.yeyito.backrooms.item;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class BackroomsComponents {
	/** backrooms:rarity — e.g. /give @s potion[backrooms:rarity="uncommon"] */
	public static final DataComponentType<LootRarity> RARITY = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "rarity"),
			DataComponentType.<LootRarity>builder().persistent(LootRarity.CODEC).networkSynchronized(LootRarity.STREAM_CODEC).build());

	private BackroomsComponents() {}

	public static void init() {}
}
