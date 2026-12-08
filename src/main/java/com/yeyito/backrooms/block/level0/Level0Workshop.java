package com.yeyito.backrooms.block.level0;

import static com.yeyito.backrooms.block.BackroomsBlocks.register;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/**
 * Level 0's workshop: the workbench (the only place to craft in a run), the toolbox that sits on it, and the blocks
 * made at it: the bedroll, the can alarm, chalk marks (item/Makeshift has the items). Registered with
 * BackroomsBlocks.register, so they join the Level 0 tab. Where they stand: world/Level0Props (workshop corners).
 */
public final class Level0Workshop {
	/** Blocks that open the workbench screen: the crafting table and ours (CraftingMenu.stillValid accepts any). */
	public static final TagKey<Block> WORKBENCHES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "workbenches"));
	public static final TagKey<Item> WORKBENCH_ITEMS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "workbenches"));

	/** Slow by hand (about 4 s), quick with a crowbar; drops itself so it can be carried. */
	public static final Block WORKBENCH = register("workbench", WorkbenchBlock::new,
			Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
	/** Flattened cardboard and a blanket to sleep on (BedrollBlock, SleepQuality). */
	public static final Block BEDROLL = register("bedroll", BedrollBlock::new,
			Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.3F).sound(SoundType.WOOL).noOcclusion().ignitedByLava()
					.pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
	/** Cans strung on a line across a doorway (CanAlarmBlock). */
	public static final Block CAN_ALARM = register("can_alarm", CanAlarmBlock::new,
			Properties.of().mapColor(MapColor.METAL).strength(0.2F).sound(SoundType.LANTERN).noOcclusion().noCollision()
					.pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
	/** A chalk mark on a wall (ChalkItem); no item, no drop. */
	public static final Block CHALK_MARK = registerBare("chalk_mark", ChalkMarkBlock::new,
			Properties.of().mapColor(MapColor.SNOW).strength(0.0F).sound(SoundType.SAND).noOcclusion().noCollision().noLootTable()
					.replaceable().pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
	public static final SoundEvent CHALK_DRAW = sound("item.chalk.draw");
	public static final SoundEvent CAN_ALARM_RATTLE = sound("block.can_alarm.rattle");

	/** A dented steel toolbox, one row of 9; generated on workbenches with workshop loot. */
	public static final Block TOOLBOX = register("toolbox", ToolboxBlock::new,
			Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion());

	private Level0Workshop() {}

	private static Block registerBare(String name, java.util.function.Function<Properties, Block> factory, Properties properties) {
		net.minecraft.resources.ResourceKey<Block> key = net.minecraft.resources.ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name));
		return net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
		Level0Storage.STORAGE.addValidBlock(TOOLBOX);
	}
}
