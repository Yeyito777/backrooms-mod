package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.Landmarks;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.block.level0.Level0Fixtures;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.Level0Workshop;
import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0ExitFinder;
import com.yeyito.backrooms.world.Level0Landmarks;
import com.yeyito.backrooms.world.Level0Landmarks.Kind;
import com.yeyito.backrooms.world.Level0Landmarks.Site;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import com.yeyito.backrooms.world.Place;
import java.util.ArrayDeque;
import java.util.HashSet;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 0's places by world rarity (design/rarity/WORLD.md): the epic set pieces (camp, hall of doors, stairs to
 * nowhere), the pillar field sub-biome and the mythical reception, generated in the world as their layout says.
 */
public class WorldRarityTests {
	/** A camp near the spawn: boarded up but its way in, lights out, the lamp on its crate, the crate and box stocked. */
	@GameTest
	public void camp(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level0Props props = props(helper);
		ServerLevel level = Headless.level0(helper);
		Site s = near(helper, props, Kind.CAMP, c);
		if (s == null) {
			c.done();
			return;
		}
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 16);
		int floor = props.layout().floorY(s.centreX(), s.centreZ());
		int crates = 0, lamps = 0, stocked = 0, boards = 0, bedrolls = 0;
		for (int x = s.x0(); x <= s.x0() + s.xl(); x++) {
			for (int z = s.z0(); z <= s.z0() + s.zl(); z++) {
				BlockState a = level.getBlockState(new BlockPos(x, floor + 1, z)), b = level.getBlockState(new BlockPos(x, floor + 2, z));
				if (a.is(Level0Storage.WOODEN_CRATE)) crates++;
				if (b.is(Landmarks.DESK_LAMP)) lamps++;
				if (a.is(Level0Workshop.BEDROLL)) bedrolls++;
				if (s.ring(x, z) && a.is(Level0Barriers.WOODEN_BARRICADE)) boards++;
				BlockEntity be = level.getBlockEntity(new BlockPos(x, floor + 1, z));
				if (be instanceof StorageBlockEntity sb && sb.getLootTable() != null) stocked++;
			}
		}
		c.check(crates == 1 && lamps == 1, "camp: a crate with the lamp on it (" + crates + " crates, " + lamps + " lamps)");
		c.check(stocked == 2, "camp: the crate and the box have loot tables (" + stocked + ")");
		c.check(bedrolls == 1, "camp: a bedroll");
		c.check(level.getBlockState(new BlockPos(s.ax(), floor + 1, s.az())).isAir(), "camp: its way in is open");
		c.check(boards > 0 || openings(props, s) <= 2, "camp: the other ways in are boarded up (" + boards + " boards)");
		c.check(Place.at(props, s.centreX(), s.centreZ()) == Place.CAMP, "camp: Place.at says CAMP");
		c.done();
	}

	/** A hall of doors near the spawn: locked doors down both walls, the exit door signed and listed as an exit. */
	@GameTest
	public void hallOfDoors(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level0Props props = props(helper);
		ServerLevel level = Headless.level0(helper);
		Site s = near(helper, props, Kind.DOORS, c);
		if (s == null) {
			c.done();
			return;
		}
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 32);
		int floor = props.layout().floorY(s.x0() + 1, s.z0() + 1);
		int doors = 0;
		for (int x = s.x0(); x <= s.x0() + s.xl(); x++) {
			for (int z = s.z0(); z <= s.z0() + s.zl(); z++) {
				if (level.getBlockState(new BlockPos(x, floor + 1, z)).is(Level0Fixtures.LOCKED_DOOR)) doors++;
			}
		}
		c.check(doors >= 6, "doors: " + doors + " locked doors down the hall (6 or more)");
		if (s.variant() == 1) {
			BlockPos exit = new BlockPos(s.ax(), floor + 1, s.az());
			c.check(level.getBlockState(exit).is(Level0Fixtures.LOCKED_DOOR), "doors: the exit door stands in the wall");
			c.check(com.yeyito.backrooms.block.level0.LockedDoorBlock.signedExit(level, exit), "doors: an exit sign hangs over it (a keycard opens it)");
			c.check(Level0ExitFinder.hallExit(props, s.ax(), s.az()), "doors: the exit finder counts it");
		}
		c.check(Place.at(props, s.centreX(), s.centreZ()) == Place.HALL_OF_DOORS, "doors: Place.at says HALL_OF_DOORS");
		c.done();
	}

	/** Stairs to nowhere near the spawn: eight carpet steps (two wide, four up) and the missing tile over the top one. */
	@GameTest
	public void stairsToNowhere(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level0Props props = props(helper);
		ServerLevel level = Headless.level0(helper);
		Site s = near(helper, props, Kind.STAIRS, c);
		if (s == null) {
			c.done();
			return;
		}
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 16);
		int floor = props.layout().floorY(s.ax(), s.az()), ceil = props.layout().ceilingY(s.ax(), s.az());
		int steps = 0, holes = 0;
		for (int x = s.x0(); x <= s.x0() + s.xl(); x++) {
			for (int z = s.z0(); z <= s.z0() + s.zl(); z++) {
				for (int y = floor + 1; y < ceil; y++) if (level.getBlockState(new BlockPos(x, y, z)).is(Landmarks.CARPET_STAIRS)) steps++;
				if (level.getBlockState(new BlockPos(x, ceil, z)).is(Level0Barriers.MISSING_CEILING_TILE) && Level0Landmarks.stairsAt(s, x, z)) holes++;
			}
		}
		c.check(steps == Level0Landmarks.STAIRS_W * Level0Landmarks.STAIRS_STEPS, "stairs: " + steps + " carpet steps");
		c.check(holes == Level0Landmarks.STAIRS_W, "stairs: the ceiling is open over the top step (" + holes + ")");
		c.check(Place.at(props, s.ax(), s.az()) == Place.STAIRS, "stairs: Place.at says STAIRS");
		c.done();
	}

	/** A pillar field within three field cells of the origin: level open floor, every wall a lone pillar. */
	@GameTest
	public void pillarField(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level0Props props = props(helper);
		Level0Layout l = props.layout();
		int[] f = l.nearestField(0, 0, 3);
		c.check(f != null, "field: a pillar field within 3 field cells of the origin");
		if (f == null) {
			c.done();
			return;
		}
		c.check(l.pillarField(f[0], f[1]) && Place.at(props, f[0], f[1]) == Place.PILLAR_FIELD, "field: its centre is in it");
		int open = 0, runs = 0, uneven = 0;
		for (int x = f[0] - 16; x <= f[0] + 16; x++) {
			for (int z = f[1] - 16; z <= f[1] + 16; z++) {
				if (!l.pillarField(x, z)) continue;
				if (!l.wall(x, z)) {
					open++;
					if (l.floorY(x, z) != Level0Layout.FLOOR_Y || l.ceilingY(x, z) != Level0Layout.CEILING_Y) uneven++;
				} else if (l.wall(x + 1, z) && l.pillarField(x + 1, z) || l.wall(x, z + 1) && l.pillarField(x, z + 1)) runs++;
			}
		}
		c.check(open > 600, "field: " + open + " open columns in the 33 x 33 around its centre");
		c.check(runs == 0, "field: no walls, only lone pillars (" + runs + " wall runs)");
		c.check(uneven == 0, "field: level floor and ceiling (" + uneven + " columns off)");
		c.done();
	}

	/**
	 * The reception: 1000-1400 blocks out, two or more ways in from the maze, lobby tile, the glass front doors; open
	 * one and step through it, and you get out (Run.escape).
	 */
	@GameTest(maxTicks = 200)
	public void reception(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level0Props props = props(helper);
		Level0Landmarks marks = props.landmarks();
		Site s = marks.reception();
		c.check(s != null, "reception: the world has one");
		if (s == null) {
			c.done();
			return;
		}
		double d = Math.hypot(s.centreX(), s.centreZ());
		c.check(d >= 1000 && d <= 1400, "reception: " + Math.round(d) + " blocks from the origin (1000-1400)");
		int ways = 0;
		for (int k : marks.receptionDoors()) if (k >= 0) ways++;
		c.check(ways >= 2, "reception: " + ways + " ways in from the maze");
		ServerLevel level = Headless.level0(helper);
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 24);
		c.check(level.getBlockState(new BlockPos(s.centreX(), 0, s.centreZ())).is(Landmarks.LOBBY_TILE), "reception: lobby tile underfoot");
		c.check(fromMaze(level, props.layout(), s), "reception: a way in from the maze at " + s.centreX() + "," + s.centreZ());
		BlockPos door = null;
		for (int x = s.x0(); x <= s.x0() + s.xl() && door == null; x++)
			for (int z = s.z0(); z <= s.z0() + s.zl() && door == null; z++)
				if (level.getBlockState(new BlockPos(x, 1, z)).is(Landmarks.FRONT_DOOR)) door = new BlockPos(x, 1, z);
		c.check(door != null, "reception: a glass front door");
		c.check(Place.at(props, s.centreX(), s.centreZ()) == Place.RECEPTION, "reception: Place.at says RECEPTION");
		if (door == null) {
			c.done();
			return;
		}
		BlockPos lower = door;
		level.setBlock(lower, level.getBlockState(lower).setValue(DoorBlock.OPEN, true), 3);
		level.setBlock(lower.above(), level.getBlockState(lower.above()).setValue(DoorBlock.OPEN, true), 3);
		ServerPlayer p = Headless.player(helper, level, lower.getX() + 0.5, 1, lower.getZ() + 0.5);
		new Steps(helper, c)
				.waitFor(60, () -> Run.escaped(p), out -> c.check(out, "reception: stepping through the open front door gets you out"))
				.run(() -> Headless.leave(p));
	}

	/** Walk through the built lobby out into the layout. On seed 813 both doors faced sealed rooms,
	 * and on 3695 both were beyond the glass. Loose furnishings can be cleared. */
	private static boolean fromMaze(ServerLevel level, Level0Layout layout, Site s) {
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		HashSet<BlockPos> seen = new HashSet<>();
		q.add(new BlockPos(s.centreX(), 1, s.centreZ()));
		while (!q.isEmpty()) {
			BlockPos pos = q.remove();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos p = pos.relative(d);
				if (!seen.add(p)) continue;
				int x = p.getX(), z = p.getZ();
				if (s.ring(x, z) || s.interior(x, z)) {
					BlockState st = level.getBlockState(p);
					if (!st.isAir() && !st.is(Level0Storage.OFFICE_CHAIR) && !st.is(Blocks.POTTED_DEAD_BUSH)) continue;
				} else if (layout.wall(x, z)) continue;
				if (Math.max(Math.abs(x - s.centreX()), Math.abs(z - s.centreZ())) >= 64) return true;
				q.add(p);
			}
		}
		return false;
	}

	private static Level0Props props(GameTestHelper helper) {
		return new Level0Props(new Level0Layout(Headless.seed(helper)));
	}

	private static Site near(GameTestHelper helper, Level0Props props, Kind kind, Checks c) {
		int[] spawn = Level0.spawnColumn(Headless.seed(helper));
		Site s = props.landmarks().find(kind, spawn[0], spawn[1], 4);
		c.check(s != null, kind.name().toLowerCase() + ": one within 4 cells (1000 blocks) of the spawn");
		return s;
	}

	private static int openings(Level0Props props, Site s) {
		int n = 0;
		for (int x = s.x0(); x <= s.x0() + s.xl(); x++)
			for (int z = s.z0(); z <= s.z0() + s.zl(); z++) if (s.ring(x, z) && !props.layout().wall(x, z)) n++;
		return n;
	}
}
