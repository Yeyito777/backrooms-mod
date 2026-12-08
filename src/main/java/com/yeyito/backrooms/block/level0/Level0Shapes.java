package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.block.BackroomsBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Blocks for Level 0's room shapes: the carpet step between floor levels and the interior window. Part of the shell. */
public final class Level0Shapes {
	/** Half a block of carpet where a raised floor meets a lower one. */
	public static final Block CARPET_STEP = BackroomsBlocks.register("carpet_step", SlabBlock::new,
			shell(MapColor.TERRACOTTA_YELLOW, SoundType.WOOL));
	/** An office interior window (frame and glass) set in a wallpapered wall. */
	public static final Block INTERIOR_WINDOW = BackroomsBlocks.register("interior_window", InteriorWindowBlock::new,
			shell(MapColor.NONE, SoundType.GLASS).noOcclusion().isRedstoneConductor(net.minecraft.world.level.block.Blocks::never)
					.isSuffocating(net.minecraft.world.level.block.Blocks::never).isValidSpawn(net.minecraft.world.level.block.Blocks::never));

	private Level0Shapes() {}

	private static BlockBehaviour.Properties shell(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	public static void init() {}
}
