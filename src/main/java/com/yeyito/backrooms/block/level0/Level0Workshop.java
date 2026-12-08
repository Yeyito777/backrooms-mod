package com.yeyito.backrooms.block.level0;

import static com.yeyito.backrooms.block.BackroomsBlocks.register;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/**
 * Level 0's workshop: the workbench (the only place to craft in a run), the toolbox that sits on it. Registered with
 * BackroomsBlocks.register, so they join the Level 0 tab. Where they stand: world/Level0Props (workshop corners).
 */
public final class Level0Workshop {
	/** Blocks that open the workbench screen: the crafting table and ours (CraftingMenu.stillValid accepts any). */
	public static final TagKey<Block> WORKBENCHES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "workbenches"));
	public static final TagKey<Item> WORKBENCH_ITEMS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "workbenches"));

	/** Slow by hand (about 4 s), quick with a crowbar; drops itself so it can be carried. */
	public static final Block WORKBENCH = register("workbench", WorkbenchBlock::new,
			Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
	/** A dented steel toolbox, one row of 9; generated on workbenches with workshop loot. */
	public static final Block TOOLBOX = register("toolbox", ToolboxBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion());

	private Level0Workshop() {}

	public static void init() {
		Level0Storage.STORAGE.addValidBlock(TOOLBOX);
	}
}
