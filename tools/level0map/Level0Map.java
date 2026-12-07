import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Top-down map of Level 0 for a seed: walls dark, carpet yellow, soaked brown, lights white, dark zones dimmed; props: crates/boxes brown, office blue, fence grey, barricades dark brown, doors magenta, exit signs green, signs orange. */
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
		ImageIO.write(img, "png", new File(args[3]));
		System.out.println("spawn " + spawn[0] + " " + spawn[1]);
	}
}
