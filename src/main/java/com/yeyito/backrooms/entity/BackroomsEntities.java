package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The mod's entities that are not creatures. */
public final class BackroomsEntities {
	private static final ResourceKey<EntityType<?>> SEAT_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "seat"));
	/** What a player sits on in an office chair; no size, no model. */
	public static final EntityType<SeatEntity> SEAT = Registry.register(BuiltInRegistries.ENTITY_TYPE, SEAT_KEY,
			EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.0F, 0.0F).noSummon().noLootTable()
					.clientTrackingRange(10).updateInterval(20).build(SEAT_KEY));

	private BackroomsEntities() {}

	public static void init() {}
}
