import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Top-down map of Level 0 for a seed: walls dark, carpet yellow, soaked brown, lights white, dark zones dimmed; props:
 * crates/boxes brown, office blue, fence grey, barricades dark brown, doors magenta, exit signs green, signs orange.
 * Shapes: floors shaded by height (raised lighter, level 2 lighter still), tall halls violet, carpet steps tan, the
 * lintel over an opening into a taller room pink, windows cyan, fake doorways red, walls taller than usual brown.
 */
public final class Level0Map {
	public static void main(String[] args) throws Exception {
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
			if (sh.wall()) c = l.window(x, z) != null ? 0x30d0e0 : sh.top() > Level0Layout.CEILING_Y + 2 ? 0x5a3a20 : 0x3a3420;
			else {
				c = switch (l.floor(x, z)) { case SOAKED -> 0x8a6a3a; case PUDDLE -> 0x9a8a60; default -> 0xd8c070; };
				if (l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT) c = 0xffffff;
				for (Level0Props.Prop p : props.column(x, z)) if (p != null) c = switch (p.kind()) {
					case CRATE -> 0xa05a10; case BOX -> 0xc08a50; case FILING_CABINET, DESK, COMPUTER, CHAIR -> 0x2060ff;
					case CHAIN_FENCE -> 0x808080; case BARRICADE -> 0x703000; case LOCKED_DOOR_LOWER, LOCKED_DOOR_UPPER, LINTEL -> 0xff00ff;
					case EXIT_SIGN -> 0x00ff00; case SAWHORSE, WET_SIGN -> 0xff8000; default -> c;
				};
				if (l.tall(x, z)) c = blend(c, 0x8040c0, 0.45);
				c = blend(c, sh.floor() > 0 ? 0xffffff : 0x000000, sh.floor() == 0 ? 0.12 : 0.18 * sh.floor());
				if (sh.step()) c = 0xb08050;
				if (sh.top() > sh.ceiling()) c = 0xe070a0;
				if (l.fakeDoor(x, z)) c = 0xff3030;
				if (l.dark(x, z)) c = (c >> 2) & 0x3f3f3f;
			}
			if (Math.abs(x - spawn[0]) <= 1 && Math.abs(z - spawn[1]) <= 1) c = 0xff2020;
			for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) img.setRGB(i * scale + a, j * scale + b, c);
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

	private static int blend(int a, int b, double t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}
}
