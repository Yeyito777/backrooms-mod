package com.yeyito.backrooms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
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

	private static final int HEIGHT = 16;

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
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int wx = baseX + x, wz = baseZ + z;
				Level1Props.Prop[] here = props.column(wx, wz);
				BlockState[] column = column(props, here, wx, wz);
				for (int y = 0; y < column.length; y++) {
					BlockState state = column[y];
					if (state.isAir()) continue;
					chunk.setBlockState(pos.set(x, y, z), state);
					oceanFloor.update(x, y, z, state);
					worldSurface.update(x, y, z, state);
					if (state.is(Level1Blocks.LIFT_CALL)) controller(chunk, wx, y, wz);
					else if (y < here.length && here[y] != null && state.hasBlockEntity()) loot(chunk, props.layout(), here[y], wx, y, wz);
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

	private static void loot(ChunkAccess chunk, Level1Layout l, Level1Props.Prop prop, int x, int y, int z) {
		Level1Loot.Table table = Level1Loot.table(l, prop, x, y, z);
		if (table == null) return;
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level0Storage.STORAGE).toString());
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		tag.putString(RandomizableContainer.LOOT_TABLE_TAG, table.key.identifier().toString());
		tag.putLong(RandomizableContainer.LOOT_TABLE_SEED_TAG, Level1Loot.seed(l, x, y, z));
		chunk.setBlockEntityNbt(tag);
	}

	/** Block states for y = 0 .. CEILING_Y of one column. */
	static BlockState[] column(Level1Props props, Level1Props.Prop[] here, int x, int z) {
		Level1Layout l = props.layout();
		BlockState[] column = new BlockState[Level1Layout.CEILING_Y + 1];
		column[Level1Layout.FLOOR_Y] = here[0] != null ? Level1PropStates.state(props, here[0], x, 0, z) : switch (l.floor(x, z)) {
			case PUDDLE -> l.solid(x, z) ? Level1Blocks.CONCRETE_FLOOR.defaultBlockState() : Level1Blocks.CONCRETE_PUDDLE.defaultBlockState();
			case LINE_X -> Level1Blocks.FLOOR_LINE.defaultBlockState().setValue(AxisBlock.AXIS, Direction.Axis.X);
			case LINE_Z -> Level1Blocks.FLOOR_LINE.defaultBlockState().setValue(AxisBlock.AXIS, Direction.Axis.Z);
			case CONCRETE -> Level1Blocks.CONCRETE_FLOOR.defaultBlockState();
		};
		for (int y = Level1Layout.FLOOR_Y + 1; y < Level1Layout.CEILING_Y; y++) {
			column[y] = here[y] == null ? Blocks.AIR.defaultBlockState() : Level1PropStates.state(props, here[y], x, y, z);
		}
		column[Level1Layout.CEILING_Y] = Level1Blocks.WAREHOUSE_CEILING.defaultBlockState();
		return column;
	}

	@Override
	public int getSpawnHeight(LevelHeightAccessor heightAccessor) {
		return Level1Layout.FLOOR_Y + 1;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level1Layout.CEILING_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		BlockState[] states = new BlockState[HEIGHT];
		Level1Props p = Level1.props(randomState.seed());
		BlockState[] column = column(p, p.column(x, z), x, z);
		for (int y = 0; y < HEIGHT; y++) states[y] = y < column.length ? column[y] : Blocks.AIR.defaultBlockState();
		return new NoiseColumn(0, states);
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos, SamplerContext samplerContext) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {
	}

	@Override
	public int getMinY() {
		return 0;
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
