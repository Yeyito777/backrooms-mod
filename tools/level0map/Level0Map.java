import com.yeyito.backrooms.world.Level0Layout;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Top-down map of Level 0 for a seed: walls dark, carpet yellow, soaked brown, lights white, dark zones dimmed. */
public final class Level0Map {
	public static void main(String[] args) throws Exception {
		long seed = Long.parseLong(args[0]);
		int radius = Integer.parseInt(args[1]);
		int scale = Integer.parseInt(args[2]);
		Level0Layout l = new Level0Layout(seed);
		int size = radius * 2;
		BufferedImage img = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
		int[] spawn = l.findSpawn();
		for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
			int x = i - radius, z = j - radius;
			int c;
			if (l.wall(x, z)) c = 0x3a3420;
			else {
				c = switch (l.floor(x, z)) { case SOAKED -> 0x8a6a3a; case PUDDLE -> 0x9a8a60; default -> 0xd8c070; };
				if (l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT) c = 0xffffff;
				if (l.dark(x, z)) c = (c >> 2) & 0x3f3f3f;
			}
			if (Math.abs(x - spawn[0]) <= 1 && Math.abs(z - spawn[1]) <= 1) c = 0xff2020;
			for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) img.setRGB(i * scale + a, j * scale + b, c);
		}
		ImageIO.write(img, "png", new File(args[3]));
		System.out.println("spawn " + spawn[0] + " " + spawn[1]);
	}
}
