package com.yeyito.backrooms.world;

import java.util.ArrayList;
import java.util.List;

/**
 * Level 2's details and furnishings (the things lane, design/levels/level2/THINGS.md): a pure function of
 * {@link Level2Layout} and a column, no Minecraft types, so the census (Level2ThingsTests.detailTiers) can count them.
 * Level2DetailStates turns them into blocks; the generator fills them in last, only into cells nothing else took.
 *
 * <p>Heights are offsets over the column's floor block: 0 is the floor itself (puddles, soot, drain grates, hatches),
 * -1 the subfloor (a hatch's cubby), 1..3 the open tunnel (3 is up under the ceiling with the line pipes).
 *
 * <p>Three kinds of placement:
 * <ul>
 * <li>Per column (common): puddles, soot, rag piles against a wall, drain grates at plain junctions.</li>
 * <li>Per tunnel stretch between two nodes (uncommon/rare): a gate valve in a line's pipe, a relief valve on the wall
 * beside a line, a fallen pipe section along a wall, a junction box.</li>
 * <li>Per room (a plain 5 x 5 room with a blind side): one {@link Furnishing} along that side, or none.</li>
 * </ul>
 */
public final class Level2Details {
	/** What a placed detail is. */
	public enum Thing {
		PUDDLE, SOOT, DRAIN_GRATE, RAG_PILE, JUNCTION_BOX, FALLEN_PIPE, GATE_VALVE, RELIEF_VALVE, SHOWER, TOOL_CRIB, SUMP_PUMP,
		FLOOR_HATCH, CUBBY, WORKBENCH, TOOLBOX, BEDROLL, NOOK_CRATE, LOCKER, LOCKER_TOP, COAL_HEAP
	}

	/** Room furnishings: one per furnished room, along its blind side. */
	public enum Furnishing { NONE, SHOWERS, TOOL_CRIB, PUMP_SET, HATCH, JUNCTION_BANK, WORKBENCH, REST_NOOK, PIPE_STOCK }

	/**
	 * One detail in a column: {@code dy} over the floor, {@code facing} (Level2Layout.WEST/NORTH/EAST/SOUTH: the way it
	 * looks, into the tunnel or room), {@code part} for two-block things, {@code arg}: a line's colour for valves, 1 for a
	 * weeping relief valve (+4), the loot table for containers ({@link #lootTable}).
	 */
	public record Placed(Thing thing, int dy, int facing, int part, int arg) {}

	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
	private static final int G = Level2Layout.GRID;
	/** Loot tables (chests/level_2/NAME) for containers placed here. */
	public static final String[] LOOT = {"tool_crib", "cubby", "toolbox", "lockers"};
	public static final int LOOT_CRIB = 0, LOOT_CUBBY = 1, LOOT_TOOLBOX = 2, LOOT_LOCKER = 3;

	/** Rates (per stretch, per room, per column): kept here so the census and THINGS.md can quote them. */
	static final double GATE_VALVE = 0.30, RELIEF_VALVE = 0.10, WEEPING = 0.35, FALLEN_PIPE = 0.07, JUNCTION_BOX = 0.06,
			PUDDLE = 1.0 / 40, SOOT = 1.0 / 70, RAG_PILE = 1.0 / 100, DRAIN_GRATE = 0.30, COAL_HEAP = 1.0 / 30,
			ROOM = 0.6, DEAD_END = 0.6, BEND = 0.12, JUNCTION = 0.06;

	/**
	 * Region leanings, by Level2Layout.Region order (MAINS, STEAM_GALLERIES, OLD_BRICK, FLOODED_SUMPS, FURNACE_WORKS,
	 * COLD_MAINS): standing water gathers by the sumps and sweats out of the cold mains; soot lies thick round the
	 * furnaces and the galleries' vents, and the wet washes it away.
	 */
	static final double[] PUDDLE_LEAN = {1, 0.8, 1.3, 3, 0.25, 2}, SOOT_LEAN = {1, 2, 0.8, 0.3, 4, 0.3};

	private Level2Details() {}

	/** A rate's multiplier at (x, z): the region's leaning, faded in from its border. */
	static double lean(Level2Layout l, int x, int z, double[] by) {
		return 1 + (by[l.region(x, z).ordinal()] - 1) * l.regionWeight(x, z);
	}

	/** Global node index and offset from its centre: {I, J, dx, dz} (as Level2Layout.locate). */
	static int[] locate(int x, int z) {
		int I = Math.floorDiv(x, G), J = Math.floorDiv(z, G);
		return new int[] {I, J, x - (I * G + 4), z - (J * G + 4)};
	}

	/** Half width of node (I, J)'s open square (1: a 3 x 3 junction, 2: a 5 x 5 room), or 0 if it isn't a plain open node. */
	static int half(Level2Layout l, int I, int J) {
		if (!l.nodeOpen(I, J)) return 0;
		int cx = I * G + 4, cz = J * G + 4;
		if (l.kindAt(cx, cz) != Level2Layout.K_PLAIN || !tunnel(l, cx, cz)) return 0;
		for (int h = 2; h >= 1; h--)
			if (tunnel(l, cx + h, cz + h) && tunnel(l, cx - h, cz - h) && tunnel(l, cx + h, cz - h) && tunnel(l, cx - h, cz + h)) return h;
		return 0;
	}

	private static boolean tunnel(Level2Layout l, int x, int z) {
		return l.cell(x, z) == Level2Layout.Cell.TUNNEL && l.door(x, z) == null && l.gate(x, z) == null;
	}

	/** Tunnels leaving node (I, J). */
	static int degree(Level2Layout l, int I, int J) {
		return (l.eastEdge(I, J) ? 1 : 0) + (l.eastEdge(I - 1, J) ? 1 : 0) + (l.southEdge(I, J) ? 1 : 0) + (l.southEdge(I, J - 1) ? 1 : 0);
	}

	/** The node's blind side its furnishing stands against (no tunnel leaves it; a dead end's far wall first), or -1. */
	public static int blindSide(Level2Layout l, int I, int J) {
		int cx = I * G + 4, cz = J * G + 4, h = half(l, I, J);
		if (h == 0) return -1;
		if (degree(l, I, J) == 1) {
			for (int d = 0; d < 4; d++) if (l.open(cx - STEP[d][0] * (h + 1), cz - STEP[d][1] * (h + 1)) && !l.open(cx + STEP[d][0] * (h + 1), cz + STEP[d][1] * (h + 1))) return d;
		}
		int first = (int) (l.roll(800, I, J) * 4);
		for (int t = 0; t < 4; t++) {
			int d = (first + t) % 4;
			if (!l.open(cx + STEP[d][0] * (h + 1), cz + STEP[d][1] * (h + 1))) return d;
		}
		return -1;
	}

	/**
	 * How node (I, J) is furnished: rooms and dead ends often (a dead end holding a crate never), a junction with a
	 * blind side now and then.
	 */
	public static Furnishing furnishing(Level2Layout l, int I, int J) {
		int h = half(l, I, J);
		if (h == 0 || blindSide(l, I, J) < 0) return Furnishing.NONE;
		int deg = degree(l, I, J);
		int cx = I * G + 4, cz = J * G + 4;
		if (deg == 1 && h == 1) for (int d = 0; d < 4; d++) if (l.storage(cx + STEP[d][0], cz + STEP[d][1]) != null) return Furnishing.NONE;
		double chance = h == 2 ? ROOM : deg == 1 ? DEAD_END : deg == 2 ? BEND : JUNCTION;
		if (l.roll(801, I, J) >= chance) return Furnishing.NONE;
		// weights: SHOWERS, TOOL_CRIB, PUMP_SET, HATCH, JUNCTION_BANK, WORKBENCH, REST_NOOK, PIPE_STOCK
		double[] w = {0.7, 0.8, 1.2, 1.3, 1.6, 1.0, 1.0, 1.4};
		// the region leans it: pumps by the sumps, showers by the furnaces, banks of boxes in the galleries
		switch (l.nodeRegion(I, J)) {
			case FLOODED_SUMPS -> w[2] *= 3;
			case FURNACE_WORKS -> { w[0] *= 2.5; w[3] *= 0.5; }
			case STEAM_GALLERIES -> w[4] *= 2;
			case OLD_BRICK -> { w[5] *= 1.6; w[6] *= 1.6; }
			case COLD_MAINS -> w[7] *= 1.8;
			default -> {}
		}
		double sum = 0;
		for (double v : w) sum += v;
		double r = l.roll(802, I, J) * sum;
		for (int i = 0; i < w.length; i++) {
			if ((r -= w[i]) < 0) return Furnishing.values()[i + 1];
		}
		return Furnishing.PIPE_STOCK;
	}

	/** Everything this column holds, bottom up. */
	public static List<Placed> column(Level2Layout l, int x, int z) {
		List<Placed> out = new ArrayList<>(2);
		if (!tunnel(l, x, z) || Level2Landmarks.of(l).covers(x, z)) return out;   // the places lane's sites furnish themselves
		// the world lane's shapes keep their own floors: pits, shafts, the manifold, crawlspaces, pipe-hop trenches
		Level2Layout.Shape shape = l.shapeAt(x, z);
		if (shape != Level2Layout.Shape.TUNNEL && shape != Level2Layout.Shape.GALLERY || l.crawl(x, z) || l.hop(x, z) != 0 || l.manifold(x, z)) return out;
		int wet = l.waterTop(x, z);
		if (wet != Level2Layout.DRY && wet >= l.floorY(x, z) + 1) return out;   // nothing stands in the sumps' water
		int[] p = locate(x, z);
		int I = p[0], J = p[1], dx = p[2], dz = p[3];
		int h = half(l, I, J);
		boolean inRoom = h > 0 && Math.abs(dx) <= h && Math.abs(dz) <= h;
		if (inRoom) {
			furnish(l, out, x, z, I, J, h, dx, dz);
			if (!out.isEmpty()) return out;
		} else stretch(l, out, x, z, I, J, dx, dz);
		floor(l, out, x, z, I, J, dx, dz);
		return out;
	}

	/** A furnishing's piece at offset (dx, dz) from its room's centre, if any. */
	private static void furnish(Level2Layout l, List<Placed> out, int x, int z, int I, int J, int h, int dx, int dz) {
		Furnishing f = furnishing(l, I, J);
		if (f == Furnishing.NONE) return;
		int d = blindSide(l, I, J);
		int[] u = STEP[d], v = STEP[(d + 1) % 4];
		int in = d ^ 2, along = (d + 1) % 4;
		// position in the node's frame: a = how far toward the blind side (h = against it, a == W), t = along it
		int a = dx * u[0] + dz * u[1] - (h - 2), t = dx * v[0] + dz * v[1];
		int T = h;   // |t| <= T
		boolean wallFree = l.service(x, l.floorY(x, z) + 2, z) == null;
		boolean topFree = l.service(x, Level2Layout.PIPE_Y, z) == null && l.bulb(x, z) == null && l.pipe(x, z) == null;
		switch (f) {
			case SHOWERS -> {
				if (a == 2 && Math.abs(t) == 1 && topFree) out.add(new Placed(Thing.SHOWER, 3, in, 0, 0));
				if (a == 1 && Math.abs(t) == 1) out.add(new Placed(Thing.DRAIN_GRATE, 0, 0, 0, 0));
				if (a == 2 && t == 0 && T == 2) out.add(new Placed(Thing.RAG_PILE, 1, in, 0, 0));
			}
			case TOOL_CRIB -> {
				if (a == 2 && t == 0) out.add(new Placed(Thing.TOOL_CRIB, 1, in, 0, LOOT_CRIB));
				if (a == 2 && t == 1 && wallFree) out.add(new Placed(Thing.JUNCTION_BOX, 2, in, 0, 0));
			}
			case PUMP_SET -> {
				if (a == 2 && t == 0) out.add(new Placed(Thing.SUMP_PUMP, 1, in, 0, 0));
				if (a == 1 && t == 0) out.add(new Placed(Thing.DRAIN_GRATE, 0, 0, 0, 0));
				if (a >= 1 && Math.abs(t) == 1) out.add(new Placed(Thing.PUDDLE, 0, 0, 0, 0));
			}
			case HATCH -> {
				if (a == 1 && t == 0) {
					out.add(new Placed(Thing.CUBBY, -1, in, 0, LOOT_CUBBY));
					out.add(new Placed(Thing.FLOOR_HATCH, 0, along, 0, 0));
				}
			}
			case JUNCTION_BANK -> {
				if (a == 2 && Math.abs(t) <= 1 && wallFree) out.add(new Placed(Thing.JUNCTION_BOX, 2, in, 0, 0));
				if (a == 2 && t == -T) out.add(new Placed(Thing.RAG_PILE, 1, in, 0, 0));
			}
			case WORKBENCH -> {
				if (a == 2 && t == 0) out.add(new Placed(Thing.WORKBENCH, 1, in, 0, 0));
				if (a == 2 && t == 1) out.add(new Placed(Thing.TOOLBOX, 1, in, 0, LOOT_TOOLBOX));
				if (a == 2 && t == -1) out.add(new Placed(Thing.RAG_PILE, 1, in, 0, 0));
			}
			case REST_NOOK -> {
				if (a == 2 && t == -1) out.add(new Placed(Thing.BEDROLL, 1, along, 0, 0));
				// somebody slept here: a bedroll, and their locker (the places lane's) at its head, or a crate
				if (a == 2 && t == 1) {
					if (l.roll(803, I, J) < 0.5 && wallFree) {
						out.add(new Placed(Thing.LOCKER, 1, in, 0, LOOT_LOCKER));
						out.add(new Placed(Thing.LOCKER_TOP, 2, in, 0, 0));
					} else out.add(new Placed(Thing.NOOK_CRATE, 1, in, 0, LOOT_CUBBY));
				}
			}
			case PIPE_STOCK -> {
				// two lengths of pipe lying along the blind wall, end to end
				if (a == 2 && t >= -T && t <= T - 1 && (T == 2 || t <= 0)) out.add(new Placed(Thing.FALLEN_PIPE, 1, along, (t + T) % 2 == 0 ? 0 : 1, 0));
			}
			default -> {}
		}
	}

	/**
	 * The stretch of tunnel from node (I, J) east (alongX) or south: valves on its line, a relief valve and a junction
	 * box on its walls, a fallen pipe along one side. k = blocks from the start node (1..7).
	 */
	private static void stretch(Level2Layout l, List<Placed> out, int x, int z, int I, int J, int dx, int dz) {
		boolean alongX = Math.abs(dz) <= 1 && Math.abs(dx) >= 2;
		boolean alongZ = Math.abs(dx) <= 1 && Math.abs(dz) >= 2;
		if (alongX == alongZ) return;
		int sI = alongX ? (dx > 0 ? I : I - 1) : I, sJ = alongZ ? (dz > 0 ? J : J - 1) : J;
		if (!(alongX ? l.eastEdge(sI, sJ) : l.southEdge(sI, sJ))) return;
		int k = alongX ? (dx > 0 ? dx : dx + G) : (dz > 0 ? dz : dz + G);
		int side = alongX ? dz : dx;
		int salt = alongX ? 0 : 1;
		// centre line of the stretch at this k
		int cx = alongX ? x : sI * G + 4, cz = alongX ? sJ * G + 4 : z;
		int[] pipe = l.pipe(cx, cz);
		boolean line = pipe != null && pipe[0] != Level2Layout.GREY && pipe[1] == 0;
		// a gate valve in the line's pipe, mid-stretch
		if (side == 0 && k == 4 && line && l.leak(x, z) == null && l.valve(x, z) == null && l.roll(810 + salt, sI, sJ) < GATE_VALVE) {
			out.add(new Placed(Thing.GATE_VALVE, 3, alongX ? Level2Layout.EAST : Level2Layout.SOUTH, 0, pipe[0]));
			return;
		}
		if (side == 0) return;
		int wallDir = alongX ? (side > 0 ? Level2Layout.SOUTH : Level2Layout.NORTH) : (side > 0 ? Level2Layout.EAST : Level2Layout.WEST);
		if (l.open(x + STEP[wallDir][0], z + STEP[wallDir][1]) || l.gauge(x, z) >= 0) return;
		int into = wallDir ^ 2;
		int pickSide = l.roll(811 + salt, sI, sJ) < 0.5 ? -1 : 1;
		// a relief valve on the wall beside a line, at k = 3
		if (k == 3 && side == pickSide && line && l.service(x, l.floorY(x, z) + 2, z) == null && l.roll(812 + salt, sI, sJ) < RELIEF_VALVE) {
			int weeping = l.roll(813 + salt, sI, sJ) < WEEPING ? 4 : 0;
			out.add(new Placed(Thing.RELIEF_VALVE, 2, into, 0, pipe[0] | weeping));
			return;
		}
		// a junction box at k = 5
		if (k == 5 && side == -pickSide && l.service(x, l.floorY(x, z) + 2, z) == null && l.roll(814 + salt, sI, sJ) < JUNCTION_BOX) {
			out.add(new Placed(Thing.JUNCTION_BOX, 2, into, 0, 0));
			return;
		}
		// a fallen length of pipe along the wall, k = 2..3 or 5..6
		if (l.roll(815 + salt, sI, sJ) < FALLEN_PIPE && side == pickSide) {
			int k0 = l.roll(816 + salt, sI, sJ) < 0.5 ? 2 : 5;
			if (k == k0 || k == k0 + 1) {
				out.add(new Placed(Thing.FALLEN_PIPE, 1, alongX ? Level2Layout.EAST : Level2Layout.SOUTH, k == k0 ? 0 : 1, 0));
			}
		}
	}

	/** Puddles and soot in the floor, a rag pile against a wall, drain grates at plain junctions. */
	private static void floor(Level2Layout l, List<Placed> out, int x, int z, int I, int J, int dx, int dz) {
		if (!out.isEmpty() || l.grate(x, z) || l.storage(x, z) != null) return;
		if (dx == 0 && dz == 0) {
			if (l.kindAt(x, z) == Level2Layout.K_PLAIN && l.roll(820, x, z) < DRAIN_GRATE) out.add(new Placed(Thing.DRAIN_GRATE, 0, 0, 0, 0));
			return;
		}
		double r = l.roll(821, x, z), puddle = PUDDLE * lean(l, x, z, PUDDLE_LEAN), soot = SOOT * lean(l, x, z, SOOT_LEAN);
		if (r < puddle) out.add(new Placed(Thing.PUDDLE, 0, 0, 0, 0));
		else if (r < puddle + soot) out.add(new Placed(Thing.SOOT, 0, 0, 0, 0));
		// coal spilled against the walls round the furnaces (the places lane's heaps), only in the furnace works
		double coal = COAL_HEAP * l.weight(Level2Layout.Region.FURNACE_WORKS, x, z);
		if (coal > 0 && l.roll(824, x, z) < coal) {
			for (int d = 0; d < 4; d++) {
				if (!l.open(x + STEP[d][0], z + STEP[d][1])) {
					out.add(new Placed(Thing.COAL_HEAP, 1, 0, 0, 1 + (int) (l.roll(825, x, z) * 3)));
					return;
				}
			}
		}
		if (l.roll(822, x, z) < RAG_PILE) {
			for (int d = 0; d < 4; d++) {
				if (!l.open(x + STEP[d][0], z + STEP[d][1])) {
					out.add(new Placed(Thing.RAG_PILE, 1, (int) (l.roll(823, x, z) * 4), 0, 0));
					break;
				}
			}
		}
	}

	/** The loot table path ("chests/level_2/NAME") of a container placed here at {@code dy}, or null. */
	public static String lootTable(Level2Layout l, int x, int dy, int z) {
		for (Placed p : column(l, x, z)) {
			if (p.dy() != dy) continue;
			if (p.thing() == Thing.TOOL_CRIB || p.thing() == Thing.CUBBY || p.thing() == Thing.TOOLBOX || p.thing() == Thing.NOOK_CRATE
					|| p.thing() == Thing.LOCKER)
				return "chests/level_2/" + LOOT[p.arg()];
		}
		return null;
	}
}
