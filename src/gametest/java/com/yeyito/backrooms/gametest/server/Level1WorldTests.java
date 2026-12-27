package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.Level1WorldBlocks;
import com.yeyito.backrooms.sleep.Warmth;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Layout.Region;
import com.yeyito.backrooms.world.Level1Layout.Shape;
import com.yeyito.backrooms.world.Level1Props;
import com.yeyito.backrooms.world.Level1Props.Kind;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 1's regions and space shapes (world/Level1Layout, Level1Regions): heights stay in bounds with headroom, water
 * is held in, every landing reaches its lift on foot, and each shape's floors and decks can be walked to and back
 * (a pure walk over the layout: surfaces are blocks with two clear over them, steps of one up or down); then the
 * generated world matches (a ramp of stairs, channel water, a catwalk's grating, containers, cold in Cold Storage).
 */
public class Level1WorldTests {
	private static final int SECTORS = 2;

	/** Heights, headroom, water containment and the landing/lift districts' plain floor, over a few sectors. */
	@GameTest
	public void layout(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level1Props props = Level1.props(Headless.seed(helper));
		Level1Layout l = props.layout();
		int span = SECTORS * Level1Layout.SECTOR * Level1Layout.DISTRICT;
		int badHeight = 0, badRoom = 0, leaks = 0, unplain = 0;
		String firstLeak = null;
		for (int x = -span / 2; x < span / 2; x++) {
			for (int z = -span / 2; z < span / 2; z++) {
				int f = l.floorY(x, z), ce = l.ceilingY(x, z);
				if (f < Level1Layout.LOWEST_FLOOR || ce > Level1Layout.HIGHEST_CEILING) badHeight++;
				if (!l.solid(x, z) && ce - f < 5) badRoom++;
				int w = l.waterY(x, z);
				if (w != Integer.MIN_VALUE) {
					for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
						int nx = x + d[0], nz = z + d[1];
						if (l.waterY(nx, nz) == w || l.floorY(nx, nz) >= w) continue;
						leaks++;
						if (firstLeak == null) firstLeak = x + "," + z;
					}
				}
				int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
				if ((l.landing(dx, dz) || l.lift(dx, dz)) && (f != Level1Layout.FLOOR_Y || ce != Level1Layout.CEILING_Y)) unplain++;
			}
		}
		c.check(badHeight == 0, "layout: floors and ceilings within the dimension's bounds (" + badHeight + " columns out)");
		c.check(badRoom == 0, "layout: every open column has at least 4 blocks of headroom (" + badRoom + " short)");
		c.check(leaks == 0, "layout: water is held in on every side (" + leaks + " leaks, first at " + firstLeak + ")");
		c.check(unplain == 0, "layout: landings and lifts keep the plain floor and ceiling (" + unplain + " columns off)");
		// every region and shape turns up within a few kilometres
		EnumMap<Region, Integer> regions = new EnumMap<>(Region.class);
		EnumMap<Shape, Integer> shapes = new EnumMap<>(Shape.class);
		for (int dx = -24; dx < 24; dx++) {
			for (int dz = -24; dz < 24; dz++) {
				regions.merge(l.districtRegion(dx, dz), 1, Integer::sum);
				shapes.merge(l.shape(dx, dz), 1, Integer::sum);
			}
		}
		c.check(regions.size() == Region.values().length, "layout: all six regions within 1150 blocks " + regions);
		c.check(shapes.size() == Shape.values().length, "layout: every space shape within 1150 blocks " + shapes);
		// every site office room has a door: flood each room's floor and look for a door beside it
		int rooms = 0, shut = 0, stairs = 0, blocked = 0;
		for (int dx = -24; dx < 24; dx++) {
			for (int dz = -24; dz < 24; dz++) {
				if (l.shape(dx, dz) != Shape.MEZZANINE) continue;
				java.util.Set<Long> done = new java.util.HashSet<>();
				for (int i = 0; i < Level1Layout.DISTRICT; i++) {
					for (int j = 0; j < Level1Layout.DISTRICT; j++) {
						int x = dx * Level1Layout.DISTRICT + i, z = dz * Level1Layout.DISTRICT + j;
						int[] step = l.mezzanineStair(x, z);
						if (step != null && step[0] == Level1Layout.MEZZANINE_Y) {
							stairs++;
							boolean clear = false;
							for (int k = 0; k < 4; k++) {
								int ax = x + Level1Props.DX[k], az = z + Level1Props.DZ[k];
								var landing = props.column(ax, az);
								int deck = Level1Layout.MEZZANINE_Y - l.floorY(ax, az);
								if (landing[deck] != null && landing[deck].kind() == Kind.GRATING
										&& landing[deck + 1] == null && landing[deck + 2] == null) clear = true;
							}
							if (!clear) blocked++;
						}
						if (l.mezzanine(x, z) != 3 || done.contains(Walk.key(x, z, 0))) continue;
						rooms++;
						boolean door = false;
						ArrayDeque<int[]> q = new ArrayDeque<>();
						q.add(new int[] {x, z});
						done.add(Walk.key(x, z, 0));
						while (!q.isEmpty()) {
							int[] p = q.poll();
							for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
								int nx = p[0] + d[0], nz = p[1] + d[1], m = l.mezzanine(nx, nz);
								if (m == 6) door = true;
								if (m == 3 && done.add(Walk.key(nx, nz, 0))) q.add(new int[] {nx, nz});
							}
						}
						if (!door) shut++;
					}
				}
			}
		}
		c.check(rooms > 0 && shut == 0, "layout: every site office has a door (" + shut + " of " + rooms + " shut)");
		c.check(stairs > 0 && blocked == 0, "layout: mezzanine stairs reach open grating (" + blocked + " of " + stairs + " blocked)");
		int[] ship = l.shipmentSlot();
		c.check(ship != null && Math.hypot(ship[0], ship[1]) >= 400, "layout: the Shipment's slot is in a yard 400+ out ("
				+ (ship == null ? "none" : (int) Math.hypot(ship[0], ship[1])) + ")");
		c.check(ship == null || (l.containerYard(ship[0], ship[1]) && l.container(ship[0], ship[1]) == null),
				"layout: the Shipment's slot is empty yard floor");
		boolean clear = ship != null;
		for (int k = 1; clear && k <= 12; k++) {
			int fx = ship[4] == 1 ? ship[0] - k : ship[0], fz = ship[4] == 2 ? ship[1] - k : ship[1];
			for (int s = 0; s < 3; s++) {
				int x = ship[4] == 2 ? fx + s : fx, z = ship[4] == 1 ? fz + s : fz;
				if (l.container(x, z) != null || l.solid(x, z)) clear = false;
			}
		}
		c.check(clear, "layout: 12 blocks of clear floor in front of the Shipment's doors");
		int[] s0 = l.sector(0, 0);
		c.check(l.region(s0[0] * Level1Layout.DISTRICT + 20, s0[1] * Level1Layout.DISTRICT + 24) == Region.LOADING,
				"layout: the landing people arrive in is in Loading");
		c.done();
	}

	/**
	 * On foot: from each landing's arrival, its lift's gate, every sunk dock's well floor, every parking deck's lower
	 * deck, every catwalk and mezzanine deck, the inside of every site office and the yards' aisles, there and back.
	 */
	@GameTest
	public void walking(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level1Props props = Level1.props(Headless.seed(helper));
		Level1Layout l = props.layout();
		int n = 4 * Level1Layout.SECTOR;   // districts: 4 x 4 sectors, so every shape turns up
		int x0 = -n / 2 * Level1Layout.DISTRICT, z0 = -n / 2 * Level1Layout.DISTRICT, size = n * Level1Layout.DISTRICT;
		Walk w = new Walk(props, x0, z0, size);
		int landings = 0, reached = 0;
		String missed = "";
		EnumMap<Shape, int[]> features = new EnumMap<>(Shape.class);   // {found, reached}
		for (int dx = -n / 2; dx < n / 2; dx++) {
			for (int dz = -n / 2; dz < n / 2; dz++) {
				if (!l.landing(dx, dz)) continue;
				int[] s = l.sector(dx, dz);
				if (s[2] < -n / 2 || s[2] >= n / 2 || s[3] < -n / 2 || s[3] >= n / 2) continue;
				int[] a = l.arrival(dx, dz);
				Map<Long, Boolean> seen = w.from(a[0], a[1], Level1Layout.FLOOR_Y + 1);
				landings++;
				int[] gate = gateFront(props, s[2], s[3]);
				if (seen.containsKey(Walk.key(gate[0], gate[1], Level1Layout.FLOOR_Y + 1))) reached++;
				else missed += " " + dx + "," + dz;
				// shapes in this sector
				for (int ex = s[0] - 4; ex <= s[0] + 4; ex++) {
					for (int ez = s[1] - 4; ez <= s[1] + 4; ez++) {
						if (ex < -n / 2 || ex >= n / 2 || ez < -n / 2 || ez >= n / 2 || !java.util.Arrays.equals(l.sector(ex, ez), s)) continue;
						int[] want = featureSurface(l, ex, ez);
						if (want == null) continue;
						int[] fr = features.computeIfAbsent(l.shape(ex, ez), k -> new int[2]);
						fr[0]++;
						if (seen.containsKey(Walk.key(want[0], want[1], want[2]))) fr[1]++;
						else System.out.println("[Level1WorldTests] unreached " + l.shape(ex, ez) + " in district " + ex + "," + ez + " at " + want[0] + "," + want[2] + "," + want[1]);
					}
				}
			}
		}
		c.check(landings > 0 && reached == landings, "walking: every landing reaches its lift's gate on foot (" + reached + "/" + landings + missed + ")");
		for (var e : features.entrySet()) {
			c.check(e.getValue()[1] == e.getValue()[0], "walking: " + e.getKey() + " districts' floors and decks are walked to from the landing ("
					+ e.getValue()[1] + "/" + e.getValue()[0] + ")");
		}
		c.done();
	}

	/** Seed 6 used to put the siding of a trailer across the entire foot of the ramp. */
	@GameTest
	public void dockRamp(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level1Props props = new Level1Props(new Level1Layout(6));
		Walk dock = new Walk(props, -288, 96, Level1Layout.DISTRICT);
		c.check(dock.from(-243, 101, Level1Layout.FLOOR_Y + 1).containsKey(Walk.key(-250, 101, Level1Layout.WELL_Y + 1)),
				"dock: the ramp reaches open floor in the well");
		c.done();
	}

	/** The cell in front of a lift's gate (outside the cage), at floor level. */
	private static int[] gateFront(Level1Props props, int dx, int dz) {
		int[] cn = Level1Layout.liftCentre(dx, dz);
		int f = props.layout().liftFacing(dx, dz);
		int[] r = Level1Props.liftXZ(f, 0, 3);
		return new int[] {cn[0] + r[0], cn[1] + r[1]};
	}

	/** {x, z, surface y} of the part of a district's shape a walk must reach, or null for shapes with none. */
	private static int[] featureSurface(Level1Layout l, int dx, int dz) {
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		Shape sh = l.shape(dx, dz);
		for (int i = 4; i < 44; i++) {
			for (int j = 4; j < 44; j++) {
				int x = x0 + i, z = z0 + j;
				switch (sh) {
					case SUNK_DOCK -> { if (l.floorY(x, z) == Level1Layout.WELL_Y && !l.solid(x, z) && l.floorY(x + 1, z) == Level1Layout.WELL_Y) return new int[] {x, z, Level1Layout.WELL_Y + 1}; }
					case DECK -> { if (l.floorY(x, z) == Level1Layout.LOWER_DECK_Y && !l.solid(x, z) && l.floorY(x, z + 1) == Level1Layout.LOWER_DECK_Y && (i + j) % 7 == 0) return new int[] {x, z, Level1Layout.LOWER_DECK_Y + 1}; }
					case CATWALKS -> { if (l.catwalk(x, z) == 1 && l.catwalk(x + 1, z) == 1 && l.catwalk(x, z + 1) == 1 && i > 30) return new int[] {x, z, Level1Layout.CATWALK_Y + 1}; }
					case MEZZANINE -> { if (l.mezzanine(x, z) == 3 && i > 20) return new int[] {x, z, Level1Layout.MEZZANINE_Y + 1}; }
					case YARD -> { if (l.container(x, z) == null && !l.solid(x, z) && i == 30 && l.container(x + 1, z) != null) return new int[] {x, z, Level1Layout.FLOOR_Y + 1}; }
					default -> { return null; }
				}
			}
		}
		return null;
	}

	/** Walking over a pure layout: a column's surfaces are solid blocks with two passable ones over them. */
	static final class Walk {
		private final Level1Props props;
		private final Level1Layout l;
		private final int x0, z0, size;
		private final Map<Long, int[]> surfaces = new HashMap<>();

		Walk(Level1Props props, int x0, int z0, int size) {
			this.props = props;
			this.l = props.layout();
			this.x0 = x0;
			this.z0 = z0;
			this.size = size;
		}

		static long key(int x, int z, int y) {
			return ((long) x << 36) ^ ((long) (z & 0xFFFFFFF) << 8) ^ (y & 0xFF);
		}

		int[] surfaces(int x, int z) {
			return surfaces.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> compute(x, z));
		}

		private int[] compute(int x, int z) {
			int f = l.floorY(x, z), ce = l.ceilingY(x, z);
			Level1Props.Prop[] col = props.column(x, z);
			int top = Level1Layout.MAX_Y;
			boolean[] solid = new boolean[top - Level1Layout.MIN_Y + 2];
			for (int y = Level1Layout.MIN_Y; y <= top; y++) {
				boolean s;
				if (y <= f) s = true;
				else if (y >= ce) s = true;
				else {
					Level1Props.Prop p = col[y - f];
					s = p != null && solid(p.kind());
				}
				solid[y - Level1Layout.MIN_Y] = s;
			}
			int[] out = new int[0];
			for (int y = Level1Layout.MIN_Y + 1; y < top - 1; y++) {
				if (solid[y - 1 - Level1Layout.MIN_Y] && !solid[y - Level1Layout.MIN_Y] && !solid[y + 1 - Level1Layout.MIN_Y]) {
					out = java.util.Arrays.copyOf(out, out.length + 1);
					out[out.length - 1] = y;
				}
			}
			return out;
		}

		private static boolean solid(Kind k) {
			return switch (k) {
				case LAMP, CHAIN, CURTAIN, OFFICE_DOOR, CONTAINER_LAMP, PIPE, EMERGENCY_LIGHT, FREIGHT_SIGN, BREAKER, LIFT_CALL, LIFT_PANEL,
						PALLET -> false;
				default -> true;
			};
		}

		/** Every (x, z, surface y) reachable on foot from a start and back (steps of at most one). */
		Map<Long, Boolean> from(int sx, int sz, int sy) {
			Map<Long, Boolean> seen = new HashMap<>();
			ArrayDeque<int[]> q = new ArrayDeque<>();
			q.add(new int[] {sx, sz, sy});
			seen.put(key(sx, sz, sy), true);
			int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
			while (!q.isEmpty()) {
				int[] p = q.poll();
				for (int[] d : dirs) {
					int nx = p[0] + d[0], nz = p[1] + d[1];
					if (nx < x0 || nz < z0 || nx >= x0 + size || nz >= z0 + size) continue;
					for (int y : surfaces(nx, nz)) {
						if (Math.abs(y - p[2]) > 1) continue;
						long k = key(nx, nz, y);
						if (seen.putIfAbsent(k, true) == null) q.add(new int[] {nx, nz, y});
					}
				}
			}
			return seen;
		}
	}

	/** The world as generated: a ramp's stair, channel water, catwalk grating, a container, cold in Cold Storage. */
	@GameTest(maxTicks = 400)
	public void generated(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level1Layout l = Level1.props(seed).layout();
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		int[] ramp = find(l, (x, z) -> l.stairs(x, z) >= 0 && l.shape(Level1Layout.district(x), Level1Layout.district(z)) == Shape.SUNK_DOCK);
		// A lower parking deck is just as deep, but has no channel.
		int[] channel = find(l, (x, z) -> l.shape(Level1Layout.district(x), Level1Layout.district(z)) == Shape.WET
				&& l.floorY(x, z) == Level1Layout.CHANNEL_Y && !l.channelBridge(x, z));
		int[] walk = find(l, (x, z) -> l.catwalk(x, z) == 1);
		int[] box = find(l, (x, z) -> l.container(x, z) != null);
		int[] cold = find(l, (x, z) -> l.weight(Region.COLD_STORAGE, x, z) > 0.95 && !l.solid(x, z) && l.floorY(x, z) == 0);
		c.check(ramp != null && channel != null && walk != null && box != null && cold != null, "generated: a ramp, channel, catwalk, container and Cold Storage near the origin");
		if (ramp == null || channel == null || walk == null || box == null || cold == null) {
			c.done();
			return;
		}
		for (int[] p : new int[][] {ramp, channel, walk, box, cold}) Headless.loadChunks(level, p[0], p[1], 1);
		BlockState r = level.getBlockState(new BlockPos(ramp[0], l.floorY(ramp[0], ramp[1]), ramp[1]));
		c.check(r.is(Level1WorldBlocks.CONCRETE_RAMP), "generated: a sunk dock's ramp is concrete stairs (" + r + ")");
		BlockState wtr = level.getBlockState(new BlockPos(channel[0], Level1Layout.FLOOR_Y, channel[1]));
		c.check(wtr.is(Blocks.WATER), "generated: a channel holds water to the floor's level (" + wtr + ")");
		BlockState g = level.getBlockState(new BlockPos(walk[0], Level1Layout.CATWALK_Y, walk[1]));
		c.check(g.is(com.yeyito.backrooms.block.level1.Level1PlaceBlocks.STEEL_GRATING), "generated: a catwalk's deck is steel grating (" + g + ")");
		BlockState k = level.getBlockState(new BlockPos(box[0], Level1Layout.FLOOR_Y + 1, box[1]));
		c.check(k.is(Level1WorldBlocks.SHIPPING_CONTAINER) || k.is(Level1WorldBlocks.CONTAINER_DOORS) || k.is(Level1Blocks.INDUSTRIAL_LAMP) || k.isAir(),
				"generated: a container stands in the yard (" + k + ")");
		ServerPlayer p = Headless.player(helper, level, cold[0] + 0.5, Level1Layout.FLOOR_Y + 1, cold[1] + 0.5);
		float here = Warmth.feelsLike(p);
		int[] warm = find(l, (x, z) -> l.weight(Region.LOADING, x, z) > 0.95 && !l.solid(x, z) && l.floorY(x, z) == 0);
		Headless.loadChunks(level, warm[0], warm[1], 1);
		p.teleportTo(level, warm[0] + 0.5, Level1Layout.FLOOR_Y + 1, warm[1] + 0.5, java.util.Set.of(), 0, 0, false);
		float there = Warmth.feelsLike(p);
		c.check(here < 4, "generated: deep in Cold Storage it feels cold (" + here + " C)");
		c.check(there > here + 10, "generated: in Loading, warmer (" + there + " C)");
		Headless.leave(p);
		c.done();
	}

	private interface ColumnTest { boolean ok(int x, int z); }

	private static int[] find(Level1Layout l, ColumnTest t) {
		for (int r = 0; r < 1200; r += 3) {
			for (int x = -r; x <= r; x += 3) {
				for (int z = -r; z <= r; z += 3) {
					if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
					if (t.ok(x, z)) return new int[] {x, z};
				}
			}
		}
		return null;
	}
}
