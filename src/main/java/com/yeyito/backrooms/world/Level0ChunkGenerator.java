package com.yeyito.backrooms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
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

/** Generates Level 0 from {@link Level0Layout} and {@link Level0Props}: carpet, wallpapered walls, a drop ceiling with fluorescent lights, and the odd prop. */
public final class Level0ChunkGenerator extends ChunkGenerator {
	public static final MapCodec<Level0ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, i.stable(Level0ChunkGenerator::new)));

	private static final int HEIGHT = 16;

	private final Holder<Biome> biome;
	private volatile @Nullable Level0Props props;

	public Level0ChunkGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	private Level0Props props(RandomState randomState) {
		Level0Props p = props;
		if (p == null || p.layout().seed() != randomState.seed()) props = p = new Level0Props(new Level0Layout(randomState.seed()));
		return p;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion,
			Set<Holder<Biome>> possibleBiomes) {
		Level0Props l = props(randomState);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				BlockState[] column = column(l, baseX + x, baseZ + z);
				for (int y = 0; y < column.length; y++) {
					BlockState state = column[y];
					if (state.isAir()) continue;
					chunk.setBlockState(pos.set(x, y, z), state);
					oceanFloor.update(x, y, z, state);
					worldSurface.update(x, y, z, state);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/** Block states for y = 0 .. CEILING_Y at one column. */
	private static BlockState[] column(Level0Props props, int x, int z) {
		Level0Layout l = props.layout();
		BlockState[] column = new BlockState[Level0Layout.CEILING_Y + 1];
		column[Level0Layout.FLOOR_Y] = switch (l.floor(x, z)) {
			case SOAKED -> BackroomsBlocks.WET_CARPET.defaultBlockState();
			case PUDDLE -> BackroomsBlocks.MOIST_CARPET_PUDDLE.defaultBlockState();
			case CARPET -> BackroomsBlocks.MOIST_CARPET.defaultBlockState();
		};
		boolean wall = l.wall(x, z);
		Level0Props.Prop[] here = wall ? null : props.column(x, z);
		for (int y = Level0Layout.FLOOR_Y + 1; y < Level0Layout.CEILING_Y; y++) {
			if (wall) {
				column[y] = y == Level0Layout.FLOOR_Y + 1 ? BackroomsBlocks.WALLPAPER_BASEBOARD.defaultBlockState()
						: props.peeling(x, z, y) ? Level0Barriers.PEELING_WALLPAPER.defaultBlockState()
						: BackroomsBlocks.WALLPAPER.defaultBlockState();
			} else {
				column[y] = here[y] == null ? Blocks.AIR.defaultBlockState() : Level0PropStates.state(props, here[y], x, y, z);
			}
		}
		column[Level0Layout.CEILING_Y] = l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT
				? BackroomsBlocks.FLUORESCENT_LIGHT.defaultBlockState().setValue(FluorescentLightBlock.AXIS, Direction.Axis.X)
				: props.brokenTile(x, z) ? Level0Barriers.BROKEN_CEILING_TILE.defaultBlockState()
				: BackroomsBlocks.CEILING_TILE.defaultBlockState();
		return column;
	}

	@Override
	public int getSpawnHeight(LevelHeightAccessor heightAccessor) {
		return Level0Layout.FLOOR_Y + 1;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level0Layout.CEILING_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		BlockState[] states = new BlockState[HEIGHT];
		BlockState[] column = column(props(randomState), x, z);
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
