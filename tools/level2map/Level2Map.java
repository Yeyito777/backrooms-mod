import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Layout.EdgeShape;
import com.yeyito.backrooms.world.Level2Layout.Region;
import com.yeyito.backrooms.world.Level2Layout.Shape;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Top-down map of Level 2 for a seed, from Level2Layout alone. Each region tints the tunnels as strongly as its weight
 * (Mains grey, Steam galleries white, Old brick brick red, Flooded sumps teal, Furnace works orange, Cold mains ice
 * blue); water darker blue, sunk floors (pits, trenches, sumps) darker, high ceilings lighter, crawlspaces orange,
 * shafts and their lower runs violet (lower runs dimmed under walls), ladders yellow, catwalks cyan, alcoves green.
 * The manifold is outlined magenta. Walls dark; boiler rooms dark red; line pipes in their colour, cracked joints white,
 * pressure doors magenta, valves green, landings cyan.
 *
 * <p>Usage: {@code Level2Map SEED SX0 SZ0 SECTORS SCALE out.png}, or {@code Level2Map stats SECTORS SEED...}: each
 * region's share of the tunnels, shape counts and manifold spacing (one per N blocks) over SECTORS x SECTORS sectors.
 *
 * <p>Build: {@code javac -cp JSPECIFY.jar -d /tmp/l2 src/main/java/com/yeyito/backrooms/world/Level2{Layout,Shapes,Boiler,Loot,Landmarks}.java
 * tools/level2map/Level2Map.java && java -cp /tmp/l2 Level2Map 0 -1 -1 3 2 /tmp/l2.png}
 */
public final class Level2Map {
	private static final Map<Region, Integer> TINT = new EnumMap<>(Map.of(
			Region.MAINS, 0x6a6a64, Region.STEAM_GALLERIES, 0xd8d8d0, Region.OLD_BRICK, 0xa04a30,
			Region.FLOODED_SUMPS, 0x2a8a80, Region.FURNACE_WORKS, 0xe07020, Region.COLD_MAINS, 0x90c8f0));

	public static void main(String[] args) throws Exception {
		if (args[0].equals("stats")) {
			int n = Integer.parseInt(args[1]);
			for (int i = 2; i < args.length; i++) stats(Long.parseLong(args[i]), n);
			return;
		}
		long seed = Long.parseLong(args[0]);
		int sx0 = Integer.parseInt(args[1]), sz0 = Integer.parseInt(args[2]), n = Integer.parseInt(args[3]), scale = Integer.parseInt(args[4]);
		Level2Layout l = new Level2Layout(seed);
		int size = n * Level2Layout.SECTOR;
		BufferedImage img = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
		int[] colours = {0xd03030, 0xe0c020, 0x3070e0, 0x707070};
		for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
			int x = sx0 * Level2Layout.SECTOR + i, z = sz0 * Level2Layout.SECTOR + j;
			Level2Layout.Cell cell = l.cell(x, z);
			int c;
			if (cell == Level2Layout.Cell.WALL) {
				c = l.lowerRun(x, z) != null ? 0x30204a : 0x1a1a1a;
				if (l.pipe(x, z) != null) c = colours[l.pipe(x, z)[0]] / 2 & 0x7f7f7f;
			} else if (cell == Level2Layout.Cell.BOILER) c = 0x502018;
			else if (cell == Level2Layout.Cell.SHAFT) c = 0x000040;
			else {
				c = mix(0x5a5a55, TINT.get(l.region(x, z)), 0.25 + 0.6 * l.regionWeight(x, z));
				int floor = l.floorY(x, z), ceiling = l.ceilingY(x, z);
				if (ceiling > Level2Layout.CEILING_Y) c = mix(c, 0xffffff, Math.min(0.5, (ceiling - Level2Layout.CEILING_Y) * 0.08));
				if (floor < Level2Layout.FLOOR_Y) c = mix(c, 0x000000, 0.25);
				if (l.waterTop(x, z) != Level2Layout.DRY) c = mix(c, 0x1040c0, 0.55);
				if (l.crawl(x, z)) c = 0xe08020;
				if (l.catwalk(x, z)) c = 0x40e0e0;
				if (l.alcove(x, z) >= 0) c = 0x40c040;
				if (l.lowerRun(x, z) != null) c = mix(c, 0x8040c0, 0.5);
				if (l.ladder(x, z) >= 0) c = 0xffff00;
				int[] p = l.pipe(x, z);
				if (p != null && p[0] != Level2Layout.GREY) c = colours[p[0]];
				if (l.leak(x, z) != null) c = 0xffffff;
				if (l.door(x, z) != null) c = 0xff00ff;
				if (l.valve(x, z) != null) c = 0x00ff40;
				if (l.gate(x, z) != null) c = 0x00ffff;
			}
			int[] m = l.manifoldRect(x, z);
			if (m != null && (x == m[0] || x == m[2] || z == m[1] || z == m[3])) c = 0xff40ff;
			for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) img.setRGB(i * scale + a, j * scale + b, c);
		}
		ImageIO.write(img, "png", new File(args[5]));
	}

	private static int mix(int a, int b, double t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return r << 16 | g << 8 | bl;
	}

	/** Region shares of the tunnel columns, node and run shape counts, manifolds and their spacing. */
	private static void stats(long seed, int n) {
		Level2Layout l = new Level2Layout(seed);
		int half = n / 2;
		Map<Region, Integer> area = new EnumMap<>(Region.class);
		Map<Shape, Integer> shapes = new EnumMap<>(Shape.class);
		Map<EdgeShape, Integer> edges = new EnumMap<>(EdgeShape.class);
		int tunnels = 0, flooded = 0, runs = 0, manifolds = 0;
		for (int sx = -half; sx < n - half; sx++) for (int sz = -half; sz < n - half; sz++) {
			Level2Layout.Sector s = l.sector(sx, sz);
			runs += s.runs.size();
			if (l.manifoldOf(sx, sz) != null) manifolds++;
			for (int i = 0; i < Level2Layout.N; i++) for (int j = 0; j < Level2Layout.N; j++) {
				int I = sx * Level2Layout.N + i, J = sz * Level2Layout.N + j;
				if (!l.nodeOpen(I, J)) continue;
				shapes.merge(l.shape(I, J), 1, Integer::sum);
				if (l.eastEdge(I, J)) edges.merge(l.edgeShape(I, J, true), 1, Integer::sum);
				if (l.southEdge(I, J)) edges.merge(l.edgeShape(I, J, false), 1, Integer::sum);
			}
			for (int x = 0; x < Level2Layout.SECTOR; x += 2) for (int z = 0; z < Level2Layout.SECTOR; z += 2) {
				int wx = s.originX() + x, wz = s.originZ() + z;
				if (l.cell(wx, wz) != Level2Layout.Cell.TUNNEL) continue;
				tunnels++;
				area.merge(l.region(wx, wz), 1, Integer::sum);
				if (l.flooded(wx, wz)) flooded++;
			}
		}
		double side = n * Level2Layout.SECTOR;
		System.out.println("seed " + seed + ", " + n + "x" + n + " sectors (" + (int) side + " blocks square)");
		for (Region r : Region.values()) System.out.printf("  %-16s %5.1f%%%n", r, 100.0 * area.getOrDefault(r, 0) / tunnels);
		System.out.println("  nodes " + shapes + "  runs " + edges);
		System.out.printf("  flooded %.1f%% of tunnels, lower runs %d (one per %.0f), manifolds %d (one per %.0f)%n",
				100.0 * flooded / tunnels, runs, side / Math.sqrt(Math.max(1, runs)), manifolds, side / Math.sqrt(Math.max(1, manifolds)));
	}
}
