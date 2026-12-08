import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;

/**
 * Workbenches around the spawn, per seed: the starter's distance, the nearest other one, and how many stand within
 * 150 and 300 blocks. Usage: javac -d /tmp/l0 src/main/java/com/yeyito/backrooms/world/{Level0Layout,Level0Props,
 * Level0Regions,Level0Landmarks}.java tools/workshop/Census.java && java -cp /tmp/l0 Census SEED...
 */
public final class Census {
	public static void main(String[] args) {
		for (String a : args) {
			long seed = Long.parseLong(a);
			Level0Props p = new Level0Props(new Level0Layout(seed));
			int[] spawn = p.layout().findSpawn(p::clear);
			int[] st = p.starter();
			int near = Integer.MAX_VALUE, in150 = 0, in300 = 0, R = 300;
			for (int x = spawn[0] - R; x <= spawn[0] + R; x++) for (int z = spawn[1] - R; z <= spawn[1] + R; z++) {
				if (p.layout().wall(x, z)) continue;
				for (Level0Props.Prop q : p.column(x, z)) if (q != null && q.kind() == Level0Props.Kind.WORKBENCH) {
					int d = (int) Math.round(Math.hypot(x - spawn[0], z - spawn[1]));
					if (d > R) continue;
					if (st != null && x == st[0] && z == st[1]) continue;
					near = Math.min(near, d);
					if (d <= 150) in150++;
					in300++;
				}
			}
			System.out.printf("seed %d spawn %d,%d starter %s next %d  in150 %d in300 %d%n", seed, spawn[0], spawn[1],
					st == null ? "NONE" : st[0] + "," + st[1] + " (" + Math.round(Math.hypot(st[0] - spawn[0], st[1] - spawn[1])) + ")", near, in150, in300);
		}
	}
}
