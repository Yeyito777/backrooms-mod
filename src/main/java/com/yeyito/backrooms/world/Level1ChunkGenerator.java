package com.yeyito.backrooms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.Level1WorldBlocks;
import net.minecraft.world.level.block.StairBlock;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.jspecify.annotations.Nullable;

/** Generates Level 1 from {@link Level1Layout} and {@link Level1Props}: a concrete floor, the props, a steel deck ceiling. */
public final class Level1ChunkGenerator extends ChunkGenerator {
	public static final MapCodec<Level1ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, i.stable(Level1ChunkGenerator::new)));

	private static final int HEIGHT = Level1Layout.MAX_Y - Level1Layout.MIN_Y + 1;

	private final Holder<Biome> biome;

	public Level1ChunkGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion,
			Set<Holder<Biome>> possibleBiomes) {
		Level1Props props = Level1.props(randomState.seed());
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
		Level1Layout l = props.layout();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int wx = baseX + x, wz = baseZ + z;
				Level1Props.Prop[] here = props.column(wx, wz);
				BlockState[] column = column(props, here, wx, wz);
				int floor = l.floorY(wx, wz);
				for (int i = 0; i < column.length; i++) {
					BlockState state = column[i];
					if (state.isAir()) continue;
					int y = Level1Layout.MIN_Y + i, h = y - floor;
					chunk.setBlockState(pos.set(x, y, z), state);
					oceanFloor.update(x, y, z, state);
					worldSurface.update(x, y, z, state);
					if (state.is(Level1Blocks.LIFT_CALL)) controller(chunk, wx, y, wz);
					else if (state.hasBlockEntity() && props.landmarks().covers(wx, wz)) landmarkEntity(chunk, props, state, wx, y, wz);
					else if (h >= 0 && h < here.length && here[h] != null && state.hasBlockEntity()) loot(chunk, l, here[h], wx, y, h, wz);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/** The lift's controller exists from the start, so its call button's lamp follows the district's power. */
	private static void controller(ChunkAccess chunk, int x, int y, int z) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level1Blocks.FREIGHT_LIFT).toString());
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		chunk.setBlockEntityNbt(tag);
	}

	/** A landmark's block entity: the express lift's controller, or a container's loot (Level1LandmarkBlocks.loot). */
	private static void landmarkEntity(ChunkAccess chunk, Level1Props props, BlockState state, int x, int y, int z) {
		CompoundTag tag = new CompoundTag();
		if (state.is(com.yeyito.backrooms.block.level1.Level1PlaceBlocks.EXPRESS_CALL)) {
			tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(com.yeyito.backrooms.block.level1.Level1PlaceBlocks.EXPRESS_LIFT).toString());
		} else {
			var table = Level1LandmarkBlocks.loot(props, x, y, z);
			if (table == null) return;
			tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level0Storage.STORAGE).toString());
			tag.putString(RandomizableContainer.LOOT_TABLE_TAG, table.identifier().toString());
			tag.putLong(RandomizableContainer.LOOT_TABLE_SEED_TAG, Level1Loot.seed(props.layout(), x, y, z));
		}
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		chunk.setBlockEntityNbt(tag);
	}

	/** A container's loot; {@code h} is its height over the column's floor (what Level1Loot rolls on). */
	private static void loot(ChunkAccess chunk, Level1Layout l, Level1Props.Prop prop, int x, int y, int h, int z) {
		Level1Loot.Table table = Level1Loot.table(l, prop, x, h, z);
		if (table == null) return;
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level0Storage.STORAGE).toString());
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		tag.putString(RandomizableContainer.LOOT_TABLE_TAG, table.key.identifier().toString());
		tag.putLong(RandomizableContainer.LOOT_TABLE_SEED_TAG, Level1Loot.seed(l, x, h, z));
		chunk.setBlockEntityNbt(tag);
	}

	/**
	 * Block states of one column for y = MIN_Y .. MAX_Y ({@code column[y - MIN_Y]}): solid concrete from LOWEST_FLOOR
	 * up under the floor, the floor at floorY, the props over it (indexed by height over the floor), the ceiling deck
	 * at ceilingY and solid ceiling over it up to HIGHEST_CEILING, so lower and higher neighbours get walls.
	 */
	static BlockState[] column(Level1Props props, Level1Props.Prop[] here, int x, int z) {
		Level1Layout l = props.layout();
		BlockState[] column = new BlockState[Level1Layout.MAX_Y - Level1Layout.MIN_Y + 1];
		java.util.Arrays.fill(column, Blocks.AIR.defaultBlockState());
		int floor = l.floorY(x, z), ceiling = l.ceilingY(x, z), o = -Level1Layout.MIN_Y;
		// cast concrete under the floor and painted block wall over the ceiling: what a sunk or a taller neighbour sees
		for (int y = Level1Layout.LOWEST_FLOOR; y < floor; y++) column[y + o] = Level1Blocks.CONCRETE_PILLAR.defaultBlockState();
		int stair = l.stairs(x, z);
		column[floor + o] = here[0] != null ? Level1PropStates.state(props, here[0], x, 0, z)
				: stair >= 0 ? Level1WorldBlocks.CONCRETE_RAMP.defaultBlockState().setValue(StairBlock.FACING, Direction.from2DDataValue(stair))
				: switch (l.floor(x, z)) {
			case PUDDLE -> l.solid(x, z) ? Level1Blocks.CONCRETE_FLOOR.defaultBlockState() : Level1Blocks.CONCRETE_PUDDLE.defaultBlockState();
			case LINE_X -> Level1Blocks.FLOOR_LINE.defaultBlockState().setValue(AxisBlock.AXIS, Direction.Axis.X);
			case LINE_Z -> Level1Blocks.FLOOR_LINE.defaultBlockState().setValue(AxisBlock.AXIS, Direction.Axis.Z);
			case CONCRETE -> Level1Blocks.CONCRETE_FLOOR.defaultBlockState();
			case FROST -> Level1WorldBlocks.FROSTED_CONCRETE.defaultBlockState();
			case BAY_X -> Level1WorldBlocks.BAY_LINE.defaultBlockState().setValue(AxisBlock.AXIS, Direction.Axis.X);
			case BAY_Z -> Level1WorldBlocks.BAY_LINE.defaultBlockState().setValue(AxisBlock.AXIS, Direction.Axis.Z);
		};
		for (int h = 1; h < here.length; h++) {
			if (here[h] != null) column[floor + h + o] = Level1PropStates.state(props, here[h], x, h, z);
		}
		int water = l.waterY(x, z);
		for (int y = floor + 1; y <= water; y++) {
			if (column[y + o].isAir()) column[y + o] = Blocks.WATER.defaultBlockState();
		}
		BlockState deck = l.corridor(x, z) || l.shape(Level1Layout.district(x), Level1Layout.district(z)) == Level1Layout.Shape.DECK
				? Level1WorldBlocks.DECK_CEILING.defaultBlockState() : Level1Blocks.WAREHOUSE_CEILING.defaultBlockState();
		column[ceiling + o] = deck;
		for (int y = ceiling + 1; y <= Level1Layout.HIGHEST_CEILING; y++) column[y + o] = Level1Blocks.WAREHOUSE_WALL.defaultBlockState();
		return Level1LandmarkBlocks.column(props, x, z, column);
	}

	@Override
	public int getSpawnHeight(LevelHeightAccessor heightAccessor) {
		return Level1Layout.FLOOR_Y + 1;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level1Layout.HIGHEST_CEILING + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		Level1Props p = Level1.props(randomState.seed());
		return new NoiseColumn(Level1Layout.MIN_Y, column(p, p.column(x, z), x, z));
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos, SamplerContext samplerContext) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {
	}

	@Override
	public int getMinY() {
		return Level1Layout.MIN_Y;
	}

	@Override
	public int getGenDepth() {
		return HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}
}
