package com.yeyito.backrooms.client.rarity;

import com.yeyito.backrooms.item.LootRarity;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.network.chat.Component;

public final class RarityTooltips {
	private RarityTooltips() {}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			LootRarity r = LootRarity.of(stack);
			if (r == LootRarity.COMMON || lines.isEmpty()) return;
			lines.set(0, lines.get(0).copy().withColor(r.rgb()));
			lines.add(1, Component.literal(r.label() + " Item").withColor(RarityRender.scale(r.rgb(), 0.62f)));
		});
	}
}
