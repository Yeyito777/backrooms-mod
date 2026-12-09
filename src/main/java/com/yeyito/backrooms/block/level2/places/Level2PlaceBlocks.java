package com.yeyito.backrooms.block.level2.places;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level1.MountedBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * The blocks of Level 2's places (world/Level2Landmarks, world/Level2LandmarkBlocks; tools/level2places/gen.py makes
 * their art), in the Level 2 creative tab after the level's own. Shell like the tunnels: none breaks in survival but
 * the lockers, the bench and the heaps.
 */
public final class Level2PlaceBlocks {
	public static final SoundEvent PUMP_HUM = sound("block.station_pump.hum");
	public static final SoundEvent OUTFALL_RUSH = sound("block.outfall.rush");
	public static final SoundEvent HATCH_WIND = sound("block.surface_hatch.wind");
	public static final SoundEvent MASTER_TURN = sound("block.master_valve.turn");

	/** White glazed tile, grout gone grey (the locker room's walls), and its green band at shoulder height. */
	public static final Block WALL_TILE = register("wall_tile", Block::new, shell(MapColor.QUARTZ, SoundType.STONE));
	public static final Block WALL_TILE_BAND = register("wall_tile_band", Block::new, shell(MapColor.COLOR_GREEN, SoundType.STONE));
	/** Small grey quarry tiles underfoot in the locker room. */
	public static final Block FLOOR_TILE = register("floor_tile", Block::new, shell(MapColor.STONE, SoundType.STONE));
	/** Buff refractory brick, sooted: the furnace. */
	public static final Block FIREBRICK = register("firebrick", Block::new, shell(MapColor.SAND, SoundType.STONE));
	/** Old dark-red brick, salts and wet patches: the cistern. */
	public static final Block CISTERN_BRICK = register("cistern_brick", StirringBlock::new, shell(MapColor.TERRACOTTA_RED, SoundType.STONE));
	/** Precast concrete pipe, mossy at the waterline: the storm drain's culvert. */
	public static final Block CULVERT = register("culvert", SeenBlock::new, shell(MapColor.STONE, SoundType.STONE));
	/** Broken concrete where a tunnel came down. */
	public static final Block RUBBLE = register("rubble", StirringBlock::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block RUBBLE_PILE = register("rubble_pile", PileBlock::new, loose(MapColor.STONE, SoundType.GRAVEL, 1.5F));
	/** The furnace's cast-iron front: riveted plate, and the ash doors under its fire doors, the coals' glow under them. */
	public static final Block FURNACE_FRONT = register("furnace_front", IronFaceBlock::new, shell(MapColor.COLOR_BLACK, SoundType.IRON));
	public static final Block FURNACE_ASH_DOOR = register("furnace_ash_door", IronFaceBlock::new, shell(MapColor.COLOR_BLACK, SoundType.IRON).lightLevel(s -> 4));
	public static final Block COAL_HEAP = register("coal_heap", PileBlock::new, loose(MapColor.COLOR_BLACK, SoundType.GRAVEL, 1.0F));
	public static final Block ASH = register("ash", AshBlock::new, loose(MapColor.COLOR_GRAY, SoundType.SAND, 0.2F).noOcclusion());
	/** A worker's locker (one row of slots) and the louvred top half that stands on it. */
	public static final Block LOCKER = register("locker", LockerBlock::new,
			Properties.of().mapColor(MapColor.COLOR_GREEN).sound(SoundType.IRON).strength(3.0F, 6.0F).noOcclusion());
	public static final Block LOCKER_TOP = register("locker_top", p -> new MountedBlock(Block.box(0, 0, 2, 16, 16, 16), p),
			Properties.of().mapColor(MapColor.COLOR_GREEN).sound(SoundType.IRON).strength(3.0F, 6.0F).noOcclusion().noLootTable());
	/** A slatted changing-room bench. */
	public static final Block BENCH = register("bench", p -> new AxisBlock(Block.box(4, 0, 0, 12, 8.5, 16), p),
			Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(2.0F).noOcclusion());
	/** A big dial reading one line of the sector (LineGaugeBlock): the gauge hall's wall. */
	public static final Block LINE_GAUGE = register("line_gauge", LineGaugeBlock::new, shell(MapColor.METAL, SoundType.METAL).noOcclusion().noCollision());
	/** A station pump on its plinth, still running (hums). Shaped like its model: plinth, motor, inlet, pump body, stack. */
	public static final Block PUMP = register("station_pump", p -> new SoundingBlock(net.minecraft.world.phys.shapes.Shapes.or(
			Block.box(0.5, 0, 2, 15.5, 3, 14), Block.box(1, 3, 3, 8, 11, 13), Block.box(2, 4, 1.5, 7, 10, 3), Block.box(8, 4, 4, 15.5, 10, 12),
			Block.box(3, 11, 6, 7, 16, 10), Block.box(2.5, 13, 5.5, 7.5, 14, 10.5)), p),
			shell(MapColor.COLOR_GREEN, SoundType.IRON).noOcclusion());
	/** The overseer's master valve (MasterValveBlock). */
	public static final Block MASTER_VALVE = register("master_valve", MasterValveBlock::new, shell(MapColor.COLOR_RED, SoundType.IRON).noOcclusion());
	/** Steel rungs up the surface hatch's shaft. */
	public static final Block STEEL_LADDER = register("steel_ladder", HatchLadderBlock::new,
			shell(MapColor.METAL, SoundType.LADDER).noOcclusion());
	/** The surface hatch's lid, thrown back open at the top of its shaft. */
	public static final Block SURFACE_HATCH = register("surface_hatch", p -> new SoundingBlock(Block.box(1, 0, 13, 15, 12, 16), p),
			shell(MapColor.METAL, SoundType.IRON).noOcclusion());
	/** Rusted bars across the storm drain's mouth (OutfallBarsBlock). */
	public static final Block OUTFALL_BARS = register("outfall_bars", OutfallBarsBlock::new, shell(MapColor.COLOR_BROWN, SoundType.IRON).noOcclusion());

	public static final BlockEntityType<PlaceSoundBlockEntity> PLACE_SOUND = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level2_place_sound"),
			new BlockEntityType<>(PlaceSoundBlockEntity::new, Set.of(PUMP, SURFACE_HATCH, OUTFALL_BARS)));

	private Level2PlaceBlocks() {}

	private static Properties shell(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Properties loose(MapColor color, SoundType sound, float strength) {
		return Properties.of().mapColor(color).sound(sound).strength(strength).noLootTable();
	}

	private static Block register(String name, Function<Properties, Block> factory, Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Level2Blocks.ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
		return block;
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
		Level0Storage.STORAGE.addValidBlock(LOCKER);
	}
}
