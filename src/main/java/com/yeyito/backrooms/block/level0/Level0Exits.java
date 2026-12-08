package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Level 0's ways out (design/LOOP.md): the thin wall, and the sounds of leaving. Keycard doors live in LockedDoorBlock. */
public final class Level0Exits {
	/** The warble a thin wall gives off. */
	public static final SoundEvent WARBLE = sound("block.thin_wall.warble");
	/** Falling through one. */
	public static final SoundEvent NOCLIP = sound("block.thin_wall.noclip");
	/** A keycard in a locked door's reader: the lock lets go. */
	public static final SoundEvent UNLOCK = sound("block.locked_door.unlock");

	/** Part of the shell (unbreakable, no loot, immovable), with the peeling wallpaper's look; passable to people. */
	public static final Block THIN_WALL = BackroomsBlocks.register("thin_wall", ThinWallBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.WOOD).strength(-1.0F, 3600000.0F).noLootTable()
					.pushReaction(PushReaction.IMMOVEABLE).isSuffocating((s, l, p) -> false));

	/** A note lying on the carpet; no block item (picking it up gives a Note). */
	public static final Block LOOSE_NOTE = looseNote();

	private Level0Exits() {}

	private static Block looseNote() {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "loose_note");
		net.minecraft.resources.ResourceKey<Block> key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK, id);
		SoundType paper = new SoundType(0.6F, 1.2F, net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
				net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN);
		return Registry.register(BuiltInRegistries.BLOCK, key, new LooseNoteBlock(BlockBehaviour.Properties.of().setId(key).mapColor(MapColor.SNOW)
				.sound(paper).instabreak().noCollision().noOcclusion().pushReaction(PushReaction.POPPED)));
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {}
}
