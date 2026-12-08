package com.yeyito.backrooms.block.level0;

import static com.yeyito.backrooms.block.BackroomsBlocks.register;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Blocks that set Level 0's regions apart (world/Level0Regions). Registered with BackroomsBlocks.register, so they join the Level 0 tab. */
public final class Level0RegionBlocks {
	/** Office regions: a low fabric partition, cubicle farms are built of it. */
	public static final Block CUBICLE_PARTITION = register("cubicle_partition", CubiclePartitionBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).sound(SoundType.WOOL).strength(1.5F, 3.0F).noOcclusion());

	/** Part of the shell: office regions' grey loop-pile carpet. */
	public static final Block OFFICE_CARPET = register("office_carpet", Block::new, shell(MapColor.COLOR_LIGHT_GRAY, SoundType.WOOL));

	/** Part of the shell: old regions' wallpaper, faded and water-stained. */
	public static final Block WORN_WALLPAPER = register("worn_wallpaper", WornWallpaperBlock::new, shell(MapColor.SAND, SoundType.WOOD));

	/** Part of the shell: a stained ceiling tile that drips (flooded regions). */
	public static final Block LEAKING_CEILING_TILE = register("leaking_ceiling_tile", LeakingCeilingTileBlock::new,
			shell(MapColor.SAND, SoundType.WOOD));

	private Level0RegionBlocks() {}

	private static BlockBehaviour.Properties shell(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	public static void init() {}
}
