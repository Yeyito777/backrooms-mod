package com.yeyito.backroomsl1;

import java.util.function.Function;

import net.fabricmc.api.ModInitializer;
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
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Backrooms Level 1 ("Habitable Zone") building set. */
public final class BackroomsL1 implements ModInitializer {
	public static final String MOD_ID = "backrooms_l1";

	public static final Block CONCRETE_FLOOR = register("concrete_floor", Block::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
			.strength(1.8F, 6.0F).sound(SoundType.STONE));
	public static final Block CONCRETE_WALL = register("concrete_wall", Block::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
			.strength(1.8F, 6.0F).sound(SoundType.STONE));
	public static final Block SUPPLY_CRATE = register("supply_crate", SupplyCrateBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F).sound(SoundType.WOOD)
			.ignitedByLava());
	public static final Block CAGED_LAMP = register("caged_lamp", CagedLampBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.LANTERN).noOcclusion()
			.lightLevel(CagedLampBlock::lightLevel).pushReaction(PushReaction.POPPED));
	public static final Block METAL_SHELF = register("metal_shelf", MetalShelfBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.METAL).strength(2.0F, 4.0F).sound(SoundType.IRON).noOcclusion()
			.pushReaction(PushReaction.POPPED));

	private static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("main"));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB_KEY, FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.backrooms_l1.main"))
				.icon(() -> new ItemStack(CAGED_LAMP))
				.displayItems((context, entries) -> {
					entries.accept(CONCRETE_FLOOR);
					entries.accept(CONCRETE_WALL);
					entries.accept(SUPPLY_CRATE);
					entries.accept(CAGED_LAMP);
					entries.accept(METAL_SHELF);
				})
				.build());
	}
}
