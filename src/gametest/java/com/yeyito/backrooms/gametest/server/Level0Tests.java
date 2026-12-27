package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.Level0Exits;
import com.yeyito.backrooms.block.level0.Level0Workshop;
import com.yeyito.backrooms.block.level0.LockedDoorBlock;
import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.entity.Vacancy;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0ExitFinder;
import com.yeyito.backrooms.world.Level0Landmarks;
import com.yeyito.backrooms.world.Level0Landmarks.Kind;
import com.yeyito.backrooms.world.Level0Landmarks.Site;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayDeque;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Level 0's generated places read off the server (moved from LandmarksQa, Level0CraftingQa and LoopQa, which keep the pictures). */
public class Level0Tests {
	/** Also run with --seed -9223372036854775808: even Long.MIN_VALUE is a world seed, not an empty spawn cache. */
	@GameTest
	public void wake(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		ServerLevel level = Headless.level0(helper);
		int[] spawn = Level0.spawnColumn(seed);
		BlockPos feet = new BlockPos(spawn[0], new Level0Layout(seed).floorY(spawn[0], spawn[1]) + 1, spawn[1]);
		c.check(level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir() && level.getBlockState(feet.below()).isSolid(),
				"wake: clear at the feet and head with a floor underfoot at " + feet.toShortString());
		c.check(Vacancy.fromSpawn(level, spawn[0] + 0.5, spawn[1] + 0.5) == 0, "wake: the Vacancy measures distance from the same spawn");
		c.done();
	}

	/** Raised neighbourhoods used to fall back to a wall at (0, 0). Seed 3085 had 640 open squares but no way out. */
	@GameTest
	public void spawnSeeds(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level0Layout layout = new Level0Layout(2183);
		int[] bare = layout.findSpawn((x, z) -> false);
		c.check(bare != null && !layout.wall(bare[0], bare[1]) && !layout.step(bare[0], bare[1]),
				"spawn: even a filter rejecting every column falls back to open floor");
		for (long seed : new long[] {2183, 2909, 3085}) {
			Level0Props props = new Level0Props(new Level0Layout(seed));
			int[] s = Level0.spawnColumn(seed);
			int x = s[0], z = s[1];
			c.check(!props.layout().wall(x, z) && !props.layout().step(x, z) && props.clear(x, z),
					"spawn: seed " + seed + " wakes on clear floor at " + x + "," + z);
			c.check(props.starter() != null, "spawn: seed " + seed + " has a starter workbench");
			c.check(reachesThinWall(props, x, z), "spawn: seed " + seed + " can reach a thin wall");
		}
		c.done();
	}

	/** Walk only the open floor. Props can be cleared, the shell cannot. */
	private static boolean reachesThinWall(Level0Props props, int sx, int sz) {
		int r = 300, size = 2 * r + 1;
		boolean[] seen = new boolean[size * size];
		ArrayDeque<int[]> q = new ArrayDeque<>();
		q.add(new int[] {sx, sz});
		seen[r * size + r] = true;
		while (!q.isEmpty()) {
			int[] p = q.remove();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				int x = p[0] + d.getStepX(), z = p[1] + d.getStepZ();
				if (Math.abs(x - sx) > r || Math.abs(z - sz) > r) continue;
				int k = (z - sz + r) * size + (x - sx + r);
				if (seen[k]) continue;
				seen[k] = true;
				if (!props.layout().wall(x, z)) q.add(new int[] {x, z});
				else if (props.thin(x, z)) return true;
			}
		}
		return false;
	}

	/** A step occupies the same block as a loose note. Some tiny rooms have only steps and walls all around. */
	@GameTest
	public void openingNote(GameTestHelper helper) {
		Checks c = new Checks(helper);
		for (long seed : new long[] {3, 266, 896}) {
			Level0Layout l = new Level0Layout(seed);
			Level0Props props = new Level0Props(l);
			int[] s = l.findSpawn(props::clear);
			boolean note = false;
			for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) {
				if (i * i + j * j < 4 || i * i + j * j > 9) continue;
				int x = s[0] + i, z = s[1] + j;
				if (props.looseNote(x, z) < 0 || l.step(x, z)) continue;
				if (l.wall(x - Integer.signum(i), z - Integer.signum(j))) continue;
				note = true;
			}
			c.check(note, "wake: seed " + seed + " puts the first note on open carpet 2-3 blocks away");
		}
		long seed = Headless.seed(helper);
		int[] s = Level0.spawnColumn(seed);
		int y = new Level0Layout(seed).floorY(s[0], s[1]) + 1;
		boolean generated = false;
		for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) {
			if (i * i + j * j < 4 || i * i + j * j > 9) continue;
			if (Headless.level0(helper).getBlockState(new BlockPos(s[0] + i, y, s[1] + j)).is(Level0Exits.LOOSE_NOTE)) generated = true;
		}
		c.check(generated, "wake: seed " + seed + " generated the opening note");
		c.done();
	}

	/** LandmarksQa: every kind of landmark within 6 cells of the spawn; the lamp has a clear view in its room, the flooded office a way in. */
	@GameTest
	public void landmarks(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		int[] spawn = Level0.spawnColumn(seed);
		Level0Landmarks marks = new Level0Landmarks(new Level0Layout(seed));
		for (Kind kind : Kind.values()) {
			Site s = marks.find(kind, spawn[0], spawn[1], 6);
			c.check(s != null, "landmarks: a " + kind.name().toLowerCase() + " within 6 cells of the spawn"
					+ (s == null ? "" : " (" + Math.round(Math.hypot(s.centreX() - spawn[0], s.centreZ() - spawn[1])) + " blocks off)"));
			if (s == null) continue;
			if (kind == Kind.LAMP) c.check(lookFrom(marks, s, 9) != null && lookFrom(marks, s, 4) != null, "landmarks: a clear view of the lamp from inside its room");
			if (kind == Kind.FLOODED) c.check(doorway(marks, s) != null, "landmarks: the flooded office has a way in");
		}
		c.done();
	}

	/** LandmarksQa.lookFrom: a spot {x, z, yaw} about dist blocks from a LAMP's desk, in its room, with nothing in between. */
	private static double[] lookFrom(Level0Landmarks marks, Site s, int dist) {
		var l = marks.layout();
		double tx = s.ax() + 0.5, tz = s.az() + 0.5;
		for (int r = dist; r >= 3; r--) {
			for (int a = 0; a < 360; a += 10) {
				double x = tx + Math.cos(Math.toRadians(a)) * r, z = tz + Math.sin(Math.toRadians(a)) * r;
				if (!s.interior((int) Math.floor(x), (int) Math.floor(z))) continue;
				boolean clear = true;
				for (int k = 0; k <= 40 && clear; k++) {
					double px = x + (tx - x) * k / 40, pz = z + (tz - z) * k / 40;
					for (double ox = -0.35; ox <= 0.35; ox += 0.7) for (double oz = -0.35; oz <= 0.35; oz += 0.7)
						if (l.wall((int) Math.floor(px + ox), (int) Math.floor(pz + oz))) clear = false;
				}
				if (clear) return new double[] {x, z, Math.toDegrees(Math.atan2(-(tx - x), tz - z))};
			}
		}
		return null;
	}

	/** LandmarksQa.doorway: an open column of a room's wall {x, z, yaw}, looking in. */
	private static double[] doorway(Level0Landmarks marks, Site s) {
		var l = marks.layout();
		for (int x = s.x0(); x <= s.x0() + s.xl(); x++) {
			for (int z = s.z0(); z <= s.z0() + s.zl(); z++) {
				if (!s.ring(x, z) || l.wall(x, z)) continue;
				for (int i = 0; i < 4; i++) {
					int[] d = Level0Landmarks.DIRS[i];
					if (s.interior(x + d[0], z + d[1])) return new double[] {x + 0.5 - d[0] * 0.2, z + 0.5 - d[1] * 0.2, i * 90};
				}
			}
		}
		return null;
	}

	/** Level0CraftingQa starter: a workbench 40-80 blocks from the spawn, generated in the world with a toolbox of workshop loot on it. */
	@GameTest
	public void starterWorkbench(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		int[] spawn = Level0.spawnColumn(seed);
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] st = props.starter();
		c.check(st != null, "crafting0: the layout has a starter workbench");
		if (st == null) {
			c.done();
			return;
		}
		double dist = Math.hypot(st[0] - spawn[0], st[1] - spawn[1]);
		c.check(dist >= 40 && dist <= 80, "crafting0: the starter workbench is " + Math.round(dist) + " blocks from the spawn (40-80)");
		Level0Props.Dir f = Level0Props.Dir.values()[st[2]];
		ServerPlayer p = Headless.player0(helper, st[0] + 0.5 + f.dx * 2, st[1] + 0.5 + f.dz * 2, 32);
		ServerLevel level = (ServerLevel) p.level();
		BlockPos pos = new BlockPos(st[0], props.layout().floorY(st[0], st[1]) + 1, st[1]);
		BlockEntity box = level.getBlockEntity(pos.above());
		c.check(level.getBlockState(pos).is(Level0Workshop.WORKBENCH), "crafting0: a workbench stands in the world at the starter spot " + pos.toShortString());
		c.check(level.getBlockState(pos.above()).is(Level0Workshop.TOOLBOX) && box instanceof StorageBlockEntity sb && sb.getLootTable() != null,
				"crafting0: a toolbox with workshop loot stands on it");
		int items = -1;
		if (box instanceof StorageBlockEntity sb) {
			sb.unpackLootTable(p);
			items = 0;
			for (int i = 0; i < sb.getContainerSize(); i++) items += sb.getItem(i).isEmpty() ? 0 : 1;
		}
		c.check(items > 0, "crafting0: the toolbox holds " + items + " stacks");
		Headless.leave(p);
		c.done();
	}

	/**
	 * LoopQa keycardDoor: a keycard opens an exit-signed locked door near the spawn and is spent, stepping into the open
	 * door takes you down a level, and the door shuts and locks again (after LockedDoorBlock.OPEN_TICKS).
	 */
	@GameTest(maxTicks = LockedDoorBlock.OPEN_TICKS + 400)
	public void exitDoor(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		int[] spawn = Level0.spawnColumn(seed);
		Level0Props props = new Level0Props(new Level0Layout(seed));
		ServerLevel level = Headless.level0(helper);
		BlockPos door = signedDoor(props, spawn);
		c.check(door != null, "loop: an exit-signed locked door near the spawn");
		if (door == null) {
			c.done();
			return;
		}
		Headless.loadChunks(level, door.getX(), door.getZ(), 16);
		c.check(LockedDoorBlock.signedExit(level, door), "loop: the keycard recognises the exit indicated at " + door);
		Direction through = level.getBlockState(door).getValue(DoorBlock.FACING);
		int sx = door.getX() + through.getStepX() * 2, sz = door.getZ() + through.getStepZ() * 2;
		if (props.layout().wall(sx, sz) || !props.clear(sx, sz)) {
			through = through.getOpposite();
			sx = door.getX() + through.getStepX() * 2;
			sz = door.getZ() + through.getStepZ() * 2;
		}
		ServerPlayer p = Headless.player0(helper, sx + 0.5, sz + 0.5, 32);
		Vec3 approach = p.position();
		p.setYRot(through.getOpposite().toYRot());
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.KEYCARD));
		p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(door), Direction.UP, door, false));
		new Steps(helper, c)
				.waitFor(40, () -> level.getBlockState(door).getValue(DoorBlock.OPEN), open -> {
					c.check(open, "loop: a keycard opens the exit-signed door");
					c.check(p.getMainHandItem().isEmpty(), "loop: the keycard is spent");
					p.teleportTo(level, door.getX() + 0.5, door.getY(), door.getZ() + 0.5, Set.of(), p.getYRot(), 0, false);
				})
				.waitFor(60, () -> p.level() != level, down -> {
					c.check(down, "loop: stepping into the open door takes you down a level");
					p.setPortalCooldown(0);
					// Observe the timer beside the door. On seed 276 the spawn is outside its simulation distance.
					p.teleportTo(level, approach.x, approach.y, approach.z, Set.of(), 0, 0, false);
					p.setPortalCooldown(0);
				})
				.waitFor(LockedDoorBlock.OPEN_TICKS + 100, () -> !level.getBlockState(door).getValue(DoorBlock.OPEN),
						shut -> c.check(shut, "loop: the door shuts and locks again"))
				.run(() -> Headless.leave(p));
	}

	/** Use the exit finder so an unusable door cannot be skipped. On seed 8 its sign is 9 blocks above the door. */
	private static BlockPos signedDoor(Level0Props props, int[] from) {
		for (int r = 1; r < 200; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) {
					if (props.layout().doorway(c[0], c[1]) != null && Level0ExitFinder.exitDoor(props, c[0], c[1]))
						return new BlockPos(c[0], props.layout().floorY(c[0], c[1]) + 1, c[1]);
				}
			}
		}
		return null;
	}
}
