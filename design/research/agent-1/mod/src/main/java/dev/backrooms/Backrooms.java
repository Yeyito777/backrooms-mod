package dev.backrooms;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class Backrooms implements ModInitializer {
	public static final String MOD_ID = "backrooms";

	private static Block block(String name, BlockBehaviour.Properties props) {
		return block(name, props, Block::new);
	}

	private static Block block(String name, BlockBehaviour.Properties props, java.util.function.Function<BlockBehaviour.Properties, Block> factory) {
		Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		Block b = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(b, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return b;
	}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().strength(2.0F, 6.0F).sound(SoundType.COPPER).noOcclusion();
	}

	private static BlockBehaviour.Properties wall() {
		return BlockBehaviour.Properties.of().strength(1.0F, 3.0F).sound(SoundType.WOOL);
	}

	@Override
	public void onInitialize() {
		block("wallpaper", wall());
		block("wallpaper_stained", wall());
		block("wallpaper_baseboard", wall());
		block("wallpaper_baseboard_stained", wall());
		block("carpet", BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL));
		block("ceiling_tile", BlockBehaviour.Properties.of().strength(0.6F).sound(SoundType.STONE));
		block("fluorescent_light", BlockBehaviour.Properties.of().strength(0.6F).sound(SoundType.GLASS).lightLevel(s -> 15).noOcclusion());
		block("damp_carpet", BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL));
		block("soaked_carpet", BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL));
		block("concrete", BlockBehaviour.Properties.of().strength(1.5F, 6.0F).sound(SoundType.STONE));
		block("concrete_floor", BlockBehaviour.Properties.of().strength(1.5F, 6.0F).sound(SoundType.STONE));
		block("pipe", metal(), PipeBlock::new);
		block("leaking_pipe", metal(), LeakingPipeBlock::new);
		block("valve", metal(), FittingBlock::new);
		block("pressure_gauge", metal(), FittingBlock::new);
	}
}
