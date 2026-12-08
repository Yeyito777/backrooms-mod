import com.yeyito.backrooms.world.Level0Landmarks;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Top-down map of Level 0 for a seed: walls dark, carpet yellow, soaked brown, lights white, dark zones dimmed; props: crates/boxes brown, office blue, fence grey, barricades dark brown, doors magenta, exit signs green, signs orange.
 * Landmarks: their rooms outlined and tinted (chairs blue, lamp yellow with its dark circle, stairwell cyan, flooded navy,
 * sealed orange) and listed on stdout. */
public final class Level0Map {
	public static void main(String[] args) throws Exception {
		long seed = Long.parseLong(args[0]);
		int radius = Integer.parseInt(args[1]);
		int scale = Integer.parseInt(args[2]);
		Level0Layout l = new Level0Layout(seed);
		Level0Props props = new Level0Props(l);
		int size = radius * 2;
		BufferedImage img = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
		int[] spawn = l.findSpawn(props::clear);
		for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
			int x = i - radius, z = j - radius;
			int c;
			if (l.wall(x, z)) c = 0x3a3420;
			else {
				c = switch (l.floor(x, z)) { case SOAKED -> 0x8a6a3a; case PUDDLE -> 0x9a8a60; default -> 0xd8c070; };
				if (l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT) c = 0xffffff;
				for (Level0Props.Prop p : props.column(x, z)) if (p != null) c = switch (p.kind()) {
					case CRATE -> 0xa05a10; case BOX -> 0xc08a50; case FILING_CABINET, DESK, COMPUTER, CHAIR -> 0x2060ff;
					case CHAIN_FENCE -> 0x808080; case BARRICADE -> 0x703000; case LOCKED_DOOR_LOWER, LOCKED_DOOR_UPPER, LINTEL -> 0xff00ff;
					case EXIT_SIGN -> 0x00ff00; case SAWHORSE, WET_SIGN -> 0xff8000; default -> c;
				};
				if (l.dark(x, z)) c = (c >> 2) & 0x3f3f3f;
			}
			if (Math.abs(x - spawn[0]) <= 1 && Math.abs(z - spawn[1]) <= 1) c = 0xff2020;
			for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) img.setRGB(i * scale + a, j * scale + b, c);
		}
		Level0Landmarks marks = new Level0Landmarks(l);
		for (int ci = Math.floorDiv(-radius, Level0Landmarks.CELL); ci <= Math.floorDiv(radius, Level0Landmarks.CELL); ci++) {
			for (int cj = Math.floorDiv(-radius, Level0Landmarks.CELL); cj <= Math.floorDiv(radius, Level0Landmarks.CELL); cj++) {
				Level0Landmarks.Site s = marks.site(ci, cj);
				if (s == null) continue;
				System.out.println(s.kind() + " " + s.centreX() + " " + s.centreZ() + " (" + Math.round(Math.hypot(s.centreX(), s.centreZ())) + " from origin)");
				int col = switch (s.kind()) { case CHAIRS -> 0x3080ff; case LAMP -> 0xffff00; case STAIRWELL -> 0x00ffff; case FLOODED -> 0x2040a0; case SEALED -> 0xff8000; };
				for (int x = s.x0() - 1; x <= s.x0() + s.xl() + 1; x++) for (int z = s.z0() - 1; z <= s.z0() + s.zl() + 1; z++) {
					boolean edge = x == s.x0() - 1 || x == s.x0() + s.xl() + 1 || z == s.z0() - 1 || z == s.z0() + s.zl() + 1;
					if (edge) paint(img, x + radius, z + radius, scale, col, 1.0);
					else if (s.interior(x, z)) paint(img, x + radius, z + radius, scale, col, 0.45);
				}
				if (s.kind() == Level0Landmarks.Kind.LAMP) for (int a = 0; a < 360; a += 2)
					paint(img, s.ax() + radius + (int) Math.round(Math.cos(Math.toRadians(a)) * Level0Landmarks.LAMP_DARK),
							s.az() + radius + (int) Math.round(Math.sin(Math.toRadians(a)) * Level0Landmarks.LAMP_DARK), scale, col, 0.7);
			}
		}
		ImageIO.write(img, "png", new File(args[3]));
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
}
