import com.yeyito.backrooms.world.Level0Landmarks;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.*;

/**
 * How often each Level 0 feature generates, for rarity tiers. Counts instances (a room, a
 * doorway, a landmark, a connected patch of columns) in a square of side 2 * RADIUS around the origin, over the given
 * seeds, and prints one per how many blocks of floor plan each comes: spacing = sqrt(area / count).
 *
 * <p>Usage: {@code javac -cp JSPECIFY_JAR -d /tmp/l0c src/main/java/com/yeyito/backrooms/world/{Level0Layout,Level0Props,Level0Regions,Level0Landmarks}.java
 * tools/level0census/Level0Census.java && java -cp /tmp/l0c Level0Census RADIUS SEED...}
 */
public final class Level0Census {
	private static final Map<String, Long> count = new TreeMap<>();

	private static void add(String k, long n) { count.merge(k, n, Long::sum); }

	public static void main(String[] args) {
		boolean sitesOnly = args[0].equals("sites");
		if (sitesOnly) args = java.util.Arrays.copyOfRange(args, 1, args.length);
		int radius = Integer.parseInt(args[0]);
		int seeds = args.length - 1;
		for (int a = 1; a < args.length; a++) {
			if (sitesOnly) sites(new Level0Props(new Level0Layout(Long.parseLong(args[a]))), radius);
			else census(Long.parseLong(args[a]), radius);
		}
		double area = (double) (2L * radius) * (2L * radius) * seeds;
		List<Map.Entry<String, Long>> rows = new ArrayList<>(count.entrySet());
		rows.sort(Comparator.comparingLong(e -> -e.getValue()));
		System.out.printf("%-34s %10s %12s%n", "feature", "per seed", "one per N");
		for (var e : rows) {
			double per = e.getValue() / (double) seeds;
			double spacing = e.getValue() == 0 ? Double.POSITIVE_INFINITY : Math.sqrt(area / e.getValue());
			System.out.printf("%-34s %10.1f %12.0f%n", e.getKey(), per, spacing);
		}
	}

	private static void census(long seed, int radius) {
		Level0Layout l = new Level0Layout(seed);
		Level0Props p = new Level0Props(l);
		int n = 2 * radius;
		String[] cols = {"thin wall", "missing tile (Dangler)", "loose note", "leaking tile", "lone light", "standing water",
				"locked door", "exit door (locked+sign)", "barricaded doorway", "exit sign", "fake doorway", "stray window",
				"sealed-room window", "long corridor run", "wall outlet", "air vent", "wet floor sign", "fallen tile", "pillar field"};
		boolean[][] g = new boolean[cols.length][n * n];
		Map<Long, EnumSet<Level0Props.Kind>> rooms = new HashMap<>();
		Map<Long, Level0Layout.Region> roomRegion = new HashMap<>();
		Set<Long> tall = new HashSet<>(), office = new HashSet<>();
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			int x = i - radius, z = j - radius, k = j * n + i;
			Level0Layout.Shape sh = l.shape(x, z);
			if (sh.wall()) {
				g[0][k] = p.thin(x, z);
				int[] w = l.window(x, z);
				if (w != null) g[w[2] < 0 ? 11 : 12][k] = true;
				continue;
			}
			g[18][k] = l.pillarField(x, z);
			g[1][k] = p.missingTile(x, z);
			g[2][k] = p.looseNote(x, z) >= 0;
			g[3][k] = p.regions().leaking(x, z);
			g[4][k] = l.dark(x, z) && l.loneLight(x, z) && l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT;
			g[5][k] = l.floor(x, z) == Level0Layout.Floor.STANDING;
			g[10][k] = l.fakeDoor(x, z);
			g[13][k] = l.corridor(x, z);
			Level0Props.Prop[] col = p.column(x, z);
			int[] door = l.doorway(x, z);
			for (Level0Props.Prop q : col) {
				if (q == null) continue;
				switch (q.kind()) {
					case LOCKED_DOOR_LOWER -> g[6][k] = true;
					case BARRICADE -> g[8][k] = true;
					case EXIT_SIGN -> g[9][k] = true;
					case OUTLET -> g[14][k] = true;
					case AIR_VENT -> g[15][k] = true;
					case WET_SIGN -> g[16][k] = true;
					case FALLEN_TILE -> g[17][k] = true;
					default -> {}
				}
			}
			if (g[6][k] && exitDoor(p, x, z)) g[7][k] = true;
			int[] r = l.room(x, z);
			if (r != null && door == null) {
				long key = ((long) r[0] << 32) ^ (r[2] & 0xffffffffL);
				EnumSet<Level0Props.Kind> set = rooms.computeIfAbsent(key, q -> EnumSet.noneOf(Level0Props.Kind.class));
				for (Level0Props.Prop q : col) if (q != null) set.add(q.kind());
				roomRegion.putIfAbsent(key, l.region(r[0] + r[1] / 2, r[2] + r[3] / 2));
				if (l.tall(x, z)) tall.add(key);
				if (p.regions().officeCarpet(x, z)) office.add(key);
			}
		}
		for (int c = 0; c < cols.length; c++) add(cols[c], components(g[c], n));
		add("rooms (all)", rooms.size());
		add("tall hall", tall.size());
		Map<String, Level0Props.Kind> byKind = new LinkedHashMap<>();
		byKind.put("room w/ cubicle farm", Level0Props.Kind.PARTITION);
		byKind.put("room w/ computer (office)", Level0Props.Kind.COMPUTER);
		byKind.put("room w/ fridge (break room)", Level0Props.Kind.FRIDGE_LOWER);
		byKind.put("room w/ mini fridge", Level0Props.Kind.MINI_FRIDGE);
		byKind.put("room w/ workbench (workshop)", Level0Props.Kind.WORKBENCH);
		byKind.put("room w/ chain-link", Level0Props.Kind.CHAIN_FENCE);
		byKind.put("room w/ sawhorses", Level0Props.Kind.SAWHORSE);
		byKind.put("room w/ crates", Level0Props.Kind.CRATE);
		byKind.put("room w/ boxes", Level0Props.Kind.BOX);
		byKind.put("room w/ filing cabinet", Level0Props.Kind.FILING_CABINET);
		for (var e : byKind.entrySet()) add(e.getKey(), rooms.values().stream().filter(s -> s.contains(e.getValue())).count());
		add("room, office carpet", office.size());
		for (var e : roomRegion.values()) add("region room: " + e, 1);
		sites(p, radius);
	}

	/** Landmarks (the 256 grid), epic set pieces (the 128 grid) and the reception, by centre inside the square. */
	private static void sites(Level0Props p, int radius) {
		Level0Landmarks lm = p.landmarks();
		for (int size : new int[] {Level0Landmarks.CELL, Level0Landmarks.MINOR}) {
			int cells = radius / size + 1;
			for (int i = -cells; i < cells; i++) for (int j = -cells; j < cells; j++) {
				Level0Landmarks.Site s = size == Level0Landmarks.CELL ? lm.site(i, j) : lm.minor(i, j);
				if (s == null || Math.abs(s.centreX()) >= radius || Math.abs(s.centreZ()) >= radius) continue;
				add("landmark: " + s.kind(), 1);
			}
		}
		Level0Landmarks.Site r = lm.reception();
		if (r != null && Math.abs(r.centreX()) < radius && Math.abs(r.centreZ()) < radius) add("landmark: RECEPTION", 1);
	}

	/** Level0ExitFinder.exitDoor without its Minecraft imports: a locked door with an exit sign within 3 blocks. */
	private static boolean exitDoor(Level0Props p, int x, int z) {
		for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
			for (Level0Props.Prop q : p.column(x + dx, z + dz)) if (q != null && q.kind() == Level0Props.Kind.EXIT_SIGN) return true;
		return false;
	}

	private static long components(boolean[] g, int n) {
		boolean[] seen = new boolean[g.length];
		long c = 0;
		ArrayDeque<Integer> q = new ArrayDeque<>();
		for (int s = 0; s < g.length; s++) {
			if (!g[s] || seen[s]) continue;
			c++;
			seen[s] = true;
			q.add(s);
			while (!q.isEmpty()) {
				int k = q.poll(), x = k % n, z = k / n;
				for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
					int nx = x + dx, nz = z + dz;
					if (nx < 0 || nz < 0 || nx >= n || nz >= n) continue;
					int m = nz * n + nx;
					if (g[m] && !seen[m]) { seen[m] = true; q.add(m); }
				}
			}
		}
		return c;
	}
}
