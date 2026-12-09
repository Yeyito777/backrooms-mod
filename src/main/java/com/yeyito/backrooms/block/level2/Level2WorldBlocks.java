package com.yeyito.backrooms.block.level2;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.AxisBlock;
import java.util.function.Function;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * The blocks Level 2's regions and space shapes are built of (world/Level2Shapes, Level2ChunkGenerator): Old brick's
 * brick, arch stairs, setts and gas lamps; the Flooded sumps' wet concrete; the Furnace works' soot and ember vents;
 * the Cold mains' frosted concrete and floor; the crawlspaces' slabs, the pipe-hops' rusted mains, the Cold mains' icicles and the shafts' and pits' service
 * ladders. None
 * breaks in survival; all go in the Level 2 tab (art: tools/level2world/gen.py).
 */
public final class Level2WorldBlocks {
	public static final Block OLD_BRICK = register("old_brick", Block::new, shell(MapColor.TERRACOTTA_RED, SoundType.STONE));
	public static final Block OLD_BRICK_STAIRS = register("old_brick_stairs", p -> new StairBlock(OLD_BRICK.defaultBlockState(), p),
			shell(MapColor.TERRACOTTA_RED, SoundType.STONE));
	public static final Block BRICK_SETTS = register("brick_setts", Block::new, shell(MapColor.TERRACOTTA_BROWN, SoundType.STONE));
	public static final Block GAS_LAMP = register("gas_lamp", WallLampBlock::new, shell(MapColor.COLOR_ORANGE, SoundType.LANTERN).noOcclusion()
			.noCollision().lightLevel(s -> s.getValue(WallLampBlock.LIT) ? 11 : 0));
	public static final Block SUMP_CONCRETE = register("sump_concrete", Block::new, shell(MapColor.COLOR_GRAY, SoundType.STONE));
	public static final Block SOOTY_CONCRETE = register("sooty_concrete", Block::new, shell(MapColor.COLOR_BLACK, SoundType.STONE));
	public static final Block EMBER_VENT = register("ember_vent", Block::new, shell(MapColor.COLOR_RED, SoundType.METAL).lightLevel(s -> 9));
	public static final Block FROSTED_CONCRETE = register("frosted_tunnel_concrete", Block::new, shell(MapColor.SNOW, SoundType.STONE));
	/** The Cold mains' lower wall row: the rime thinning out below the crust. */
	public static final Block FROSTED_CONCRETE_LOW = register("frosted_tunnel_concrete_low", Block::new, shell(MapColor.SNOW, SoundType.STONE));
	public static final Block FROSTED_CEILING = register("frosted_tunnel_ceiling", Block::new, shell(MapColor.SNOW, SoundType.STONE));
	public static final Block FROSTED_FLOOR = register("frosted_tunnel_floor", Block::new, shell(MapColor.SNOW, SoundType.STONE));
	public static final Block CONCRETE_SLAB = register("tunnel_concrete_slab", SlabBlock::new, shell(MapColor.STONE, SoundType.STONE));
	public static final Block OLD_BRICK_SLAB = register("old_brick_slab", SlabBlock::new, shell(MapColor.TERRACOTTA_RED, SoundType.STONE));
	/** The pipe-hops' big rusted cast-iron main, across a trench, along {@link AxisBlock#AXIS}. */
	public static final Block RUSTED_MAIN = register("rusted_main", p -> new AxisBlock(Block.box(2, 1, 0, 14, 14, 16), p),
			shell(MapColor.COLOR_BROWN, SoundType.COPPER).noOcclusion());
	/** Icicles hanging under the Cold mains' ceilings: no collision, selected where they hang. */
	public static final Block ICICLES = register("icicles", p -> new Block(p) {
		private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = Block.box(2, 4, 2, 14, 16, 14);

		@Override
		protected net.minecraft.world.phys.shapes.VoxelShape getShape(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level,
				net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
			return SHAPE;
		}
	}, shell(MapColor.ICE, SoundType.GLASS).noOcclusion().noCollision());
	public static final Block SERVICE_LADDER = register("service_ladder", LadderBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.LADDER).strength(-1.0F, 3600000.0F).noLootTable()
					.noOcclusion().pushReaction(PushReaction.IMMOVEABLE));

	private Level2WorldBlocks() {}

	private static BlockBehaviour.Properties shell(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Level2Blocks.ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
		return block;
	}

	/** Level 2's soft steam haze (client: Level2Haze). */
	public static final SimpleParticleType STEAM_HAZE = Registry.register(BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "steam_haze"), FabricParticleTypes.simple());

	public static void init() {}
}
