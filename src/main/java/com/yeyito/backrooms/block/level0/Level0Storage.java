package com.yeyito.backrooms.block.level0;

import static com.yeyito.backrooms.block.BackroomsBlocks.register;

import com.yeyito.backrooms.Backrooms;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/** Level 0 props: Crates, boxes and office furniture. Registered with BackroomsBlocks.register, so they join the Level 0 tab. */
public final class Level0Storage {
	/** Dry, hollow cardboard: scaffolding's papery break and place, wool's soft steps. */
	public static final SoundType CARDBOARD = new SoundType(0.8F, 1.3F, SoundEvents.SCAFFOLDING_BREAK, SoundEvents.WOOL_STEP,
			SoundEvents.SCAFFOLDING_PLACE, SoundEvents.WOOL_HIT, SoundEvents.WOOL_FALL);

	public static final Block WOODEN_CRATE = register("wooden_crate", StorageBlock.WoodenCrate::new,
			Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0F).sound(SoundType.WOOD).ignitedByLava());
	public static final Block CARDBOARD_BOX = register("cardboard_box", StorageBlock.CardboardBox::new,
			Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.5F).sound(CARDBOARD).ignitedByLava().noOcclusion());
	public static final Block FILING_CABINET = register("filing_cabinet", StorageBlock.FilingCabinet::new,
			Properties.of().mapColor(MapColor.SAND).strength(3.0F, 6.0F).sound(SoundType.IRON).noOcclusion());
	public static final Block OFFICE_DESK = register("office_desk", OfficeDeskBlock::new,
			Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).instrument(NoteBlockInstrument.BASS).strength(2.5F).sound(SoundType.WOOD).noOcclusion());
	public static final Block OFFICE_CHAIR = register("office_chair", OfficeChairBlock::new,
			Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.0F).sound(SoundType.WOOL).noOcclusion());
	public static final Block OFFICE_FRIDGE = register("office_fridge", FridgeBlock.Office::new,
			Properties.of().mapColor(MapColor.SAND).strength(3.0F, 6.0F).sound(SoundType.IRON).noOcclusion()
					.lightLevel(FridgeBlock.Office::light));
	public static final Block MINI_FRIDGE = register("mini_fridge", FridgeBlock.Mini::new,
			Properties.of().mapColor(MapColor.SAND).strength(2.5F, 6.0F).sound(SoundType.IRON).noOcclusion()
					.lightLevel(s -> s.getValue(FridgeBlock.OPEN) ? 5 : 0));

	/** The inventory of the crate, box, filing cabinet and fridges (each knows its own size and sounds). */
	public static final BlockEntityType<StorageBlockEntity> STORAGE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level0_storage"),
			new BlockEntityType<>(StorageBlockEntity::new, Set.of(WOODEN_CRATE, CARDBOARD_BOX, FILING_CABINET, OFFICE_FRIDGE, MINI_FRIDGE)));

	private Level0Storage() {}

	public static void init() {}
}
