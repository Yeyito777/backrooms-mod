import com.yeyito.backrooms.world.Level2Layout;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Top-down map of Level 2 sectors for a seed: walls dark, tunnels grey (grating lighter), boiler room dark red,
 * line pipes in their colour, cracked joints white, pressure doors magenta, valves green, bulbs yellow, crates brown,
 * the landing cyan. Usage: Level2Map SEED SX0 SZ0 SECTORS SCALE out.png
 */
public final class Level2Map {
	public static void main(String[] args) throws Exception {
		long seed = Long.parseLong(args[0]);
		int sx0 = Integer.parseInt(args[1]), sz0 = Integer.parseInt(args[2]), n = Integer.parseInt(args[3]), scale = Integer.parseInt(args[4]);
		Level2Layout l = new Level2Layout(seed);
		int size = n * Level2Layout.SECTOR;
		BufferedImage img = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
		int[] colours = {0xd03030, 0xe0c020, 0x3070e0, 0x707070};
		for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
			int x = sx0 * Level2Layout.SECTOR + i, z = sz0 * Level2Layout.SECTOR + j;
			Level2Layout.Cell cell = l.cell(x, z);
			int c = switch (cell) { case WALL -> 0x1a1a1a; case TUNNEL -> l.grate(x, z) ? 0x8a8a80 : 0x5a5a55; case BOILER -> 0x502018; case SHAFT -> 0x000040; };
			if (cell != Level2Layout.Cell.WALL) {
				int[] p = l.pipe(x, z);
				if (p != null) c = colours[p[0]];
				if (l.leak(x, z) != null) c = 0xffffff;
				if (l.door(x, z) != null) c = 0xff00ff;
				if (l.valve(x, z) != null) c = 0x00ff40;
				if (l.bulb(x, z) != null) c = l.bulb(x, z)[1] == 1 ? 0xffff80 : 0x606020;
				if (l.storage(x, z) != null) c = 0xa05a10;
				if (l.gate(x, z) != null) c = 0x00ffff;
				if (l.gauge(x, z) >= 0) c = 0xff8000;
			} else if (l.pipe(x, z) != null) c = colours[l.pipe(x, z)[0]] / 2 & 0x7f7f7f;
			for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) img.setRGB(i * scale + a, j * scale + b, c);
		}
		ImageIO.write(img, "png", new File(args[5]));
		for (int a = 0; a < n; a++) for (int b = 0; b < n; b++) {
			Level2Layout.Sector s = l.sector(sx0 + a, sz0 + b);
			int[] land = s.landingSpot();
			System.out.println("sector " + s.sx + "," + s.sz + " door " + s.doorSide + " landing " + land[0] + "," + land[1] + " leaks " + s.leaks.size() + " doors " + s.doors.size());
			for (Level2Layout.Line line : s.lines) System.out.println("  line " + line.colour + " side " + line.side + " valve " + line.valveX + "," + line.valveZ + " live " + line.startsLive);
		}
	}
}
