package com.yeyito.backrooms.world;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's ways out, read off the layout (no world access, safe off-thread): the boiler room of every sector (common),
 * storm-drain outfalls (rare, the flooded sumps), the overseer's master valve (legendary) and the surface hatch
 * (mythical, once per world). Rings of sectors out from you, each asked for its exits.
 */
public final class Level2ExitFinder implements LevelExits.Finder {
	private volatile @Nullable Level2Layout layout;

	/** The exits in sector (sx, sz) as {x, z, kind} rows; kind 0 boiler room, 1 outfall, 2 master valve, 3 surface hatch. */
	public static int[][] exits(Level2Layout l, int sx, int sz) {
		Level2Landmarks marks = Level2Landmarks.of(l);
		java.util.List<int[]> out = new java.util.ArrayList<>();
		out.add(new int[] {sx * Level2Layout.SECTOR + Level2Layout.BOILER_MID, sz * Level2Layout.SECTOR + Level2Layout.BOILER_MID, 0});
		for (Level2Landmarks.Site s : marks.sector(sx, sz)) {
			int[] e = exit(marks, s);
			if (e != null) out.add(e);
		}
		return out.toArray(new int[0][]);
	}

	/** The column {x, z, kind} a landmark's way out is at, or null when it isn't one. */
	public static int @Nullable [] exit(Level2Landmarks marks, Level2Landmarks.Site s) {
		return switch (s.kind()) {
			case OUTFALL -> {
				int[] d = s.deadEnd();
				yield new int[] {d[0] * Level2Layout.GRID + 4, d[1] * Level2Layout.GRID + 4, 1};
			}
			case OVERSEER_OFFICE -> {
				int[] v = Level2LandmarkBlocks.valveUV(s), xz = s.xz(v[0], v[1]);
				yield new int[] {xz[0], xz[1], 2};
			}
			case SURFACE_HATCH -> {
				int[] xz = s.xz(3, 3);
				yield new int[] {xz[0], xz[1], 3};
			}
			default -> null;
		};
	}

	@Override
	public @Nullable BlockPos nearest(long seed, BlockPos from, int radius) {
		Level2Layout l = layout;
		if (l == null || l.seed() != seed) layout = l = new Level2Layout(seed);
		int size = Level2Layout.SECTOR;
		int fx = from.getX(), fz = from.getZ(), cx = Math.floorDiv(fx, size), cz = Math.floorDiv(fz, size);
		long best = Long.MAX_VALUE;
		int[] found = null;
		for (int r = 0; r <= radius / size + 1; r++) {
			long near = (long) Math.max(0, r - 1) * size;
			if (near * near > best) break;
			for (int x = cx - r; x <= cx + r; x++) {
				for (int z = cz - r; z <= cz + r; z++) {
					if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != r) continue;
					for (int[] e : exits(l, x, z)) {
						long dx = e[0] - fx, dz = e[1] - fz, d = dx * dx + dz * dz;
						if (d < best) {
							best = d;
							found = e;
						}
					}
				}
			}
		}
		if (found == null || best > (long) radius * radius) return null;
		return new BlockPos(found[0], Level2Layout.FLOOR_Y + 1, found[1]);
	}
}
