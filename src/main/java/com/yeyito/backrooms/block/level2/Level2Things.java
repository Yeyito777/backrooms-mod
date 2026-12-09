package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level1.MountedBlock;
import com.yeyito.backrooms.block.level1.PartPropBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Level 2's details, furnishings and fixtures (the things lane; design/levels/level2/THINGS.md; art by
 * tools/level2things/gen.py, placed by world/Level2Details), in the Level 2 tab. Fixtures you use: the gate valve
 * (portable valve handle), relief valve (vents its line), sump pump (drains flooded tunnel), floor hatch (pipe wrench,
 * then a cubby), tool crib (pipe wrench), shower (cools you). Props that make a tunnel read as a place: puddles, soot,
 * drain grates, rag piles, junction boxes, fallen pipe sections.
 */
public final class Level2Things {
	public static final SoundEvent PUMP_PULL = sound("block.sump_pump.pull");
	public static final SoundEvent PUMP_START = sound("block.sump_pump.start");
	public static final SoundEvent PUMP_RUN = sound("block.sump_pump.run");
	public static final SoundEvent PUMP_STOP = sound("block.sump_pump.stop");
	public static final SoundEvent SHOWER_CHAIN = sound("block.shower.chain");
	public static final SoundEvent SHOWER_RUN = sound("block.shower.run");

	public static final Block GATE_VALVE = register("gate_valve", GateValveBlock::new, shell(MapColor.METAL, SoundType.COPPER).noOcclusion());
	public static final Block RELIEF_VALVE = register("relief_valve", ReliefValveBlock::new, shell(MapColor.METAL, SoundType.COPPER).noOcclusion());
	public static final Block SUMP_PUMP = register("sump_pump", SumpPumpBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).sound(SoundType.METAL).strength(2.5F, 6.0F).noOcclusion());
	public static final Block FLOOR_HATCH = register("floor_hatch", FloorHatchBlock::new, shell(MapColor.METAL, SoundType.IRON).noOcclusion());
	public static final Block TOOL_CRIB = register("tool_crib", ToolCribBlock::new, shell(MapColor.METAL, SoundType.CHAIN).noOcclusion());
	public static final Block SHOWER = register("shower", ShowerBlock::new, shell(MapColor.METAL, SoundType.COPPER).noOcclusion().noCollision());
	public static final Block JUNCTION_BOX = register("junction_box", p -> new MountedBlock(Block.box(3, 3, 12, 13, 14, 16), p),
			shell(MapColor.COLOR_GRAY, SoundType.METAL).noOcclusion());
	public static final Block FALLEN_PIPE = register("fallen_pipe", p -> new PartPropBlock(p, null,
			Block.box(4, 0, 0, 12, 7, 16), Block.box(4, 0, 0, 12, 7, 16)), shell(MapColor.METAL, SoundType.COPPER).noOcclusion());
	public static final Block RAG_PILE = register("rag_pile", p -> new PartPropBlock(p, null, Block.box(2, 0, 2, 14, 3, 14)),
			Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).sound(SoundType.WOOL).strength(0.1F).noOcclusion().noCollision()
					.pushReaction(PushReaction.POPPED));
	public static final Block PUDDLE = register("tunnel_puddle", Block::new, shell(MapColor.WATER, SoundType.STONE));
	public static final Block SOOT = register("tunnel_soot", Block::new, shell(MapColor.COLOR_BLACK, SoundType.STONE));
	public static final Block DRAIN_GRATE = register("drain_grate", Block::new, shell(MapColor.METAL, SoundType.METAL));

	private Level2Things() {}

	private static Properties shell(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block register(String name, Function<Properties, Block> factory, Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Level2Blocks.ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
		return block;
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
		Level0Storage.STORAGE.addValidBlock(TOOL_CRIB);
	}
}
