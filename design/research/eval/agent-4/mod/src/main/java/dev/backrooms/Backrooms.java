package dev.backrooms;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class Backrooms implements ModInitializer {
	public static final String MOD_ID = "backrooms";
	private static final List<Item> ITEMS = new ArrayList<>();

	// Level 0
	public static Block WALLPAPER;
	public static Block WALLPAPER_BASEBOARD;
	public static Block MOIST_CARPET;
	public static Block MOIST_CARPET_PUDDLE;
	public static Block WET_CARPET;
	public static Block CEILING_TILE;
	public static Block FLUORESCENT_LIGHT;
	// Level 2
	public static Block CONCRETE;
	public static Block PIPE;
	public static Block PIPE_VALVE;
	public static Block PRESSURE_GAUGE;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ITEMS.add(item);
		return block;
	}

	@Override
	public void onInitialize() {
		WALLPAPER = register("wallpaper", Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.SAND).strength(1.0F).sound(SoundType.WOOD));
		WALLPAPER_BASEBOARD = register("wallpaper_baseboard", Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.SAND).strength(1.0F).sound(SoundType.WOOD));
		MOIST_CARPET = register("moist_carpet", Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.8F).sound(SoundType.WOOL));
		MOIST_CARPET_PUDDLE = register("moist_carpet_puddle", Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.8F).sound(SoundType.WOOL));
		WET_CARPET = register("wet_carpet", Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.TERRACOTTA_BROWN).strength(0.8F).sound(SoundType.WET_SPONGE));
		CEILING_TILE = register("ceiling_tile", Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.SAND).strength(0.6F).sound(SoundType.WOOD));
		FLUORESCENT_LIGHT = register("fluorescent_light", FluorescentLightBlock::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.SNOW).strength(0.6F).sound(SoundType.GLASS).lightLevel(state -> 15)
				.noOcclusion());

		CONCRETE = register("level2_concrete", Block::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(1.8F).sound(SoundType.STONE));
		PIPE = register("pipe", PipeBlock::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_BROWN).requiresCorrectToolForDrops().strength(3.0F, 6.0F)
				.sound(SoundType.COPPER).noOcclusion());
		PIPE_VALVE = register("pipe_valve", InlinePipeBlock::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_RED).requiresCorrectToolForDrops().strength(3.0F, 6.0F)
				.sound(SoundType.COPPER).noOcclusion());
		PRESSURE_GAUGE = register("pressure_gauge", InlinePipeBlock::new, BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_BROWN).requiresCorrectToolForDrops().strength(3.0F, 6.0F)
				.sound(SoundType.COPPER).noOcclusion());

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> {
			for (Item item : ITEMS) entries.accept(item);
		});
	}
}
