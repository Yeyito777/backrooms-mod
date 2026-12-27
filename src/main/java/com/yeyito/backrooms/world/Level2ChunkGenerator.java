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
import com.yeyito.backrooms.block.level2.Level2WorldBlocks;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.block.level1.Level1WorldBlocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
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
		Level2Landmarks.Site site = Level2Landmarks.of(l).at(x, z);
		// An outfall runs under two intact tunnels. Any containers there still belong to the tunnels.
		if (site != null && site.kind() != Level2Landmarks.Kind.OUTFALL) {
			String table = Level2LandmarkBlocks.loot(l, x, y, z);
			if (table != null) lootTag(chunk, x, y, z, "backrooms:" + table, Level2Loot.seed(l, x, y, z));
			return;
		}
		int[] s = l.storage(x, z);
		int floor = l.floorY(x, z);
		int shelf = l.manifold(x, z) ? Level2Shapes.MANIFOLD_DECK : floor;
		String table = s != null && y == shelf + 1 ? Level2Loot.table(s[2]) : Level2Details.lootTable(l, x, y - floor, z);
		if (table == null) return;
		CompoundTag tag = new CompoundTag();
		tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Level0Storage.STORAGE).toString());
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		tag.putString(RandomizableContainer.LOOT_TABLE_TAG, "backrooms:" + table);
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

	/** A region's shell: walls, the painted band at FLOOR_Y + 1, floors, ceilings. */
	private record Palette(BlockState wall, BlockState band, BlockState floor, BlockState ceiling) {}

	private static final Palette MAINS = new Palette(Level2Blocks.TUNNEL_CONCRETE.defaultBlockState(), Level2Blocks.TUNNEL_PAINT.defaultBlockState(),
			Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2Blocks.TUNNEL_CEILING.defaultBlockState());
	private static final Palette BRICK = new Palette(Level2WorldBlocks.OLD_BRICK.defaultBlockState(), Level2WorldBlocks.OLD_BRICK.defaultBlockState(),
			Level2WorldBlocks.BRICK_SETTS.defaultBlockState(), Level2WorldBlocks.OLD_BRICK.defaultBlockState());
	private static final Palette SUMPS = new Palette(Level2WorldBlocks.SUMP_CONCRETE.defaultBlockState(), Level2WorldBlocks.SUMP_CONCRETE.defaultBlockState(),
			Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2Blocks.TUNNEL_CEILING.defaultBlockState());
	private static final Palette FURNACE = new Palette(Level2WorldBlocks.SOOTY_CONCRETE.defaultBlockState(), Level2Blocks.TUNNEL_PAINT.defaultBlockState(),
			Level2Blocks.TUNNEL_FLOOR.defaultBlockState(), Level2WorldBlocks.SOOTY_CONCRETE.defaultBlockState());
	private static final Palette COLD = new Palette(Level2WorldBlocks.FROSTED_CONCRETE.defaultBlockState(), Level2Blocks.TUNNEL_PAINT.defaultBlockState(),
			Level2WorldBlocks.FROSTED_FLOOR.defaultBlockState(), Level2WorldBlocks.FROSTED_CEILING.defaultBlockState());

	/** The column's shell: its region's once a little way in (a ragged edge on the border), else the Mains'. */
	private static Palette palette(Level2Layout l, int x, int z) {
		if (l.regionWeight(x, z) + (l.roll(11, x, z) - 0.5) * 0.12 < 0.12) return MAINS;
		return switch (l.region(x, z)) {
			case OLD_BRICK -> BRICK;
			case FLOODED_SUMPS -> SUMPS;
			case FURNACE_WORKS -> FURNACE;
			case COLD_MAINS -> COLD;
			default -> MAINS;
		};
	}

	private static void put(BlockState[] c, int y, @Nullable BlockState s) {
		if (y >= MIN_Y && y <= Level2Layout.MAX_Y) c[y - MIN_Y] = s;
	}

	private static @Nullable BlockState get(BlockState[] c, int y) {
		return y >= MIN_Y && y <= Level2Layout.MAX_Y ? c[y - MIN_Y] : null;
	}

	private static final BlockState WATER = Blocks.WATER.defaultBlockState();

	/**
	 * Block states of one column for y = MIN_Y .. MAX_Y, {@code column[y - MIN_Y]} (null = air): solid shell below the
	 * subfloor (cut by lower runs, pits, trenches and sumps), then the column's tunnel, wall, boiler room or manifold.
	 */
	static BlockState[] column(Level2Layout l, int x, int z) {
		BlockState[] c = shell(l, x, z);
		Level2DetailStates.fill(l, x, z, l.floorY(x, z) - MIN_Y, c);   // the things lane's details, into what's left
		return Level2LandmarkBlocks.column(l, x, z, c);
	}

	/** {@link #column} before the landmarks. */
	private static BlockState[] shell(Level2Layout l, int x, int z) {
		BlockState[] c = new BlockState[HEIGHT];
		Palette pal = palette(l, x, z);
		int F = Level2Layout.FLOOR_Y, C = Level2Layout.CEILING_Y, P = Level2Layout.PIPE_Y;
		put(c, MIN_Y, Level2Blocks.SUBFLOOR.defaultBlockState());
		for (int y = MIN_Y + 1; y < 0; y++) put(c, y, pal.wall);
		put(c, 0, Level2Blocks.SUBFLOOR.defaultBlockState());
		Level2Layout.Run run = l.lowerRun(x, z);
		if (run != null) {
			put(c, Level2Layout.LOWER_FLOOR, Level2Blocks.TUNNEL_FLOOR.defaultBlockState());
			for (int y = Level2Layout.LOWER_FLOOR + 1; y < Level2Layout.LOWER_CEILING; y++) put(c, y, null);
			put(c, Level2Layout.LOWER_CEILING, Level2Blocks.TUNNEL_CEILING.defaultBlockState());
			lowerRun(l, run, x, z, c);
		}
		Level2Layout.Cell cell = l.cell(x, z);
		Level2Layout.Sector s = l.sectorAt(x, z);
		int lx = x - s.originX(), lz = z - s.originZ();
		boolean boilerWall = lx >= Level2Layout.BOILER_MIN && lx <= Level2Layout.BOILER_MAX && lz >= Level2Layout.BOILER_MIN && lz <= Level2Layout.BOILER_MAX;
		int[] m = l.manifoldRect(x, z);
		if (cell == Level2Layout.Cell.BOILER) {
			BlockState[] t = new BlockState[TOP + 1];
			t[0] = Level2Blocks.SUBFLOOR.defaultBlockState();
			boiler(l, s, x, z, t);
			for (int y = 1; y <= TOP; y++) put(c, y, t[y]);
			return c;
		}
		if (cell == Level2Layout.Cell.WALL) {
			int top = boilerWall ? TOP : m != null ? Level2Shapes.MANIFOLD_CEILING + 1 : Level2Shapes.WALL_TOP;
			for (int y = 1; y <= top; y++) put(c, y, y == F + 1 ? pal.band : pal == COLD && y == F + 2 ? Level2WorldBlocks.FROSTED_CONCRETE_LOW.defaultBlockState() : pal.wall);
			put(c, F, pal == MAINS ? Level2Blocks.TUNNEL_FLOOR.defaultBlockState() : pal.wall);
			if (pal == FURNACE && emberVent(l, x, z)) put(c, F + 1, Level2WorldBlocks.EMBER_VENT.defaultBlockState());
			int[] pipe = l.pipe(x, z);
			if (pipe != null) put(c, P, pipe(l, x, P, z, pipe));
			return c;
		}
		if (cell == Level2Layout.Cell.SHAFT) {
			put(c, F, Level2Blocks.SUBFLOOR.defaultBlockState());
			for (int y = F + 1; y < C; y++) put(c, y, null);
			put(c, C, pal.ceiling);
			return c;
		}
		if (m != null && x > m[0] && x < m[2] && z > m[1] && z < m[3]) {
			manifold(l, m, x, z, c, pal);
			return c;
		}

		int f = l.floorY(x, z), ceil = l.ceilingY(x, z), water = l.waterTop(x, z);
		boolean pit = l.pit(x, z), crawl = l.crawl(x, z);
		int hop = l.hop(x, z);
		int bottom = pit ? Level2Shapes.PIT_FLOOR : hop != 0 ? Level2Shapes.TRENCH_FLOOR : f;
		BlockState floor = bottom == F && l.grate(x, z) ? Level2Blocks.FLOOR_GRATE.defaultBlockState() : pal.floor;
		put(c, bottom, floor);
		for (int y = bottom + 1; y < ceil; y++) put(c, y, null);
		if (water != Level2Layout.DRY) for (int y = bottom + 1; y <= water; y++) put(c, y, WATER);
		if (bottom == F && floor.is(Level2Blocks.FLOOR_GRATE) && (x + z & 1) == 0 && l.roll(3, x, z) < 0.5) put(c, 0, Level2Blocks.STEAM_PIPE.defaultBlockState()
				.setValue(LineColour.PROPERTY, LineColour.GREY)
				.setValue(SteamPipeBlock.SIDES.get(Direction.EAST), true).setValue(SteamPipeBlock.SIDES.get(Direction.WEST), true));
		// the ceiling: a crawlspace's slab, an arch's stair, a raised vault
		int arch = l.arch(x, z);
		if (crawl) {
			put(c, ceil, (pal == BRICK ? Level2WorldBlocks.OLD_BRICK_SLAB : Level2WorldBlocks.CONCRETE_SLAB).defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
			for (int y = ceil + 1; y <= C; y++) put(c, y, pal.wall);
		} else if (arch >= 0 && arch < 4) {
			put(c, ceil, Level2WorldBlocks.OLD_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, DIRS[arch]));
		} else put(c, ceil, pal.ceiling);
		// pits: a grating catwalk over the water, railings at its edges; trenches: two pipes to hop
		if (pit && l.catwalk(x, z)) {
			put(c, F, Level2Blocks.FLOOR_GRATE.defaultBlockState());
			int rail = l.railing(x, z);
			if (rail >= 0) put(c, F + 1, Level1WorldBlocks.STEEL_RAILING.defaultBlockState().setValue(AxisBlock.AXIS, rail == 0 ? Direction.Axis.X : Direction.Axis.Z));
		}
		if (hop == 2) {
			int[] sp = l.runSpot(x, z);
			put(c, F, Level2WorldBlocks.RUSTED_MAIN.defaultBlockState().setValue(AxisBlock.AXIS, sp[2] == 1 ? Direction.Axis.Z : Direction.Axis.X));
		}
		int ladder = l.ladder(x, z);
		if (ladder >= 0) {
			for (int y = f + 1; y <= F + 1; y++) put(c, y, Level2WorldBlocks.SERVICE_LADDER.defaultBlockState()
					.setValue(LadderBlock.FACING, DIRS[ladder]).setValue(LadderBlock.WATERLOGGED, water != Level2Layout.DRY && y <= water));
		}

		Level2Layout.Door door = l.door(x, z);
		if (door != null) {
			boolean boilerDoor = door.line() < 0;
			int col = door.alongX() ? z - door.z() + 1 : x - door.x() + 1;
			LineColour colour = boilerDoor ? LineColour.GREY : LineColour.of(s.lines[door.line()].colour);
			for (int y = F + 1; y < C; y++) {
				put(c, y, Level2Blocks.PRESSURE_DOOR.defaultBlockState().setValue(PressureDoorBlock.AXIS, door.alongX() ? Direction.Axis.X : Direction.Axis.Z)
						.setValue(PressureDoorBlock.COL, col).setValue(PressureDoorBlock.ROW, y - F - 1).setValue(LineColour.PROPERTY, colour));
			}
			if (boilerWall || boilerDoor) for (int y = C; y <= TOP; y++) put(c, y, Level2Blocks.TUNNEL_CONCRETE.defaultBlockState());
			put(c, C, Level2Blocks.TUNNEL_CEILING.defaultBlockState());
			return c;
		}
		int[] gate = l.gate(x, z);
		if (gate != null) {
			for (int y = F + 1; y < C; y++) put(c, y, Level2Blocks.LIFT_GATE.defaultBlockState()
					.setValue(LiftGateBlock.AXIS, gate[2] == 1 ? Direction.Axis.Z : Direction.Axis.X).setValue(LiftGateBlock.ROW, y - F - 1));
			return c;
		}
		if (crawl) return c;
		int[] pipe = l.pipe(x, z);
		Level2Layout.Leak leak = l.leak(x, z);
		if (leak != null) {
			put(c, P, Level2Blocks.CRACKED_JOINT.defaultBlockState().setValue(CrackedJointBlock.AXIS, leak.alongX() ? Direction.Axis.X : Direction.Axis.Z)
					.setValue(LineColour.LINES, LineColour.of(s.lines[leak.line()].colour)));
		} else if (pipe != null) put(c, P, pipe(l, x, P, z, pipe));
		// pipes under a high ceiling hang on chains
		if ((leak != null || pipe != null) && ceil > P + 1 && l.valve(x, z) == null && Math.floorMod(pipe != null && pipe[0] != Level2Layout.GREY ? x + z : x * 3 + z, 4) == 1) {
			for (int y = P + 1; y < ceil; y++) put(c, y, Blocks.IRON_CHAIN.defaultBlockState());
		}
		Level2Layout.Line valve = l.valve(x, z);
		if (valve != null) {
			LineColour colour = LineColour.of(valve.colour);
			put(c, P - 1, Level2Blocks.VALVE_WHEEL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, DIRS[valve.valveFacing])
					.setValue(LineColour.LINES, colour).setValue(ValveWheelBlock.OPEN, valve.startsLive));
			put(c, P - 2, Level2Blocks.STEAM_PIPE.defaultBlockState().setValue(LineColour.PROPERTY, colour)
					.setValue(SteamPipeBlock.SIDES.get(Direction.UP), true).setValue(SteamPipeBlock.SIDES.get(Direction.DOWN), true));
		}
		int[] bulb = l.bulb(x, z);
		if (bulb != null && get(c, P) == null) put(c, P, lamp(l, x, z, bulb, pal));
		int gauge = l.gauge(x, z);
		if (gauge >= 0) put(c, F + 2, Level2Blocks.GAUGE_PANEL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, DIRS[gauge]));
		if (!pit && hop == 0 && ladder < 0) {
			for (int y = F + 2; y <= P; y++) {
				if (get(c, y) != null) continue;
				int[] sv = l.service(x, y, z);
				if (sv != null) put(c, y, service(l, x, y, z, sv));
			}
		}
		if (pal == COLD && ceil - 1 > f + 2 && get(c, ceil - 1) == null && l.roll(15, x, z) < 0.22) put(c, ceil - 1, Level2WorldBlocks.ICICLES.defaultBlockState());
		int[] storage = l.storage(x, z);
		if (storage != null && get(c, f + 1) == null || storage != null && water == F) {
			put(c, f + 1, storage[0] == 0 ? Level0Storage.WOODEN_CRATE.defaultBlockState()
					: Level0Storage.FILING_CABINET.defaultBlockState().setValue(StorageBlock.FilingCabinet.FACING, DIRS[storage[1]]));
		}
		Direction note = arrivalNote(s, x, z);
		if (note != null && get(c, F + 1) == null)
			put(c, F + 1, com.yeyito.backrooms.block.level0.Level0Exits.LOOSE_NOTE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, note));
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

	/** A wall bulb, as its region lights it: gas lamps in Old brick (fewer lit), more bulbs lit in the Cold mains. */
	private static BlockState lamp(Level2Layout l, int x, int z, int[] bulb, Palette pal) {
		boolean red = l.kindAt(x, z) == Level2Layout.K_VESTIBULE;
		boolean lit = red || bulb[1] == 1;
		if (pal == BRICK && !red) {
			return Level2WorldBlocks.GAS_LAMP.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, DIRS[bulb[0]])
					.setValue(WallLampBlock.LIT, gasLampLit(l, x, z));
		}
		if (pal == COLD && !lit && l.roll(12, x, z) < 0.6) lit = true;
		return (red ? Level2Blocks.RED_LAMP : Level2Blocks.CAGED_BULB).defaultBlockState()
				.setValue(HorizontalDirectionalBlock.FACING, DIRS[bulb[0]]).setValue(WallLampBlock.LIT, lit);
	}

	/** Whether Old brick's gas lamp at bulb column (x, z) burns: about half of them, each a warm pool, dark between. */
	public static boolean gasLampLit(Level2Layout l, int x, int z) {
		int[] bulb = l.bulb(x, z);
		return bulb != null && bulb[1] == 1 && l.roll(12, x, z) < 0.8;
	}

	/** Furnace works: a glowing vent low in a wall facing a tunnel, now and then. */
	private static boolean emberVent(Level2Layout l, int x, int z) {
		if (l.roll(13, x, z) > 0.09) return false;
		for (Direction d : DIRS) {
			int nx = x + d.getStepX(), nz = z + d.getStepZ();
			if (l.cell(nx, nz) == Level2Layout.Cell.TUNNEL && l.floorY(nx, nz) == Level2Layout.FLOOR_Y && !l.crawl(nx, nz)) return true;
		}
		return false;
	}

	/** A lower run: bare concrete, a dim bulb at its middle, grey pipe along its ceiling. */
	private static void lowerRun(Level2Layout l, Level2Layout.Run run, int x, int z, BlockState[] c) {
		int along = run.alongX() ? x : z, across = run.alongX() ? z - run.az() : x - run.ax();
		int a0 = run.alongX() ? Math.min(run.ax(), run.bx()) : Math.min(run.az(), run.bz());
		int a1 = run.alongX() ? Math.max(run.ax(), run.bx()) : Math.max(run.az(), run.bz());
		int top = Level2Layout.LOWER_CEILING - 1;
		if (across == 0 && along > a0 && along < a1) {
			Direction a = run.alongX() ? Direction.EAST : Direction.SOUTH;
			put(c, top, Level2Blocks.STEAM_PIPE.defaultBlockState().setValue(LineColour.PROPERTY, LineColour.GREY)
					.setValue(SteamPipeBlock.SIDES.get(a), along + 1 < a1).setValue(SteamPipeBlock.SIDES.get(a.getOpposite()), along - 1 > a0)
					.setValue(SteamPipeBlock.SIDES.get(Direction.UP), along - 1 == a0 || along + 1 == a1));
		}
		if (Math.abs(across) == 1 && along == (a0 + a1) / 2) {
			Direction face = run.alongX() ? (across > 0 ? Direction.NORTH : Direction.SOUTH) : (across > 0 ? Direction.WEST : Direction.EAST);
			put(c, top, Level2Blocks.CAGED_BULB.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, face).setValue(WallLampBlock.LIT, true));
		}
	}

	// ---- the manifold ----

	/**
	 * Inside the manifold (its rectangle less the wall ring): open from the floor to MANIFOLD_CEILING. A catwalk at
	 * MANIFOLD_DECK runs round the walls and once across the middle, railings on its open edges, two ladders up; grey pipes
	 * cross at every height on both axes (low ones under the deck, high ones over the heads of anyone on it), risers stand
	 * floor to ceiling; caged bulbs on the walls low and high, a crate up on the deck.
	 */
	private static void manifold(Level2Layout l, int[] m, int x, int z, BlockState[] c, Palette pal) {
		int F = Level2Layout.FLOOR_Y, top = Level2Shapes.MANIFOLD_CEILING, deck = Level2Shapes.MANIFOLD_DECK;
		int u = x - m[0], v = z - m[1], wu = m[2] - m[0], wv = m[3] - m[1];
		put(c, F, l.grate(x, z) ? Level2Blocks.FLOOR_GRATE.defaultBlockState() : pal.floor);
		for (int y = F + 1; y < top; y++) put(c, y, null);
		put(c, top, pal.ceiling);
		int ladder = manifoldLadder(l, m, x, z);
		boolean onDeck = manifoldDeck(u, v, wu, wv);
		if (onDeck && ladder < 0) {
			put(c, deck, Level2Blocks.FLOOR_GRATE.defaultBlockState());
			boolean hx = inside(u - 1, v, wu, wv) && !manifoldDeck(u - 1, v, wu, wv) || inside(u + 1, v, wu, wv) && !manifoldDeck(u + 1, v, wu, wv);
			boolean hz = inside(u, v - 1, wu, wv) && !manifoldDeck(u, v - 1, wu, wv) || inside(u, v + 1, wu, wv) && !manifoldDeck(u, v + 1, wu, wv);
			if (hz != hx) put(c, deck + 1, Level1WorldBlocks.STEEL_RAILING.defaultBlockState().setValue(AxisBlock.AXIS, hz ? Direction.Axis.X : Direction.Axis.Z));
		}
		if (ladder >= 0) for (int y = F + 1; y <= deck + 1; y++) put(c, y, Level2WorldBlocks.SERVICE_LADDER.defaultBlockState().setValue(LadderBlock.FACING, DIRS[ladder]));
		if (u == wu - 2 && v == wv - 2) put(c, deck + 1, Level0Storage.WOODEN_CRATE.defaultBlockState());
		// pipes: runs along x at fixed v, along z at fixed u, each at its own height
		int[][] xRuns = {{6, 4, 0}, {15, 4, 1}, {9, 9, 1}, {17, 9, 0}, {4, 12, 0}, {12, 12, 1}, {19, 12, 0}, {7, 15, 1}, {15, 15, 0}};
		int[][] zRuns = {{8, 5, 1}, {16, 5, 0}, {6, 10, 0}, {13, 10, 1}, {19, 10, 0}, {10, 13, 0}, {17, 13, 1}};
		for (int[] r : xRuns) if (v == r[0] && ladder < 0) put(c, r[1], runPipe(r[2] == 1, Direction.Axis.X));
		for (int[] r : zRuns) if (u == r[0] && ladder < 0) put(c, r[1], runPipe(r[2] == 1, Direction.Axis.Z));
		int[][] risers = {{7, 8}, {15, 14}, {11, 18}, {18, 10}};
		for (int[] r : risers) {
			if (u != r[0] || v != r[1]) continue;
			for (int y = F + 1; y < top; y++) put(c, y, Level2Blocks.LARGE_STEAM_PIPE.defaultBlockState().setValue(LineColour.PROPERTY, LineColour.GREY)
					.setValue(SteamPipeBlock.SIDES.get(Direction.UP), true).setValue(SteamPipeBlock.SIDES.get(Direction.DOWN), true));
		}
		// bulbs on the walls: low every 6, high every 6 offset
		for (Direction d : DIRS) {
			boolean wall = d == Direction.WEST && u == 1 || d == Direction.EAST && u == wu - 1 || d == Direction.NORTH && v == 1 || d == Direction.SOUTH && v == wv - 1;
			if (!wall) continue;
			int along = d.getAxis() == Direction.Axis.X ? v : u;
			if (Math.floorMod(along, 6) == 3 && get(c, F + 3) == null && ladder < 0) put(c, F + 3, Level2Blocks.CAGED_BULB.defaultBlockState()
					.setValue(HorizontalDirectionalBlock.FACING, d.getOpposite()).setValue(WallLampBlock.LIT, l.roll(14, x, z) < 0.6));
			if (Math.floorMod(along, 6) == 0 && get(c, deck + 4) == null) put(c, deck + 4, Level2Blocks.CAGED_BULB.defaultBlockState()
					.setValue(HorizontalDirectionalBlock.FACING, d.getOpposite()).setValue(WallLampBlock.LIT, true));
		}
	}

	private static boolean inside(int u, int v, int wu, int wv) {
		return u > 0 && v > 0 && u < wu && v < wv;
	}

	/** The manifold's catwalk: three wide along each wall, and across the middle along x. */
	private static boolean manifoldDeck(int u, int v, int wu, int wv) {
		if (!inside(u, v, wu, wv)) return false;
		if (u <= 3 || u >= wu - 3 || v <= 3 || v >= wv - 3) return true;
		return Math.abs(v - wv / 2) <= 1;
	}

	/** The manifold's two ladders up to the deck, on the west and east walls at the cross walk: facing, or -1. */
	private static int manifoldLadder(Level2Layout l, int[] m, int x, int z) {
		boolean west = x == m[0] + 1;
		if (!west && x != m[2] - 1) return -1;
		int middle = m[1] + (m[3] - m[1]) / 2;
		// A tunnel through this wall starts at the middle. Step one block north onto solid backing.
		if (l.open(west ? m[0] : m[2], middle)) middle--;
		if (z != middle) return -1;
		return west ? Level2Layout.EAST : Level2Layout.WEST;
	}

	private static BlockState runPipe(boolean large, Direction.Axis axis) {
		Direction a = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
		return (large ? Level2Blocks.LARGE_STEAM_PIPE : Level2Blocks.STEAM_PIPE).defaultBlockState().setValue(LineColour.PROPERTY, LineColour.GREY)
				.setValue(SteamPipeBlock.SIDES.get(a), true).setValue(SteamPipeBlock.SIDES.get(a.getOpposite()), true);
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
