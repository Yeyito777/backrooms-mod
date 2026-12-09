package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.Backrooms;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * The blocks of Level 1's regions and space shapes (tools/level1world/gen.py makes their art), in the Level 1 tab:
 * Cold Storage's frosted floor, strip curtains and freezer panels; Parking's bay lines, deck ceiling and ramps;
 * catwalks and mezzanines (grating, railings, steel stairs and posts); Machine Hall's machines; the site offices on the
 * mezzanines; Drainage's pipes; the container yard's shipping containers. All part of the level's shell: unbreakable
 * in survival, except the site office doors, which open by hand.
 */
public final class Level1WorldBlocks {

	/** Colour of a container (0 red, 1 blue, 2 green, 3 rust) and which block of its 3-high wall this is (0 bottom .. 2 top). */
	public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, 3);
	public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 2);
	/** Across a container's 3-wide door end, seen from outside: 0 left, 1 middle, 2 right. */
	public static final IntegerProperty SLOT = IntegerProperty.create("slot", 0, 2);

	public static final Block FROSTED_CONCRETE = register("frosted_concrete", Block::new, shell(MapColor.ICE, SoundType.STONE));
	public static final Block STRIP_CURTAIN = register("strip_curtain", p -> new AxisBlock(Block.box(7.5, 0, 0, 8.5, 16, 16), p) {
		@Override
		protected net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext c) {
			return Shapes.empty();
		}
	}, shell(MapColor.COLOR_LIGHT_GRAY, SoundType.WOOL).noOcclusion().noCollision());
	public static final Block FREEZER_PANEL = register("freezer_panel", Block::new, shell(MapColor.SNOW, SoundType.METAL));
	public static final Block BAY_LINE = register("bay_line", AxisBlock.full(), shell(MapColor.STONE, SoundType.STONE));
	public static final Block DECK_CEILING = register("deck_ceiling", Block::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block CONCRETE_RAMP = register("concrete_ramp", p -> new StairBlock(Level1Blocks.CONCRETE_FLOOR.defaultBlockState(), p),
			shell(MapColor.STONE, SoundType.STONE));
	public static final Block STEEL_RAILING = register("steel_railing", p -> new AxisBlock(Block.box(7, 0, 0, 9, 16, 16), p),
			shell(MapColor.COLOR_YELLOW, SoundType.METAL).noOcclusion());
	public static final Block MACHINE_CASING = register("machine_casing", Block::new, shell(MapColor.COLOR_GREEN, SoundType.METAL));
	public static final Block MACHINE_PANEL = register("machine_panel", p -> new MountedBlock(Shapes.block(), p),
			shell(MapColor.COLOR_GREEN, SoundType.METAL).lightLevel(s -> 2));
	public static final Block SITE_OFFICE_WALL = register("site_office_wall", Block::new, shell(MapColor.TERRACOTTA_WHITE, SoundType.METAL));
	public static final Block SITE_OFFICE_WINDOW = register("site_office_window", p -> new AxisBlock(Block.box(6, 0, 0, 10, 16, 16), p),
			shell(MapColor.TERRACOTTA_WHITE, SoundType.GLASS).noOcclusion());
	public static final Block SITE_OFFICE_DOOR = register("site_office_door", p -> new DoorBlock(BlockSetType.COPPER, p),
			Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).sound(SoundType.METAL).strength(-1.0F, 3600000.0F).noLootTable()
					.noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
	public static final Block DRAIN_PIPE = register("drain_pipe", DrainPipe::new, shell(MapColor.COLOR_GRAY, SoundType.METAL).noOcclusion());
	public static final Block SHIPPING_CONTAINER = register("shipping_container", ShippingContainer::new, shell(MapColor.COLOR_RED, SoundType.METAL));
	public static final Block CONTAINER_DOORS = register("container_doors", ContainerDoors::new, shell(MapColor.COLOR_RED, SoundType.METAL));

	private Level1WorldBlocks() {}

	private static Properties shell(MapColor color, SoundType sound) {
		return Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block register(String name, Function<Properties, Block> factory, Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Item.Properties ip = new Item.Properties().setId(itemKey).useBlockDescriptionPrefix();
		Level1Blocks.ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey,
				block instanceof DoorBlock ? new net.minecraft.world.item.DoubleHighBlockItem(block, ip) : new BlockItem(block, ip)));
		return block;
	}

	public static void init() {
	}

	/** A drain pipe under the ceiling; now and then a drop falls from a joint. */
	public static final class DrainPipe extends AxisBlock {
		public DrainPipe(Properties p) {
			super(Block.box(5, 9, 0, 11, 15, 16), p);
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
			if (random.nextInt(14) != 0) return;
			level.addParticle(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.35 + random.nextDouble() * 0.3, pos.getY() + 0.55,
					pos.getZ() + 0.35 + random.nextDouble() * 0.3, 0, 0, 0);
		}
	}

	/** A shipping container's wall: corrugated steel, ribs upright, a rail along the tier's bottom and top. */
	public static final class ShippingContainer extends AxisBlock {
		public ShippingContainer(Properties p) {
			super(Shapes.block(), p);
			registerDefaultState(defaultBlockState().setValue(COLOR, 0).setValue(LEVEL, 1));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(COLOR, LEVEL);
		}
	}

	/** A container's door end, three blocks wide and three high: two doors, lock rods, the cam keepers. */
	public static final class ContainerDoors extends MountedBlock {
		public ContainerDoors(Properties p) {
			super(Shapes.block(), p);
			registerDefaultState(defaultBlockState().setValue(COLOR, 0).setValue(LEVEL, 1).setValue(SLOT, 1));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(COLOR, LEVEL, SLOT);
		}
	}
}
