import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Layout.Region;
import com.yeyito.backrooms.world.Level1Layout.Shape;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Top-down map of Level 1 for a seed, from Level1Layout alone. Each region tints the floor as strongly as its weight
 * (Loading tan, Cold Storage ice blue, Drainage teal, Machine Hall rust, Parking grey, Offices green); floors shaded by
 * height (sunk darker, raised lighter), ceilings over 9 a violet cast, low ceilings (4 high) an orange cast. Walls dark,
 * doorways up white, shutters down grey, service corridors orange, pillars black, racks brown, cage fences grey, water
 * blue, ramps yellow, catwalks and mezzanine decks cyan (offices on them magenta), containers in their colours (open
 * ones lighter), the Shipment's slot red. Landings are outlined green, lifts yellow, lit districts get a white dot.
 *
 * <p>Usage: {@code Level1Map SEED RADIUS SCALE out.png [CX CZ]}, or {@code Level1Map stats RADIUS SEED...}: each region's
 * share of the area, shape counts, yards (one per N blocks), the Shipment's slot and its distance from the origin.
 *
 * <p>Build: {@code javac -d /tmp/l1 src/main/java/com/yeyito/backrooms/world/Level1Layout.java tools/level1map/Level1Map.java
 * && java -cp /tmp/l1 Level1Map 0 400 2 /tmp/l1.png}
 */
public final class Level1Map {
	private static final Map<Region, Integer> TINT = new EnumMap<>(Map.of(
			Region.LOADING, 0xc8a870, Region.COLD_STORAGE, 0x90c8f0, Region.DRAINAGE, 0x30a090,
			Region.MACHINE_HALL, 0xb05030, Region.PARKING, 0x9090a0, Region.OFFICES, 0x60b060));
	private static final int[] CONTAINER = {0xb03020, 0x2050a0, 0x308040, 0xa06030};

	public static void main(String[] args) throws Exception {
		if (args[0].equals("stats")) {
			int radius = Integer.parseInt(args[1]);
			for (int i = 2; i < args.length; i++) stats(Long.parseLong(args[i]), radius);
			return;
		}
		long seed = Long.parseLong(args[0]);
		int radius = Integer.parseInt(args[1]);
		int scale = Integer.parseInt(args[2]);
		int cx = args.length > 5 ? Integer.parseInt(args[4]) : 0, cz = args.length > 5 ? Integer.parseInt(args[5]) : 0;
		Level1Layout l = new Level1Layout(seed);
		int size = radius * 2;
		BufferedImage img = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
		int[] ship = l.shipmentSlot();
		for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
			int x = cx + i - radius, z = cz + j - radius;
			int c = color(l, ship, x, z);
			for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) img.setRGB(i * scale + a, j * scale + b, c);
		}
		ImageIO.write(img, "png", new File(args[3]));
		if (ship != null) System.out.printf("shipment slot %d %d .. %d %d, %.0f from the origin%n", ship[0], ship[1], ship[2], ship[3], Math.hypot(ship[0], ship[1]));
	}

	static int color(Level1Layout l, int[] ship, int x, int z) {
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
		if (l.landing(dx, dz) && (lx == 1 || lz == 1 || lx == 46 || lz == 46)) return 0x00ff00;
		if (l.lift(dx, dz) && (lx == 1 || lz == 1 || lx == 46 || lz == 46)) return 0xffff00;
		if (l.litAtStart(dx, dz) && Math.abs(lx - 20) <= 1 && Math.abs(lz - 20) <= 1) return 0xffffff;
		if (ship != null && x >= ship[0] && x <= ship[2] && z >= ship[1] && z <= ship[3]) return 0xff0000;
		if (l.inLift(x, z)) return 0xffd000;
		if (l.pillar(x, z)) return 0x101010;
		if (l.onWallLine(x, z)) {
			return switch (l.door(x, z)) { case UP -> 0xf0f0f0; case DOWN -> 0x808080; case NONE -> l.corridorWall(x, z) ? 0x804010 : 0x303030; };
		}
		if (l.corridor(x, z)) return 0xe08020;
		Level1Layout.Container k = l.container(x, z);
		if (k != null) {
			int c = CONTAINER[k.color()];
			c = shade(c, 0.6 + 0.2 * k.tiers());
			return k.open() ? (k.lit() ? 0xffe080 : mix(c, 0xffffff, 0.4)) : c;
		}
		if (l.stairs(x, z) >= 0 || l.catwalkStair(x, z) != null || l.mezzanineStair(x, z) != null) return 0xffe000;
		int m = l.mezzanine(x, z);
		if (m >= 4 && m <= 6) return 0xc040c0;
		if (m != 0 || l.catwalk(x, z) != 0) return m == 2 || l.catwalk(x, z) == 2 ? 0x208080 : 0x40d0d0;
		if (l.wellRail(x, z)) return 0xe0e000;
		if (l.rack(x, z)) return 0x6a4020;
		if (l.cageFence(x, z)) return 0x909090;
		if (l.waterY(x, z) != Integer.MIN_VALUE) {
			if (l.channelBridge(x, z)) return 0x506070;
			return l.floorY(x, z) < -2 ? 0x103070 : 0x3070b0;
		}
		int c = mix(0xd8d0c0, TINT.get(l.region(x, z)), 0.25 + 0.6 * l.regionWeight(x, z));
		int f = l.floorY(x, z), ceil = l.ceilingY(x, z) - f;
		c = shade(c, 1 + f * 0.08);
		if (ceil > 9) c = mix(c, 0x8040c0, 0.25);
		if (ceil <= 5) c = mix(c, 0xe08040, 0.2);
		if (l.lamp(x, z)) c = shade(c, 1.25);
		return c;
	}

	static int mix(int a, int b, double t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}

	static int shade(int c, double k) {
		int r = Math.min(255, (int) (((c >> 16) & 255) * k)), g = Math.min(255, (int) (((c >> 8) & 255) * k)), b = Math.min(255, (int) ((c & 255) * k));
		return (r << 16) | (g << 8) | b;
	}

	static void stats(long seed, int radius) {
		Level1Layout l = new Level1Layout(seed);
		EnumMap<Region, Integer> area = new EnumMap<>(Region.class);
		int total = 0;
		for (int x = -radius; x < radius; x += 4) for (int z = -radius; z < radius; z += 4) {
			area.merge(l.region(x, z), 1, Integer::sum);
			total++;
		}
		EnumMap<Shape, Integer> shapes = new EnumMap<>(Shape.class);
		int corridors = 0, edges = 0, n = radius / Level1Layout.DISTRICT;
		java.util.Set<Long> yards = new java.util.HashSet<>();
		for (int dx = -n; dx < n; dx++) for (int dz = -n; dz < n; dz++) {
			shapes.merge(l.shape(dx, dz), 1, Integer::sum);
			for (int o = 0; o < 2; o++) {
				edges++;
				if (l.edge(o, dx, dz) == Level1Layout.Edge.CORRIDOR) corridors++;
			}
			int[] y = l.yardOf(dx, dz);
			if (y != null) yards.add(Level1Layout.key(y[0], y[1]));
		}
		StringBuilder sb = new StringBuilder("seed " + seed + ": regions");
		for (var e : area.entrySet()) sb.append(String.format(" %s %.0f%%", e.getKey(), 100.0 * e.getValue() / total));
		sb.append("\n  shapes");
		for (var e : shapes.entrySet()) sb.append(" ").append(e.getKey()).append(" ").append(e.getValue());
		double side = 2.0 * n * Level1Layout.DISTRICT;
		sb.append(String.format("%n  corridors %d of %d edges; yards %d (one per %.0f blocks)", corridors, edges, yards.size(),
				yards.isEmpty() ? 0 : Math.sqrt(side * side / yards.size())));
		int[] ship = l.shipmentSlot();
		sb.append(ship == null ? "\n  no shipment slot" : String.format("%n  shipment slot at %d %d, %.0f from the origin", ship[0], ship[1], Math.hypot(ship[0], ship[1])));
		var a = Level1Layout.class;
		int[] s = l.sector(0, 0);
		sb.append(String.format("%n  origin sector's landing %d %d region %s", s[0], s[1], l.region(s[0] * 48 + 20, s[1] * 48 + 24)));
		System.out.println(sb);
	}
}
