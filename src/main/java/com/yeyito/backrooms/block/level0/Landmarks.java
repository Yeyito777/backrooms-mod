package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Blocks of Level 0's landmarks (world/Level0Landmarks): the stairwell that only goes down, the walled-up room's crack,
 * the flooded office's papers. Like the shell they can't be broken; the papers can.
 */
public final class Landmarks {
	public static final Block STAIRWELL_WALL = BackroomsBlocks.register("stairwell_wall", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block STAIRWELL_CONCRETE = BackroomsBlocks.register("stairwell_concrete", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block STAIRWELL_STAIRS = BackroomsBlocks.register("stairwell_stairs",
			p -> new StairBlock(STAIRWELL_CONCRETE.defaultBlockState(), p), shell(MapColor.STONE, SoundType.STONE));
	public static final Block STAIRWELL_RAIL = BackroomsBlocks.register("stairwell_rail", StairwellRailBlock::new,
			shell(MapColor.COLOR_BLACK, SoundType.METAL).noOcclusion());
	public static final Block STAIRWELL_LAMP = BackroomsBlocks.register("stairwell_lamp", StairwellLampBlock::new,
			shell(MapColor.METAL, SoundType.METAL).noOcclusion().noCollision()
					.lightLevel(s -> s.getValue(StairwellLampBlock.LIT) ? StairwellLampBlock.LIGHT : 0));
	/** The bottom of the stairwell: nothing to see, and stepping into it takes you down a level. No item. */
	public static final Block STAIRWELL_DARK = registerBare("stairwell_dark", StairwellDarkBlock::new,
			BlockBehaviour.Properties.of().noCollision().noLootTable().strength(-1.0F, 3600000.0F).pushReaction(PushReaction.IMMOVEABLE)
					.noOcclusion());
	public static final Block CRACKED_WALL = BackroomsBlocks.register("cracked_wall", CrackedWallBlock::new,
			shell(MapColor.SAND, SoundType.WOOD).noOcclusion().isViewBlocking((s, l, p, a) -> false).isSuffocating((s, l, p) -> false));
	public static final Block DESK_LAMP = BackroomsBlocks.register("desk_lamp", DeskLampBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.LANTERN).strength(0.5F).noOcclusion()
					.lightLevel(s -> DeskLampBlock.LIGHT).pushReaction(PushReaction.POPPED));
	public static final Block FLOATING_PAPERS = BackroomsBlocks.register("floating_papers", FloatingPapersBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.WET_GRASS).instabreak().noCollision().noOcclusion()
					.noLootTable().pushReaction(PushReaction.POPPED));

	/** Stairs to nowhere (Level0Landmarks STAIRS): carpeted steps climbing into the ceiling. */
	public static final Block CARPET_STAIRS = BackroomsBlocks.register("carpet_stairs",
			p -> new StairBlock(BackroomsBlocks.MOIST_CARPET.defaultBlockState(), p), shell(MapColor.TERRACOTTA_YELLOW, SoundType.WOOL));
	/** The reception's polished floor. */
	public static final Block LOBBY_TILE = BackroomsBlocks.register("lobby_tile", Block::new, shell(MapColor.SAND, SoundType.STONE));
	/** The reception's glass front door: opens by hand, and through it is the way out. No item. */
	public static final Block FRONT_DOOR = registerBare("front_door", FrontDoorBlock::new,
			shell(MapColor.SNOW, SoundType.GLASS).noOcclusion());
	/** Daylight past the reception's glass: nothing to see but white. No item. */
	public static final Block OUTSIDE_LIGHT = registerBare("outside_light", Block::new,
			shell(MapColor.SNOW, SoundType.GLASS).lightLevel(s -> 15));

	private Landmarks() {}

	private static BlockBehaviour.Properties shell(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block registerBare(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	public static void init() {}
}
