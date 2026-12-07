package com.yeyito.backrooms;

import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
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
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class Backrooms implements ModInitializer {
	public static final String MOD_ID = "backrooms";

	public static final SoundEvent BUZZ = Registry.register(BuiltInRegistries.SOUND_EVENT, id("fluorescent_buzz"),
			SoundEvent.createVariableRangeEvent(id("fluorescent_buzz")));

	// Level 0
	public static final Block WALLPAPER = register("wallpaper", Block::new, props(SoundType.WOOL, 0));
	public static final Block WALLPAPER_STAINED = register("wallpaper_stained", Block::new, props(SoundType.WOOL, 0));
	public static final Block WALLPAPER_BASEBOARD = register("wallpaper_baseboard", Block::new, props(SoundType.WOOD, 0).noOcclusion());
	public static final Block CARPET = register("moist_carpet", Block::new, props(SoundType.WOOL, 0));
	public static final Block WET_CARPET = register("wet_carpet", Block::new, props(SoundType.MUD, 0));
	public static final Block CEILING_TILE = register("ceiling_tile", Block::new, props(SoundType.STONE, 0));
	public static final Block FLUORESCENT_LIGHT = register("fluorescent_light", FixtureBlock::new, props(SoundType.GLASS, 15).noOcclusion());
	// Level 2
	public static final Block CONCRETE = register("level2_concrete", Block::new, props(SoundType.STONE, 0).strength(1.5F));
	public static final Block CONCRETE_FLOOR = register("level2_concrete_floor", Block::new, props(SoundType.STONE, 0).strength(1.5F));
	public static final Block PIPE = register("pipe", PipeBlock::new, props(SoundType.COPPER, 0).noOcclusion());
	public static final Block VALVE = register("pipe_valve", InlinePipeFitting::new, props(SoundType.COPPER, 0).noOcclusion());
	public static final Block GAUGE = register("pipe_gauge", InlinePipeFitting::new, props(SoundType.COPPER, 0).noOcclusion());

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static BlockBehaviour.Properties props(SoundType sound, int light) {
		return BlockBehaviour.Properties.of().strength(0.8F).sound(sound).lightLevel(state -> light);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		Identifier id = id(name);
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(props.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	@Override
	public void onInitialize() {
	}
}
