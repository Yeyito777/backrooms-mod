package com.yeyito.backrooms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.block.level0.InteriorWindowBlock;
import com.yeyito.backrooms.block.level0.Level0Exits;
import com.yeyito.backrooms.block.level0.Level0RegionBlocks;
import com.yeyito.backrooms.block.level0.WetCarpetBlock;
import com.yeyito.backrooms.block.level0.WornWallpaperBlock;
import com.yeyito.backrooms.block.level0.Level0Shapes;
import com.yeyito.backrooms.block.level0.ThinWallBlock;
import com.yeyito.backrooms.block.level0.LooseNoteBlock;
import com.yeyito.backrooms.block.level0.Level0Storage;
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

/** Generates Level 0 from {@link Level0Layout} and {@link Level0Props}: carpet, wallpapered walls, a drop ceiling with fluorescent lights, and the odd prop. */
public final class Level0ChunkGenerator extends ChunkGenerator {
	public static final MapCodec<Level0ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, i.stable(Level0ChunkGenerator::new)));

	/** The dimension is 48 high from y -32: Level 0's floor is at y 0 and nothing generates below it but a stairwell landmark. */
	private static final int MIN_Y = -32, HEIGHT = 48;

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
				int wx = baseX + x, wz = baseZ + z;
				Level0Props.Prop[] here = l.layout().wall(wx, wz) ? null : l.column(wx, wz);
				BlockState[] column = column(l, here, wx, wz);
				for (int y = 0; y < column.length; y++) {
					BlockState state = column[y];
					if (state.isAir()) continue;
					chunk.setBlockState(pos.set(x, y, z), state);
					oceanFloor.update(x, y, z, state);
					worldSurface.update(x, y, z, state);
					if (!state.hasBlockEntity()) continue;
					Level0Loot.Table table = Level0LandmarkBlocks.loot(l, wx, y, wz);
					if (table == null && here != null && y < here.length && here[y] != null) table = Level0Loot.table(l.layout(), here[y].kind(), wx, y, wz);
					if (table != null) loot(chunk, l.layout(), table, wx, y, wz);
				}
				BlockState[] below = Level0LandmarkBlocks.below(l, wx, wz); // a landmark that goes under the floor
				if (below != null) for (int i = 0; i < below.length; i++) if (below[i] != null) chunk.setBlockState(pos.set(x, MIN_Y + i, z), below[i]);
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/** Leaves the container's loot table for the block entity the chunk creates from it. */
	private static void loot(ChunkAccess chunk, Level0Layout l, Level0Loot.Table table, int x, int y, int z) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level0Storage.STORAGE).toString());
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		tag.putString(RandomizableContainer.LOOT_TABLE_TAG, table.key.identifier().toString());
		tag.putLong(RandomizableContainer.LOOT_TABLE_SEED_TAG, Level0Loot.seed(l, x, y, z));
		chunk.setBlockEntityNbt(tag);
	}

	/**
	 * Block states for y = 0 .. the column's top ({@code here}: its props, null for a wall). Heights come from the
	 * layout per column: the floor block at floorY (with the same block under it down to 0; a carpet step on it where
	 * floor levels meet), open space or wall up to the ceiling block at ceilingY. Over an opening into a taller room,
	 * wallpaper (a lintel) fills from the ceiling up to the column's top, capped with a tile. Walls may carry a window.
	 */
	private static BlockState[] column(Level0Props props, Level0Props.Prop @Nullable [] here, int x, int z) {
		Level0Layout l = props.layout();
		Level0Layout.Shape shape = l.shape(x, z);
		int floor = shape.floor(), ceil = shape.ceiling(), top = shape.top();
		BlockState[] column = new BlockState[top + 1];
		Level0Regions regions = props.regions();
		BlockState carpet = switch (l.floor(x, z)) {
			case STANDING -> BackroomsBlocks.WET_CARPET.defaultBlockState().setValue(WetCarpetBlock.STANDING, true);
			case SOAKED -> BackroomsBlocks.WET_CARPET.defaultBlockState();
			case PUDDLE -> BackroomsBlocks.MOIST_CARPET_PUDDLE.defaultBlockState();
			case CARPET -> regions.officeCarpet(x, z) ? Level0RegionBlocks.OFFICE_CARPET.defaultBlockState() : BackroomsBlocks.MOIST_CARPET.defaultBlockState();
		};
		for (int y = 0; y < floor; y++) column[y] = BackroomsBlocks.MOIST_CARPET.defaultBlockState();
		column[floor] = carpet;
		boolean wall = shape.wall(), thin = wall && props.thin(x, z);
		int[] window = wall && !thin ? l.window(x, z) : null;
		for (int y = floor + 1; y < ceil; y++) {
			if (thin) {
				column[y] = Level0Exits.THIN_WALL.defaultBlockState().setValue(ThinWallBlock.BASE, y == floor + 1);
			} else if (window != null && y >= window[0] && y <= window[0] + 1) {
				column[y] = window(l, window, x, y, z);
			} else if (wall) {
				column[y] = y == floor + 1 ? BackroomsBlocks.WALLPAPER_BASEBOARD.defaultBlockState()
						: props.peeling(x, z, y) ? Level0Barriers.PEELING_WALLPAPER.defaultBlockState()
						: regions.wornWall(x, z, y) ? Level0RegionBlocks.WORN_WALLPAPER.defaultBlockState().setValue(WornWallpaperBlock.DAMP, y == floor + 2)
						: BackroomsBlocks.WALLPAPER.defaultBlockState();
			} else if (y == floor + 1 && shape.step()) {
				column[y] = Level0Shapes.CARPET_STEP.defaultBlockState();
			} else {
				column[y] = y >= here.length || here[y] == null ? Blocks.AIR.defaultBlockState() : Level0PropStates.state(props, here[y], x, y, z);
			}
		}
		if (!wall && floor + 1 < ceil && column[floor + 1].isAir()) {
			int note = props.looseNote(x, z);
			if (note >= 0) column[floor + 1] = Level0Exits.LOOSE_NOTE.defaultBlockState().setValue(LooseNoteBlock.FACING, Direction.from2DDataValue(note));
		}
		for (int y = ceil; y < top; y++) column[y] = BackroomsBlocks.WALLPAPER.defaultBlockState();
		column[top] = top > ceil ? BackroomsBlocks.CEILING_TILE.defaultBlockState()
				: l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT
				? FluorescentLightBlock.generated(l, x, z)
				: props.missingTile(x, z) ? Level0Barriers.MISSING_CEILING_TILE.defaultBlockState()
				: props.brokenTile(x, z) ? Level0Barriers.BROKEN_CEILING_TILE.defaultBlockState()
				: regions.leaking(x, z) ? Level0RegionBlocks.LEAKING_CEILING_TILE.defaultBlockState()
				: BackroomsBlocks.CEILING_TILE.defaultBlockState();
		return Level0LandmarkBlocks.column(props, x, z, column);
	}

	/** A window block, joined to the window blocks around it in the same wall. */
	private static BlockState window(Level0Layout l, int[] window, int x, int y, int z) {
		boolean alongZ = window[1] == 0;
		int dx = alongZ ? 0 : 1, dz = alongZ ? 1 : 0;
		int[] lo = l.wall(x - dx, z - dz) ? l.window(x - dx, z - dz) : null, hi = l.wall(x + dx, z + dz) ? l.window(x + dx, z + dz) : null;
		return ((InteriorWindowBlock) Level0Shapes.INTERIOR_WINDOW).joined(alongZ ? Direction.Axis.Z : Direction.Axis.X,
				y < window[0] + 1, y > window[0], lo != null && lo[0] == window[0], hi != null && hi[0] == window[0]);
	}

	@Override
	public int getSpawnHeight(LevelHeightAccessor heightAccessor) {
		return Level0Layout.FLOOR_Y + 1;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return props(randomState).layout().topY(x, z) + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		BlockState[] states = new BlockState[HEIGHT];
		Level0Props p = props(randomState);
		BlockState[] column = column(p, p.layout().wall(x, z) ? null : p.column(x, z), x, z);
		for (int i = 0; i < HEIGHT; i++) {
			int y = MIN_Y + i;
			states[i] = y >= 0 && y < column.length ? column[y] : Blocks.AIR.defaultBlockState();
		}
		return new NoiseColumn(MIN_Y, states);
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos, SamplerContext samplerContext) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {
	}

	@Override
	public int getMinY() {
		return MIN_Y;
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
