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
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Level 0 props: Computers and things on walls and doors. Registered with BackroomsBlocks.register, so they join the Level 0 tab. */
public final class Level0Fixtures {
	private static final Identifier RATTLE_ID = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "block.locked_door.rattle");
	/** The handle of a locked door, tried (the locked-chest clunk, with its own subtitle). */
	public static final SoundEvent LOCKED_DOOR_RATTLE = Registry.register(BuiltInRegistries.SOUND_EVENT, RATTLE_ID,
			SoundEvent.createVariableRangeEvent(RATTLE_ID));

	/** An outlet arcing (ElectricalOutletBlock). */
	public static final SoundEvent OUTLET_ZAP = sound("block.electrical_outlet.zap");
	/** Air breathing through a vent grille (AirVentBlock). */
	public static final SoundEvent VENT_DRAFT = sound("block.air_vent.draft");

	public static final Block CRT_COMPUTER = BackroomsBlocks.register("crt_computer", CrtComputerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.METAL).strength(1.5F).noOcclusion()
					.lightLevel(state -> state.getValue(CrtComputerBlock.LIT) ? CrtComputerBlock.SCREEN_LIGHT : 0));
	public static final Block ELECTRICAL_OUTLET = BackroomsBlocks.register("electrical_outlet", ElectricalOutletBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.STONE).strength(0.5F).noCollision().noOcclusion()
					.pushReaction(PushReaction.POPPED));
	public static final Block AIR_VENT = BackroomsBlocks.register("air_vent", AirVentBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.METAL).strength(1.0F).noCollision().noOcclusion()
					.pushReaction(PushReaction.POPPED));
	public static final Block EXIT_SIGN = BackroomsBlocks.register("exit_sign", ExitSignBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).sound(SoundType.METAL).strength(1.0F).noCollision().noOcclusion()
					.lightLevel(state -> ExitSignBlock.LIGHT).pushReaction(PushReaction.POPPED));
	public static final Block LOCKED_DOOR = BackroomsBlocks.register("locked_door", p -> new LockedDoorBlock(LOCKED_DOOR_RATTLE, p),
			BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASS).strength(3.0F).noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED));

	private Level0Fixtures() {}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {}
}
