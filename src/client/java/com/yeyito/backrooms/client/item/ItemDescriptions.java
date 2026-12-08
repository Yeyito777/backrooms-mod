package com.yeyito.backrooms.client.item;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.item.LootRarity;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A one-line description under the name of every mod item and block that has one in the lang file
 * ({@code <description id>.desc}), after the rarity line when there is one. Registered after the rarity tooltips.
 */
public final class ItemDescriptions {
	private static final int COLOR = 0x9C968A;

	private ItemDescriptions() {}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (lines.isEmpty()) return;
			Component d = description(stack);
			if (d == null) return;
			lines.add(Math.min(lines.size(), LootRarity.of(stack) == LootRarity.COMMON ? 1 : 2), d);
		});
	}

	/** The description line for a stack, or null when it has none. */
	public static Component description(ItemStack stack) {
		if (!Backrooms.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) return null;
		String key = stack.getItem().getDescriptionId() + ".desc";
		return Language.getInstance().has(key) ? Component.translatable(key).withColor(COLOR) : null;
	}
}
