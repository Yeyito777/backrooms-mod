package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Layout.Region;
import com.yeyito.backrooms.world.Level1Layout.Shape;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;

/**
 * Level 1's regions and space shapes in the running game. {@code level1regions}: the nearest deep district of each
 * region, powered, seen across from near its middle. {@code level1shapes}: each shape's nearest district, powered,
 * from where it reads best (a catwalk's stair and from up on the walk, a mezzanine's offices, a sunk dock's ramp and
 * well, a parking deck's ramp and lower deck, a channel's bridge, a container yard's aisle and a lit open container,
 * long aisles, a service corridor from inside).
 */
final class Level1WorldQa {
	private Level1WorldQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "level1world: " + what);
	}

	private interface DistrictTest { boolean ok(int dx, int dz); }

	private interface ColumnTest { boolean ok(int x, int z); }

	static void regions(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = setUp(world, ctx);
		Level1Props props = Level1.props(seed);
		Level1Layout l = props.layout();
		for (Region r : Region.values()) {
			// the region's signature district if there is one near, else any deep one
			DistrictTest deep = (dx, dz) -> l.districtRegion(dx, dz) == r && l.districtWeight(dx, dz) > 0.85 && !l.landing(dx, dz)
					&& !l.lift(dx, dz) && l.shape(dx, dz) != Shape.YARD;
			DistrictTest sig = switch (r) {
				case LOADING -> (dx, dz) -> l.shape(dx, dz) == Shape.FLAT && l.kind(dx, dz) == Level1Layout.Kind.OPEN;
				case COLD_STORAGE -> (dx, dz) -> l.shape(dx, dz) == Shape.FLAT && l.kind(dx, dz) == Level1Layout.Kind.CAGES;
				case DRAINAGE -> (dx, dz) -> l.shape(dx, dz) == Shape.WET;
				case MACHINE_HALL -> (dx, dz) -> l.shape(dx, dz) == Shape.CATWALKS && l.kind(dx, dz) == Level1Layout.Kind.OPEN;
				case PARKING -> (dx, dz) -> l.shape(dx, dz) == Shape.DECK;
				case OFFICES -> (dx, dz) -> l.shape(dx, dz) == Shape.MEZZANINE;
			};
			int[] d = district(l, (dx, dz) -> deep.ok(dx, dz) && sig.ok(dx, dz));
			if (d == null) d = district(l, deep);
			check(d != null, "a deep " + r + " district near the origin");
			if (d == null) continue;
			int x0 = d[0] * Level1Layout.DISTRICT, z0 = d[1] * Level1Layout.DISTRICT;
			int[] s = stand(l, props, x0 + 24, z0 + 24, 8, 20, (x, z) -> l.floorY(x, z) >= Level1Layout.FLOOR_Y - 1 && open(l, x, z, 3));
			if (s == null) continue;
			power(ctx, world, d[0], d[1], s);
			look(ctx, world, l, s[0], s[1], l.floorY(s[0], s[1]) + 1, x0 + 24 + (x0 + 24 - s[0]), l.floorY(s[0], s[1]) + 2.5, z0 + 24 + (z0 + 24 - s[1]));
			Qa.shot(ctx, "level1world-region-" + r.name().toLowerCase());
			System.out.println("[Level1WorldQa] region " + r + " district " + d[0] + "," + d[1] + " shape " + l.shape(d[0], d[1]));
		}
		done(ctx);
	}

	static void shapes(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = setUp(world, ctx);
		Level1Props props = Level1.props(seed);
		Level1Layout l = props.layout();

		// a catwalk hall: its stair from the floor, then from up on the walk
		feature(ctx, world, l, props, "catwalks", Shape.CATWALKS, (x, z) -> {
			int[] st = l.catwalkStair(x, z);
			return st != null && st[0] == 4;
		}, Level1Layout.CATWALK_Y - 2, 7, 11);
		int[] walk = shapeColumn(l, Shape.CATWALKS, (x, z) -> l.catwalk(x, z) == 1 && l.catwalk(x + 6, z) == 1 && l.catwalk(x - 6, z) == 1);
		if (walk != null) {
			power(ctx, world, Level1Layout.district(walk[0]), Level1Layout.district(walk[1]), walk);
			look(ctx, world, l, walk[0], walk[1], Level1Layout.CATWALK_Y + 1, walk[0] + 10, Level1Layout.CATWALK_Y - 1.5, walk[1]);
			Qa.shot(ctx, "level1world-shape-catwalk-walk");
		}
		// a mezzanine: a site office's door from the floor
		feature(ctx, world, l, props, "mezzanine", Shape.MEZZANINE, (x, z) -> l.mezzanine(x, z) == 6, Level1Layout.MEZZANINE_Y + 2, 10, 16);
		int[] deck = shapeColumn(l, Shape.MEZZANINE, (x, z) -> clearRun(l, x, z, 0, 1));
		boolean alongZ = deck != null;
		if (deck == null) deck = shapeColumn(l, Shape.MEZZANINE, (x, z) -> clearRun(l, x, z, 1, 0));
		if (deck != null) {
			power(ctx, world, Level1Layout.district(deck[0]), Level1Layout.district(deck[1]), deck);
			look(ctx, world, l, deck[0], deck[1], Level1Layout.MEZZANINE_Y + 1, deck[0] + (alongZ ? 0 : 12), Level1Layout.MEZZANINE_Y + 1.5, deck[1] + (alongZ ? 12 : 0));
			Qa.shot(ctx, "level1world-shape-mezzanine-deck");
		}
		// a sunk dock: the ramp down, then the well from its floor
		feature(ctx, world, l, props, "sunk-dock", Shape.SUNK_DOCK, (x, z) -> l.stairs(x, z) >= 0 && l.floorY(x, z) == Level1Layout.FLOOR_Y - 1, 0, 7, 10);
		int[] well = shapeColumn(l, Shape.SUNK_DOCK, (x, z) -> l.floorY(x, z) == Level1Layout.WELL_Y && l.floorY(x + 3, z) == Level1Layout.WELL_Y
				&& l.floorY(x - 3, z) == Level1Layout.WELL_Y && l.floorY(x, z + 3) == Level1Layout.WELL_Y && l.floorY(x, z - 3) == Level1Layout.WELL_Y
				&& props.clear(x, z));
		if (well != null) {
			power(ctx, world, Level1Layout.district(well[0]), Level1Layout.district(well[1]), well);
			look(ctx, world, l, well[0], well[1], Level1Layout.WELL_Y + 1, well[0] + 1, Level1Layout.FLOOR_Y + 2, well[1] + 12);
			Qa.shot(ctx, "level1world-shape-sunk-dock-well");
		}
		// a parking deck: the ramp, then the lower deck
		feature(ctx, world, l, props, "deck", Shape.DECK, (x, z) -> l.stairs(x, z) >= 0 && l.floorY(x, z) == Level1Layout.FLOOR_Y - 1, 0, 6, 9);
		int[] lower = shapeColumn(l, Shape.DECK, (x, z) -> l.floorY(x, z) == Level1Layout.LOWER_DECK_Y && l.floorY(x + 5, z) == Level1Layout.LOWER_DECK_Y
				&& l.floorY(x, z + 5) == Level1Layout.LOWER_DECK_Y && l.floorY(x - 5, z) == Level1Layout.LOWER_DECK_Y && props.clear(x, z));
		if (lower != null) {
			power(ctx, world, Level1Layout.district(lower[0]), Level1Layout.district(lower[1]), lower);
			look(ctx, world, l, lower[0], lower[1], Level1Layout.LOWER_DECK_Y + 1, lower[0] + 12, Level1Layout.LOWER_DECK_Y + 2.2, lower[1] + 4);
			Qa.shot(ctx, "level1world-shape-deck-lower");
		}
		// drainage: a channel's bridge, ankle water round it
		feature(ctx, world, l, props, "channel", Shape.WET, (x, z) -> l.channelBridge(x, z), 0, 6, 9);
		// the container yard: down an aisle, then a lit open container
		// an aisle: containers on both sides, 20 clear blocks ahead
		int[] aisle = shapeColumn(l, Shape.YARD, (x, z) -> yardAisle(l, x, z, true));
		boolean aisleX = aisle != null;
		if (aisle == null) aisle = shapeColumn(l, Shape.YARD, (x, z) -> yardAisle(l, x, z, false));
		check(aisle != null, "a container yard aisle near the origin");
		if (aisle != null) {
			power(ctx, world, Level1Layout.district(aisle[0]), Level1Layout.district(aisle[1]), aisle);
			look(ctx, world, l, aisle[0], aisle[1], Level1Layout.FLOOR_Y + 1, aisle[0] + (aisleX ? 20 : 0), 3.5, aisle[1] + (aisleX ? 0 : 20));
			Qa.shot(ctx, "level1world-shape-yard");
		}
		int[] open = shapeColumn(l, Shape.YARD, (x, z) -> {
			Level1Layout.Container k = l.container(x, z);
			return k != null && k.open() && k.lit() && (k.alongX() ? (k.doorsLow() ? x == k.x0() : x == k.x1()) && z == k.z0() + 1
					: (k.doorsLow() ? z == k.z0() : z == k.z1()) && x == k.x0() + 1);
		});
		check(open != null, "a lit open container near the origin");
		if (open != null) {
			Level1Layout.Container k = l.container(open[0], open[1]);
			int ox = k.alongX() ? (k.doorsLow() ? -3 : 3) : 0, oz = k.alongX() ? 0 : (k.doorsLow() ? -3 : 3);
			look(ctx, world, l, open[0] + ox, open[1] + oz, 1, open[0] - ox, 2.2, open[1] - oz);
			Qa.shot(ctx, "level1world-shape-yard-open");
		}
		// a high bay and long aisles
		feature(ctx, world, l, props, "high-bay", Shape.HIGH_BAY, (x, z) -> Level1Layout.local(x) == 24 && Level1Layout.local(z) == 30, 9, 14, 20);
		int[] ad = district(l, (dx, dz) -> l.shape(dx, dz) == Shape.AISLES);
		check(ad != null, "long aisles near the origin");
		if (ad != null) {
			int x0 = ad[0] * Level1Layout.DISTRICT, z0 = ad[1] * Level1Layout.DISTRICT;
			boolean ax = l.racksAlongX(ad[0], ad[1]);
			int sx = ax ? x0 + 3 : x0 + 20, sz = ax ? z0 + 20 : z0 + 3;
			power(ctx, world, ad[0], ad[1], new int[] {sx, sz});
			look(ctx, world, l, sx, sz, 1, sx + (ax ? 30 : 0), 2.5, sz + (ax ? 0 : 30));
			Qa.shot(ctx, "level1world-shape-aisles");
		}
		// a service corridor from inside, looking down it
		int[] cor = nearestColumn(l, (x, z) -> l.corridor(x, z) && l.corridor(x + 8, z) && l.corridor(x - 8, z) && !l.corridor(x, z + 2) && !l.corridor(x, z - 2), 30);
		boolean alongX = true;
		if (cor == null) {
			cor = nearestColumn(l, (x, z) -> l.corridor(x, z) && l.corridor(x, z + 8) && l.corridor(x, z - 8) && !l.corridor(x + 2, z) && !l.corridor(x - 2, z), 30);
			alongX = false;
		}
		check(cor != null, "a service corridor near the origin");
		if (cor != null) {
			power(ctx, world, Level1Layout.district(cor[0]), Level1Layout.district(cor[1]), cor);
			look(ctx, world, l, cor[0], cor[1], 1, cor[0] + (alongX ? 20 : 0), 2, cor[1] + (alongX ? 0 : 20));
			Qa.shot(ctx, "level1world-shape-corridor");
		}
		done(ctx);
	}

	// ---- helpers ----

	private static long setUp(TestSingleplayerContext world, ClientGameTestContext ctx) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runCommand("gamerule spawn_mobs false");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		return seed;
	}

	private static void done(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	/** The nearest district (spiralling out from the origin's) that passes the test. */
	private static int[] district(Level1Layout l, DistrictTest t) {
		for (int r = 0; r <= 24; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					if (t.ok(dx, dz)) return new int[] {dx, dz};
				}
			}
		}
		return null;
	}

	/** A column passing the test in the nearest district of this shape that has one. */
	private static int[] shapeColumn(Level1Layout l, Shape shape, ColumnTest t) {
		for (int r = 0; r <= 24; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r || l.shape(dx, dz) != shape) continue;
					for (int x = 0; x < Level1Layout.DISTRICT; x++) {
						for (int z = 0; z < Level1Layout.DISTRICT; z++) {
							int wx = dx * Level1Layout.DISTRICT + x, wz = dz * Level1Layout.DISTRICT + z;
							if (t.ok(wx, wz)) return new int[] {wx, wz};
						}
					}
				}
			}
		}
		return null;
	}

	private static int[] nearestColumn(Level1Layout l, ColumnTest t, int districts) {
		for (int r = 0; r <= districts * Level1Layout.DISTRICT; r += 2) {
			for (int x = -r; x <= r; x += 2) {
				for (int z = -r; z <= r; z += 2) {
					if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
					if (t.ok(x, z)) return new int[] {x, z};
				}
			}
		}
		return null;
	}

	/** A clear floor column between rmin and rmax blocks from (tx, tz) that passes the test, nearest rmin first. */
	private static int[] stand(Level1Layout l, Level1Props props, int tx, int tz, int rmin, int rmax, ColumnTest t) {
		for (int r = rmin; r <= rmax; r++) {
			for (int i = 0; i < 64; i++) {
				double a = i * Math.PI * 2 / 64;
				int x = tx + (int) Math.round(Math.cos(a) * r), z = tz + (int) Math.round(Math.sin(a) * r);
				if (l.solid(x, z) || l.onWallLine(x, z) || !props.clear(x, z) || l.waterY(x, z) != Integer.MIN_VALUE || !t.ok(x, z)) continue;
				if (l.mezzanine(x, z) != 0 || l.container(x, z) != null || l.stairs(x, z) >= 0 || l.ceilingY(x, z) - l.floorY(x, z) < 4) continue;
				return new int[] {x, z};
			}
		}
		return null;
	}

	/** Nothing over the floor (deck, catwalk) within r columns: a spot with the room above it in view. */
	private static boolean open(Level1Layout l, int x, int z, int r) {
		for (int i = -r; i <= r; i++) {
			for (int j = -r; j <= r; j++) if (l.mezzanine(x + i, z + j) != 0 || l.catwalk(x + i, z + j) != 0 || l.mezzaninePost(x + i, z + j)) return false;
		}
		return true;
	}

	/** Finds the shape's nearest feature column, powers its district, stands back from it and looks at it (target y). */
	private static void feature(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Layout l, Level1Props props, String name,
			Shape shape, ColumnTest t, double ty, int rmin, int rmax) {
		int[] c = shapeColumn(l, shape, t);
		check(c != null, "a " + name + " near the origin");
		if (c == null) return;
		int dx = Level1Layout.district(c[0]), dz = Level1Layout.district(c[1]);
		int[] s = stand(l, props, c[0], c[1], rmin, rmax, (x, z) -> Level1Layout.district(x) == dx && Level1Layout.district(z) == dz && open(l, x, z, 2));
		if (s == null) s = stand(l, props, c[0], c[1], rmin, rmax + 6, (x, z) -> true);
		check(s != null, "somewhere to stand by the " + name);
		if (s == null) return;
		power(ctx, world, dx, dz, s);
		look(ctx, world, l, s[0], s[1], l.floorY(s[0], s[1]) + 1, c[0], ty + 0.5, c[1]);
		Qa.shot(ctx, "level1world-shape-" + name);
		System.out.println("[Level1WorldQa] " + name + " at " + c[0] + "," + c[1] + " from " + s[0] + "," + s[1]);
	}

	/** A mezzanine walkway column with walkway either side and 12 pillar-free walkway blocks ahead along (ax, az). */
	private static boolean clearRun(Level1Layout l, int x, int z, int ax, int az) {
		if (l.mezzanine(x + az, z + ax) != 1 || l.mezzanine(x - az, z - ax) != 1) return false;
		for (int k = 0; k <= 12; k++) {
			int cx = x + ax * k, cz = z + az * k;
			if (l.mezzanine(cx, cz) != 1 || l.pillar(cx, cz) || l.mezzaninePost(cx, cz)) return false;
		}
		return true;
	}

	/** The middle of a yard aisle running along x (or z): containers 2 and 3 blocks either side, 20 clear blocks ahead. */
	private static boolean yardAisle(Level1Layout l, int x, int z, boolean alongX) {
		int sx = alongX ? 0 : 1, sz = alongX ? 1 : 0;
		Level1Layout.Container a = l.container(x - 2 * sx, z - 2 * sz), b = l.container(x + 3 * sx, z + 3 * sz);
		if (a == null || b == null || a.alongX() != alongX || b.alongX() != alongX || a.tiers() < 2 || b.tiers() < 2) return false;
		for (int k = 0; k <= 20; k++) {
			int cx = x + (alongX ? k : 0), cz = z + (alongX ? 0 : k);
			if (l.container(cx, cz) != null || l.solid(cx, cz) || !l.containerYard(cx, cz)) return false;
		}
		return true;
	}

	/** Turns the district's power on (its lamps sweep on round the spot) and waits for it. */
	private static void power(ClientGameTestContext ctx, TestSingleplayerContext world, int dx, int dz, int[] at) {
		tpRaw(ctx, world, at[0] + 0.5, 30, at[1] + 0.5, 0, 0);   // load it first
		world.getServer().runOnServer(s -> {
			var level = s.getLevel(Level1.LEVEL);
			Level1Layout l = Level1.layout(level);
			int[] y = l.yardOf(dx, dz);
			int[][] ds = y == null ? new int[][] {{dx, dz}} : new int[][] {{y[0], y[1]}, {y[0] + 1, y[1]}, {y[0], y[1] + 1}, {y[0] + 1, y[1] + 1}};
			for (int[] d : ds) Level1Power.get(level).set(level, d[0], d[1], true, new BlockPos(at[0], 1, at[1]));
		});
		ctx.waitTicks(80);
	}

	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Layout l, int x, int z, double y,
			double tx, double ty, double tz) {
		double ex = x + 0.5, ez = z + 0.5, ey = y + 1.62;
		double ddx = tx + 0.5 - ex, ddz = tz + 0.5 - ez, ddy = ty - ey;
		float yaw = (float) Math.toDegrees(Math.atan2(-ddx, ddz));
		float pitch = (float) -Math.toDegrees(Math.atan2(ddy, Math.sqrt(ddx * ddx + ddz * ddz)));
		tpRaw(ctx, world, ex, y, ez, yaw, pitch);
		ctx.waitTicks(20);
	}

	private static void tpRaw(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double y, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}
}
