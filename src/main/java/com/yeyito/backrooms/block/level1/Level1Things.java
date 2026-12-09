package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level0.Level0Storage;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Level 1's details and furnishings (design/levels/level1/PLAN.md; art by tools/level1things/gen.py, placed by
 * world/Level1Details), in the Level 1 tab: the fixtures you use (work light, tool cage, vending machine, conveyor,
 * portable generator, the cabinets, the forklift's horn) and the props that make the floor read as a warehouse
 * (oil stains, floor drains, cardboard heaps, a pallet jack, a scissor lift, a site trailer).
 */
public final class Level1Things {
	public static final SoundEvent CABLES_CLAMP = sound("block.breaker_box.clamp");
	public static final SoundEvent BREAKER_SHOCK = sound("block.breaker_box.shock");
	public static final SoundEvent BREAKER_CRACKLE = sound("block.breaker_box.crackle");
	public static final SoundEvent CAGE_RATTLE = sound("block.tool_cage.rattle");
	public static final SoundEvent VENDING_DISPENSE = sound("block.vending_machine.dispense");
	public static final SoundEvent VENDING_THUMP = sound("block.vending_machine.thump");
	public static final SoundEvent VENDING_EMPTY = sound("block.vending_machine.empty");
	public static final SoundEvent VENDING_HUM = sound("block.vending_machine.hum");
	public static final SoundEvent CONVEYOR_RUN = sound("block.conveyor.run");
	public static final SoundEvent GENERATOR_PULL = sound("block.portable_generator.pull");
	public static final SoundEvent GENERATOR_START = sound("block.portable_generator.start");
	public static final SoundEvent GENERATOR_RUN = sound("block.portable_generator.run");
	public static final SoundEvent GENERATOR_STOP = sound("block.portable_generator.stop");
	public static final SoundEvent FORKLIFT_HORN = sound("block.forklift.horn");
	public static final SoundEvent DRAIN_DRIP = sound("block.floor_drain.drip");

	/** Placed through its item (Level1Items.WORK_LIGHT); breaks back into it with its charge. */
	public static final Block WORK_LIGHT = block("work_light", WorkLightBlock::new,
			Properties.of().mapColor(MapColor.COLOR_YELLOW).sound(SoundType.LANTERN).strength(0.5F).noOcclusion().lightLevel(WorkLightBlock::light)
					.pushReaction(PushReaction.POPPED));
	public static final Block TOOL_CAGE = register("tool_cage", ToolCageBlock::new, shell(MapColor.METAL, SoundType.CHAIN).noOcclusion());
	public static final Block EXTINGUISHER_CABINET = register("extinguisher_cabinet",
			p -> new WallCabinetBlock(Block.box(3, 1, 11, 13, 15, 16), p), shell(MapColor.COLOR_RED, SoundType.METAL).noOcclusion());
	public static final Block FIRST_AID_STATION = register("first_aid_station",
			p -> new WallCabinetBlock(Block.box(2, 2, 12, 14, 14, 16), p), shell(MapColor.SNOW, SoundType.METAL).noOcclusion());
	public static final Block VENDING_MACHINE = register("vending_machine", VendingMachineBlock::new,
			shell(MapColor.COLOR_RED, SoundType.METAL).noOcclusion().lightLevel(VendingMachineBlock::light));
	public static final Block CONVEYOR = register("conveyor", ConveyorBlock::new,
			Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.0F, 6.0F).noOcclusion());
	public static final Block PORTABLE_GENERATOR = register("portable_generator", PortableGeneratorBlock::new,
			Properties.of().mapColor(MapColor.COLOR_ORANGE).sound(SoundType.METAL).strength(2.5F, 6.0F).noOcclusion()
					.lightLevel(PortableGeneratorBlock::light));
	public static final Block FORKLIFT = register("forklift", p -> new PartPropBlock(p, FORKLIFT_HORN,
			// shaped like the model: forks + mast and front wheels; the mast's top; chassis, seat, wheel and counterweight; the guard
			Shapes.or(Block.box(2, 0, 0, 14, 2, 12), Block.box(0.5, 0, 11, 15.5, 6, 16), Block.box(2, 0, 13, 4, 16, 15), Block.box(12, 0, 13, 14, 16, 15),
					Block.box(4, 2, 13, 12, 11, 15)),
			Block.box(2, 0, 13, 14, 14, 15),
			Shapes.or(Block.box(0, 0, 0, 16, 9, 16), Block.box(4, 9, 3, 12, 15, 9), Block.box(6, 9, 0, 10, 14, 2), Block.box(2, 9, 10, 14, 14, 16)),
			Block.box(1, 0, 0, 15, 4, 16)),
			shell(MapColor.COLOR_YELLOW, SoundType.METAL).noOcclusion());
	public static final Block SCISSOR_LIFT = register("scissor_lift", p -> new PartPropBlock(p, null,
			Block.box(0, 0, 0, 16, 8, 16),
			Shapes.or(Block.box(1, 0, 0, 2, 16, 16), Block.box(14, 0, 0, 15, 16, 16), Block.box(2, 7.5, 7.5, 14, 8.5, 8.5)),
			Block.box(0, 0, 0, 16, 4, 16)),
			shell(MapColor.COLOR_ORANGE, SoundType.METAL).noOcclusion());
	public static final Block PALLET_JACK = register("pallet_jack", p -> new PartPropBlock(p, null, Block.box(2, 0, 0, 14, 5, 16)),
			Properties.of().mapColor(MapColor.COLOR_RED).sound(SoundType.METAL).strength(2.0F, 6.0F).noOcclusion());
	public static final Block CARDBOARD_HEAP = register("cardboard_heap", p -> new PartPropBlock(p, null,
			Shapes.or(Block.box(0, 0, 0, 16, 4, 16), Block.box(1, 4, 2, 13, 6, 14), Block.box(5, 6, 5, 13, 7, 11))),
			Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.WOOL).strength(0.4F).noOcclusion().ignitedByLava());
	public static final Block OIL_STAIN = register("oil_stain", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block FLOOR_DRAIN = register("floor_drain", FloorDrainBlock::new, shell(MapColor.STONE, SoundType.METAL));
	public static final Block TRAILER_SIDING = register("trailer_siding", AxisBlock.full(), shell(MapColor.TERRACOTTA_WHITE, SoundType.METAL));
	public static final Block TRAILER_WINDOW = register("trailer_window", AxisBlock.full(), shell(MapColor.TERRACOTTA_WHITE, SoundType.GLASS).noOcclusion());
	public static final Block TRAILER_ROOF = register("trailer_roof", Block::new, shell(MapColor.TERRACOTTA_WHITE, SoundType.METAL));
	public static final Block TRAILER_DOOR = register("trailer_door", p -> new DoorBlock(BlockSetType.COPPER, p),
			Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).sound(SoundType.METAL).strength(-1.0F, 3600000.0F).noOcclusion()
					.pushReaction(PushReaction.IMMOVEABLE));

	private Level1Things() {}

	private static Properties shell(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block block(String name, Function<Properties, Block> factory, Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Block register(String name, Function<Properties, Block> factory, Properties properties) {
		Block block = block(name, factory, properties);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name));
		Level1Blocks.ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
		return block;
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	private record Later(long at, Runnable run) {}
	private static final java.util.List<Later> LATER = new java.util.ArrayList<>();
	private static long now;

	/** Runs {@code run} on the server thread {@code ticks} ticks from now (a multimeter's beeps one after another). */
	public static void later(int ticks, Runnable run) {
		LATER.add(new Later(now + ticks, run));
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			now++;
			for (Later l : java.util.List.copyOf(LATER)) {
				if (l.at() > now) continue;
				LATER.remove(l);
				l.run().run();
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> LATER.clear());
		// sneak-use on a breaker box works whatever is in your hands (vanilla never lets a sneak with an item in hand
		// reach the block): take the cables back, throw it off, pull a fuse
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!player.isSecondaryUseActive() || player.isSpectator() || hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
			if (player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) return net.minecraft.world.InteractionResult.PASS;
			net.minecraft.world.level.block.state.BlockState state = level.getBlockState(hit.getBlockPos());
			if (!(state.getBlock() instanceof BreakerBoxBlock)) return net.minecraft.world.InteractionResult.PASS;
			if (level instanceof net.minecraft.server.level.ServerLevel server) {
				BreakerBoxBlock.shock(server, hit.getBlockPos(), state, player, hand);
				BreakerBoxBlock.sneak(server, hit.getBlockPos(), state, player);
			}
			return net.minecraft.world.InteractionResult.SUCCESS;
		});
		Level0Storage.STORAGE.addValidBlock(TOOL_CAGE);
		Level0Storage.STORAGE.addValidBlock(EXTINGUISHER_CABINET);
		Level0Storage.STORAGE.addValidBlock(FIRST_AID_STATION);
	}
}
