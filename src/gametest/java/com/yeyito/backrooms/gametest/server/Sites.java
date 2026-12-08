package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import net.minecraft.util.Mth;

/** Spots in the Level 0 layout the headless tests look for (same searches as the client QA's). */
public final class Sites {
	private Sites() {}

	/**
	 * SopQa.find(SOAKED): nearest lit spot spiralling out from {@code from} where a 2 x 2 of soaked carpet has a
	 * 3-wide open lane 21 blocks long on one side. {x, z, dx, dz} (the block corner and the open direction), or null.
	 */
	public static int[] soakedPatch(Level0Props props, int[] from) {
		return patch(props, from, Level0Layout.Floor.SOAKED);
	}

	public static int[] patch(Level0Props props, int[] from, Level0Layout.Floor floor) {
		Level0Layout l = props.layout();
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int r = 0; r < 400; r++) {
			for (int i = -r; i <= r; i++) {
				for (int[] c : new int[][] {{i, -r}, {i, r}, {-r, i}, {r, i}}) {
					int x = from[0] + c[0], z = from[1] + c[1];
					if (!patchAt(props, x, z, floor) || !lit(l, x, z)) continue;
					for (int[] d : dirs) if (open(props, x, z, d)) return new int[] {x, z, d[0], d[1]};
				}
			}
		}
		return null;
	}

	private static boolean patchAt(Level0Props props, int x, int z, Level0Layout.Floor floor) {
		Level0Layout l = props.layout();
		for (int dx = -1; dx <= 0; dx++) for (int dz = -1; dz <= 0; dz++) {
			if (l.floor(x + dx, z + dz) != floor || l.wall(x + dx, z + dz) || !props.clear(x + dx, z + dz)) return false;
			if (l.floorY(x + dx, z + dz) != Level0Layout.FLOOR_Y || l.step(x + dx, z + dz)) return false;
		}
		return true;
	}

	private static boolean lit(Level0Layout l, int x, int z) {
		if (l.dark(x, z)) return false;
		for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (l.ceiling(x + dx, z + dz) == Level0Layout.Ceiling.LIGHT) return true;
		return false;
	}

	private static boolean open(Level0Props props, int x, int z, int[] d) {
		Level0Layout l = props.layout();
		for (int k = 1; k <= 21; k++) {
			for (double o = -1.5; o <= 1.5; o += 1.0) {
				double px = x + d[0] * k + d[1] * o, pz = z + d[1] * k + d[0] * o;
				int bx = Mth.floor(px), bz = Mth.floor(pz);
				if (l.wall(bx, bz) || !props.clear(bx, bz)) return false;
			}
		}
		return true;
	}

	/** LookalikeQa.quietSpots: up to {@code want} room columns deep in DEAD or OLD regions, 60+ apart, on rings out from the spawn. */
	public static java.util.List<int[]> quietSpots(long seed, int[] spawn, int want) {
		Level0Layout l = new Level0Layout(seed);
		java.util.List<int[]> out = new java.util.ArrayList<>();
		for (int r = 120; r < 1200 && out.size() < want; r += 24) {
			for (int a = 0; a < 16 && out.size() < want; a++) {
				int x = spawn[0] + (int) (Math.cos(a * Math.PI / 8) * r), z = spawn[1] + (int) (Math.sin(a * Math.PI / 8) * r);
				Level0Layout.Region g = l.region(x, z);
				if ((g != Level0Layout.Region.DEAD && g != Level0Layout.Region.OLD) || l.regionWeight(x, z) < 0.5) continue;
				if (l.wall(x, z) || l.room(x, z) == null) continue;
				boolean far = true;
				for (int[] o : out) far &= Math.hypot(o[0] - x, o[1] - z) > 60;
				if (far) out.add(new int[] {x, z});
			}
		}
		return out;
	}

	/**
	 * The nearest column of a Level 0 place around {@code from}: a landmark's site through Level0Landmarks.find (its
	 * focus, {@link #focus}), a pillar field's middle (Level0Layout.nearestField), anything else spiralling out up to
	 * {@code radius} blocks over Place.at. Null when there is
	 * none (a place that doesn't generate yet).
	 */
	public static int[] place(Level0Props props, com.yeyito.backrooms.world.Place place, int[] from, int radius) {
		for (com.yeyito.backrooms.world.Level0Landmarks.Kind k : com.yeyito.backrooms.world.Level0Landmarks.Kind.values()) {
			if (com.yeyito.backrooms.world.Place.of(k) != place) continue;
			var s = props.landmarks().find(k, from[0], from[1], 8);
			return s == null ? null : focus(s);
		}
		if (place == com.yeyito.backrooms.world.Place.PILLAR_FIELD) return props.layout().nearestField(from[0], from[1], radius / 384 + 1);
		for (int r = 0; r <= radius; r++) {
			for (int i = -r; i <= r; i++) {
				for (int[] c : new int[][] {{i, -r}, {i, r}, {-r, i}, {r, i}}) {
					int x = from[0] + c[0], z = from[1] + c[1];
					if (com.yeyito.backrooms.world.Place.at(props, x, z) == place) return new int[] {x, z};
				}
			}
		}
		return null;
	}

	/** The column a landmark is about: the LAMP's desk, the SEALED room's crack, the middle of the room otherwise. */
	public static int[] focus(com.yeyito.backrooms.world.Level0Landmarks.Site s) {
		return switch (s.kind()) {
			case LAMP, SEALED -> new int[] {s.ax(), s.az()};
			default -> new int[] {s.centreX(), s.centreZ()};
		};
	}
}
