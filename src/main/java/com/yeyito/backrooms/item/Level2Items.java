package com.yeyito.backrooms.item;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;

/**
 * Level 2's own items (design/levels/level2/PLAN.md, Items; design/levels/level2/THINGS.md). Plumbing tools first:
 * the pipe wrench undoes bolts (floor hatches, tool cribs), plumber's tape seals a cracked joint for a few minutes,
 * the pressure gauge reads a line from any of its pipes, the portable valve handle turns a line from a gate valve out
 * in the tunnels, the master valve key cranks any pressure door open by hand. Heat: a wet rag round your neck cools
 * you (thirst back to normal for a while), the heat suit and the steam mask take the bite out of steam
 * (world/Level2Pressure.scald), each at a cost: the suit is hot (thirst +25%), the mask shrinks the world to two fogged
 * lenses and fills your ears with your own breathing (world/Level2Heat). Behaviour lives where it is used: the blocks check for the item.
 */
public final class Level2Items {
	/** Blocks the pipe wrench takes apart fast (none are breakable in survival yet; kept for the tool component). */
	public static final TagKey<Block> PIPE_WRENCH_MINEABLE = TagKey.create(Registries.BLOCK,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "mineable/pipe_wrench"));

	public static final SoundEvent WRENCH_TURN = BackroomsItems.sound("item.pipe_wrench.turn");
	public static final SoundEvent TAPE_WRAP = BackroomsItems.sound("item.plumbers_tape.wrap");
	public static final SoundEvent TAPE_POP = BackroomsItems.sound("item.plumbers_tape.pop");
	public static final SoundEvent GAUGE_TICK = BackroomsItems.sound("item.pressure_gauge.tick");
	public static final SoundEvent RAG_WRING = BackroomsItems.sound("item.rag.wring");
	public static final SoundEvent RAG_SOAK = BackroomsItems.sound("item.rag.soak");
	public static final SoundEvent HANDLE_FIT = BackroomsItems.sound("item.portable_valve_handle.fit");
	public static final SoundEvent MASTER_CRANK = BackroomsItems.sound("item.master_valve_key.crank");
	public static final SoundEvent MASK_BREATHE = BackroomsItems.sound("item.steam_mask.breathe");
	public static final SoundEvent SUIT_RUSTLE = BackroomsItems.sound("item.heat_suit.rustle");

	public static final Item PIPE_WRENCH = BackroomsItems.tool("pipe_wrench", LootRarity.COMMON, PIPE_WRENCH_MINEABLE, WRENCH_TURN,
			new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 200, 4.0F, 2.0F, 5, ItemTags.IRON_TOOL_MATERIALS), 3.0F, -3.2F);
	public static final Item RAG = BackroomsItems.item("rag", LootRarity.COMMON, 16, RagItem::new);
	public static final Item WET_RAG = BackroomsItems.item("wet_rag", LootRarity.COMMON, 16, RagItem.Wet::new);
	public static final Item PLUMBERS_TAPE = BackroomsItems.item("plumbers_tape", LootRarity.COMMON, 16, Item::new);
	public static final Item PRESSURE_GAUGE = BackroomsItems.item("pressure_gauge", LootRarity.UNCOMMON, 1, PressureGaugeItem::new);
	public static final Item HEAT_SUIT = BackroomsItems.item("heat_suit", LootRarity.UNCOMMON, 1,
			p -> new Item(p.durability(160).component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
					Equippable.builder(EquipmentSlot.CHEST).setEquipSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER)
							.setAsset(asset("heat_suit")).setDamageOnHurt(false).build())));
	public static final Item STEAM_MASK = BackroomsItems.item("steam_mask", LootRarity.RARE, 1,
			p -> new Item(p.durability(120).component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
					Equippable.builder(EquipmentSlot.HEAD).setEquipSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_GENERIC)
							.setAsset(asset("steam_mask")).setCameraOverlay(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "misc/steam_mask"))
							.setDamageOnHurt(false).build())));
	public static final Item PORTABLE_VALVE_HANDLE = BackroomsItems.item("portable_valve_handle", LootRarity.RARE, 1, Item::new);
	public static final Item MASTER_VALVE_KEY = BackroomsItems.item("master_valve_key", LootRarity.EPIC, 1, Item::new);

	private Level2Items() {}

	private static ResourceKey<EquipmentAsset> asset(String name) {
		return ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name));
	}

	public static void init() {
		BuiltInRegistries.ITEM.getKey(PIPE_WRENCH);
	}
}
