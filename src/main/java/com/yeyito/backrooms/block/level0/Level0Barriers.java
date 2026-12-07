package com.yeyito.backrooms.block.level0;

import static com.yeyito.backrooms.block.BackroomsBlocks.register;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;

/** Level 0 props: Fences, barricades, signs and ceiling damage. Registered with BackroomsBlocks.register, so they join the Level 0 tab. */
public final class Level0Barriers {
	public static final Block CHAIN_LINK_FENCE = register("chain_link_fence", ChainLinkFenceBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.CHAIN).strength(3.0F, 6.0F).noOcclusion());

	/** Boards across an opening: 2 px of planks in the middle of the block, a thin wall you can't pass. */
	public static final Block WOODEN_BARRICADE = register("wooden_barricade",
			p -> new FacingPropBlock(p, Shapes.rotateHorizontal(Block.boxZ(16.0, 7.0, 9.0)), false),
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(2.0F, 3.0F).noOcclusion().ignitedByLava());

	/** A striped rail on two A-frames: the rail plus the legs' footprint. */
	public static final Block SAWHORSE_BARRICADE = register("sawhorse_barricade",
			p -> new FacingPropBlock(p, Shapes.rotateHorizontal(Shapes.or(Block.box(0.0, 9.0, 6.5, 16.0, 14.0, 9.5),
					Block.box(1.5, 0.0, 3.0, 4.5, 9.0, 13.0), Block.box(11.5, 0.0, 3.0, 14.5, 9.0, 13.0))), true),
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).sound(SoundType.WOOD).strength(1.5F).noOcclusion()
					.pushReaction(PushReaction.POPPED));

	/** A yellow plastic A-frame, a small box around its panels. */
	public static final Block WET_FLOOR_SIGN = register("wet_floor_sign",
			p -> new FacingPropBlock(p, Shapes.rotateHorizontal(Block.box(4.0, 0.0, 4.0, 12.0, 13.5, 12.0)), true),
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).sound(SoundType.SCAFFOLDING).strength(0.5F).noOcclusion()
					.pushReaction(PushReaction.POPPED));

	/** Part of the shell like ceiling_tile (unbreakable, no loot): a cracked, holed or missing tile. */
	public static final Block BROKEN_CEILING_TILE = register("broken_ceiling_tile", Block::new, shell(MapColor.SAND, SoundType.WOOD));

	/** Part of the shell: a tile frame with the tile gone, open to the dark plenum. Always the missing look (the Dangler's hole). */
	public static final Block MISSING_CEILING_TILE = register("missing_ceiling_tile", Block::new, shell(MapColor.SAND, SoundType.WOOD).noOcclusion());

	/** The pieces of a fallen tile on the carpet: breaks at a touch, drops itself, no collision. */
	public static final Block FALLEN_CEILING_TILE = register("fallen_ceiling_tile", FallenCeilingTileBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.CALCITE).strength(0.2F).noCollision().noOcclusion()
					.pushReaction(PushReaction.POPPED));

	/** Part of the shell like wallpaper: yellow wallpaper peeling off a crimson layer. */
	public static final Block PEELING_WALLPAPER = register("peeling_wallpaper", Block::new, shell(MapColor.SAND, SoundType.WOOD));

	private Level0Barriers() {}

	/** The shell's properties, as BackroomsBlocks.shell gives them: unbreakable, no loot, immovable. */
	private static BlockBehaviour.Properties shell(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	public static void init() {}
}
