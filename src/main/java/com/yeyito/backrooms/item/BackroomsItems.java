package com.yeyito.backrooms.item;

import com.yeyito.backrooms.Backrooms;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;

/**
 * The mod's general items (design/items/ITEMS.md, sprites in assets/backrooms/items). Each carries its default
 * backrooms:rarity, and they fill the "Backrooms: General" creative tab (each level has its own tab). Food and drink get their components from Provisions; the crowbar and box cutter are tools (PryToolItem).
 */
public final class BackroomsItems {
	public static final List<Item> ALL = new ArrayList<>();

	/** Blocks the crowbar pries apart fast: barricades and crates. */
	public static final TagKey<Block> CROWBAR_MINEABLE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "mineable/crowbar"));
	/** Blocks the box cutter slices open fast: cardboard. */
	public static final TagKey<Block> BOX_CUTTER_MINEABLE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "mineable/box_cutter"));

	public static final Item ALMOND_WATER = item("almond_water", LootRarity.UNCOMMON, 16);
	public static final Item BOTTLED_WATER = item("bottled_water", LootRarity.COMMON, 16);
	public static final Item DIRTY_WATER = item("dirty_water", LootRarity.COMMON, 16);
	public static final Item EMPTY_BOTTLE = item("empty_bottle", LootRarity.COMMON, 16);
	public static final Item EMPTY_CAN = item("empty_can", LootRarity.COMMON, 64);
	public static final Item CANNED_FOOD = item("canned_food", LootRarity.COMMON, 16);
	public static final Item ENERGY_BAR = item("energy_bar", LootRarity.COMMON, 16);
	public static final Item ENERGY_DRINK = item("energy_drink", LootRarity.UNCOMMON, 16);
	public static final Item MOTH_JELLY = item("moth_jelly", LootRarity.RARE, 16);
	public static final Item THERMOS = item("thermos", LootRarity.UNCOMMON, 1, Provisions.ThermosItem::new);
	public static final Item BANDAGE = medical("bandage", LootRarity.COMMON, 16, 0);
	public static final Item SPLINT = medical("splint", LootRarity.COMMON, 16, 0);
	public static final Item TOURNIQUET = medical("tourniquet", LootRarity.UNCOMMON, 16, 0);
	public static final Item ANTISEPTIC = medical("antiseptic", LootRarity.UNCOMMON, 16, 0);
	public static final Item PAINKILLERS = medical("painkillers", LootRarity.UNCOMMON, 16, 0);
	public static final Item SEDATIVES = medical("sedatives", LootRarity.RARE, 16, 0);
	public static final Item ADRENALINE = medical("adrenaline", LootRarity.RARE, 16, 0);
	public static final Item SUTURE_KIT = medical("suture_kit", LootRarity.UNCOMMON, 1, 8);
	public static final Item TWEEZERS = medical("tweezers", LootRarity.COMMON, 1, 48);
	public static final Item BLOOD_BAG = medical("blood_bag", LootRarity.RARE, 4, 0);
	public static final Item FIRST_AID_KIT = medical("first_aid_kit", LootRarity.RARE, 1, 5);
	public static final Item PEG_LEG = medical("peg_leg", LootRarity.UNCOMMON, 1, 0);
	public static final Item FLASHLIGHT = item("flashlight", LootRarity.UNCOMMON, 1, FlashlightItem::new);
	public static final Item BATTERY = item("battery", LootRarity.COMMON, 64);
	public static final Item GLOWSTICK = item("glowstick", LootRarity.COMMON, 16, GlowstickItem::new);
	public static final Item LIGHTER = item("lighter", LootRarity.COMMON, 1, LighterItem::new);
	public static final Item FLUORESCENT_TUBE = item("fluorescent_tube", LootRarity.COMMON, 16);
	public static final Item FUSE = item("fuse", LootRarity.COMMON, 64);
	public static final Item WALKIE_TALKIE = item("walkie_talkie", LootRarity.RARE, 1, com.yeyito.backrooms.curio.Walkie.WalkieItem::new);
	public static final Item KEYCARD = item("keycard", LootRarity.RARE, 1);
	public static final Item NOCLIP_COMPASS = item("noclip_compass", LootRarity.EPIC, 1, com.yeyito.backrooms.curio.NoclipCompass.CompassItem::new);
	public static final Item STOPPED_CLOCK = item("stopped_clock", LootRarity.LEGENDARY, 1, com.yeyito.backrooms.curio.TimeStop.ClockItem::new);
	public static final Item EXIT_KEY = item("exit_key", LootRarity.MYTHICAL, 1);
	/** The Custodian's: opens any of Level 0's locked doors (exit sign or not) like a keycard, and is never used up (LockedDoorBlock). */
	public static final Item KEY_RING = item("key_ring", LootRarity.LEGENDARY, 1);
	/** The Vacancy's heart (its drop): held to a Level 0 wall, the wall opens a doorway and grows shut behind you. */
	public static final Item VACANCY_HEART = item("vacancy_heart", LootRarity.MYTHICAL, 1, com.yeyito.backrooms.entity.VacancyHeartItem::new);
	/** The Night Watchman's: a bull's-eye lantern that never runs out; use opens and shuts its shutter (Lights). */
	public static final Item WATCHMANS_LANTERN = item("watchmans_lantern", LootRarity.LEGENDARY, 1, WatchmansLanternItem::new);
	/** The Shipment's: read through in Level 1, it delivers you (and whoever stands with you) to the dispatch bay. */
	public static final Item WAYBILL = item("waybill", LootRarity.MYTHICAL, 1, WaybillItem::new);
	/** The Plumber's: on any pipe of a Level 2 steam line, turns the line live or dead from there (Level2Pressure.turnLine). */
	public static final Item PLUMBERS_WRENCH = item("plumbers_wrench", LootRarity.LEGENDARY, 1, PlumbersWrenchItem::new);
	public static final Item BOILERMANS_HEART = item("boilermans_heart", LootRarity.MYTHICAL, 1, BoilermansHeartItem::new);
	public static final Item CROWBAR = tool("crowbar", LootRarity.UNCOMMON, CROWBAR_MINEABLE, sound("item.crowbar.pry"),
			new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 250, 8.0F, 1.0F, 10, ItemTags.IRON_TOOL_MATERIALS), 2.0F, -3.0F);
	public static final Item BOX_CUTTER = tool("box_cutter", LootRarity.COMMON, BOX_CUTTER_MINEABLE, sound("item.box_cutter.slice"),
			new ToolMaterial(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 120, 8.0F, 0.0F, 5, ItemTags.IRON_TOOL_MATERIALS), 1.5F, -2.0F);
	public static final Item DUCT_TAPE = item("duct_tape", LootRarity.COMMON, 64);
	public static final Item ROPE = item("rope", LootRarity.COMMON, 64);
	public static final Item VALVE_KEY = item("valve_key", LootRarity.UNCOMMON, 1);
	public static final Item PIPE_PATCH = item("pipe_patch", LootRarity.COMMON, 64);
	/** The Stoker's drop: locked round a valve wheel, nothing turns it (ValveWheelBlock.CHAINED); sneak-use takes it back. */
	public static final Item VALVE_CHAIN = item("valve_chain", LootRarity.RARE, 16);
	public static final Item AIR_BLADDER = item("air_bladder", LootRarity.EPIC, 1, p -> new AirBladderItem(p.durability(AirBladderItem.USES)));
	public static final Item CLOTH_SCRAP = item("cloth_scrap", LootRarity.COMMON, 64);
	public static final Item WALLPAPER_SCRAP = item("wallpaper_scrap", LootRarity.COMMON, 64);
	public static final Item SCRAP_METAL = item("scrap_metal", LootRarity.COMMON, 64);
	public static final Item NOTE = item("note", LootRarity.COMMON, 1, NoteItem::new);
	public static final Item BACKPACK = item("backpack", LootRarity.UNCOMMON, 1);
	public static final Item CRAFTING_BACKPACK = item("crafting_backpack", LootRarity.RARE, 1);

	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "general"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.backrooms.general"))
					.icon(() -> new ItemStack(ALMOND_WATER))
					.displayItems((params, out) -> ALL.forEach(out::accept))
					.build());

	private BackroomsItems() {}

	private static Item item(String id, LootRarity rarity, int stack) {
		return item(id, rarity, stack, Item::new);
	}

	static Item item(String id, LootRarity rarity, int stack, java.util.function.Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, id));
		Item item = Registry.register(BuiltInRegistries.ITEM, key,
				factory.apply(new Item.Properties().setId(key).stacksTo(stack).component(BackroomsComponents.RARITY, rarity)));
		ALL.add(item);
		return item;
	}

	/** Medical items (health system): {@code uses} > 0 makes a single item with that many uses. */
	private static Item medical(String id, LootRarity rarity, int stack, int uses) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, id));
		Item.Properties props = new Item.Properties().setId(key).component(BackroomsComponents.RARITY, rarity);
		props = uses > 0 ? props.durability(uses) : props.stacksTo(stack);
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new com.yeyito.backrooms.health.MedicalItem(props));
		ALL.add(item);
		return item;
	}

	/**
	 * A tool item ({@link PryToolItem}): fast on {@code mineable} at the material's speed, a weak weapon (1 + damage +
	 * the material's bonus, 4 + speed attacks a second), worn down by use.
	 */
	static Item tool(String id, LootRarity rarity, TagKey<Block> mineable, SoundEvent sound, ToolMaterial material, float damage, float speed) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, id));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new PryToolItem(new Item.Properties().setId(key)
				.tool(material, mineable, damage, speed, 0.0F).component(BackroomsComponents.RARITY, rarity), mineable, sound));
		ALL.add(item);
		return item;
	}

	static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {}
}
