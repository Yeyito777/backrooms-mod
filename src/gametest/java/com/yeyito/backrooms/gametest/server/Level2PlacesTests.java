package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.Landmarks;
import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.PressureDoorBlock;
import com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks;
import com.yeyito.backrooms.block.level2.places.LineGaugeBlock;
import com.yeyito.backrooms.block.level2.places.MasterValveBlock;
import com.yeyito.backrooms.block.level2.places.OutfallBarsBlock;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2ExitFinder;
import com.yeyito.backrooms.world.Level2LandmarkBlocks;
import com.yeyito.backrooms.world.Level2Landmarks;
import com.yeyito.backrooms.world.Level2Landmarks.Kind;
import com.yeyito.backrooms.world.Level2Landmarks.Site;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Loot;
import com.yeyito.backrooms.world.Level2Places;
import com.yeyito.backrooms.world.Level2Pressure;
import com.yeyito.backrooms.world.Place;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Level 2's landmarks (world/Level2Landmarks) and the ways out they hold: the layout rules (whole free nodes, none
 * touching, none by a landing, every tunnel in gets a doorway), the places the Codex knows them by, each place built in
 * a real level, and each exit walked: the storm drain swum and its bars passed, the master valve turned (every line of
 * the sector live, the boiler room open), the surface hatch climbed.
 */
public class Level2PlacesTests {
	/** Sectors searched each way from the origin. */
	private static final int R = 7;

	private static Level2Layout l2(GameTestHelper helper) {
		return Level2.layout(Headless.server(helper).getLevel(Level2.LEVEL));
	}

	private static List<Site> all(Level2Landmarks m) {
		List<Site> out = new ArrayList<>();
		for (int sx = -R; sx <= R; sx++) for (int sz = -R; sz <= R; sz++) out.addAll(m.sector(sx, sz));
		return out;
	}

	private static WeakReference<Level2Layout> closedLayout() {
		Level2Layout layout = new Level2Layout(42);
		Level2Landmarks.of(layout).sector(0, 0);
		return new WeakReference<>(layout);
	}

	/** Changing worlds must not keep the last layout and all of its generated sectors alive. */
	@GameTest
	public void releaseLayout(GameTestHelper helper) {
		Checks c = new Checks(helper);
		var closed = closedLayout();
		var control = new WeakReference<>(new Object());
		System.gc();
		// Some JVMs ignore explicit GC. Only compare reachability if we observed a collection.
		if (control.refersTo(null)) c.check(closed.refersTo(null), "places: a closed world's landmark cache releases its layout");
		Level2Layout live = l2(helper);
		c.check(Level2Landmarks.of(live) == Level2Landmarks.of(live), "places: the active layout reuses its landmarks");
		c.done();
	}

	@GameTest
	public void layout(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level2Layout l = l2(helper);
		Level2Landmarks m = Level2Landmarks.of(l);
		List<Site> sites = all(m);
		Map<Kind, Integer> n = new EnumMap<>(Kind.class);
		int unfree = 0, touching = 0, nearLanding = 0, noDoor = 0, wallCrossed = 0;
		for (Site s : sites) {
			n.merge(s.kind(), 1, Integer::sum);
			for (int i = s.i0(); i < s.i0() + s.w(); i++) for (int j = s.j0(); j < s.j0() + s.h(); j++) if (!l.freeNode(i, j)) unfree++;
			for (Site o : sites)
				if (o != s && o.i0() <= s.i0() + s.w() && s.i0() <= o.i0() + o.w() && o.j0() <= s.j0() + s.h() && s.j0() <= o.j0() + o.h()) touching++;
			Level2Layout.Sector sec = l.sectorAt(s.centreX(), s.centreZ());
			int li = sec.sx * Level2Layout.N + sec.landing % Level2Layout.N, lj = sec.sz * Level2Layout.N + sec.landing / Level2Layout.N;
			for (int i = s.i0(); i < s.i0() + s.w(); i++)
				for (int j = s.j0(); j < s.j0() + s.h(); j++) if (Math.max(Math.abs(i - li), Math.abs(j - lj)) <= 3) nearLanding++;
			// every tunnel that runs into the footprint meets a doorway (for an outfall, only its dead end is rebuilt)
			int doors = 0;
			for (int x = s.x0(); x <= s.x1(); x++)
				for (int z = s.z0(); z <= s.z1(); z++) {
					if (x != s.x0() && x != s.x1() && z != s.z0() && z != s.z1()) continue;
					if (s.kind() == Kind.OUTFALL && Place.at(m, x, z) != Place.OUTFALL) continue;
					if (m.doorway(s, x, z) != null) doors++;
					else if (enters(l, s, x, z)) wallCrossed++;
				}
			if (doors == 0) noDoor++;
		}
		c.check(unfree == 0, "layout: every landmark sits on free nodes (" + unfree + ")");
		c.check(touching == 0, "layout: no two landmarks touch (" + touching + ")");
		c.check(nearLanding == 0, "layout: none within three nodes of a landing (" + nearLanding + ")");
		c.check(noDoor == 0, "layout: every landmark has a way in (" + noDoor + " without)");
		c.check(wallCrossed == 0, "layout: every tunnel running into a landmark meets a doorway (" + wallCrossed + " walled)");
		for (Kind k : Kind.values()) {
			if (k == Kind.SURFACE_HATCH || k == Kind.OVERSEER_OFFICE) continue;
			c.check(n.getOrDefault(k, 0) > 0, "layout: " + k + " generates within " + R + " sectors (" + n.getOrDefault(k, 0) + ")");
		}
		int[] h = m.hatchSector();
		c.check(h != null, "layout: the world has a surface hatch");
		Site hatch = m.nearest(Kind.SURFACE_HATCH, 0, 0, 0);
		c.check(hatch != null, "layout: the hatch's sector holds it");
		if (hatch != null) {
			double r = Math.hypot(hatch.centreX(), hatch.centreZ());
			c.check(r > 900 && r < 1500, "layout: the surface hatch is 1000-1400 out (" + Math.round(r) + ")");
			c.check(Place.at(m, hatch.centreX(), hatch.centreZ()) == Place.SURFACE_HATCH, "places: the hatch's middle is the surface hatch");
		}
		Site office = m.nearest(Kind.OVERSEER_OFFICE, 0, 0, 40);
		c.check(office != null, "layout: an overseer's office within 40 sectors");
		// places and exits
		for (Kind k : Kind.values()) {
			Site s = m.nearest(k, 0, 0, k == Kind.OVERSEER_OFFICE ? 40 : R);
			if (s == null) continue;
			int[] at = k == Kind.OUTFALL ? new int[] {s.deadEnd()[0] * 8 + 4, s.deadEnd()[1] * 8 + 4} : new int[] {s.centreX(), s.centreZ()};
			c.check(Place.at(m, at[0], at[1]) == Place.of(k), "places: the middle of a " + k + " is its place");
		}
		Level2ExitFinder finder = new Level2ExitFinder();
		for (Kind k : new Kind[] {Kind.OUTFALL, Kind.OVERSEER_OFFICE, Kind.SURFACE_HATCH}) {
			Site s = m.nearest(k, 0, 0, 40);
			if (s == null) continue;
			int[] e = Level2ExitFinder.exit(m, s);
			BlockPos got = finder.nearest(l.seed(), new BlockPos(e[0], 2, e[1]), 200);
			c.check(got != null && got.getX() == e[0] && got.getZ() == e[1], "exits: the compass finds the " + k + "'s way out from beside it");
		}
		c.done();
	}

	/** Whether the tunnel outside edge column (x, z) actually runs into the footprint there (an edge into one of its nodes). */
	private static boolean enters(Level2Layout l, Site s, int x, int z) {
		int I = Math.floorDiv(x, 8), J = Math.floorDiv(z, 8), dx = x - (I * 8 + 4), dz = z - (J * 8 + 4);
		if (x == s.x0() && Math.abs(dz) <= 1) return l.eastEdge(I - 1, J);
		if (x == s.x1() && Math.abs(dz) <= 1) return l.eastEdge(I, J);
		if (z == s.z0() && Math.abs(dx) <= 1) return l.southEdge(I, J - 1);
		if (z == s.z1() && Math.abs(dx) <= 1) return l.southEdge(I, J);
		return false;
	}

	/** One of each place built in the level: its key blocks where they belong, its doorways open. */
	@GameTest(maxTicks = 40)
	public void built(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = l2(helper);
		Level2Landmarks m = Level2Landmarks.of(l);
		int F = Level2Layout.FLOOR_Y;
		for (Kind k : Kind.values()) {
			Site s = m.nearest(k, 0, 0, k == Kind.OVERSEER_OFFICE ? 40 : R);
			if (s == null) continue;
			Headless.loadChunks(level, s.centreX(), s.centreZ(), 24);
			int blocked = 0;
			for (int x = s.x0(); x <= s.x1(); x++)
				for (int z = s.z0(); z <= s.z1(); z++) {
					int[] d = m.doorway(s, x, z);
					if (d == null || d[1] != 0) continue;
					if (k == Kind.OUTFALL && Place.at(m, x, z) != Place.OUTFALL) continue;
					for (int y = F + 1; y <= F + 2; y++)
						if (!level.getBlockState(new BlockPos(x, y, z)).getCollisionShape(level, new BlockPos(x, y, z)).isEmpty()) blocked++;
				}
			c.check(blocked == 0, k + ": its doorways are open two high (" + blocked + " blocked)");
			int found = switch (k) {
				case PUMP_ROOM -> count(level, s, Level2PlaceBlocks.PUMP);
				case LOCKER_ROOM -> count(level, s, Level2PlaceBlocks.LOCKER);
				case GAUGE_HALL -> count(level, s, Level2PlaceBlocks.LINE_GAUGE);
				case CISTERN -> count(level, s, Level2PlaceBlocks.CISTERN_BRICK);
				case COLLAPSED_TUNNEL -> count(level, s, Level2PlaceBlocks.RUBBLE);
				case FURNACE -> count(level, s, Level2PlaceBlocks.FIREBRICK);
				case OVERSEER_OFFICE -> count(level, s, Level2PlaceBlocks.MASTER_VALVE);
				case SURFACE_HATCH -> count(level, s, Level2PlaceBlocks.STEEL_LADDER);
				case OUTFALL -> count(level, s, Level2PlaceBlocks.OUTFALL_BARS);
				case FLOODED_JUNCTION -> count(level, s, net.minecraft.world.level.block.Blocks.WATER);
			};
			c.check(found > 0, k + ": built at " + s.centreX() + "," + s.centreZ() + " (" + found + " of its key block)");
			if (k == Kind.GAUGE_HALL) {
				int live = 0;
				for (int u : Level2LandmarkBlocks.liveU(m, s)) {
					int[] xz = s.xz(u, s.breadth() - 2);
					BlockState g = level.getBlockState(new BlockPos(xz[0], F + 3, xz[1]));
					if (g.is(Level2PlaceBlocks.LINE_GAUGE) && g.getValue(LineColour.PROPERTY) != LineColour.GREY) live++;
				}
				c.check(live == 3, "gauge hall: three live dials, one per line (" + live + ")");
			}
			if (k == Kind.SURFACE_HATCH) {
				int[] xz = s.xz(3, 2);
				int missing = 0;
				for (int y = F + 1; y <= Level2LandmarkBlocks.SHAFT_TOP; y++) if (!level.getBlockState(new BlockPos(xz[0], y, xz[1])).is(Level2PlaceBlocks.STEEL_LADDER)) missing++;
				c.check(missing == 0, "surface hatch: the ladder runs unbroken from the floor to the top (" + missing + " gaps)");
				int[] top = s.xz(3, 3);
				c.check(level.getBlockState(new BlockPos(top[0], Level2LandmarkBlocks.SHAFT_TOP + 1, top[1])).is(Landmarks.OUTSIDE_LIGHT), "surface hatch: daylight over the shaft");
			}
		}
		// Over the buried part of an outfall the original tunnel and its supplies stay put (two on seed 0).
		for (Site s : all(m)) {
			if (s.kind() != Kind.OUTFALL) continue;
			for (int x = s.x0(); x <= s.x1(); x++) for (int z = s.z0(); z <= s.z1(); z++) {
				int[] supply = l.storage(x, z);
				if (supply == null || l.floorY(x, z) < 0 || Level2LandmarkBlocks.run(s, x, z)[0] < Level2Layout.GRID) continue;
				BlockPos pos = new BlockPos(x, l.floorY(x, z) + 1, z);
				c.check(level.getBlockEntity(pos) instanceof StorageBlockEntity box && box.getLootTable() != null
						&& box.getLootTable().identifier().getPath().equals(Level2Loot.table(supply[2])),
						"outfall: supplies in the tunnel above the culvert at " + pos);
			}
		}
		c.done();
	}

	private static int count(ServerLevel level, Site s, net.minecraft.world.level.block.Block b) {
		int n = 0;
		for (int x = s.x0(); x <= s.x1(); x++)
			for (int z = s.z0(); z <= s.z1(); z++)
				for (int y = Level2Layout.MIN_Y; y <= Level2Layout.MAX_Y; y++) if (level.getBlockState(new BlockPos(x, y, z)).is(b)) n++;
		return n;
	}

	/**
	 * The storm drain: down the dead end's slope into the water, on under the next node, up into the culvert; the bars
	 * have a gap; past them, the run ends escaped.
	 */
	@GameTest(maxTicks = 200)
	public void outfall(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = l2(helper);
		Level2Landmarks m = Level2Landmarks.of(l);
		Site s = m.nearest(Kind.OUTFALL, 0, 0, R);
		c.check(s != null, "outfall: one within " + R + " sectors");
		if (s == null) {
			c.done();
			return;
		}
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 24);
		// the swim: every step of the way along the centre line has room for a swimmer (water or air, no collision)
		int blocked = 0, underwater = 0;
		for (int a = 1; a <= Level2LandmarkBlocks.BARS_A + 1; a++) {
			int y = a < 8 ? Level2LandmarkBlocks.slopeFloor(a) + 1 : Level2LandmarkBlocks.OUTFALL_BED + 1;
			int[] xz = Level2LandmarkBlocks.runXZ(s, a, 0);
			BlockPos pos = new BlockPos(xz[0], y, xz[1]);
			BlockState st = level.getBlockState(pos);
			if (!st.getCollisionShape(level, pos).isEmpty()) blocked++;
			if (st.getFluidState().isSource() && level.getBlockState(pos.above()).getFluidState().isSource()) underwater++;
		}
		c.check(blocked == 0, "outfall: the way from the dead end to the bars is open along its middle (" + blocked + " blocked)");
		c.check(underwater >= 8 && underwater <= 20, "outfall: a real swim, 8-20 blocks under water (" + underwater + ")");
		int[] bars = Level2LandmarkBlocks.runXZ(s, Level2LandmarkBlocks.BARS_A, 0);
		BlockState b = level.getBlockState(new BlockPos(bars[0], Level2LandmarkBlocks.OUTFALL_BED + 1, bars[1]));
		c.check(b.is(Level2PlaceBlocks.OUTFALL_BARS) && b.getValue(OutfallBarsBlock.BROKEN), "outfall: the middle bars are broken through");
		int[] day = Level2LandmarkBlocks.runXZ(s, Level2LandmarkBlocks.DAYLIGHT_A, 0);
		c.check(level.getBlockState(new BlockPos(day[0], Level2LandmarkBlocks.OUTFALL_BED + 2, day[1])).is(Landmarks.OUTSIDE_LIGHT), "outfall: daylight past the bars");
		int[] before = Level2LandmarkBlocks.runXZ(s, Level2LandmarkBlocks.BARS_A - 2, 0), past = Level2LandmarkBlocks.runXZ(s, Level2LandmarkBlocks.BARS_A + 1, 0);
		ServerPlayer pl = Headless.player(helper, level, before[0] + 0.5, Level2LandmarkBlocks.OUTFALL_BED + 1, before[1] + 0.5);
		int n0 = Level2Places.outfallEscapes;
		new Steps(helper, c)
				.idle(10)
				.then(() -> {
					c.check(!Run.escaped(pl), "outfall: in the culvert short of the bars isn't out yet");
					pl.teleportTo(level, past[0] + 0.5, Level2LandmarkBlocks.OUTFALL_BED + 1, past[1] + 0.5, java.util.Set.of(), 0, 0, false);
				})
				.waitFor(100, () -> Run.escaped(pl), ok -> c.check(ok && Level2Places.outfallEscapes > n0, "outfall: past the bars, you get out"))
				.run(() -> Headless.leave(pl));
	}

	/** The master valve: by hand it sets every line of its sector live; the pressure comes up and the boiler room opens. */
	@GameTest(maxTicks = 600)
	public void masterValve(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = l2(helper);
		Level2Landmarks m = Level2Landmarks.of(l);
		Site s = m.nearest(Kind.OVERSEER_OFFICE, 0, 0, 40);
		c.check(s != null, "master valve: an office within 40 sectors");
		if (s == null) {
			c.done();
			return;
		}
		int[] v = Level2LandmarkBlocks.valveUV(s), xz = s.xz(v[0], v[1]);
		BlockPos valve = new BlockPos(xz[0], Level2Layout.FLOOR_Y + 2, xz[1]);
		Level2Layout.Sector sec = l.sectorAt(xz[0], xz[1]);
		Headless.loadChunks(level, xz[0], xz[1], 16);
		int[] boiler = sec.boilerCentre();
		Headless.loadChunks(level, boiler[0], boiler[1], 40);
		BlockState st = level.getBlockState(valve);
		c.check(st.is(Level2PlaceBlocks.MASTER_VALVE) && !st.getValue(MasterValveBlock.OPEN), "master valve: shut on the office's back wall at " + valve.toShortString());
		Level2Pressure p = Level2Pressure.get(level);
		for (int i = 0; i < 3; i++) p.set(sec, i, false, 0);
		int[] in = s.xz(v[0], v[1] - 2);
		ServerPlayer pl = Headless.player(helper, level, in[0] + 0.5, Level2Layout.FLOOR_Y + 1, in[1] + 0.5);
		st.useWithoutItem(level, pl, new BlockHitResult(Vec3.atCenterOf(valve), Direction.UP, valve, false));
		c.check(level.getBlockState(valve).getValue(MasterValveBlock.OPEN), "master valve: turns by hand");
		boolean allLive = true;
		for (int i = 0; i < 3; i++) allLive &= p.live(sec, i);
		c.check(allLive, "master valve: every line of the sector is live");
		Level2Layout.Door door = null;
		for (Level2Layout.Door d : sec.doors) if (d.line() < 0) door = d;
		BlockPos doorPos = door == null ? null : new BlockPos(door.x(), Level2Layout.FLOOR_Y + 1, door.z());
		new Steps(helper, c)
				.waitFor(400, () -> p.full(sec), ok -> c.check(ok, "master valve: all three lines come up to full pressure"))
				.waitFor(120, () -> doorPos != null && level.getBlockState(doorPos).is(com.yeyito.backrooms.block.level2.Level2Blocks.PRESSURE_DOOR)
						&& level.getBlockState(doorPos).getValue(PressureDoorBlock.LIFT) == 3, ok -> c.check(ok, "master valve: the boiler room's door lifts"))
				.run(() -> Headless.leave(pl));
	}

	/** The surface hatch: at the top of the ladder you get out. */
	@GameTest(maxTicks = 200)
	public void surfaceHatch(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Landmarks m = Level2Landmarks.of(l2(helper));
		Site s = m.nearest(Kind.SURFACE_HATCH, 0, 0, 0);
		c.check(s != null, "surface hatch: the world has one");
		if (s == null) {
			c.done();
			return;
		}
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 16);
		int[] xz = s.xz(3, 3);
		ServerPlayer pl = Headless.player(helper, level, xz[0] + 0.5, Level2Layout.FLOOR_Y + 1, xz[1] + 0.5);
		int n0 = Level2Places.hatchEscapes;
		new Steps(helper, c)
				.idle(10)
				.then(() -> {
					c.check(!Run.escaped(pl), "surface hatch: at the foot of the ladder isn't out yet");
					pl.teleportTo(level, xz[0] + 0.5, Level2LandmarkBlocks.SHAFT_TOP - 1, xz[1] + 0.5, java.util.Set.of(), 0, 0, false);
				})
				.waitFor(100, () -> Run.escaped(pl), ok -> c.check(ok && Level2Places.hatchEscapes > n0, "surface hatch: at the top of the shaft, you get out"))
				.run(() -> Headless.leave(pl));
	}

	/** A gauge hall's live dial follows its line's pressure. */
	@GameTest(maxTicks = 300)
	public void gaugeHall(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level2.LEVEL);
		Level2Layout l = l2(helper);
		Level2Landmarks m = Level2Landmarks.of(l);
		Site s = m.nearest(Kind.GAUGE_HALL, 0, 0, R);
		c.check(s != null, "gauge hall: one within " + R + " sectors");
		if (s == null) {
			c.done();
			return;
		}
		Level2Layout.Sector sec = l.sectorAt(s.centreX(), s.centreZ());
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 24);
		Level2Pressure p = Level2Pressure.get(level);
		p.set(sec, 0, true, Level2Pressure.FULL);
		int u = Level2LandmarkBlocks.liveU(m, s)[0];
		int[] xz = s.xz(u, s.breadth() - 2);
		BlockPos g = new BlockPos(xz[0], Level2Layout.FLOOR_Y + 3, xz[1]);
		ServerPlayer pl = Headless.player(helper, level, s.centreX() + 0.5, Level2Layout.FLOOR_Y + 1, s.centreZ() + 0.5);
		new Steps(helper, c)
				.waitFor(100, () -> level.getBlockState(g).is(Level2PlaceBlocks.LINE_GAUGE) && level.getBlockState(g).getValue(LineGaugeBlock.NEEDLE) == Level2Pressure.FULL,
						ok -> c.check(ok, "gauge hall: a live line's dial reads full"))
				.then(() -> p.set(sec, 0, false, Level2Pressure.FULL))
				.waitFor(150, () -> level.getBlockState(g).getValue(LineGaugeBlock.NEEDLE) == 0, ok -> c.check(ok, "gauge hall: shut off, its needle falls to nothing"))
				.run(() -> Headless.leave(pl));
	}
}
