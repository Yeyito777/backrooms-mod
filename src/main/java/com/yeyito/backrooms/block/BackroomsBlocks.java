package com.yeyito.backrooms.block;

import com.yeyito.backrooms.Backrooms;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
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
import net.minecraft.world.level.material.PushReaction;

/**
 * Level 0's building blocks (design/research/agent-4, the round-3 set). They make up the level's shell, so in
 * survival they cannot be broken: one layer of carpet is all that stands between you and the void.
 *
 * <p>Every block registered through {@link #register} lands in the "Backrooms: Level 0" creative tab, in
 * registration order: the shell here, then block/level0's props (Level0Storage, Level0Fixtures, Level0Barriers).
 */
public final class BackroomsBlocks {
	/** The "Backrooms: Level 0" tab's contents, in order. */
	public static final List<Item> ITEMS = new ArrayList<>();

	public static final Block WALLPAPER = register("wallpaper", Block::new, shell(MapColor.SAND, SoundType.WOOD));
	public static final Block WALLPAPER_BASEBOARD = register("wallpaper_baseboard", Block::new, shell(MapColor.SAND, SoundType.WOOD));
	public static final Block MOIST_CARPET = register("moist_carpet", Block::new, shell(MapColor.TERRACOTTA_YELLOW, SoundType.WOOL));
	public static final Block MOIST_CARPET_PUDDLE = register("moist_carpet_puddle", Block::new, shell(MapColor.TERRACOTTA_YELLOW, SoundType.WOOL));
	public static final Block WET_CARPET = register("wet_carpet", com.yeyito.backrooms.block.level0.WetCarpetBlock::new, shell(MapColor.TERRACOTTA_BROWN, SoundType.WET_SPONGE));
	public static final Block CEILING_TILE = register("ceiling_tile", Block::new, shell(MapColor.SAND, SoundType.WOOD));
	public static final Block FLUORESCENT_LIGHT = register("fluorescent_light", FluorescentLightBlock::new,
			shell(MapColor.SNOW, SoundType.GLASS).lightLevel(FluorescentLightBlock::light).noOcclusion());

	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_0"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.backrooms.level_0"))
					.icon(() -> new ItemStack(WALLPAPER))
					.displayItems((params, out) -> ITEMS.forEach(out::accept))
					.build());

	private BackroomsBlocks() {}

	private static BlockBehaviour.Properties shell(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	/** Registers a Level 0 block and its block item, and lists the item in the Level 0 tab. */
	public static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
		return block;
	}

	public static void init() {}
}
