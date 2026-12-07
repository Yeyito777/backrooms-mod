package dev.backrooms;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class Backrooms implements ModInitializer {
	public static final String MOD_ID = "backrooms";
	private static final List<Block> ORDER = new ArrayList<>();

	public static Block WALLPAPER, WALLPAPER_BASEBOARD, MOIST_CARPET, MOIST_CARPET_PUDDLE, SOAKED_CARPET,
			CEILING_TILE, FLUORESCENT_LIGHT, LEVEL2_CONCRETE, PIPE, PIPE_VALVE, PIPE_GAUGE;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ORDER.add(block);
		return block;
	}

	@Override
	public void onInitialize() {
		WALLPAPER = register("wallpaper", Block::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.0f).sound(SoundType.WOOD));
		WALLPAPER_BASEBOARD = register("wallpaper_baseboard", Block::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.0f).sound(SoundType.WOOD));
		MOIST_CARPET = register("moist_carpet", Block::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.8f).sound(SoundType.WOOL));
		MOIST_CARPET_PUDDLE = register("moist_carpet_puddle", Block::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.8f).sound(SoundType.WOOL));
		SOAKED_CARPET = register("soaked_carpet", Block::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.8f).sound(SoundType.MUD));
		CEILING_TILE = register("ceiling_tile", Block::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.6f).sound(SoundType.WOOL));
		FLUORESCENT_LIGHT = register("fluorescent_light", FluorescentLightBlock::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.6f).sound(SoundType.GLASS)
						.lightLevel(s -> 15).noOcclusion());
		LEVEL2_CONCRETE = register("level2_concrete", Block::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.8f, 6.0f).sound(SoundType.STONE));
		PIPE = register("pipe", PipeBlock::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion());
		PIPE_VALVE = register("pipe_valve", PipeValveBlock::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion());
		PIPE_GAUGE = register("pipe_gauge", PipeGaugeBlock::new,
				BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion());

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("blocks"), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.backrooms.blocks"))
				.icon(() -> new ItemStack(WALLPAPER))
				.displayItems((params, output) -> ORDER.forEach(output::accept))
				.build());
	}
}
