package com.yeyito.backrooms.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * Level 0's ways out, read off the layout (no world access, safe off-thread): thin walls ({@link Level0Props#thin}),
 * locked doors with an exit sign hanging within 3 blocks (what a keycard opens, LockedDoorBlock.signedExit), and the
 * stairwell landmark's well. Each 16 x 16 cell's walls and doors are worked out once and kept.
 */
public final class Level0ExitFinder implements LevelExits.Finder {
	private static final int CELL = 16, MAX_CELLS = 40_000;
	private volatile @Nullable Level0Props props;
	private final Map<Long, int[]> cells = new ConcurrentHashMap<>();

	@Override
	public @Nullable BlockPos nearest(long seed, BlockPos from, int radius) {
		Level0Props p = props(seed);
		int fx = from.getX(), fz = from.getZ();
		int cx = Math.floorDiv(fx, CELL), cz = Math.floorDiv(fz, CELL), rings = radius / CELL + 1;
		long best = Long.MAX_VALUE;
		int bx = 0, bz = 0;
		for (int r = 0; r <= rings; r++) {
			// every cell of ring r is at least (r - 1) * CELL away: stop once that can't beat the best
			long near = (long) Math.max(0, r - 1) * CELL;
			if (near * near > best) break;
			for (int x = cx - r; x <= cx + r; x++) {
				for (int z = cz - r; z <= cz + r; z++) {
					if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != r) continue;
					int[] exits = cell(p, x, z);
					for (int j = 0; j < exits.length; j += 2) {
						long dx = exits[j] - fx, dz = exits[j + 1] - fz, d = dx * dx + dz * dz;
						if (d < best) {
							best = d;
							bx = exits[j];
							bz = exits[j + 1];
						}
					}
				}
			}
		}
		int[] well = stairwell(p, fx, fz, radius);
		if (well != null) {
			long dx = well[0] - fx, dz = well[1] - fz;
			if (dx * dx + dz * dz < best) return new BlockPos(well[0], Level0Landmarks.STAIRWELL_BOTTOM + 1, well[1]);
		}
		if (best > (long) radius * radius) return null;
		return new BlockPos(bx, p.layout().floorY(bx, bz) + 1, bz);
	}

	private Level0Props props(long seed) {
		Level0Props p = props;
		if (p == null || p.layout().seed() != seed) {
			props = p = new Level0Props(new Level0Layout(seed));
			cells.clear();
		}
		return p;
	}

	/** Exits in cell (x, z) as {x0, z0, x1, z1, ...}. */
	int[] cell(Level0Props p, int x, int z) {
		long key = (long) x << 32 | (z & 0xFFFFFFFFL);
		int[] got = cells.get(key);
		if (got != null) return got;
		Level0Layout l = p.layout();
		List<int[]> found = new ArrayList<>();
		for (int ox = 0; ox < CELL; ox++) {
			for (int oz = 0; oz < CELL; oz++) {
				int wx = x * CELL + ox, wz = z * CELL + oz;
				if (p.thin(wx, wz) || l.doorway(wx, wz) != null && exitDoor(p, wx, wz) || hallExit(p, wx, wz)) found.add(new int[] {wx, wz});
			}
		}
		int[] out = new int[found.size() * 2];
		for (int i = 0; i < found.size(); i++) {
			out[2 * i] = found.get(i)[0];
			out[2 * i + 1] = found.get(i)[1];
		}
		if (cells.size() > MAX_CELLS) cells.clear();
		cells.put(key, out);
		return out;
	}

	/** The nearest stairwell's well (the way down its middle) within {@code radius}, as {x, z}, or null. */
	public static int[] stairwell(Level0Props p, int x, int z, int radius) {
		Level0Landmarks.Site s = p.landmarks().find(Level0Landmarks.Kind.STAIRWELL, x, z, radius / Level0Landmarks.CELL + 1);
		if (s == null) return null;
		int[] w = s.world(Level0Landmarks.CORE_U / 2, Level0Landmarks.CORE_V / 2);
		long dx = w[0] - x, dz = w[1] - z;
		return dx * dx + dz * dz <= (long) radius * radius ? w : null;
	}

	/** A locked door in this doorway column with an exit sign within 3 blocks of it. */
	public static boolean exitDoor(Level0Props p, int x, int z) {
		if (p.layout().wall(x, z) || !has(p.column(x, z), Level0Props.Kind.LOCKED_DOOR_LOWER)) return false;
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (has(p.column(x + dx, z + dz), Level0Props.Kind.EXIT_SIGN)) return true;
			}
		}
		return false;
	}

	/** A hall of doors' exit door (Level0Landmarks DOORS): a locked door in the wall with an exit sign over it. */
	public static boolean hallExit(Level0Props p, int x, int z) {
		Level0Landmarks.Site s = p.landmarks().at(x, z);
		return s != null && p.landmarks().hallExit(s, x, z) && p.landmarks().hallDoor(s, x, z) && !p.thin(x, z);
	}

	private static boolean has(Level0Props.Prop[] column, Level0Props.Kind kind) {
		for (Level0Props.Prop prop : column) if (prop != null && prop.kind() == kind) return true;
		return false;
	}
}
