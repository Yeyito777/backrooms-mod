package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.codex.LevelCatalog;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.LootRarity;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import com.yeyito.backrooms.world.Place;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The Codex's logic (moved from CodexQa where it needed no screen): what each level lists, every creature's rarity, and
 * how entries are found (scan) and carried between worlds (merge). The client QA keeps the toasts, the sync to the
 * client, the install file and the tab.
 */
public class CodexTests {
	/** Level 0's items come from its loot, recipes and leftovers (LevelCatalog, worked out when the server starts). */
	@GameTest
	public void levelItems(GameTestHelper helper) {
		Checks c = new Checks(helper);
		var l0 = LevelCatalog.items("level_0");
		System.out.println("[headless] codex level_0 items " + l0);
		c.check(l0 != null && l0.contains("items/almond_water") && l0.contains("items/empty_can") && l0.contains("items/keycard")
				&& l0.contains("items/rope") && l0.contains("items/bandage") && !l0.contains("items/exit_key"),
				"codex: Level 0's items come from its loot, recipes and leftovers");
		for (String level : Codex.LEVEL_IDS) c.check(LevelCatalog.items(level) != null && !LevelCatalog.items(level).isEmpty(), "codex: " + level + " has an item list");
		c.done();
	}

	/** The grids: Level 0's Entities and Notes are its own, its Items fewer than every item. */
	@GameTest
	public void grids(GameTestHelper helper) {
		Checks c = new Checks(helper);
		int[] counts = {Codex.catalog("items", "level_0").size(), Codex.catalog("entities", "level_0").size(),
				Codex.catalog("levels", null).size(), Codex.catalog("notes", "level_0").size()};
		c.check(counts[1] == Codex.CREATURES_BY_LEVEL.get("level_0").size() && counts[3] == Codex.NOTES_BY_LEVEL.get("level_0").size()
				&& counts[0] < BackroomsItems.ALL.size(), "codex: grids sized to Level 0 (" + Arrays.toString(counts) + ")");
		List<String> unlisted = new ArrayList<>();
		for (var t : Codex.CREATURES) if (Codex.CREATURES_BY_LEVEL.values().stream().noneMatch(l -> l.contains(t))) unlisted.add(t.toShortString());
		c.check(unlisted.isEmpty(), "codex: every creature belongs to a level's Entities grid" + (unlisted.isEmpty() ? "" : " (" + unlisted + ")"));
		c.done();
	}

	@GameTest
	public void rarity(GameTestHelper helper) {
		Checks c = new Checks(helper);
		c.check(Codex.CREATURES.stream().allMatch(Codex.CREATURE_RARITY::containsKey) && Codex.rarity(BackroomsEntities.TENANT) == LootRarity.RARE,
				"codex: every creature has a rarity");
		c.done();
	}

	/** A scan finds the level the player is in, the mod items they carry, and gives blank notes their text in story order. */
	@GameTest
	public void scan(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		Codex.clear(p);
		Codex.scan(p);
		c.check(Codex.has(p, "levels/level_0"), "codex: being in Level 0 finds it");
		p.getInventory().clearContent();
		for (var i : List.of(BackroomsItems.ALMOND_WATER, BackroomsItems.BANDAGE, BackroomsItems.CROWBAR, BackroomsItems.CANNED_FOOD,
				BackroomsItems.NOTE, BackroomsItems.NOTE)) p.getInventory().add(new ItemStack(i));
		Codex.scan(p);
		for (String k : List.of("items/almond_water", "items/bandage", "items/crowbar", "items/note", "notes/first_day", "notes/the_hum"))
			c.check(Codex.has(p, k), "codex: carrying it finds " + k);
		c.check(!Codex.has(p, "notes/doors"), "codex: two notes are the first two in story order");
		Headless.leave(p);
		c.done();
	}

	/** The join merge adds what the install knows, once each, and drops keys that aren't entries. */
	@GameTest
	public void merge(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		Codex.clear(p);
		Codex.unlock(p, "levels/level_0");
		List<String> install = List.of("levels/level_0", "entities/sop", "notes/the_hum", "items/crowbar", "items/no_such_thing", "bogus");
		Codex.merge(p, install);
		List<String> found = Codex.found(p);
		c.check(found.size() == 4 && found.containsAll(List.of("levels/level_0", "entities/sop", "notes/the_hum", "items/crowbar")),
				"codex: the join merge gives the world what the install knows, once each, and drops unknown keys (" + found + ")");
		Headless.leave(p);
		c.done();
	}

	/** Places: Level 0's grid is Place.of(level_0), every place is an entry, and the join merge takes place keys. */
	@GameTest
	public void places(GameTestHelper helper) {
		Checks c = new Checks(helper);
		List<String> l0 = Codex.catalog("places", "level_0");
		c.check(l0.equals(Place.of("level_0").stream().map(Codex::placeKey).toList()) && !l0.isEmpty(),
				"codex: Level 0's Places grid is its places (" + l0.size() + ")");
		c.check(Codex.catalog("places").size() == Place.values().length && Codex.catalog("places", "level_1").stream().noneMatch(l0::contains),
				"codex: every place is an entry, each under its own level");
		c.check(Arrays.stream(Place.values()).allMatch(pl -> Codex.place(Codex.placeKey(pl)) == pl && Codex.sightingsKey(pl.tier).startsWith("codex.backrooms.sightings.")),
				"codex: a place's key names it back, with a sightings line from its tier");
		ServerPlayer p = Headless.playerAtSpawn(helper);
		Codex.clear(p);
		Codex.merge(p, List.of("places/audience", "places/no_such_place"));
		c.check(Codex.found(p).equals(List.of("places/audience")), "codex: the join merge keeps places and drops unknown ones (" + Codex.found(p) + ")");
		Headless.leave(p);
		c.done();
	}

	/**
	 * A place is found by standing in it or seeing it up close (in view, in line of sight, within PLACE_SIGHT); not
	 * when it is behind the player or behind another wall. The scan is cheap.
	 */
	@GameTest
	public void placesFound(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] spawn = Level0.spawnColumn(seed);

		// Standing in a landmark room.
		int[] audience = Sites.place(props, Place.AUDIENCE, spawn, 0);
		ServerPlayer p = Headless.player0(helper, audience[0] + 0.5, audience[1] + 0.5, 16);
		Codex.clear(p);
		Codex.scan(p);
		c.check(Codex.has(p, "places/audience"), "codex: standing in the Audience finds it");
		c.check(Codex.found(p).stream().filter(k -> k.startsWith("places/")).count() == 1, "codex: and nothing else (" + Codex.found(p) + ")");
		Headless.leave(p);

		// Seeing a thin wall from a few blocks off; not with your back to it, not through another wall.
		int[] thin = Sites.place(props, Place.THIN_WALL, spawn, 400);
		c.check(thin != null, "codex: a thin wall near the spawn");
		if (thin != null) {
			int[] front = null, behind = null;
			for (int r = 3; r <= 5 && (front == null || behind == null); r++) {
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > Codex.PLACE_SIGHT * Codex.PLACE_SIGHT) continue;
						int x = thin[0] + dx, z = thin[1] + dz;
						if (!standable(props, x, z, thin) || Place.at(props, x, z) != null) continue;
						Boolean clear = clear(props, x, z, thin);
						if (clear == null) continue;
						if (clear && front == null) front = new int[] {x, z};
						if (!clear && behind == null) behind = new int[] {x, z};
					}
				}
			}
			c.check(front != null && behind != null, "codex: spots in front of and behind a wall from the thin wall at " + thin[0] + " " + thin[1]);
			if (front != null) {
				ServerPlayer q = Headless.player0(helper, front[0] + 0.5, front[1] + 0.5, 16);
				Codex.clear(q);
				face(q, thin, 180);
				Codex.scan(q);
				c.check(!Codex.has(q, "places/thin_wall"), "codex: a thin wall behind you isn't found");
				face(q, thin, 0);
				Codex.scan(q);
				var eye = q.getEyePosition();
				var hit = q.level().clip(new net.minecraft.world.level.ClipContext(eye, new net.minecraft.world.phys.Vec3(thin[0] + 0.5, eye.y, thin[1] + 0.5),
						net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, q));
				c.check(Codex.has(q, "places/thin_wall"), "codex: seeing a thin wall " + Math.round(Math.hypot(front[0] - thin[0], front[1] - thin[1]))
						+ " blocks off finds it (from " + front[0] + " " + front[1] + " to " + thin[0] + " " + thin[1] + ", line ends at "
						+ hit.getBlockPos().toShortString() + " " + q.level().getBlockState(hit.getBlockPos()) + ")");

				// Cost: a pass with nothing to find around (places all unfound) stays under a millisecond of CPU (~70-400 us on a
				// quiet machine; cache misses under a load of 40 pushed it past an earlier 500 us line).
				Codex.clear(q);
				Headless.loadChunks(Headless.level0(helper), spawn[0], spawn[1], 16);
				q.teleportTo(spawn[0] + 0.5, Headless.standY(seed, spawn[0] + 0.5, spawn[1] + 0.5), spawn[1] + 0.5);
				for (int i = 0; i < 50; i++) Codex.scan(q);
				// CPU time of this thread, not wall time: with many builds on the machine the thread waits for a core.
				var cpu = java.lang.management.ManagementFactory.getThreadMXBean();
				long t0 = cpu.getCurrentThreadCpuTime();
				for (int i = 0; i < 200; i++) {
					q.setYRot(i * 7.3f);
					Codex.scan(q);
				}
				double us = (cpu.getCurrentThreadCpuTime() - t0) / 200 / 1000.0;
				System.out.println("[headless] codex scan at the spawn " + us + " us");
				c.check(us < 1000, "codex: a scan pass takes " + Math.round(us) + " us");
				Headless.leave(q);
			}
			if (behind != null) {
				ServerPlayer q = Headless.player0(helper, behind[0] + 0.5, behind[1] + 0.5, 16);
				Codex.clear(q);
				face(q, thin, 0);
				Codex.scan(q);
				c.check(!Codex.has(q, "places/thin_wall"), "codex: a thin wall behind another wall isn't found (from " + behind[0] + " " + behind[1] + ")");
				Headless.leave(q);
			}
		}
		c.done();
	}

	/** Open floor level with the target's, no step, no other thin wall within sight (so only the one is in question). */
	private static boolean standable(Level0Props props, int x, int z, int[] target) {
		Level0Layout l = props.layout();
		if (l.wall(x, z) || l.step(x, z) || l.floorY(x, z) != l.floorY(target[0], target[1])) return false;
		for (int dx = -7; dx <= 7; dx++)
			for (int dz = -7; dz <= 7; dz++)
				if ((x + dx != target[0] || z + dz != target[1]) && props.thin(x + dx, z + dz)) return false;
		return true;
	}

	/**
	 * Whether the target column can be seen from (x, z) by the layout's walls, along the lines the scan tries (to the
	 * column's middle and to its two faces toward the viewer): true when one of them crosses only open columns, false
	 * when every one runs into another wall, null when unsure (a line grazes a corner or crosses a doorway).
	 */
	private static Boolean clear(Level0Props props, int x, int z, int[] t) {
		double sx = Math.signum(x - t[0]) * 0.49, sz = Math.signum(z - t[1]) * 0.49;
		boolean unsure = false;
		for (double[] aim : new double[][] {{0, 0}, {sx, 0}, {0, sz}}) {
			Boolean one = line(props, x, z, t, t[0] + 0.5 + aim[0], t[1] + 0.5 + aim[1]);
			if (one == null) unsure = true;
			else if (one) return true;
		}
		return unsure ? null : false;
	}

	private static Boolean line(Level0Props props, int x, int z, int[] t, double bx, double bz) {
		Level0Layout l = props.layout();
		double ax = x + 0.5, az = z + 0.5;
		int n = 200;
		boolean blocked = false, graze = false;
		for (int i = 1; i < n; i++) {
			double px = ax + (bx - ax) * i / n, pz = az + (bz - az) * i / n;
			int cx = (int) Math.floor(px), cz = (int) Math.floor(pz);
			if (cx == t[0] && cz == t[1] || cx == x && cz == z) continue;
			if (l.doorway(cx, cz) != null || l.window(cx, cz) != null) graze = true;   // open or shut, glass: unsure
			else if (l.wall(cx, cz)) {
				double fx = px - cx, fz = pz - cz;
				boolean edge = fx < 0.15 || fx > 0.85 || fz < 0.15 || fz > 0.85;
				if (edge) graze = true;
				else blocked = true;
			}
		}
		if (blocked) return false;
		return graze ? null : true;
	}

	/** Points the player's eyes at the target column's middle at eye height, turned by {@code turn} degrees. */
	private static void face(ServerPlayer p, int[] t, float turn) {
		double dx = t[0] + 0.5 - p.getX(), dz = t[1] + 0.5 - p.getZ();
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)) + turn;
		p.setYRot(yaw);
		p.setYHeadRot(yaw);
		p.setXRot(0);
	}
}
