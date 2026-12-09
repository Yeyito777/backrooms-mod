package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Loot;
import com.yeyito.backrooms.world.Levels;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Going down a level (moved from Level1Qa and Level2Qa, which keep the pictures, the sounds and what comes after). */
public class LevelsTests {
	/** Level1Qa arrival: down from Level 0's spawn column to the sector's landing, which is lit, with the camp by its middle pillar. */
	@GameTest(maxTicks = 300)
	public void level1Arrival(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		BlockPos from = p.blockPosition();
		boolean down = Levels.descend(p);
		c.check(down, "level1: Levels.descend from Level 0 goes somewhere");
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		String dim = p.level().dimension().identifier().toString();
		c.check(dim.equals(Level1.ID.toString()), "level1: arrived in " + dim);
		if (!down || p.level() != level) {
			Headless.leave(p);
			c.done();
			return;
		}
		Vec3 at = p.position();
		Levels.Landing want = Level1.arrival(seed, from.getX(), from.getZ());
		c.check(at.distanceTo(want.feet()) < 1.5, "level1: landed at the sector's landing " + fmt(at) + " (want " + fmt(want.feet()) + ")");
		int dx = Level1Layout.district((int) Math.floor(at.x)), dz = Level1Layout.district((int) Math.floor(at.z));
		c.check(Level1.props(seed).layout().landing(dx, dz), "level1: the landing district is the sector's landing");
		Headless.loadChunks(level, (int) Math.floor(at.x), (int) Math.floor(at.z), 32);
		int[] light = new int[1];
		new Steps(helper, c)
				.waitFor(200, () -> (light[0] = level.getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()))) > Vitals.DARK_LIGHT,
						lit -> c.check(lit, "level1: the landing is lit (light " + light[0] + " at the eyes)"))
				.then(() -> {
					int[] camp = Level1Layout.CAMP[0];
					BlockPos crate = new BlockPos(dx * Level1Layout.DISTRICT + camp[0], 1, dz * Level1Layout.DISTRICT + camp[1]);
					c.check(level.getBlockState(crate).is(Level1Blocks.PALLET_CRATE), "level1: the camp's first pallet crate stands by the middle pillar");
					int[] n = com.yeyito.backrooms.world.Level1Props.ARRIVAL_NOTE;
					BlockPos note = new BlockPos(dx * Level1Layout.DISTRICT + n[0], Level1.props(seed).layout().floorY(dx * Level1Layout.DISTRICT + n[0],
							dz * Level1Layout.DISTRICT + n[1]) + 1, dz * Level1Layout.DISTRICT + n[1]);
					double d = Math.hypot(note.getX() + 0.5 - at.x, note.getZ() + 0.5 - at.z);
					c.check(level.getBlockState(note).is(com.yeyito.backrooms.block.level0.Level0Exits.LOOSE_NOTE) && d >= 1.5 && d <= 3.5,
							String.format("level1: a loose note lies %.1f blocks from where you land", d));
					String first = com.yeyito.backrooms.codex.Codex.noteOf(p, new net.minecraft.world.item.ItemStack(com.yeyito.backrooms.item.BackroomsItems.NOTE));
					c.check(first.equals("freight_lift"), "level1: the first note read on Level 1 is the freight lift's (" + first + ")");
				})
				.run(() -> Headless.leave(p));
	}

	/**
	 * Level2Qa arrival: Levels.travel(2) lands at the landing of the sector under the column left, open with a floor
	 * underfoot; the run records level 2; thirst drains faster; the landing's crate always holds a valve key and patches.
	 */
	@GameTest(maxTicks = 300)
	public void level2Arrival(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level2Layout l = new Level2Layout(seed);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		int[] from = {p.getBlockX(), p.getBlockZ()};
		boolean went = Levels.travel(p, 2);
		c.check(went, "level2: Levels.travel(2) takes a player down into Level 2");
		c.check(p.level().dimension() == Level2.LEVEL, "level2: the player is in backrooms:level_2");
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		if (!went || p.level() != level) {
			Headless.leave(p);
			c.done();
			return;
		}
		int[] spot = l.sectorAt(from[0], from[1]).landingSpot();
		int[] at = {p.getBlockX(), p.getBlockZ()};
		c.check(at[0] == spot[0] && at[1] == spot[1], "level2: arrival at the landing of the sector under the column left (" + at[0] + "," + at[1] + " vs " + spot[0] + "," + spot[1] + ")");
		Headless.loadChunks(level, at[0], at[1], 16);
		BlockPos feet = p.blockPosition();
		c.check(level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir() && !level.getBlockState(feet.below()).isAir(),
				"level2: the landing is open with a floor underfoot");
		c.check(Run.deepest(p) >= 2, "level2: the run records level 2 reached");
		c.check(Vitals.thirstScale(Level2.LEVEL) == Level2.THIRST_SCALE, "level2: thirst drains " + Level2.THIRST_SCALE + "x here");
		Level2Layout.Sector sec = l.sectorAt(spot[0], spot[1]);
		BlockPos ahead = feet.relative(p.getDirection(), 2);
		c.check(level.getBlockState(ahead).is(com.yeyito.backrooms.block.level0.Level0Exits.LOOSE_NOTE),
				"level2: a note lies two steps ahead of the arrival (" + level.getBlockState(ahead) + " at " + ahead.toShortString() + ")");
		BlockPos crate = null;
		for (int dx = -4; dx <= 4 && crate == null; dx++) for (int dz = -4; dz <= 4 && crate == null; dz++) {
			int[] st = l.storage(spot[0] + dx, spot[1] + dz);
			if (st != null && st[2] == Level2Loot.LANDING) crate = new BlockPos(spot[0] + dx, Level2Layout.FLOOR_Y + 1, spot[1] + dz);
		}
		c.check(crate != null, "level2: a crate stands at the landing (sector " + sec.sx + "," + sec.sz + ")");
		if (crate != null) {
			String held;
			if (!(level.getBlockEntity(crate) instanceof StorageBlockEntity box)) held = "no container at " + crate;
			else {
				box.unpackLootTable(p);
				boolean key = false;
				int patches = 0;
				for (int i = 0; i < box.getContainerSize(); i++) {
					ItemStack it = box.getItem(i);
					if (it.is(BackroomsItems.VALVE_KEY)) key = true;
					if (it.is(BackroomsItems.PIPE_PATCH)) patches += it.getCount();
				}
				held = key && patches >= 2 ? null : "key " + key + ", patches " + patches;
			}
			c.check(held == null, "level2: the landing crate holds a valve key and 2+ pipe patches" + (held == null ? "" : " (" + held + ")"));
		}
		Headless.leave(p);
		c.done();
	}

	private static String fmt(Vec3 v) {
		return String.format("%.1f %.1f %.1f", v.x, v.y, v.z);
	}
}
