package com.yeyito.backrooms.world;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * A {@link LevelExits.Finder} for levels whose ways out sit at most one per square cell of a fixed grid (Level 1's
 * freight lift per 48-block district, Level 2's boiler room per 128-block sector): rings of cells out from you, each
 * asked for its exit column.
 */
public final class GridExitFinder implements LevelExits.Finder {
	/** The exit column {x, z} in grid cell (cx, cz), or null when that cell has none. */
	public interface Cell {
		int @Nullable [] exit(long seed, int cx, int cz);
	}

	private final int size, y;
	private final Cell cell;

	public GridExitFinder(int size, int y, Cell cell) {
		this.size = size;
		this.y = y;
		this.cell = cell;
	}

	@Override
	public @Nullable BlockPos nearest(long seed, BlockPos from, int radius) {
		int fx = from.getX(), fz = from.getZ(), cx = Math.floorDiv(fx, size), cz = Math.floorDiv(fz, size);
		long best = Long.MAX_VALUE;
		int[] found = null;
		for (int r = 0; r <= radius / size + 1; r++) {
			long near = (long) Math.max(0, r - 1) * size;
			if (near * near > best) break;
			for (int x = cx - r; x <= cx + r; x++) {
				for (int z = cz - r; z <= cz + r; z++) {
					if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != r) continue;
					int[] e = cell.exit(seed, x, z);
					if (e == null) continue;
					long dx = e[0] - fx, dz = e[1] - fz, d = dx * dx + dz * dz;
					if (d < best) {
						best = d;
						found = e;
					}
				}
			}
		}
		return found == null || best > (long) radius * radius ? null : new BlockPos(found[0], y, found[1]);
	}

	/** Level 1: the freight lift's shaft in its district. */
	public static GridExitFinder level1() {
		Level1Layout[] cache = new Level1Layout[1];
		return new GridExitFinder(Level1Layout.DISTRICT, Level1Layout.FLOOR_Y + 1, (seed, dx, dz) -> {
			Level1Layout l = cache[0];
			if (l == null || l.seed() != seed) cache[0] = l = new Level1Layout(seed);
			return l.lift(dx, dz) ? new int[] {dx * Level1Layout.DISTRICT + Level1Layout.LIFT_CENTRE, dz * Level1Layout.DISTRICT + Level1Layout.LIFT_CENTRE} : null;
		});
	}

	/** Level 2: the boiler room in the middle of every sector, where the Key to the Exit waits. */
	public static GridExitFinder level2() {
		return new GridExitFinder(Level2Layout.SECTOR, Level2Layout.FLOOR_Y + 1, (seed, sx, sz) ->
				new int[] {sx * Level2Layout.SECTOR + Level2Layout.BOILER_MID, sz * Level2Layout.SECTOR + Level2Layout.BOILER_MID});
	}
}
