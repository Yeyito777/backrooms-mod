package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.Backrooms;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Level 2's blocks ("Pipe Dreams"): the tunnel shell (concrete, a dark grey painted band, grating), the pipes and what
 * hangs on them (cracked joints, valve wheels, gauges, pressure doors), caged bulbs, the boiler and its key cage, and
 * the freight lift's gate. Like Level 0's, none of it breaks in survival. All of it fills the "Backrooms: Level 2" tab.
 */
public final class Level2Blocks {
	public static final List<Item> ITEMS = new ArrayList<>();

	public static final SoundEvent LEAK_HISS = sound("block.cracked_joint.hiss");
	public static final SoundEvent LEAK_JET = sound("block.cracked_joint.jet");
	public static final SoundEvent PATCH_SOUND = sound("block.cracked_joint.patch");
	public static final SoundEvent VALVE_TURN = sound("block.valve_wheel.turn");
	public static final SoundEvent VALVE_STUCK = sound("block.valve_wheel.stuck");
	public static final SoundEvent DOOR_MOVE = sound("block.pressure_door.move");
	public static final SoundEvent DOOR_THUD = sound("block.pressure_door.thud");
	public static final SoundEvent BOILER_RUMBLE = sound("block.boiler.rumble");
	public static final SoundEvent BOILER_ROAR = sound("block.boiler.roar");

	public static final Block TUNNEL_CONCRETE = register("tunnel_concrete", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block TUNNEL_PAINT = register("tunnel_paint", Block::new, shell(MapColor.COLOR_GRAY, SoundType.STONE));
	public static final Block TUNNEL_FLOOR = register("tunnel_floor", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block TUNNEL_CEILING = register("tunnel_ceiling", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block SUBFLOOR = register("subfloor", Block::new, shell(MapColor.COLOR_BLACK, SoundType.STONE));
	public static final Block FLOOR_GRATE = register("floor_grate", Block::new, shell(MapColor.METAL, SoundType.COPPER_GRATE).noOcclusion());
	public static final Block STEAM_PIPE = register("steam_pipe", p -> new SteamPipeBlock(p, 3), shell(MapColor.METAL, SoundType.COPPER).noOcclusion());
	public static final Block LARGE_STEAM_PIPE = register("large_steam_pipe", p -> new SteamPipeBlock(p, 5), shell(MapColor.METAL, SoundType.COPPER).noOcclusion());
	public static final Block CRACKED_JOINT = register("cracked_joint", CrackedJointBlock::new, shell(MapColor.METAL, SoundType.COPPER).noOcclusion());
	public static final Block VALVE_WHEEL = register("valve_wheel", ValveWheelBlock::new, shell(MapColor.METAL, SoundType.COPPER).noOcclusion());
	public static final Block GAUGE_PANEL = register("gauge_panel", GaugePanelBlock::new, shell(MapColor.METAL, SoundType.METAL).noOcclusion().noCollision());
	public static final Block PRESSURE_DOOR = register("pressure_door", PressureDoorBlock::new, shell(MapColor.METAL, SoundType.IRON).noOcclusion());
	public static final Block CAGED_BULB = register("caged_bulb", WallLampBlock::new, shell(MapColor.METAL, SoundType.LANTERN).noOcclusion().noCollision()
			.lightLevel(s -> s.getValue(WallLampBlock.LIT) ? 10 : 0));
	public static final Block RED_LAMP = register("red_lamp", WallLampBlock::new, shell(MapColor.COLOR_RED, SoundType.LANTERN).noOcclusion().noCollision()
			.lightLevel(s -> s.getValue(WallLampBlock.LIT) ? 12 : 0));
	public static final Block BOILER_SHELL = register("boiler_shell", Block::new, shell(MapColor.COLOR_BLACK, SoundType.IRON));
	public static final Block FIREBOX = register("firebox", FireboxBlock::new, shell(MapColor.COLOR_RED, SoundType.IRON).lightLevel(s -> 13));
	public static final Block KEY_CAGE = register("key_cage", KeyCageBlock::new, shell(MapColor.METAL, SoundType.CHAIN).noOcclusion());
	public static final Block WALL_PIPES = register("wall_pipes", WallPipesBlock::new, shell(MapColor.METAL, SoundType.COPPER).noOcclusion().noCollision());
	public static final Block LIFT_GATE = register("lift_gate", LiftGateBlock::new, shell(MapColor.METAL, SoundType.CHAIN).noOcclusion());

	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_2"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.backrooms.level_2"))
					.icon(() -> new ItemStack(VALVE_WHEEL))
					.displayItems((params, out) -> ITEMS.forEach(out::accept))
					.build());

	private Level2Blocks() {}

	private static BlockBehaviour.Properties shell(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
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
		// the Knocker's spawn egg, last in the tab
		ResourceKey<Item> egg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "knocker_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, egg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(egg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.KNOCKER))));
		ResourceKey<Item> laggerEgg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "lagger_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, laggerEgg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(laggerEgg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.LAGGER))));
		ITEMS.add(com.yeyito.backrooms.entity.BackroomsEntities.PLUMBER_SPAWN_EGG);
		ResourceKey<Item> undertowEgg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "undertow_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, undertowEgg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(undertowEgg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.UNDERTOW))));
		ResourceKey<Item> stokerEgg = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "stoker_spawn_egg"));
		ITEMS.add(Registry.register(BuiltInRegistries.ITEM, stokerEgg,
				new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(stokerEgg).spawnEgg(com.yeyito.backrooms.entity.BackroomsEntities.STOKER))));
		ITEMS.add(com.yeyito.backrooms.entity.BackroomsEntities.BOILERMAN_SPAWN_EGG);
		ITEMS.add(com.yeyito.backrooms.entity.BackroomsEntities.BELLOWS_SPAWN_EGG);
	}
}
