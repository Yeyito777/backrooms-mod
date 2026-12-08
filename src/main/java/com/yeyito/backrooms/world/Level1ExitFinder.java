package com.yeyito.backrooms.world;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's ways out, read off the layout (no world access, safe off-thread): the freight lift of every sector
 * (common), sumps (rare, Drainage), the express lift under a control room (legendary) and the dispatch bay's truck
 * (mythical, once per world). Rings of districts out from you, each asked for its exits.
 */
public final class Level1ExitFinder implements LevelExits.Finder {
	private volatile @Nullable Level1Props props;

	/** The exits in district (dx, dz), as {x, z, kind} rows; kind 0 freight lift, 1 sump, 2 express lift, 3 dispatch bay. */
	public static int[][] exits(Level1Props p, int dx, int dz) {
		Level1Layout l = p.layout();
		if (l.lift(dx, dz)) return new int[][] {{dx * Level1Layout.DISTRICT + Level1Layout.LIFT_CENTRE, dz * Level1Layout.DISTRICT + Level1Layout.LIFT_CENTRE, 0}};
		Level1Landmarks.Site s = p.landmarks().district(dx, dz);
		if (s == null) return new int[0][];
		return switch (s.kind()) {
			case SUMP -> {
				int[] c = Level1Landmarks.sumpCentre(s);
				yield new int[][] {{c[0], c[1], 1}};
			}
			case CONTROL_ROOM -> {
				int[] c = Level1Landmarks.expressLift(s);
				yield new int[][] {{c[0], c[1], 2}};
			}
			case DISPATCH_BAY -> {
				int[] c = Level1Landmarks.truck(s);
				yield new int[][] {{c[0], c[1], 3}};
			}
			default -> new int[0][];
		};
	}

	@Override
	public @Nullable BlockPos nearest(long seed, BlockPos from, int radius) {
		Level1Props p = props;
		if (p == null || p.layout().seed() != seed) props = p = new Level1Props(new Level1Layout(seed));
		int size = Level1Layout.DISTRICT;
		int fx = from.getX(), fz = from.getZ(), cx = Math.floorDiv(fx, size), cz = Math.floorDiv(fz, size);
		long best = Long.MAX_VALUE;
		int[] found = null;
		for (int r = 0; r <= radius / size + 1; r++) {
			long near = (long) Math.max(0, r - 1) * size;
			if (near * near > best) break;
			for (int x = cx - r; x <= cx + r; x++) {
				for (int z = cz - r; z <= cz + r; z++) {
					if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != r) continue;
					for (int[] e : exits(p, x, z)) {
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
		return new BlockPos(found[0], p.layout().floorY(found[0], found[1]) + 1, found[1]);
	}
}
