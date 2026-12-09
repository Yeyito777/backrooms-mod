import com.yeyito.backrooms.world.Level2Landmarks;
import com.yeyito.backrooms.world.Level2Layout;
import java.util.*;

/**
 * How often each Level 2 feature generates, for rarity tiers (design/rarity/WORLD.md). Counts instances in a square of
 * side 2 * RADIUS around the origin over the given seeds and prints one per how many blocks each comes (spacing =
 * sqrt(area / count)) and its tier.
 *
 * <ul>
 * <li>Landmarks ({@link Level2Landmarks}): by kind, counted by the sector they sit in (sectors whose middle is in the
 *     square); the surface hatch once per world.</li>
 * <li>Columns (full run only): the layout's own features as connected patches of columns: cracked joints, stash
 *     doors, valves, gauge panels, lit and dead bulbs, crates and cabinets, grating; the manifold; free nodes.</li>
 * <li>Sectors and regions (untiered: areas, not finds).</li>
 * </ul>
 *
 * <p>Usage: {@code javac -cp JSPECIFY_JAR -sourcepath src/main/java -implicit:class -d /tmp/l2c
 * src/main/java/com/yeyito/backrooms/world/{Level2Layout,Level2Landmarks}.java tools/level2census/Level2Census.java
 * && java -cp /tmp/l2c:JSPECIFY_JAR Level2Census [sites] RADIUS SEED...} ({@code sites}: landmarks only, seconds).
 */
public final class Level2Census {
	private static final Map<String, Long> count = new TreeMap<>();
	private static final Set<String> untiered = new HashSet<>();

	private static void add(String k, long n) { count.merge(k, n, Long::sum); }

	private static void area(String k, long n) {
		add(k, n);
		untiered.add(k);
	}

	public static void main(String[] args) {
		boolean sitesOnly = args[0].equals("sites");
		if (sitesOnly) args = Arrays.copyOfRange(args, 1, args.length);
		int radius = Integer.parseInt(args[0]);
		int seeds = args.length - 1;
		for (int a = 1; a < args.length; a++) {
			long seed = Long.parseLong(args[a]);
			Level2Layout l = new Level2Layout(seed);
			Level2Landmarks m = Level2Landmarks.of(l);
			sectors(l, m, radius);
			if (!sitesOnly) columns(l, m, radius);
		}
		double area = (double) (2L * radius) * (2L * radius) * seeds;
		List<Map.Entry<String, Long>> rows = new ArrayList<>(count.entrySet());
		rows.sort(Comparator.comparingLong(e -> -e.getValue()));
		System.out.printf("%-44s %10s %12s  %s%n", "feature", "per seed", "one per N", "tier");
		for (var e : rows) {
			double per = e.getValue() / (double) seeds;
			double spacing = e.getValue() == 0 ? Double.POSITIVE_INFINITY : Math.sqrt(area / e.getValue());
			String tier = untiered.contains(e.getKey()) ? "-" : tier(spacing);
			System.out.printf("%-44s %10.1f %12.0f  %s%n", e.getKey(), per, spacing, tier);
		}
	}

	static String tier(double n) {
		return n < 24 ? "common" : n < 64 ? "uncommon" : n < 160 ? "rare" : n < 640 ? "epic" : n < 1280 ? "legendary" : "mythical";
	}

	private static void sectors(Level2Layout l, Level2Landmarks m, int radius) {
		int S = Level2Layout.SECTOR, N = Level2Layout.N;
		int lo = Math.floorDiv(-radius, S), hi = Math.floorDiv(radius - 1, S);
		for (int sx = lo; sx <= hi; sx++) for (int sz = lo; sz <= hi; sz++) {
			int mx = sx * S + S / 2, mz = sz * S + S / 2;
			if (Math.abs(mx) >= radius || Math.abs(mz) >= radius) continue;
			area("sectors (boiler room each, guaranteed)", 1);
			int free = 0;
			for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) {
				int I = sx * N + i, J = sz * N + j;
				area("node region: " + l.nodeRegion(I, J).name().toLowerCase(), 1);
				if (l.freeNode(I, J)) free++;
			}
			area("free nodes", free);
			for (Level2Landmarks.Site s : m.sector(sx, sz)) {
				if (s.kind() == Level2Landmarks.Kind.SURFACE_HATCH) continue;
				add("place: " + s.kind().name().toLowerCase(), 1);
			}
		}
		int[] h = m.hatchSector();
		String k = "place: surface_hatch (once per world)";
		add(k, h == null ? 0 : 1);
		untiered.add(k);
		if (h != null) {
			for (Level2Landmarks.Site s : m.sector(h[0], h[1]))
				if (s.kind() == Level2Landmarks.Kind.SURFACE_HATCH)
					System.err.println("surface hatch seed " + l.seed() + ": " + s.centreX() + "," + s.centreZ() + " ("
							+ Math.round(Math.hypot(s.centreX(), s.centreZ())) + " blocks out)");
		}
	}

	/** The layout's own features, column by column, as connected patches. */
	private static void columns(Level2Layout l, Level2Landmarks m, int radius) {
		int n = 2 * radius;
		String[] names = {"cracked joint", "valve (one per line)", "gauge panel", "bulb lit", "bulb dead", "crate", "cabinet",
				"grating", "manifold", "landmark footprint"};
		BitSet[] g = new BitSet[names.length];
		for (int i = 0; i < g.length; i++) g[i] = new BitSet(n * n);
		for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
			int x = i - radius, z = j - radius, k = j * n + i;
			if (m.covers(x, z)) {
				g[9].set(k);
				continue;
			}
			if (l.manifold(x, z)) g[8].set(k);
			if (!l.open(x, z)) continue;
			if (l.leak(x, z) != null) g[0].set(k);
			if (l.valve(x, z) != null) g[1].set(k);
			if (l.gauge(x, z) >= 0) g[2].set(k);
			int[] b = l.bulb(x, z);
			if (b != null) g[b[1] == 1 ? 3 : 4].set(k);
			int[] st = l.storage(x, z);
			if (st != null) g[st[0] == 0 ? 5 : 6].set(k);
			if (l.grate(x, z)) g[7].set(k);
		}
		for (int i = 0; i < names.length; i++) {
			if (i == 9) area(names[i] + " (patches)", components(g[i], n));
			else if (i == 1) area(names[i], components(g[i], n));
			else add(names[i], components(g[i], n));
		}
	}

	/** Connected (4-neighbour) patches of set cells. */
	static long components(BitSet g, int n) {
		BitSet seen = new BitSet(n * n);
		long c = 0;
		int[] stack = new int[1 << 16];
		for (int k = g.nextSetBit(0); k >= 0; k = g.nextSetBit(k + 1)) {
			if (seen.get(k)) continue;
			c++;
			int sp = 0;
			stack[sp++] = k;
			seen.set(k);
			while (sp > 0) {
				int q = stack[--sp], x = q % n, z = q / n;
				int[] nb = {x > 0 ? q - 1 : -1, x < n - 1 ? q + 1 : -1, z > 0 ? q - n : -1, z < n - 1 ? q + n : -1};
				for (int r : nb) {
					if (r < 0 || seen.get(r) || !g.get(r)) continue;
					seen.set(r);
					if (sp == stack.length) stack = Arrays.copyOf(stack, sp * 2);
					stack[sp++] = r;
				}
			}
		}
		return c;
	}
}
