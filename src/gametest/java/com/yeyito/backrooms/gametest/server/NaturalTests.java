package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Dangler;
import com.yeyito.backrooms.entity.Hummer;
import com.yeyito.backrooms.entity.Level0Spawner;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Natural spawning left to run (moved from HummerQa and DanglerQa): the game ticks with spawn_mobs on and the
 * creatures turn up where they should. Each test has its own environment (test_environment/*_spawning.json: spawn_mobs
 * on, normal difficulty), so they run one after the other and never share a player's spawn caps.
 */
public class NaturalTests {
	private static final int CEIL = Level0Layout.CEILING_Y;

	/** HummerQa naturalSpawning: hummers turn up at lit lights round the player, a few, in small groups, out of reach; they leave once no one is near. */
	@GameTest(environment = "backrooms-gametest:hummer_spawning", maxTicks = 2000)
	public void hummer(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel lvl = Headless.level0(helper);
		int[] spawn = Level0.spawnColumn(Headless.seed(helper));
		lvl.getEntities(BackroomsEntities.HUMMER, e -> true).forEach(Entity::discard);
		// creative while spawning is on: the other creatures' rules run too, and a hit or a grab must not move the player
		ServerPlayer p = Headless.playerAtSpawn(helper);
		p.setGameMode(GameType.CREATIVE);
		int[] count = new int[1];
		new Steps(helper, c)
				.waitFor(1400, () -> hummers(lvl, p.position()).size() >= 3, any -> {
					Vec3 player = new Vec3(spawn[0] + 0.5, Level0Layout.FLOOR_Y + 1, spawn[1] + 0.5);
					double moved = flat(p.position(), new BlockPos(spawn[0], 0, spawn[1]));
					List<Hummer> hs = lvl.getEntities(BackroomsEntities.HUMMER, new AABB(BlockPos.containing(player)).inflate(80), e -> true);
					Map<BlockPos, Integer> per = new HashMap<>();
					int bad = 0, near = 0;
					double nearest = 99;
					for (Hummer h : hs) {
						BlockPos home = h.home();
						if (home == null || !Hummer.isLit(lvl, home) || flat(h.position(), home) > Hummer.LIGHT_REACH + 0.5 || h.getY() < home.getY() - 1.6) bad++;
						else per.merge(home, 1, Integer::sum);
						if (home != null && flat(player, home) < 12) near++;
						if (home != null) nearest = Math.min(nearest, flat(player, home));
					}
					int maxPer = per.values().stream().mapToInt(i -> i).max().orElse(0);
					count[0] = hs.size();
					System.out.println("[headless] hummer natural spawning: " + hs.size() + " hummers at " + per.size() + " lights, at most " + maxPer
							+ " per light, nearest light " + String.format("%.2f", nearest) + " blocks across (player moved " + String.format("%.2f", moved) + ")");
					c.check(hs.size() > 0, "hummer: natural spawning puts hummers in Level 0 (" + hs.size() + ")");
					c.check(hs.size() > 0 && bad == 0, "hummer: every natural hummer is at a lit light, near the ceiling (" + bad + " not)");
					c.check(hs.size() <= Hummer.CAP, "hummer: at most " + Hummer.CAP + " near a player (" + hs.size() + ")");
					c.check(maxPer <= Hummer.PER_LIGHT, "hummer: at most " + Hummer.PER_LIGHT + " at one light (" + maxPer + ")");
					c.check(near == 0, "hummer: natural spawns are 12+ blocks across from the player (" + near + " nearer, nearest " + String.format("%.2f", nearest) + ")");
					// despawn when far: the player (as a spectator, so no walls hurt) goes 72 blocks off; the natural ones leave.
					// Only ticking entities check: at simulation distance 6 the hummers 60+ blocks behind would just stop
					// ticking (as in vanilla), so this part runs at the default 12 (its own environment: nothing else runs)
					Headless.server(helper).getPlayerList().setSimulationDistance(12);
					p.setGameMode(GameType.SPECTATOR);
					p.teleportTo(lvl, spawn[0] + 72.5, Headless.standY(Headless.seed(helper), spawn[0] + 72.5, spawn[1] + 0.5), spawn[1] + 0.5, Set.of(), 0, 0, false);
				})
				// they leave within a couple of seconds; poll (a loaded machine ticks chunks late) instead of a fixed wait
				.waitFor(300, () -> farHummers(lvl, spawn) == 0, any -> {
					// the ones still within RADIUS of the player (spawned on its side of the spawn) rightly stay
					List<Hummer> near = lvl.getEntities(BackroomsEntities.HUMMER, new AABB(new BlockPos(spawn[0], CEIL, spawn[1])).inflate(60), e -> true);
					int left = farHummers(lvl, spawn), stay = near.size() - left;
					c.check(count[0] > stay && left == 0, "hummer: natural hummers despawn once no player is within " + Level0Spawner.RADIUS + " blocks ("
							+ left + " left of " + (count[0] - stay) + "; " + stay + " still near the player)");
				})
				.run(() -> {
					Headless.server(helper).getPlayerList().setSimulationDistance(6);
					Headless.leave(p);
					lvl.getEntities(BackroomsEntities.HUMMER, e -> true).forEach(Entity::discard);
				});
	}

	/** Hummers around the spawn with no player within Level0Spawner.RADIUS: the ones that should have left. */
	private static int farHummers(ServerLevel lvl, int[] spawn) {
		int n = 0;
		for (Hummer h : lvl.getEntities(BackroomsEntities.HUMMER, new AABB(new BlockPos(spawn[0], CEIL, spawn[1])).inflate(60), e -> true))
			if (lvl.getNearestPlayer(h, Level0Spawner.RADIUS) == null) n++;
		return n;
	}

	private static List<Hummer> hummers(ServerLevel lvl, Vec3 p) {
		return lvl.getEntities(BackroomsEntities.HUMMER, new AABB(BlockPos.containing(p)).inflate(80), e -> true);
	}

	private static double flat(Vec3 p, BlockPos light) {
		return Math.hypot(p.x - (light.getX() + 0.5), p.z - (light.getZ() + 0.5));
	}

	/**
	 * DanglerQa: missing ceiling tiles generate exactly where planned, none near a light; with spawning on, a Dangler
	 * hangs right under one near the player, starts hidden and lowers out while nobody looks.
	 */
	@GameTest(environment = "backrooms-gametest:dangler_spawning", maxTicks = 1400)
	public void dangler(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		ServerLevel l = Headless.level0(helper);
		int[] spawn = Level0.spawnColumn(seed);
		Level0Layout layout = new Level0Layout(seed);
		int r = 48;
		List<int[]> holes = Dangler.holes(seed, spawn[0], spawn[1], r);
		c.check(!holes.isEmpty(), "dangler: missing tiles are planned within " + r + " blocks of the spawn (" + holes.size() + ")");
		Headless.loadChunks(l, spawn[0], spawn[1], r);
		int found = 0, lit = 0;
		for (int x = spawn[0] - r; x <= spawn[0] + r; x++) for (int z = spawn[1] - r; z <= spawn[1] + r; z++) {
			int cy = layout.ceilingY(x, z);
			if (!l.getBlockState(new BlockPos(x, cy, z)).is(Level0Barriers.MISSING_CEILING_TILE)) continue;
			found++;
			boolean light = false;
			for (int ox = -2; ox <= 2; ox++) for (int oz = -2; oz <= 2; oz++)
				if (l.getBlockState(new BlockPos(x + ox, cy, z + oz)).is(BackroomsBlocks.FLUORESCENT_LIGHT)) light = true;
			if (light) lit++;
		}
		c.check(found == holes.size() && found > 0, "dangler: the world has exactly the planned missing tiles (" + found + " in " + (2 * r + 1) + "x" + (2 * r + 1) + ")");
		c.check(lit == 0, "dangler: no missing tile has a light within 2 blocks (" + lit + " do)");

		// natural spawns sit under the tiles and lower out of them: the player stands at the spawn looking at the floor
		l.getEntities(BackroomsEntities.DANGLER, e -> true).forEach(Entity::discard);
		// the rule looks for holes within 40 blocks (square) of the player and not within 10: the player stands at the
		// spawn if it has one in reach, else 15-30 blocks from the hole nearest the spawn (some seeds have none in reach)
		double[] stand = danglerStand(layout, spawn, holes);
		ServerPlayer p = stand == null ? Headless.playerAtSpawn(helper) : Headless.player0(helper, stand[0], stand[1], 48);
		p.setXRot(90);
		Dangler[] natural = new Dangler[1];
		String[] first = new String[1];
		new Steps(helper, c)
				.waitFor(900, () -> {
					List<Dangler> ds = l.getEntities(BackroomsEntities.DANGLER, p.getBoundingBox().inflate(Level0Spawner.RADIUS), d -> d.isAlive());
					if (!ds.isEmpty()) natural[0] = ds.get(0);
					return natural[0] != null;
				}, any -> {
					if (!any) {
						c.check(false, "dangler: a natural spawn appears near the player within 45 s");
						return;
					}
					Dangler d = natural[0];
					int x = (int) Math.floor(d.getX()), z = (int) Math.floor(d.getZ());
					boolean centred = Math.abs(d.getX() - x - 0.5) < 1e-6 && Math.abs(d.getZ() - z - 0.5) < 1e-6;
					int y100 = (int) Math.round(d.getY() * 100);
					int nCeil = layout.ceilingY(x, z), nFloor = layout.floorY(x, z) + 1;
					boolean underTile = l.getBlockState(new BlockPos(x, nCeil, z)).is(Level0Barriers.MISSING_CEILING_TILE);
					c.check(underTile && centred && y100 == nFloor * 100, "dangler: a natural spawn hangs right under a missing tile (" + x + ", " + z + ", y " + y100 / 100.0 + ")");
					first[0] = d.phase().name();
					c.check(first[0].equals("HIDDEN") || first[0].equals("LOWER") || first[0].equals("IDLE"), "dangler: a natural spawn starts hidden in the ceiling (" + first[0] + ")");
				})
				.waitFor(300, () -> natural[0] == null || natural[0].phase() == Dangler.Phase.LOWER || natural[0].phase() == Dangler.Phase.IDLE, ok -> {
					if (natural[0] != null) c.check(ok, "dangler: the natural spawn lowers out of the ceiling while nobody looks (" + (ok ? natural[0].phase() : "null") + ")");
				})
				.run(() -> {
					Headless.leave(p);
					l.getEntities(BackroomsEntities.DANGLER, e -> true).forEach(Entity::discard);
				});
	}

	/** Where to stand for the dangler rule: null (the spawn) if a hole is in its reach there, else open floor 15-30 from the nearest hole (never within 10 on both axes). */
	private static double[] danglerStand(Level0Layout layout, int[] spawn, List<int[]> holes) {
		int[] nearest = null;
		for (int[] h : holes) {
			int dx = Math.abs(h[0] - spawn[0]), dz = Math.abs(h[1] - spawn[1]);
			if (dx <= 40 && dz <= 40 && (dx >= 10 || dz >= 10)) return null;
			if (nearest == null || Math.hypot(dx, dz) < Math.hypot(nearest[0] - spawn[0], nearest[1] - spawn[1])) nearest = h;
		}
		if (nearest == null) return null;
		for (int d = 15; d <= 30; d++) for (int a = 0; a < 360; a += 15) {
			int x = nearest[0] + (int) Math.round(Math.cos(Math.toRadians(a)) * d), z = nearest[1] + (int) Math.round(Math.sin(Math.toRadians(a)) * d);
			if (!layout.wall(x, z) && layout.room(x, z) != null && !layout.step(x, z)) return new double[] {x + 0.5, z + 0.5};
		}
		return null;
	}
}
