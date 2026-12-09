package com.yeyito.backrooms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.block.level0.ExitSignBlock;
import com.yeyito.backrooms.block.level0.Level0Fixtures;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.StorageBlock;
import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.GaugePanelBlock;
import com.yeyito.backrooms.block.level2.KeyCageBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.LiftGateBlock;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.PressureDoorBlock;
import com.yeyito.backrooms.block.level2.SteamPipeBlock;
import com.yeyito.backrooms.block.level2.ValveWheelBlock;
import com.yeyito.backrooms.block.level2.WallLampBlock;
import com.yeyito.backrooms.block.level2.WallPipesBlock;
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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.jspecify.annotations.Nullable;

/**
 * Generates Level 2 from {@link Level2Layout}: concrete tunnels with a dark painted band, ceiling pipes, cracked
 * joints, valve standpipes, pressure doors, caged bulbs, crates, the boiler room and the lift landings.
 */
public final class Level2ChunkGenerator extends ChunkGenerator {
	public static final MapCodec<Level2ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, i.stable(Level2ChunkGenerator::new)));

	private static final int MIN_Y = Level2Layout.MIN_Y;
	private static final int HEIGHT = Level2Layout.MAX_Y - Level2Layout.MIN_Y + 1;
	private static final int TOP = Level2Layout.BOILER_TOP;
	private static final Direction[] DIRS = {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};

	private final Holder<Biome> biome;
	private volatile @Nullable Level2Layout layout;

	public Level2ChunkGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	public Level2Layout layout(long seed) {
		Level2Layout l = layout;
		if (l == null || l.seed() != seed) layout = l = Level2.layout(seed);
		return l;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion,
			Set<Holder<Biome>> possibleBiomes) {
		Level2Layout l = layout(randomState.seed());
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int wx = baseX + x, wz = baseZ + z;
				BlockState[] column = column(l, wx, wz);
				for (int i = 0; i < column.length; i++) {
					BlockState state = column[i];
					int y = MIN_Y + i;
					if (state == null || state.isAir()) continue;
					chunk.setBlockState(pos.set(x, y, z), state);
					oceanFloor.update(x, y, z, state);
					worldSurface.update(x, y, z, state);
					if (state.getBlock() instanceof StorageBlock) loot(chunk, l, wx, y, wz);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	private static void loot(ChunkAccess chunk, Level2Layout l, int x, int y, int z) {
		if (Level2Landmarks.of(l).covers(x, z)) {
			String table = Level2LandmarkBlocks.loot(l, x, y, z);
			if (table != null) lootTag(chunk, x, y, z, "backrooms:" + table, Level2Loot.seed(l, x, y, z));
			return;
		}
		int[] s = l.storage(x, z);
		if (s == null) return;
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level0Storage.STORAGE).toString());
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		tag.putString(RandomizableContainer.LOOT_TABLE_TAG, "backrooms:" + Level2Loot.table(s[2]));
		tag.putLong(RandomizableContainer.LOOT_TABLE_SEED_TAG, Level2Loot.seed(l, x, y, z));
		chunk.setBlockEntityNbt(tag);
	}

	private static void lootTag(ChunkAccess chunk, int x, int y, int z, String table, long seed) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level0Storage.STORAGE).toString());
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		tag.putString(RandomizableContainer.LOOT_TABLE_TAG, table);
		tag.putLong(RandomizableContainer.LOOT_TABLE_SEED_TAG, seed);
		chunk.setBlockEntityNbt(tag);
	}

	/**
	 * Block states of one column for y = MIN_Y .. MAX_Y, {@code column[y - MIN_Y]} (null = air): solid subfloor below
	 * y 0, then the tunnel's own column.
	 */
	static BlockState[] column(Level2Layout l, int x, int z) {
		BlockState[] out = new BlockState[HEIGHT];
		BlockState[] t = tunnelColumn(l, x, z);
		for (int y = MIN_Y; y < 0; y++) out[y - MIN_Y] = Level2Blocks.SUBFLOOR.defaultBlockState();
		System.arraycopy(t, 0, out, -MIN_Y, t.length);
		return Level2LandmarkBlocks.column(l, x, z, out);
	}

	/** The tunnels' own blocks, y = 0 .. TOP ({@code c[y]}). */
	private static BlockState[] tunnelColumn(Level2Layout l, int x, int z) {
		BlockState[] c = new BlockState[TOP + 1];
		Level2Layout.Cell cell = l.cell(x, z);
		int F = Level2Layout.FLOOR_Y, C = Level2Layout.CEILING_Y, P = Level2Layout.PIPE_Y;
		c[0] = Level2Blocks.SUBFLOOR.defaultBlockState();
		Level2Layout.Sector s = l.sectorAt(x, z);
		int lx = x - s.originX(), lz = z - s.originZ();
		boolean boilerWall = cell == Level2Layout.Cell.WALL && lx >= Level2Layout.BOILER_MIN && lx <= Level2Layout.BOILER_MAX
				&& lz >= Level2Layout.BOILER_MIN && lz <= Level2Layout.BOILER_MAX;
		if (cell == Level2Layout.Cell.WALL) {
			int top = boilerWall ? TOP : C;
			for (int y = 1; y <= top; y++) c[y] = y == F + 1 ? Level2Blocks.TUNNEL_PAINT.defaultBlockState() : Level2Blocks.TUNNEL_CONCRETE.defaultBlockState();
			c[F] = Level2Blocks.TUNNEL_FLOOR.defaultBlockState();
			int[] pipe = l.pipe(x, z);
			if (pipe != null) c[P] = pipe(l, x, P, z, pipe);
			return c;
		}
		if (cell == Level2Layout.Cell.BOILER) return boiler(l, s, x, z, c);
		c[F] = l.grate(x, z) ? Level2Blocks.FLOOR_GRATE.defaultBlockState() : Level2Blocks.TUNNEL_FLOOR.defaultBlockState();
		c[C] = Level2Blocks.TUNNEL_CEILING.defaultBlockState();
		if (c[F].is(Level2Blocks.FLOOR_GRATE) && (x + z & 1) == 0 && l.roll(3, x, z) < 0.5) c[0] = Level2Blocks.STEAM_PIPE.defaultBlockState()
				.setValue(LineColour.PROPERTY, LineColour.GREY)
				.setValue(SteamPipeBlock.SIDES.get(Direction.EAST), true).setValue(SteamPipeBlock.SIDES.get(Direction.WEST), true);
		if (cell == Level2Layout.Cell.SHAFT) {
			c[F] = Level2Blocks.SUBFLOOR.defaultBlockState();
			return c;
		}
		Level2Layout.Door door = l.door(x, z);
		if (door != null) {
			boolean boilerDoor = door.line() < 0;
			int col = door.alongX() ? z - door.z() + 1 : x - door.x() + 1;
			LineColour colour = boilerDoor ? LineColour.GREY : LineColour.of(s.lines[door.line()].colour);
			for (int y = F + 1; y < C; y++) {
				c[y] = Level2Blocks.PRESSURE_DOOR.defaultBlockState().setValue(PressureDoorBlock.AXIS, door.alongX() ? Direction.Axis.X : Direction.Axis.Z)
						.setValue(PressureDoorBlock.COL, col).setValue(PressureDoorBlock.ROW, y - F - 1).setValue(LineColour.PROPERTY, colour);
			}
			if (boilerWall || boilerDoor) for (int y = C; y <= TOP; y++) c[y] = Level2Blocks.TUNNEL_CONCRETE.defaultBlockState();
			c[C] = Level2Blocks.TUNNEL_CEILING.defaultBlockState();
			return c;
		}
		int[] gate = l.gate(x, z);
		if (gate != null) {
			for (int y = F + 1; y < C; y++) c[y] = Level2Blocks.LIFT_GATE.defaultBlockState()
					.setValue(LiftGateBlock.AXIS, gate[2] == 1 ? Direction.Axis.Z : Direction.Axis.X).setValue(LiftGateBlock.ROW, y - F - 1);
			return c;
		}
		int[] pipe = l.pipe(x, z);
		Level2Layout.Leak leak = l.leak(x, z);
		if (leak != null) {
			c[P] = Level2Blocks.CRACKED_JOINT.defaultBlockState().setValue(CrackedJointBlock.AXIS, leak.alongX() ? Direction.Axis.X : Direction.Axis.Z)
					.setValue(LineColour.LINES, LineColour.of(s.lines[leak.line()].colour));
		} else if (pipe != null) c[P] = pipe(l, x, P, z, pipe);
		Level2Layout.Line valve = l.valve(x, z);
		if (valve != null) {
			LineColour colour = LineColour.of(valve.colour);
			c[P - 1] = Level2Blocks.VALVE_WHEEL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, DIRS[valve.valveFacing])
					.setValue(LineColour.LINES, colour).setValue(ValveWheelBlock.OPEN, valve.startsLive);
			c[P - 2] = Level2Blocks.STEAM_PIPE.defaultBlockState().setValue(LineColour.PROPERTY, colour)
					.setValue(SteamPipeBlock.SIDES.get(Direction.UP), true).setValue(SteamPipeBlock.SIDES.get(Direction.DOWN), true);
		}
		int[] bulb = l.bulb(x, z);
		if (bulb != null && c[P] == null) {
			boolean red = l.kindAt(x, z) == Level2Layout.K_VESTIBULE;
			c[P] = (red ? Level2Blocks.RED_LAMP : Level2Blocks.CAGED_BULB).defaultBlockState()
					.setValue(HorizontalDirectionalBlock.FACING, DIRS[bulb[0]]).setValue(WallLampBlock.LIT, red || bulb[1] == 1);
		}
		int gauge = l.gauge(x, z);
		if (gauge >= 0) c[F + 2] = Level2Blocks.GAUGE_PANEL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, DIRS[gauge]);
		for (int y = F + 2; y <= P; y++) {
			if (c[y] != null) continue;
			int[] sv = l.service(x, y, z);
			if (sv != null) c[y] = service(l, x, y, z, sv);
		}
		int[] storage = l.storage(x, z);
		if (storage != null && c[F + 1] == null) {
			c[F + 1] = storage[0] == 0 ? Level0Storage.WOODEN_CRATE.defaultBlockState()
					: Level0Storage.FILING_CABINET.defaultBlockState().setValue(StorageBlock.FilingCabinet.FACING, DIRS[storage[1]]);
		}
		Direction note = arrivalNote(s, x, z);
		if (note != null && c[F + 1] == null)
			c[F + 1] = com.yeyito.backrooms.block.level0.Level0Exits.LOOSE_NOTE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, note);
		return c;
	}

	/**
	 * The note on the landing's floor, two steps in front of where you arrive (the foundation's note near the arrival):
	 * the way it faces (toward the arrival spot), or null for any other column.
	 */
	static @org.jspecify.annotations.Nullable Direction arrivalNote(Level2Layout.Sector s, int x, int z) {
		int[] spot = s.landingSpot();
		int cx = s.originX() + s.landing % Level2Layout.N * Level2Layout.GRID + 4, cz = s.originZ() + s.landing / Level2Layout.N * Level2Layout.GRID + 4;
		if (x != 2 * cx - spot[0] || z != 2 * cz - spot[1]) return null;
		return Direction.getApproximateNearest(spot[0] - x, 0, spot[1] - z);
	}

	/** Service pipes: capped where the next cell along the wall doesn't carry the same run; brackets every 4, a dial now and then. */
	private static BlockState service(Level2Layout l, int x, int y, int z, int[] sv) {
		Direction f = DIRS[sv[0]];
		Direction a = f.getCounterClockWise(), b = f.getClockWise();
		WallPipesBlock.Kind kind = WallPipesBlock.Kind.values()[sv[1]];
		int along = f.getAxis() == Direction.Axis.Z ? x : z;
		WallPipesBlock.Decor decor = Math.floorMod(along, 4) == 1 ? WallPipesBlock.Decor.BRACKET
				: y == Level2Layout.FLOOR_Y + 2 && kind != WallPipesBlock.Kind.BUNDLE && l.roll(97, x, z) < 0.05 ? WallPipesBlock.Decor.GAUGE
				: WallPipesBlock.Decor.PLAIN;
		return Level2Blocks.WALL_PIPES.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, f).setValue(WallPipesBlock.KIND, kind)
				.setValue(WallPipesBlock.END, WallPipesBlock.End.of(!sameRun(l, x + a.getStepX(), y, z + a.getStepZ(), sv),
						!sameRun(l, x + b.getStepX(), y, z + b.getStepZ(), sv)))
				.setValue(WallPipesBlock.DECOR, decor);
	}

	private static boolean sameRun(Level2Layout l, int x, int y, int z, int[] sv) {
		int[] n = l.service(x, y, z);
		return n != null && n[0] == sv[0] && n[1] == sv[1];
	}

	/** A pipe joined to its neighbours of the same paint; a run that ends turns up into the ceiling. */
	private static BlockState pipe(Level2Layout l, int x, int y, int z, int[] pipe) {
		BlockState s = (pipe[1] == 1 ? Level2Blocks.LARGE_STEAM_PIPE : Level2Blocks.STEAM_PIPE).defaultBlockState()
				.setValue(LineColour.PROPERTY, LineColour.of(pipe[0]));
		int joins = 0;
		for (int d = 0; d < 4; d++) {
			Direction dir = DIRS[d];
			int nx = x + dir.getStepX(), nz = z + dir.getStepZ();
			int[] n = l.pipe(nx, nz);
			boolean join = n != null && n[0] == pipe[0];
			if (!join && pipe[0] != Level2Layout.GREY) {
				Level2Layout.Door door = l.door(nx, nz);
				join = door != null && door.line() >= 0 && l.sectorAt(nx, nz).lines[door.line()].colour == pipe[0];
				if (!join) join = boilerShellAt(l, nx, y, nz);
			}
			if (join) {
				s = s.setValue(SteamPipeBlock.SIDES.get(dir), true);
				joins++;
			}
		}
		Level2Layout.Line valve = l.valve(x, z);
		if (valve != null) s = s.setValue(SteamPipeBlock.SIDES.get(Direction.DOWN), true);
		else if (joins <= 1 && l.cell(x, z) != Level2Layout.Cell.BOILER) s = s.setValue(SteamPipeBlock.SIDES.get(Direction.UP), true);
		return s;
	}

	private static boolean boilerShellAt(Level2Layout l, int x, int y, int z) {
		if (l.cell(x, z) != Level2Layout.Cell.BOILER) return false;
		Level2Layout.Sector s = l.sectorAt(x, z);
		int[] c = Level2Boiler.toCanonical(s, x, z);
		return Level2Boiler.shell(c[0], c[1], y);
	}

	private static BlockState[] boiler(Level2Layout l, Level2Layout.Sector s, int x, int z, BlockState[] c) {
		int[] cc = Level2Boiler.toCanonical(s, x, z);
		int F = Level2Layout.FLOOR_Y;
		c[F] = Level2Boiler.grate(cc[0], cc[1]) ? Level2Blocks.FLOOR_GRATE.defaultBlockState() : Level2Blocks.TUNNEL_FLOOR.defaultBlockState();
		c[TOP] = Level2Blocks.TUNNEL_CEILING.defaultBlockState();
		for (int y = F + 1; y < TOP; y++) {
			Level2Boiler.Part part = Level2Boiler.part(cc[0], cc[1], y);
			Direction west = DIRS[Level2Boiler.facing(s, Level2Layout.WEST)];
			c[y] = switch (part) {
				case SHELL -> Level2Blocks.BOILER_SHELL.defaultBlockState();
				case FIREBOX -> Level2Blocks.FIREBOX.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, west);
				case CAGE -> Level2Blocks.KEY_CAGE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, west);
				case EXIT_DOOR_LOWER, EXIT_DOOR_UPPER -> Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, west)
						.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
						.setValue(DoorBlock.HALF, part == Level2Boiler.Part.EXIT_DOOR_LOWER ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
				case EXIT_SIGN -> Level0Fixtures.EXIT_SIGN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, west).setValue(ExitSignBlock.HANGING, false);
				case RED_LAMP -> Level2Blocks.RED_LAMP.defaultBlockState()
						.setValue(HorizontalDirectionalBlock.FACING, DIRS[Level2Boiler.facing(s, Level2Boiler.redLamp(cc[0], cc[1]))]);
				case FLUE -> Level2Blocks.LARGE_STEAM_PIPE.defaultBlockState().setValue(LineColour.PROPERTY, LineColour.GREY)
						.setValue(SteamPipeBlock.SIDES.get(Direction.UP), true).setValue(SteamPipeBlock.SIDES.get(Direction.DOWN), true);
				case AIR -> null;
			};
		}
		int[] pipe = l.pipe(x, z);
		if (pipe != null && c[Level2Layout.PIPE_Y] == null) c[Level2Layout.PIPE_Y] = pipe(l, x, Level2Layout.PIPE_Y, z, pipe);
		return c;
	}

	@Override
	public int getSpawnHeight(LevelHeightAccessor heightAccessor) {
		return Level2Layout.FLOOR_Y + 1;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		return Level2Layout.CEILING_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		BlockState[] states = new BlockState[HEIGHT];
		BlockState[] column = column(layout(randomState.seed()), x, z);
		for (int i = 0; i < HEIGHT; i++) states[i] = column[i] != null ? column[i] : Blocks.AIR.defaultBlockState();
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
