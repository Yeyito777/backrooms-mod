package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level0.Level0Storage;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Level 1's blocks ("Habitable Zone", tools/level1blocks/gen.py makes their art), in the "Backrooms: Level 1" creative
 * tab. The warehouse's shell, its lamps, breaker boxes and the freight lift can't be broken in survival; shelving,
 * pallets and crates can.
 */
public final class Level1Blocks {
	public static final List<Item> ITEMS = new ArrayList<>();

	public static final SoundEvent HUM = sound("ambient.level_1.hum");
	public static final SoundEvent LAMP_STRIKE = sound("block.industrial_lamp.strike");
	public static final SoundEvent FUSE_IN = sound("block.breaker_box.fuse_in");
	public static final SoundEvent FUSE_OUT = sound("block.breaker_box.fuse_out");
	public static final SoundEvent BREAKER_ON = sound("block.breaker_box.on");
	public static final SoundEvent BREAKER_OFF = sound("block.breaker_box.off");
	public static final SoundEvent BREAKER_DEAD = sound("block.breaker_box.dead");
	public static final SoundEvent BREAKER_HUM = sound("block.breaker_box.hum");
	public static final SoundEvent LIFT_HUM = sound("block.freight_lift.hum");
	public static final SoundEvent LIFT_BELL = sound("block.freight_lift.call");
	public static final SoundEvent LIFT_DENIED = sound("block.freight_lift.denied");
	public static final SoundEvent LIFT_RATTLE = sound("block.freight_lift.gate");
	public static final SoundEvent LIFT_DESCEND = sound("block.freight_lift.descend");
	public static final SoundEvent LIFT_STALL = sound("block.freight_lift.stall");

	public static final Block CONCRETE_FLOOR = register("concrete_floor", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block CONCRETE_PUDDLE = register("concrete_puddle", Block::new, shell(MapColor.STONE, SoundType.MUD));
	public static final Block FLOOR_LINE = register("floor_line", AxisBlock.full(), shell(MapColor.STONE, SoundType.STONE));
	public static final Block WAREHOUSE_WALL = register("warehouse_wall", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block WAREHOUSE_WALL_BASE = register("warehouse_wall_base", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block CONCRETE_PILLAR = register("concrete_pillar", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block CONCRETE_PILLAR_BASE = register("concrete_pillar_base", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block WAREHOUSE_CEILING = register("warehouse_ceiling", Block::new, shell(MapColor.COLOR_GRAY, SoundType.METAL));
	public static final Block ROLL_UP_DOOR = register("roll_up_door",
			p -> new AxisBlock(Block.box(4, 0, 0, 12, 16, 16), p), shell(MapColor.METAL, SoundType.METAL).noOcclusion());
	public static final Block SHUTTER_HOUSING = register("shutter_housing", AxisBlock.full(), shell(MapColor.METAL, SoundType.METAL));
	public static final Block INDUSTRIAL_LAMP = register("industrial_lamp", IndustrialLampBlock::new,
			shell(MapColor.COLOR_GREEN, SoundType.LANTERN).lightLevel(IndustrialLampBlock::light).noOcclusion());
	public static final Block EMERGENCY_LIGHT = register("emergency_light", p -> new MountedBlock(Block.box(3, 4, 12, 13, 9, 16), p),
			shell(MapColor.COLOR_RED, SoundType.METAL).lightLevel(s -> 5).noOcclusion().noCollision());
	public static final Block BREAKER_BOX = register("breaker_box", BreakerBoxBlock::new,
			shell(MapColor.COLOR_GREEN, SoundType.METAL).noOcclusion().lightLevel(s -> 1));
	public static final Block FREIGHT_SIGN = register("freight_sign", FreightSignBlock::new,
			shell(MapColor.COLOR_YELLOW, SoundType.METAL).noOcclusion().noCollision());
	public static final Block HAZARD_BEAM = register("hazard_beam", Block::new, shell(MapColor.COLOR_YELLOW, SoundType.METAL));
	public static final Block LIFT_CAGE = register("lift_cage", p -> new AxisBlock(Block.box(7.5, 0, 0, 8.5, 16, 16), p),
			shell(MapColor.METAL, SoundType.CHAIN).noOcclusion());
	public static final Block LIFT_FLOOR = register("lift_floor", Block::new, shell(MapColor.METAL, SoundType.METAL));
	public static final Block LIFT_GATE = register("freight_gate", LiftGateBlock::new, shell(MapColor.METAL, SoundType.CHAIN).noOcclusion());
	public static final Block WARNING_BEACON = register("warning_beacon", WarningBeaconBlock::new,
			shell(MapColor.COLOR_ORANGE, SoundType.METAL).lightLevel(s -> WarningBeaconBlock.LIGHT).noOcclusion());
	public static final Block LIFT_CALL = register("lift_call", LiftCallBlock::new, shell(MapColor.METAL, SoundType.METAL).noOcclusion().noCollision());
	public static final Block LIFT_PANEL = register("lift_panel", p -> new MountedBlock(Block.box(4, 1, 15, 12, 14, 16), p),
			shell(MapColor.METAL, SoundType.METAL).noOcclusion().noCollision());
	public static final Block METAL_SHELF = register("metal_shelf", MetalShelfBlock::new,
			Properties.of().mapColor(MapColor.COLOR_BLUE).sound(SoundType.METAL).strength(3.0F, 6.0F).noOcclusion());
	public static final Block STOCKED_SHELF = register("stocked_shelf", Level1Storage.StockedShelf::new,
			Properties.of().mapColor(MapColor.COLOR_BLUE).sound(SoundType.METAL).strength(3.0F, 6.0F).noOcclusion());
	public static final Block PALLET = register("pallet", p -> new MountedBlock(Block.box(0, 0, 0, 16, 4, 16), p),
			Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).sound(SoundType.WOOD).strength(1.5F).noOcclusion().ignitedByLava());
	public static final Block PALLET_CRATE = register("pallet_crate", Level1Storage.PalletCrate::new,
			Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).sound(SoundType.WOOD).strength(2.0F).noOcclusion().ignitedByLava());
	public static final Block PALLET_GOODS = register("pallet_goods", p -> new MountedBlock(net.minecraft.world.phys.shapes.Shapes.block(), p),
			Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.WOOL).strength(1.0F).noOcclusion().ignitedByLava());

	public static final BlockEntityType<FreightLiftBlockEntity> FREIGHT_LIFT = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "freight_lift"), new BlockEntityType<>(FreightLiftBlockEntity::new, Set.of(LIFT_CALL)));

	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_1"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.backrooms.level_1"))
					.icon(() -> new ItemStack(BREAKER_BOX))
					.displayItems((params, out) -> ITEMS.forEach(out::accept))
					.build());

	private Level1Blocks() {}

	private static Properties shell(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block register(String name, Function<Properties, Block> factory, Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
		return block;
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
		// the Burnout's spawn egg, last in the tab
		ResourceKey<Item> egg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "burnout_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, egg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(egg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.BURNOUT))));
		ITEMS.add(com.yeyito.backrooms.entity.BackroomsEntities.NIGHT_WATCHMAN_SPAWN_EGG);
		ITEMS.add(com.yeyito.backrooms.entity.BackroomsEntities.SHELF_CRAWLER_SPAWN_EGG);
		ResourceKey<Item> stowawayEgg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "stowaway_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, stowawayEgg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(stowawayEgg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.STOWAWAY))));
		ResourceKey<Item> haulerEgg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "hauler_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, haulerEgg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(haulerEgg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.HAULER))));
		ResourceKey<Item> linesmanEgg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "linesman_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, linesmanEgg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(linesmanEgg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.LINESMAN))));
		ITEMS.add(com.yeyito.backrooms.entity.BackroomsEntities.SHIPMENT_SPAWN_EGG);
		Level0Storage.STORAGE.addValidBlock(PALLET_CRATE);
		Level0Storage.STORAGE.addValidBlock(STOCKED_SHELF);
	}
}
