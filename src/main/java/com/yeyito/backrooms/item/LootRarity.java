package com.yeyito.backrooms.item;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/** Item rarity (design: Loot Tint). Every item is common unless it carries the backrooms:rarity component. */
public enum LootRarity implements StringRepresentable {
	COMMON("common", "Common", 0xFFFFFF),
	UNCOMMON("uncommon", "Uncommon", 0x5ED84E),
	RARE("rare", "Rare", 0x459CFF),
	EPIC("epic", "Epic", 0xB25BFF),
	LEGENDARY("legendary", "Legendary", 0xFF9B1C),
	MYTHICAL("mythical", "Mythical", 0xFF366A);

	public static final Codec<LootRarity> CODEC = StringRepresentable.fromEnum(LootRarity::values);
	public static final StreamCodec<ByteBuf, LootRarity> STREAM_CODEC =
			ByteBufCodecs.idMapper(i -> values()[i], LootRarity::ordinal);

	private final String id;
	private final String label;
	private final int rgb;

	LootRarity(String id, String label, int rgb) {
		this.id = id;
		this.label = label;
		this.rgb = rgb;
	}

	public String id() { return id; }
	public String label() { return label; }
	public int rgb() { return rgb; }
	public int tier() { return ordinal(); }

	@Override
	public String getSerializedName() { return id; }

	public static LootRarity of(ItemStack stack) {
		LootRarity r = stack.isEmpty() ? null : stack.get(BackroomsComponents.RARITY);
		return r == null ? COMMON : r;
	}
}
