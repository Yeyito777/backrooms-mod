package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.block.level0.Level0RegionBlocks;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The room a Vacancy takes: one cell of Level 0's lattice ({@link Level0Layout#room}), checked block by block in the
 * world. Interior {@code x0..x1, z0..z1} inclusive, open from {@code floor + 1} to {@code floor + 4} under a ceiling
 * at {@code floor + 5}; the ring around it is wall or open doorway, nothing else.
 *
 * <p>It qualifies when it is a plain room: 5 to 13 blocks each way, flat, the standard height, empty (nothing to bump
 * into: outlets and vents are fine, desks and crates are not), walled in wallpaper (no windows or thin walls), at most {@link #MAX_OPENINGS} open columns in its ring
 * (doorways, not missing walls), and at least two ceiling lights.
 */
public record VacancyRoom(int x0, int z0, int x1, int z1, int floor, List<BlockPos> openings, List<BlockPos> lights) {
	public static final int MIN = 5, MAX = 13, HEIGHT = 4, MAX_OPENINGS = 8;

	public int width() { return x1 - x0 + 1; }
	public int depth() { return z1 - z0 + 1; }

	public boolean inside(double x, double z) {
		return x >= x0 && x < x1 + 1 && z >= z0 && z < z1 + 1;
	}

	/** The room holding column (x, z) if it qualifies; null otherwise (or when any of it isn't loaded). */
	public static @Nullable VacancyRoom at(ServerLevel level, Level0Layout layout, int x, int z) {
		return check(level, layout, x, z) instanceof VacancyRoom r ? r : null;
	}

	/** Why the room at (x, z) doesn't qualify, or "ok" (QA). */
	public static String why(ServerLevel level, Level0Layout layout, int x, int z) {
		return check(level, layout, x, z) instanceof String s ? s : "ok";
	}

	private static Object check(ServerLevel level, Level0Layout layout, int x, int z) {
		int[] r = layout.room(x, z);
		if (r == null) return "on the lattice";
		int x0 = r[0] + 1, x1 = r[0] + r[1] - 1, z0 = r[2] + 1, z1 = r[2] + r[3] - 1;
		int w = x1 - x0 + 1, d = z1 - z0 + 1;
		if (w < MIN || d < MIN || w > MAX || d > MAX) return "size";
		if (!level.isLoaded(new BlockPos(x0 - 1, 0, z0 - 1)) || !level.isLoaded(new BlockPos(x1 + 1, 0, z1 + 1))
				|| !level.isLoaded(new BlockPos(x0 - 1, 0, z1 + 1)) || !level.isLoaded(new BlockPos(x1 + 1, 0, z0 - 1))) return "not loaded";
		int floor = layout.floorY(x0, z0);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		List<BlockPos> lights = new ArrayList<>();
		for (int i = x0; i <= x1; i++) {
			for (int j = z0; j <= z1; j++) {
				if (layout.floorY(i, j) != floor || layout.ceilingY(i, j) != floor + HEIGHT + 1 || layout.step(i, j)) return "uneven floor or height";
				if (level.getBlockState(p.set(i, floor, j)).isAir()) return "no floor";
				for (int y = floor + 1; y <= floor + HEIGHT; y++) if (!clear(level, p.set(i, y, j))) return "not empty";
				BlockState c = level.getBlockState(p.set(i, floor + HEIGHT + 1, j));
				if (c.is(BackroomsBlocks.FLUORESCENT_LIGHT)) lights.add(p.immutable());
				else if (!ceiling(c)) return "odd ceiling";
			}
		}
		if (lights.size() < 2) return "under two lights";
		List<BlockPos> openings = new ArrayList<>();
		for (int[] c : ring(x0, z0, x1, z1)) {
			int walls = 0, air = 0;
			for (int y = floor + 1; y <= floor + HEIGHT; y++) {
				BlockState s = level.getBlockState(p.set(c[0], y, c[1]));
				if (clear(level, p)) air++;
				else if (wall(s)) walls++;
				else return "odd wall block";
			}
			if (walls == HEIGHT) continue;
			if (air != HEIGHT || level.getBlockState(p.set(c[0], floor, c[1])).isAir()) return "part-open wall column";
			openings.add(new BlockPos(c[0], floor, c[1]));
		}
		if (openings.size() > MAX_OPENINGS) return "too many openings";
		return new VacancyRoom(x0, z0, x1, z1, floor, List.copyOf(openings), List.copyOf(lights));
	}

	/** Open, or a fixture with nothing to bump into (an outlet, a vent) and no block entity: walls may come in over it. */
	static boolean clear(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		return s.isAir() || (s.getCollisionShape(level, p).isEmpty() && !s.hasBlockEntity() && s.getFluidState().isEmpty());
	}

	/** The columns around the interior, corners included. */
	static List<int[]> ring(int x0, int z0, int x1, int z1) {
		List<int[]> out = new ArrayList<>();
		for (int i = x0 - 1; i <= x1 + 1; i++) {
			out.add(new int[] {i, z0 - 1});
			out.add(new int[] {i, z1 + 1});
		}
		for (int j = z0; j <= z1; j++) {
			out.add(new int[] {x0 - 1, j});
			out.add(new int[] {x1 + 1, j});
		}
		return out;
	}

	/** Level 0 wall blocks a Vacancy can live in (and its heart can open). */
	public static boolean wall(BlockState s) {
		return s.is(BackroomsBlocks.WALLPAPER) || s.is(BackroomsBlocks.WALLPAPER_BASEBOARD) || s.is(Level0Barriers.PEELING_WALLPAPER)
				|| s.is(Level0RegionBlocks.WORN_WALLPAPER);
	}

	static boolean ceiling(BlockState s) {
		return s.is(BackroomsBlocks.CEILING_TILE) || s.is(Level0Barriers.BROKEN_CEILING_TILE) || s.is(Level0Barriers.MISSING_CEILING_TILE)
				|| s.is(Level0RegionBlocks.LEAKING_CEILING_TILE);
	}

	/** The wall block for height {@code y} of a column standing on {@code floor}: baseboard at the bottom, wallpaper above. */
	static BlockState wallAt(int floor, int y) {
		return (y == floor + 1 ? BackroomsBlocks.WALLPAPER_BASEBOARD : BackroomsBlocks.WALLPAPER).defaultBlockState();
	}

	/** What the dressing turns a block into, or null to leave it: lights lit and steady, tiles whole, carpet dry, walls clean. */
	static @Nullable BlockState dressed(BlockState s, int floor, int y) {
		if (s.is(BackroomsBlocks.FLUORESCENT_LIGHT)) {
			BlockState lit = s.setValue(FluorescentLightBlock.LIT, true).setValue(FluorescentLightBlock.FLICKER, 0)
					.setValue(FluorescentLightBlock.TUBE, FluorescentLightBlock.Tube.NEW);
			return lit == s ? null : lit;
		}
		if (s.is(Level0Barriers.BROKEN_CEILING_TILE) || s.is(Level0Barriers.MISSING_CEILING_TILE) || s.is(Level0RegionBlocks.LEAKING_CEILING_TILE))
			return BackroomsBlocks.CEILING_TILE.defaultBlockState();
		if (s.is(BackroomsBlocks.WET_CARPET) || s.is(BackroomsBlocks.MOIST_CARPET_PUDDLE)) return BackroomsBlocks.MOIST_CARPET.defaultBlockState();
		if (s.is(Level0Barriers.PEELING_WALLPAPER) || s.is(Level0RegionBlocks.WORN_WALLPAPER)) return wallAt(floor, y);
		return null;
	}

	/** The light turned off: dark tube, no flicker. */
	static BlockState dark(BlockState light) {
		return light.setValue(FluorescentLightBlock.LIT, false).setValue(FluorescentLightBlock.FLICKER, 0)
				.setValue(FluorescentLightBlock.TUBE, FluorescentLightBlock.Tube.DEAD);
	}

	static final int UPDATE = Block.UPDATE_ALL;
}
