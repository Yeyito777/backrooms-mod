package com.yeyito.backrooms.item;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.Level1Things;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;

/**
 * Level 1's own items (design/levels/level1/PLAN.md, Items). Most do their work at a breaker box (BreakerBoxBlock):
 * work gloves in the off hand keep a sparking box from shocking you, the multimeter reads a box before you touch it,
 * jumper cables power a dark district off a lit neighbour, a master fuse fills any box on its own. The road flare and
 * the work light are real light (item/Lights, block light), so the Burnout and sanity see them. Bolt cutters open
 * locked tool cages and cut chain-link. The wire spool is what the rest are made from (recipe/level_1).
 */
public final class Level1Items {
	/** Blocks bolt cutters cut fast: chain-link. */
	public static final TagKey<Block> BOLT_CUTTERS_MINEABLE = TagKey.create(Registries.BLOCK,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "mineable/bolt_cutters"));

	/** Seconds a struck road flare burns. */
	public static final int FLARE_SECONDS = 60;

	public static final SoundEvent FLARE_STRIKE = BackroomsItems.sound("item.road_flare.strike");
	public static final SoundEvent FLARE_HISS = BackroomsItems.sound("item.road_flare.hiss");
	public static final SoundEvent FLARE_THROW = BackroomsItems.sound("item.road_flare.throw");
	public static final SoundEvent MULTIMETER_BEEP = BackroomsItems.sound("item.multimeter.beep");
	public static final SoundEvent MULTIMETER_BUZZ = BackroomsItems.sound("item.multimeter.buzz");
	public static final SoundEvent CUTTERS_SNAP = BackroomsItems.sound("item.bolt_cutters.snap");

	public static final Item WIRE_SPOOL = BackroomsItems.item("wire_spool", LootRarity.COMMON, 64, Item::new);
	public static final Item WORK_GLOVES = BackroomsItems.item("work_gloves", LootRarity.COMMON, 1, p -> new WorkGlovesItem(p.durability(48)));
	public static final Item ROAD_FLARE = BackroomsItems.item("road_flare", LootRarity.COMMON, 16, RoadFlareItem::new);
	public static final Item WORK_LIGHT = BackroomsItems.item("work_light", LootRarity.UNCOMMON, 16,
			p -> new BlockItem(Level1Things.WORK_LIGHT, p.useBlockDescriptionPrefix()));
	public static final Item MULTIMETER = BackroomsItems.item("multimeter", LootRarity.UNCOMMON, 1, Item::new);
	public static final Item JUMPER_CABLES = BackroomsItems.item("jumper_cables", LootRarity.RARE, 1, Item::new);
	public static final Item BOLT_CUTTERS = BackroomsItems.tool("bolt_cutters", LootRarity.RARE, BOLT_CUTTERS_MINEABLE, CUTTERS_SNAP,
			new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 64, 10.0F, 1.5F, 5, ItemTags.IRON_TOOL_MATERIALS), 2.5F, -3.0F);
	public static final Item MASTER_FUSE = BackroomsItems.item("master_fuse", LootRarity.EPIC, 1, Item::new);

	private Level1Items() {}

	public static void init() {}
}
