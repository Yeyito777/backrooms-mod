import com.yeyito.backrooms.world.Level0Landmarks;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Top-down map of Level 0 for a seed: walls dark, carpet yellow, soaked brown, standing water blue, office carpet grey,
 * lights white, dark zones dimmed; props: crates/boxes brown, office furniture blue, partitions navy, fence grey,
 * barricades dark brown, doors magenta, exit signs green, signs orange; thin walls red. Each region tints its floor
 * (office blue, storage orange, flooded teal, dead violet, old crimson), as strongly as its weight; region borders are
 * drawn as thin black lines. The spawn is a red square. Landmarks: their rooms outlined and tinted (chairs blue, lamp yellow
 * with its dark circle, stairwell cyan, flooded navy, sealed orange; camp green, hall of doors magenta, stairs to nowhere
 * tan, the reception white) and listed on stdout. Pillar fields are tinted mint.
 * Shapes: floors shaded by height (raised lighter, level 2 lighter still), tall halls violet, carpet steps tan, the
 * lintel over an opening into a taller room pink, windows cyan, fake doorways red, walls taller than usual brown.
 *
 * <p>Usage: {@code Level0Map SEED RADIUS SCALE out.png [CX CZ]}, or {@code Level0Map stats RADIUS SEED...} to print, per seed,
 * the spawn's region, the nearest thin wall (distance and region), and each region's share of the area.
 */
public final class Level0Map {
	private static final Map<Level0Layout.Region, Integer> TINT = new EnumMap<>(Map.of(
			Level0Layout.Region.PLAIN, 0xd8c070, Level0Layout.Region.OFFICE, 0x6080d0, Level0Layout.Region.STORAGE, 0xe08030,
			Level0Layout.Region.FLOODED, 0x30a0a0, Level0Layout.Region.DEAD, 0x7040a0, Level0Layout.Region.OLD, 0x902050));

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
		Level0Layout l = new Level0Layout(seed);
		Level0Props props = new Level0Props(l);
		int size = radius * 2;
		BufferedImage img = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
		int[] spawn = l.findSpawn(props::clear);
		for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
			int x = cx + i - radius, z = cz + j - radius;
			int c;
			Level0Layout.Shape sh = l.shape(x, z);
			if (sh.wall()) c = props.thin(x, z) ? 0xff0000 : l.window(x, z) != null ? 0x30d0e0 : sh.top() > Level0Layout.CEILING_Y + 2 ? 0x5a3a20 : 0x3a3420;
			else {
				c = switch (l.floor(x, z)) {
					case SOAKED -> 0x8a6a3a; case PUDDLE -> 0x9a8a60; case STANDING -> 0x5080a0;
					default -> props.regions().officeCarpet(x, z) ? 0xb0b0a8 : 0xd8c070;
				};
				if (l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT) c = 0xffffff;
				for (Level0Props.Prop p : props.column(x, z)) if (p != null) c = switch (p.kind()) {
					case CRATE -> 0xa05a10; case BOX -> 0xc08a50; case FILING_CABINET, DESK, COMPUTER, CHAIR -> 0x2060ff;
					case PARTITION -> 0x102060;
					case CHAIN_FENCE -> 0x808080; case BARRICADE -> 0x703000; case LOCKED_DOOR_LOWER, LOCKED_DOOR_UPPER, LINTEL -> 0xff00ff;
					case EXIT_SIGN -> 0x00ff00; case SAWHORSE, WET_SIGN -> 0xff8000; default -> c;
				};
				c = blend(c, TINT.get(l.region(x, z)), 0.45 * l.regionWeight(x, z));
				if (l.tall(x, z)) c = blend(c, 0x8040c0, 0.45);
				if (l.pillarField(x, z)) c = blend(c, 0x40ffd0, 0.35);
				c = blend(c, sh.floor() > 0 ? 0xffffff : 0x000000, sh.floor() == 0 ? 0.12 : 0.18 * sh.floor());
				if (sh.step()) c = 0xb08050;
				if (sh.top() > sh.ceiling()) c = 0xe070a0;
				if (l.fakeDoor(x, z)) c = 0xff3030;
				if (l.dark(x, z)) c = (c >> 2) & 0x3f3f3f;
			}
			if (l.region(x, z) != l.region(x + 1, z) || l.region(x, z) != l.region(x, z + 1)) c = 0x000000;
			if (Math.abs(x - spawn[0]) <= 2 && Math.abs(z - spawn[1]) <= 2) c = 0xff2020;
			for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) img.setRGB(i * scale + a, j * scale + b, c);
		}
		Level0Landmarks marks = props.landmarks();
		java.util.List<Level0Landmarks.Site> found = new java.util.ArrayList<>();
		for (int grid : new int[] {Level0Landmarks.CELL, Level0Landmarks.MINOR}) {
			for (int ci = Math.floorDiv(cx - radius, grid); ci <= Math.floorDiv(cx + radius, grid); ci++) {
				for (int cj = Math.floorDiv(cz - radius, grid); cj <= Math.floorDiv(cz + radius, grid); cj++) {
					Level0Landmarks.Site s = grid == Level0Landmarks.CELL ? marks.site(ci, cj) : marks.minor(ci, cj);
					if (s != null) found.add(s);
				}
			}
		}
		if (marks.reception() != null) found.add(marks.reception());
		for (Level0Landmarks.Site s : found) {
			System.out.println(s.kind() + " " + s.centreX() + " " + s.centreZ() + " (" + Math.round(Math.hypot(s.centreX(), s.centreZ())) + " from origin)");
			int col = switch (s.kind()) {
				case CHAIRS -> 0x3080ff; case LAMP -> 0xffff00; case STAIRWELL -> 0x00ffff; case FLOODED -> 0x2040a0; case SEALED -> 0xff8000;
				case CAMP -> 0x40ff40; case DOORS -> 0xff40ff; case STAIRS -> 0xc08040; case RECEPTION -> 0xffffff;
			};
			int ox = radius - cx, oz = radius - cz;
			for (int x = s.x0() - 1; x <= s.x0() + s.xl() + 1; x++) for (int z = s.z0() - 1; z <= s.z0() + s.zl() + 1; z++) {
				boolean edge = x == s.x0() - 1 || x == s.x0() + s.xl() + 1 || z == s.z0() - 1 || z == s.z0() + s.zl() + 1;
				if (edge) paint(img, x + ox, z + oz, scale, col, 1.0);
				else if (s.interior(x, z)) paint(img, x + ox, z + oz, scale, col, 0.45);
			}
			if (s.kind() == Level0Landmarks.Kind.LAMP) for (int a = 0; a < 360; a += 2)
				paint(img, s.ax() + ox + (int) Math.round(Math.cos(Math.toRadians(a)) * Level0Landmarks.LAMP_DARK),
						s.az() + oz + (int) Math.round(Math.sin(Math.toRadians(a)) * Level0Landmarks.LAMP_DARK), scale, col, 0.7);
		}
		ImageIO.write(img, "png", new File(args[3]));
		int tall = 0, raised = 0, steps = 0, windows = 0, fakes = 0, corridor = 0, open = 0;
		for (int x = cx - radius; x < cx + radius; x++) for (int z = cz - radius; z < cz + radius; z++) {
			Level0Layout.Shape sh = l.shape(x, z);
			if (sh.wall()) { if (l.window(x, z) != null) windows++; continue; }
			open++;
			if (l.tall(x, z)) tall++;
			if (sh.floor() > 0) raised++;
			if (sh.step()) steps++;
			if (l.fakeDoor(x, z)) fakes++;
			if (l.corridor(x, z)) corridor++;
		}
		System.out.printf("open %d: tall %.1f%%, raised %.1f%%, steps %d, window columns %d, fake doorway columns %d, corridor %d%n",
				open, 100.0 * tall / open, 100.0 * raised / open, steps, windows, fakes, corridor);
		System.out.println("spawn " + spawn[0] + " " + spawn[1]);
	}

	private static void paint(BufferedImage img, int i, int j, int scale, int col, double a) {
		for (int p = 0; p < scale; p++) for (int q = 0; q < scale; q++) {
			int x = i * scale + p, y = j * scale + q;
			if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) continue;
			int c = img.getRGB(x, y);
			int r = (int) (((c >> 16) & 255) * (1 - a) + ((col >> 16) & 255) * a), g = (int) (((c >> 8) & 255) * (1 - a) + ((col >> 8) & 255) * a), b = (int) ((c & 255) * (1 - a) + (col & 255) * a);
			img.setRGB(x, y, (r << 16) | (g << 8) | b);
		}
	}

	private static void stats(long seed, int radius) {
		Level0Layout l = new Level0Layout(seed);
		Level0Props props = new Level0Props(l);
		int[] spawn = l.findSpawn(props::clear);
		double best = Double.MAX_VALUE;
		int[] thin = null;
		int thinCount = 0;
		Map<Level0Layout.Region, Integer> area = new EnumMap<>(Level0Layout.Region.class);
		Map<Level0Layout.Region, Integer> thins = new EnumMap<>(Level0Layout.Region.class);
		for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
			Level0Layout.Region r = l.region(x, z);
			area.merge(r, 1, Integer::sum);
			if (!props.thin(x, z)) continue;
			thinCount++;
			thins.merge(r, 1, Integer::sum);
			double d = Math.hypot(x - spawn[0], z - spawn[1]);
			if (d < best) { best = d; thin = new int[] {x, z}; }
		}
		StringBuilder s = new StringBuilder(String.format("seed %-6d spawn %4d %4d %-7s nearest thin %5.0f (%s)  thin walls %d %s  area",
				seed, spawn[0], spawn[1], l.region(spawn[0], spawn[1]), best, thin == null ? "-" : l.region(thin[0], thin[1]), thinCount, thins));
		double total = (2.0 * radius + 1) * (2.0 * radius + 1);
		area.forEach((r, n) -> s.append(String.format(" %s %.0f%%", r.name().toLowerCase(), 100 * n / total)));
		System.out.println(s);
	}

	private static int blend(int a, int b, double t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}
}
