import com.yeyito.backrooms.world.Level1Landmarks;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Props;
import java.util.*;

/**
 * How often each Level 1 feature generates, for rarity tiers (design/rarity/WORLD.md). Counts instances in a square of
 * side 2 * RADIUS around the origin over the given seeds and prints one per how many blocks each comes (spacing =
 * sqrt(area / count)) and its tier.
 *
 * <ul>
 * <li>Props: every {@link Level1Props.Kind} is counted as connected patches of columns holding it (a pallet stack, a
 *     rack run, a lift), so new props show up here with no change to this tool.</li>
 * <li>Floors: puddles, hazard lines; doorways up / down (one per 4-wide slot).</li>
 * <li>Districts: lit at start (not a landing), kinds, regions (untiered: areas, not finds).</li>
 * <li>Landmarks ({@link Level1Landmarks}): by kind, counted by the district they sit in; the dispatch bay once per world.</li>
 * </ul>
 *
 * <p>Usage: {@code javac -cp JSPECIFY_JAR -sourcepath src/main/java -implicit:class -d /tmp/l1c
 * src/main/java/com/yeyito/backrooms/world/{Level1Layout,Level1Props,Level1Landmarks}.java tools/level1census/Level1Census.java
 * && java -cp /tmp/l1c:JSPECIFY_JAR Level1Census RADIUS SEED...} ({@code sites} first: landmarks and plain districts only, seconds;
 * the full run takes ~15 min at RADIUS 4096 x 8 seeds).
 */
public final class Level1Census {
	private static final Map<String, Long> count = new TreeMap<>();
	private static final Set<String> untiered = new HashSet<>();

	private static void add(String k, long n) { count.merge(k, n, Long::sum); }

	public static void main(String[] args) {
		boolean sitesOnly = args[0].equals("sites");
		if (sitesOnly) args = Arrays.copyOfRange(args, 1, args.length);
		int radius = Integer.parseInt(args[0]);
		int seeds = args.length - 1;
		for (int a = 1; a < args.length; a++) {
			long seed = Long.parseLong(args[a]);
			Level1Props p = new Level1Props(new Level1Layout(seed));
			if (!sitesOnly) columns(p, radius);
			districts(p, radius);
		}
		double area = (double) (2L * radius) * (2L * radius) * seeds;
		List<Map.Entry<String, Long>> rows = new ArrayList<>(count.entrySet());
		rows.sort(Comparator.comparingLong(e -> -e.getValue()));
		System.out.printf("%-40s %10s %12s  %s%n", "feature", "per seed", "one per N", "tier");
		for (var e : rows) {
			double per = e.getValue() / (double) seeds;
			double spacing = e.getValue() == 0 ? Double.POSITIVE_INFINITY : Math.sqrt(area / e.getValue());
			String tier = untiered.contains(e.getKey()) ? "-" : tier(spacing);
			System.out.printf("%-40s %10.1f %12.0f  %s%n", e.getKey(), per, spacing, tier);
		}
	}

	static String tier(double n) {
		return n < 24 ? "common" : n < 64 ? "uncommon" : n < 160 ? "rare" : n < 640 ? "epic" : n < 1280 ? "legendary" : "mythical";
	}

	/** Props and floors, column by column, as connected patches. */
	private static void columns(Level1Props p, int radius) {
		Level1Layout l = p.layout();
		Level1Landmarks lm = p.landmarks();
		int n = 2 * radius;
		Level1Props.Kind[] kinds = Level1Props.Kind.values();
		BitSet[] g = new BitSet[kinds.length];
		String[] extra = {"puddle", "doorway up", "doorway down", "landmark footprint"};
		BitSet[] e = new BitSet[extra.length];
		for (int i = 0; i < e.length; i++) e[i] = new BitSet(n * n);
		for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
			int x = i - radius, z = j - radius, k = j * n + i;
			if (lm.covers(x, z)) {
				e[3].set(k);
				continue;
			}
			for (Level1Props.Prop q : p.column(x, z)) {
				if (q == null) continue;
				int o = q.kind().ordinal();
				if (g[o] == null) g[o] = new BitSet(n * n);
				g[o].set(k);
			}
			if (l.floor(x, z) == Level1Layout.Floor.PUDDLE && !l.solid(x, z)) e[0].set(k);
			Level1Layout.Door d = l.door(x, z);
			if (d == Level1Layout.Door.UP) e[1].set(k);
			else if (d == Level1Layout.Door.DOWN) e[2].set(k);
		}
		for (int o = 0; o < kinds.length; o++) if (g[o] != null) add("prop: " + kinds[o].name().toLowerCase(), components(g[o], n));
		for (int i = 0; i < 3; i++) add(extra[i], components(e[i], n));
	}

	/** Districts whose middle lies in the square: kinds, regions, lit ones, landmarks. */
	private static void districts(Level1Props p, int radius) {
		Level1Layout l = p.layout();
		Level1Landmarks lm = p.landmarks();
		int D = Level1Layout.DISTRICT;
		int lo = Math.floorDiv(-radius, D), hi = Math.floorDiv(radius - 1, D);
		for (int dx = lo; dx <= hi; dx++) for (int dz = lo; dz <= hi; dz++) {
			int mx = dx * D + D / 2, mz = dz * D + D / 2;
			if (Math.abs(mx) >= radius || Math.abs(mz) >= radius) continue;
			region("districts (all)", 1);
			region("district region: " + l.districtRegion(dx, dz).name().toLowerCase(), 1);
			region("district kind: " + l.kind(dx, dz).name().toLowerCase(), 1);
			if (l.landing(dx, dz)) region("landing (guaranteed)", 1);
			if (l.lift(dx, dz)) region("freight lift (guaranteed)", 1);
			if (l.litAtStart(dx, dz) && !l.landing(dx, dz)) add("place: lit district", 1);
			if (!l.plainDistrict(dx, dz)) region("district not plain (shapes)", 1);
			Level1Landmarks.Site s = lm.district(dx, dz);
			if (s != null && s.kind() != Level1Landmarks.Kind.DISPATCH_BAY) add("place: " + s.kind().name().toLowerCase(), 1);
		}
		Level1Landmarks.Site d = lm.dispatch();
		add("place: dispatch_bay (once per world)", d == null ? 0 : 1);
		untiered.add("place: dispatch_bay (once per world)");
		if (d != null) System.err.println("dispatch bay seed " + l.seed() + ": district " + d.dx() + "," + d.dz() + " ("
				+ Math.round(Math.hypot(d.centreX(), d.centreZ())) + " blocks out)");
	}

	private static void region(String k, long n) {
		add(k, n);
		untiered.add(k);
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
