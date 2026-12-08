package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.Backrooms;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * The blocks of Level 1's landmarks (world/Level1Landmarks, world/Level1LandmarkBlocks; tools/level1places/gen.py
 * makes their art), in the Level 1 creative tab after the level's own. Shell like the warehouse: none can be broken in
 * survival but the fallen racks and the radio.
 */
public final class Level1PlaceBlocks {
	public static final SoundEvent GRATE_PRY = sound("block.sump_grate.pry");
	public static final SoundEvent GRATE_RATTLE = sound("block.sump_grate.rattle");
	public static final SoundEvent SUMP_GURGLE = sound("block.sump_grate.gurgle");
	public static final SoundEvent RADIO_PLAY = sound("block.radio.play");
	public static final SoundEvent PANEL_THROW = sound("block.master_panel.throw");
	public static final SoundEvent PANEL_DEAD = sound("block.master_panel.dead");
	public static final SoundEvent ENGINE = sound("block.truck.idle");

	/** Yellow and black diagonal stripes painted on concrete: round a sump, along a dock's edge. */
	public static final Block HAZARD_FLOOR = register("hazard_floor", Block::new, shell(MapColor.COLOR_YELLOW, SoundType.STONE));
	/** The sump's grate, flush with the floor: a crowbar pries it up (SumpGrateBlock). */
	public static final Block SUMP_GRATE = register("sump_grate", SumpGrateBlock::new, shell(MapColor.METAL, SoundType.METAL).noOcclusion());
	/** The drain at the bottom of a sump. */
	public static final Block SUMP_DRAIN = register("sump_drain", Block::new, shell(MapColor.COLOR_BLACK, SoundType.METAL));
	/** Wet, stained concrete lining a sump's shaft. */
	public static final Block SUMP_WALL = register("sump_wall", Block::new, shell(MapColor.STONE, SoundType.STONE));
	/** Open steel grating: the control room's deck. */
	public static final Block STEEL_GRATING = register("steel_grating", Block::new, shell(MapColor.METAL, SoundType.METAL).noOcclusion());
	public static final Block STEEL_STAIRS = register("steel_stairs", p -> new StairBlock(STEEL_GRATING.defaultBlockState(), p),
			shell(MapColor.METAL, SoundType.METAL).noOcclusion());
	/** A square steel leg (the control room's deck stands on them). */
	public static final Block STEEL_POST = register("steel_post", p -> new MountedBlock(Block.box(5, 0, 5, 11, 16, 11), p),
			shell(MapColor.METAL, SoundType.METAL).noOcclusion());
	/** Painted steel panelling of the control room. */
	public static final Block CONTROL_WALL = register("control_wall", Block::new, shell(MapColor.COLOR_LIGHT_GRAY, SoundType.METAL));
	/** The sector's master panel (MasterPanelBlock). */
	public static final Block MASTER_PANEL = register("master_panel", MasterPanelBlock::new,
			shell(MapColor.COLOR_GRAY, SoundType.METAL).noOcclusion().lightLevel(s -> s.getValue(MasterPanelBlock.LIT) ? 4 : 0));
	/** The express lift's steel doors (ExpressDoorBlock). */
	public static final Block EXPRESS_DOOR = register("express_door", ExpressDoorBlock::new, shell(MapColor.METAL, SoundType.METAL).noOcclusion());
	/** The express lift's call button; it carries the lift's controller (ExpressLiftBlockEntity). */
	public static final Block EXPRESS_CALL = register("express_call", ExpressCallBlock::new,
			shell(MapColor.METAL, SoundType.METAL).noOcclusion().noCollision());
	/** A rack gone over at 45 degrees, leaning on the next (FallenRackBlock). */
	public static final Block FALLEN_RACK = register("fallen_rack", FallenRackBlock::new,
			Properties.of().mapColor(MapColor.COLOR_BLUE).sound(SoundType.METAL).strength(3.0F, 6.0F).noOcclusion().noLootTable());
	/** A portable radio still playing (RadioBlock). */
	public static final Block RADIO = register("radio", RadioBlock::new,
			Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.METAL).strength(1.0F).noOcclusion().noLootTable());
	/** A truck trailer's ribbed white aluminium side. */
	public static final Block TRAILER_WALL = register("trailer_wall", Block::new, shell(MapColor.SNOW, SoundType.METAL));
	/** A trailer's hardwood floor with steel strips. */
	public static final Block TRAILER_FLOOR = register("trailer_floor", Block::new, shell(MapColor.WOOD, SoundType.WOOD));
	/** A black rubber dock bumper beside a bay door; the dispatch bay's are where the Level tab learns of it. */
	public static final Block DOCK_BUMPER = register("dock_bumper", DockBumperBlock::new, shell(MapColor.COLOR_BLACK, SoundType.STONE).noOcclusion());
	/** Under the trailer's floor: the engine idling (no item). */
	public static final Block TRUCK_ENGINE = registerBare("truck_engine", TruckEngineBlock::new, shell(MapColor.STONE, SoundType.STONE));

	public static final BlockEntityType<ExpressLiftBlockEntity> EXPRESS_LIFT = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "express_lift"), new BlockEntityType<>(ExpressLiftBlockEntity::new, Set.of(EXPRESS_CALL)));
	public static final BlockEntityType<SoundLoopBlockEntity> SOUND_LOOP = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "sound_loop"), new BlockEntityType<>(SoundLoopBlockEntity::new, Set.of(RADIO, TRUCK_ENGINE)));

	private Level1PlaceBlocks() {}

	private static Properties shell(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block register(String name, Function<Properties, Block> factory, Properties properties) {
		Block block = registerBare(name, factory, properties);
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Level1Blocks.ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
		return block;
	}

	private static Block registerBare(String name, Function<Properties, Block> factory, Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
