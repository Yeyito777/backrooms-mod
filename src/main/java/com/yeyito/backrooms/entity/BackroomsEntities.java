package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

/**
 * The Level 0 creatures (designs: design/creatures/) and the office chair's seat. Each hides in one feature of the level: the Tenant in the
 * wallpaper, the Sop in the soaked carpet, the Dangler above the drop ceiling, the Hummer at the lights. Natural
 * spawning is {@link Level0Spawner}; models, textures and animations come from assets/backrooms/cube/entity/.
 */
public final class BackroomsEntities {
	public static final EntityType<Tenant> TENANT = register("tenant",
			EntityType.Builder.of(Tenant::new, MobCategory.MONSTER).sized(0.6F, 2.75F).eyeHeight(2.45F).clientTrackingRange(10).notInPeaceful());
	public static final EntityType<Sop> SOP = register("sop",
			EntityType.Builder.of(Sop::new, MobCategory.MONSTER).sized(1.5F, 0.25F).eyeHeight(0.15F).clientTrackingRange(8).notInPeaceful());
	public static final EntityType<Dangler> DANGLER = register("dangler",
			EntityType.Builder.of(Dangler::new, MobCategory.MONSTER).sized(0.75F, 3.9F).eyeHeight(2.45F).clientTrackingRange(8).notInPeaceful());
	public static final EntityType<Hummer> HUMMER = register("hummer",
			EntityType.Builder.of(Hummer::new, MobCategory.AMBIENT).sized(0.5F, 0.3125F).eyeHeight(0.15F).clientTrackingRange(6));
	/** Level 1's: lives in the warehouse dark, burns out in the light (its egg is in the Level 1 tab). */
	public static final EntityType<Burnout> BURNOUT = register("burnout",
			EntityType.Builder.of(Burnout::new, MobCategory.MONSTER).sized(0.7F, 2.55F).eyeHeight(2.1F).clientTrackingRange(10).notInPeaceful());
	/** Level 2's: lives in the live steam lines; stands on the tunnel floor under the pipe (its egg is in the Level 2 tab). */
	public static final EntityType<Knocker> KNOCKER = register("knocker",
			EntityType.Builder.of(Knocker::new, MobCategory.MONSTER).sized(0.9F, 2.4F).eyeHeight(1.8F).clientTrackingRange(8).notInPeaceful());
	/** Level 1's common one: a box-crab nesting by the pallets in the dark; harmless (its egg is in the Level 1 tab). */
	public static final EntityType<Stowaway> STOWAWAY = register("stowaway",
			EntityType.Builder.of(Stowaway::new, MobCategory.AMBIENT).sized(0.625F, 0.5F).eyeHeight(0.3F).clientTrackingRange(8));

	/** Level 0's legendary: a night janitor pushing a mop bucket, 2.9 tall (bent under the ceiling). */
	public static final EntityType<Custodian> CUSTODIAN = register("custodian",
			EntityType.Builder.of(Custodian::new, MobCategory.MONSTER).sized(0.9F, 2.9F).eyeHeight(2.5F).clientTrackingRange(10).notInPeaceful());
	/** Level 0's mythical one: a room that is alive; the entity is its heart, set in one of the room's walls. */
	public static final EntityType<Vacancy> VACANCY = register("vacancy",
			EntityType.Builder.of(Vacancy::new, MobCategory.MONSTER).sized(1.0F, 2.0F).eyeHeight(1.0F).clientTrackingRange(10).notInPeaceful());

	/** Level 0's epic: wears the skin of the player it copies, sized like one. */
	public static final EntityType<Lookalike> LOOKALIKE = register("lookalike",
			EntityType.Builder.of(Lookalike::new, MobCategory.MONSTER).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).notInPeaceful());

	/** Level 1's legendary: a hooded watchman with a bull's-eye lantern on a round of the breaker boxes. */
	public static final EntityType<NightWatchman> NIGHT_WATCHMAN = register("night_watchman",
			EntityType.Builder.of(NightWatchman::new, MobCategory.MONSTER).sized(0.7F, 2.6F).eyeHeight(2.3F).clientTrackingRange(10).notInPeaceful());
	/** Level 1's rare one: a scavenger under a sack of fuses, bent double (its egg is in the Level 1 tab). */
	public static final EntityType<Hauler> HAULER = register("hauler",
			EntityType.Builder.of(Hauler::new, MobCategory.MONSTER).sized(0.8F, 1.6F).eyeHeight(1.3F).clientTrackingRange(10).notInPeaceful());

	/** Level 1's epic: hangs from the ceiling by its gaffs, its box's top at the ceiling (its egg is in the Level 1 tab). */
	public static final EntityType<Linesman> LINESMAN = register("linesman",
			EntityType.Builder.of(Linesman::new, MobCategory.MONSTER).sized(1.0F, Linesman.HEIGHT).eyeHeight(0.4F).clientTrackingRange(12).notInPeaceful());

	/** Level 1's mythical one: something wrapped and strapped, sealed in a container in the yard, once per world. */
	public static final EntityType<Shipment> SHIPMENT = register("shipment",
			EntityType.Builder.of(Shipment::new, MobCategory.MONSTER).sized(0.8F, 1.9F).eyeHeight(1.6F).clientTrackingRange(10).notInPeaceful());
	/** Level 1's uncommon one: a long-limbed thing lying flat on the rack tops that drops into the aisles. */
	public static final EntityType<ShelfCrawler> SHELF_CRAWLER = register("shelf_crawler",
			EntityType.Builder.of(ShelfCrawler::new, MobCategory.MONSTER).sized(1.0F, 0.9F).eyeHeight(0.7F).clientTrackingRange(10).notInPeaceful());

	/** Level 2's common one: a pale slug hanging under the live steam lines; harmless (its egg is in the Level 2 tab). */
	public static final EntityType<Lagger> LAGGER = register("lagger",
			EntityType.Builder.of(Lagger::new, MobCategory.AMBIENT).sized(0.5F, 0.3125F).eyeHeight(0.15F).clientTrackingRange(8));
	/** Level 2's legendary one: a stooped, dial-faced figure walking a steam line by touch, a pipe wrench in hand. */
	public static final EntityType<Plumber> PLUMBER = register("plumber",
			EntityType.Builder.of(Plumber::new, MobCategory.MONSTER).sized(0.8F, 1.95F).eyeHeight(1.75F).clientTrackingRange(10).notInPeaceful());
	/** Level 2's rare one: keeps the steam lines the way they were, stooped under the ceiling pipes (its egg is in the Level 2 tab). */
	public static final EntityType<Stoker> STOKER = register("stoker",
			EntityType.Builder.of(Stoker::new, MobCategory.MONSTER).sized(0.8F, 1.95F).eyeHeight(1.75F).clientTrackingRange(10).notInPeaceful());
	/** Level 2's mythical one: a giant of boiler plate rooted in one boiler's firebox in the world, breathing its steam. */
	public static final EntityType<Boilerman> BOILERMAN = register("boilerman",
			EntityType.Builder.of(Boilerman::new, MobCategory.MONSTER).sized(2.4F, 3.4F).eyeHeight(3.0F).clientTrackingRange(10).notInPeaceful().fireImmune());
	/** Level 2's epic one: a great sack of hide grown into the end of a dead-end tunnel, blasting steam down it. */
	public static final EntityType<Bellows> BELLOWS = register("bellows",
			EntityType.Builder.of(Bellows::new, MobCategory.MONSTER).sized(2.6F, 2.25F).eyeHeight(1.1F).clientTrackingRange(10).notInPeaceful());

	/** Level 2's flooded sumps' uncommon: lies face down under the water, long (its egg is in the Level 2 tab). */
	public static final EntityType<Undertow> UNDERTOW = register("undertow",
			EntityType.Builder.of(Undertow::new, MobCategory.MONSTER).sized(1.25F, 0.5F).eyeHeight(0.35F).clientTrackingRange(10).notInPeaceful());

	private static final ResourceKey<EntityType<?>> SEAT_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "seat"));
	/** What a player sits on in an office chair; no size, no model. */
	public static final EntityType<SeatEntity> SEAT = Registry.register(BuiltInRegistries.ENTITY_TYPE, SEAT_KEY,
			EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.0F, 0.0F).noSummon().noLootTable()
					.clientTrackingRange(10).updateInterval(20).build(SEAT_KEY));

	public static final Item TENANT_SPAWN_EGG = egg("tenant", TENANT);
	public static final Item SOP_SPAWN_EGG = egg("sop", SOP);
	public static final Item DANGLER_SPAWN_EGG = egg("dangler", DANGLER);
	public static final Item HUMMER_SPAWN_EGG = egg("hummer", HUMMER);
	public static final Item CUSTODIAN_SPAWN_EGG = egg("custodian", CUSTODIAN);
	public static final Item VACANCY_SPAWN_EGG = egg("vacancy", VACANCY);
	public static final Item LOOKALIKE_SPAWN_EGG = egg("lookalike", LOOKALIKE);
	/** Level 1's eggs: listed in the Level 1 tab (Level1Blocks.init), not here. */
	public static final Item NIGHT_WATCHMAN_SPAWN_EGG = level1Egg("night_watchman", NIGHT_WATCHMAN);
	public static final Item SHIPMENT_SPAWN_EGG = level1Egg("shipment", SHIPMENT);
	public static final Item SHELF_CRAWLER_SPAWN_EGG = level1Egg("shelf_crawler", SHELF_CRAWLER);
	/** Level 2's eggs made here: listed in the Level 2 tab (Level2Blocks.init). */
	public static final Item PLUMBER_SPAWN_EGG = level1Egg("plumber", PLUMBER);
	public static final Item BOILERMAN_SPAWN_EGG = level1Egg("boilerman", BOILERMAN);
	public static final Item BELLOWS_SPAWN_EGG = level1Egg("bellows", BELLOWS);

	private BackroomsEntities() {}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	/** A spawn egg, listed in the Level 0 tab after the blocks. */
	private static Item egg(String name, EntityType<?> type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name + "_spawn_egg"));
		Function<Item.Properties, Item> factory = SpawnEggItem::new;
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).spawnEgg(type)));
		BackroomsBlocks.ITEMS.add(item);
		return item;
	}

	/** A spawn egg for a Level 1 creature, left for the Level 1 tab to list. */
	private static Item level1Egg(String name, EntityType<?> type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name + "_spawn_egg"));
		return Registry.register(BuiltInRegistries.ITEM, key, new SpawnEggItem(new Item.Properties().setId(key).spawnEgg(type)));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(TENANT, Tenant.createAttributes());
		FabricDefaultAttributeRegistry.register(SOP, Sop.createAttributes());
		FabricDefaultAttributeRegistry.register(DANGLER, Dangler.createAttributes());
		FabricDefaultAttributeRegistry.register(HUMMER, Hummer.createAttributes());
		FabricDefaultAttributeRegistry.register(BURNOUT, Burnout.createAttributes());
		FabricDefaultAttributeRegistry.register(STOWAWAY, Stowaway.createAttributes());
		FabricDefaultAttributeRegistry.register(KNOCKER, Knocker.createAttributes());
		FabricDefaultAttributeRegistry.register(CUSTODIAN, Custodian.createAttributes());
		FabricDefaultAttributeRegistry.register(VACANCY, Vacancy.createAttributes());
		VacancyData.init();
		FabricDefaultAttributeRegistry.register(LOOKALIKE, Lookalike.createAttributes());
		FabricDefaultAttributeRegistry.register(NIGHT_WATCHMAN, NightWatchman.createAttributes());
		FabricDefaultAttributeRegistry.register(HAULER, Hauler.createAttributes());
		FabricDefaultAttributeRegistry.register(LINESMAN, Linesman.createAttributes());
		FabricDefaultAttributeRegistry.register(SHIPMENT, Shipment.createAttributes());
		ShipmentData.init();
		FabricDefaultAttributeRegistry.register(SHELF_CRAWLER, ShelfCrawler.createAttributes());
		FabricDefaultAttributeRegistry.register(LAGGER, Lagger.createAttributes());
		FabricDefaultAttributeRegistry.register(PLUMBER, Plumber.createAttributes());
		FabricDefaultAttributeRegistry.register(UNDERTOW, Undertow.createAttributes());
		FabricDefaultAttributeRegistry.register(BOILERMAN, Boilerman.createAttributes());
		Level0Spawner.init();
		Level1Spawner.init();
		FabricDefaultAttributeRegistry.register(STOKER, Stoker.createAttributes());
		FabricDefaultAttributeRegistry.register(BELLOWS, Bellows.createAttributes());
		Level2Spawner.init();
	}
}
