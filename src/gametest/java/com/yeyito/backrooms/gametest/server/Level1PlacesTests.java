package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level1.ExpressDoorBlock;
import com.yeyito.backrooms.block.level1.ExpressLiftBlockEntity;
import com.yeyito.backrooms.block.level1.Level1PlaceBlocks;
import com.yeyito.backrooms.block.level1.MasterPanelBlock;
import com.yeyito.backrooms.block.level1.SumpGrateBlock;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1ExitFinder;
import com.yeyito.backrooms.world.Level1Landmarks;
import com.yeyito.backrooms.world.Level1Landmarks.Kind;
import com.yeyito.backrooms.world.Level1Landmarks.Site;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Places;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.LevelExits;
import com.yeyito.backrooms.world.Place;
import java.util.EnumMap;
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
 * Level 1's landmarks (world/Level1Landmarks) and the ways out they hold: the layout rules (one a district, none
 * touching, none at a landing), the places the Codex knows them by, and each exit walked: a sump pried open and gone
 * down, a control room's master panel thrown and its express lift ridden, the dispatch bay's truck climbed into.
 */
public class Level1PlacesTests {
	static Site nearest(Level1Props p, Kind kind, int x, int z, int rings) {
		return p.landmarks().nearest(kind, x, z, rings);
	}

	@GameTest
	public void layout(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level1Props p = Level1.props(seed);
		Level1Layout l = p.layout();
		Map<Kind, Integer> n = new EnumMap<>(Kind.class);
		int touching = 0, atLanding = 0, inLift = 0, outside = 0, unplain = 0;
		for (int dx = -40; dx <= 40; dx++)
			for (int dz = -40; dz <= 40; dz++) {
				Site s = p.landmarks().district(dx, dz);
				if (s == null) continue;
				n.merge(s.kind(), 1, Integer::sum);
				if (l.landing(dx, dz)) atLanding++;
				if (l.lift(dx, dz)) inLift++;
				int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
				if (s.x0() < x0 + 2 || s.z0() < z0 + 2 || s.x1() > x0 + 47 || s.z1() > z0 + 47) outside++;
				if (s.kind() == Kind.SUMP) continue;
				if (!p.landmarks().plain(dx, dz)) unplain++;
				for (int i = -1; i <= 1; i++)
					for (int j = -1; j <= 1; j++) {
						if (i == 0 && j == 0) continue;
						Site o = p.landmarks().district(dx + i, dz + j);
						if (o != null && o.kind() != Kind.SUMP) touching++;
					}
				if (l.landing(dx + 1, dz) || l.landing(dx - 1, dz) || l.landing(dx, dz + 1) || l.landing(dx, dz - 1)) atLanding++;
			}
		c.check(touching == 0, "landmarks: no two set pieces in neighbouring districts (" + touching + ")");
		c.check(atLanding == 0, "landmarks: none in or beside a landing district (" + atLanding + ")");
		c.check(inLift == 0, "landmarks: none in a lift district (" + inLift + ")");
		c.check(outside == 0, "landmarks: every footprint inside its district, off the edge lines (" + outside + ")");
		c.check(unplain == 0, "landmarks: set pieces only in plain districts (" + unplain + ")");
		for (Kind k : new Kind[] {Kind.SUMP, Kind.BREAK_ROOM, Kind.COLLAPSED_AISLE, Kind.OVERFLOW, Kind.CONTROL_ROOM})
			c.check(n.getOrDefault(k, 0) > 0, "landmarks: " + k + " generates within 40 districts of the origin (" + n.getOrDefault(k, 0) + ")");
		Site d = p.landmarks().dispatch();
		c.check(d != null, "landmarks: the world has a dispatch bay");
		if (d != null) {
			double r = Math.hypot(d.centreX(), d.centreZ());
			c.check(r > 950 && r < 1450, "landmarks: the dispatch bay is 1000-1400 out (" + Math.round(r) + ")");
			c.check(p.landmarks().district(d.dx(), d.dz()) == d, "landmarks: the dispatch bay's district holds it");
			c.check(Place.at(p, Level1Landmarks.truck(d)[0], Level1Landmarks.truck(d)[1]) == Place.DISPATCH_BAY, "places: the truck is the dispatch bay");
		}
		// every kind's place, and the exits the compass knows
		for (Kind k : Kind.values()) {
			Site s = nearest(p, k, 0, 0, 40);
			if (s == null) continue;
			c.check(Place.at(p, s.centreX(), s.centreZ()) == Place.of(k) || k == Kind.COLLAPSED_AISLE || k == Kind.CONTROL_ROOM,
					"places: the middle of a " + k + " is its place");
		}
		LevelExits.Finder finder = new Level1ExitFinder();
		for (Kind k : new Kind[] {Kind.SUMP, Kind.CONTROL_ROOM}) {
			Site s = nearest(p, k, 0, 0, 40);
			if (s == null) continue;
			int[] e = Level1ExitFinder.exits(p, s.dx(), s.dz())[0];
			BlockPos got = finder.nearest(seed, new BlockPos(e[0], 1, e[1]), 200);
			c.check(got != null && got.getX() == e[0] && got.getZ() == e[1], "exits: the compass finds the " + k + "'s way out from beside it");
		}
		c.done();
	}

	/** A sump: grates over the pit, a crowbar pries them all up, the water below goes down to Level 2. */
	@GameTest(maxTicks = 400)
	public void sump(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level1Props p = Level1.props(seed);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Site s = nearest(p, Kind.SUMP, 0, 0, 60);
		c.check(s != null, "sump: one generates within 60 districts");
		if (s == null) {
			c.done();
			return;
		}
		int[] m = Level1Landmarks.sumpCentre(s);
		int floor = p.layout().floorY(m[0], m[1]);
		Headless.loadChunks(level, m[0], m[1], 16);
		BlockPos grate = new BlockPos(m[0], floor, m[1]);
		c.check(level.getBlockState(grate).is(Level1PlaceBlocks.SUMP_GRATE), "sump: a grate over the middle at " + grate.toShortString());
		c.check(level.getBlockState(grate.below(Level1Landmarks.SUMP_AIR + 1)).getFluidState().isSource(), "sump: water stands in the pit");
		SumpGrateBlock.pry(level, grate.east());
		int left = 0;
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (level.getBlockState(grate.offset(i, 0, j)).is(Level1PlaceBlocks.SUMP_GRATE)) left++;
		c.check(left == 0, "sump: prying one grate lifts all nine (" + left + " left)");
		ServerPlayer pl = Headless.player(helper, level, m[0] + 0.5, floor - Level1Landmarks.SUMP_AIR - 0.5, m[1] + 0.5);
		int before = Level1Places.sumpDescents;
		new Steps(helper, c)
				.waitFor(200, () -> pl.level().dimension() == Level2.LEVEL,
						ok -> c.check(ok && Level1Places.sumpDescents > before, "sump: the water takes you down to Level 2"))
				.run(() -> Headless.leave(pl));
	}

	/**
	 * A control room: the master panel is dead while its district is dark; with power, one throw lights all sixteen
	 * districts of the sector and the express lift under the office takes whoever stands in it down.
	 */
	@GameTest(maxTicks = 900)
	public void controlRoom(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level1Props p = Level1.props(seed);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Site s = nearest(p, Kind.CONTROL_ROOM, 0, 0, 80);
		c.check(s != null, "control room: one generates within 80 districts");
		if (s == null) {
			c.done();
			return;
		}
		int[] pc = s.xz(Level1Landmarks.PANEL_U, Level1Landmarks.OFFICE_V1 - 1);
		int floor = p.layout().floorY(pc[0], pc[1]);
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 32);
		BlockPos panel = new BlockPos(pc[0], floor + Level1Landmarks.DECK_Y + 2, pc[1]);
		c.check(level.getBlockState(panel).is(Level1PlaceBlocks.MASTER_PANEL), "control room: the master panel hangs on the back wall at " + panel.toShortString());
		int[] lc = s.xz(Level1Landmarks.XLIFT_U0 + 3, Level1Landmarks.XLIFT_V0 - 2);
		BlockPos call = new BlockPos(lc[0], floor + 2, lc[1]);
		c.check(level.getBlockState(call).is(Level1PlaceBlocks.EXPRESS_CALL), "control room: the express lift's button beside its doors at " + call.toShortString());
		int[] car = Level1Landmarks.expressLift(s);
		ServerPlayer pl = Headless.player(helper, level, panel.getX() + 0.5, floor + Level1Landmarks.DECK_Y + 1, panel.getZ() + 0.5);
		Level1Power power = Level1Power.get(level);
		power.set(level, s.dx(), s.dz(), false, panel);
		use(level, pl, panel);
		c.check(!level.getBlockState(panel).getValue(MasterPanelBlock.THROWN), "control room: the panel won't throw while its district is dark");
		power.set(level, s.dx(), s.dz(), true, panel);
		use(level, pl, panel);
		c.check(level.getBlockState(panel).getValue(MasterPanelBlock.THROWN), "control room: with power the handle throws");
		int sx = Math.floorDiv(s.dx(), Level1Layout.SECTOR) * Level1Layout.SECTOR, sz = Math.floorDiv(s.dz(), Level1Layout.SECTOR) * Level1Layout.SECTOR;
		int dark = 0;
		for (int i = 0; i < Level1Layout.SECTOR; i++) for (int j = 0; j < Level1Layout.SECTOR; j++) if (!power.powered(p.layout(), sx + i, sz + j)) dark++;
		c.check(dark == 0, "control room: every district of the sector has power (" + dark + " dark)");
		c.check(Level1Places.get(level).thrown(panel.getX(), panel.getZ()), "control room: the sector is marked thrown");
		int before = ExpressLiftBlockEntity.carried;
		new Steps(helper, c)
				.waitFor(60, () -> level.getBlockState(call).getValue(com.yeyito.backrooms.block.level1.ExpressCallBlock.POWERED),
						ok -> c.check(ok, "control room: the express lift's button lights"))
				.then(() -> {
					if (level.getBlockEntity(call) instanceof ExpressLiftBlockEntity lift) lift.call(level);
					int[] d = s.xz(Level1Landmarks.XLIFT_U0 + 1, Level1Landmarks.XLIFT_V0 - 1);
					BlockState door = level.getBlockState(new BlockPos(d[0], floor + 1, d[1]));
					c.check(door.is(Level1PlaceBlocks.EXPRESS_DOOR) && door.getValue(ExpressDoorBlock.OPEN), "control room: called, the doors slide open");
					pl.teleportTo(level, car[0] + 0.5, floor + 1, car[1] + 0.5, java.util.Set.of(), 0, 0, false);
				})
				.waitFor(400, () -> pl.level().dimension() == Level2.LEVEL,
						ok -> c.check(ok && ExpressLiftBlockEntity.carried > before, "control room: the express lift goes down to Level 2"))
				.run(() -> Headless.leave(pl));
	}

	/** The dispatch bay: climbing deep into the truck's trailer gets you out (the run ends escaped). */
	@GameTest(maxTicks = 300)
	public void dispatchBay(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		Level1Props p = Level1.props(seed);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Site s = p.landmarks().dispatch();
		c.check(s != null, "dispatch bay: the world has one");
		if (s == null) {
			c.done();
			return;
		}
		int[] mouth = Level1Landmarks.truck(s), deep = s.xz(Level1Landmarks.TRUCK_U0 + 1, Level1Landmarks.TRUCK_V1 - 1);
		int floor = p.layout().floorY(mouth[0], mouth[1]);
		Headless.loadChunks(level, s.centreX(), s.centreZ(), 24);
		c.check(level.getBlockState(new BlockPos(mouth[0], floor, mouth[1])).is(Level1PlaceBlocks.TRAILER_FLOOR), "dispatch bay: the trailer's floor at its mouth");
		c.check(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, new BlockPos(mouth[0], floor + 1, mouth[1])) >= 6,
				"dispatch bay: daylight reaches the trailer's door");
		ServerPlayer pl = Headless.player(helper, level, mouth[0] + 0.5, floor + 1, mouth[1] + 0.5);
		c.check(!Run.escaped(pl), "dispatch bay: standing in the door isn't out yet");
		int before = Level1Places.dispatchEscapes;
		new Steps(helper, c)
				.idle(10)
				.then(() -> {
					c.check(!Run.escaped(pl), "dispatch bay: the trailer's mouth doesn't end the run");
					pl.teleportTo(level, deep[0] + 0.5, floor + 1, deep[1] + 0.5, java.util.Set.of(), 0, 0, false);
				})
				.waitFor(100, () -> Run.escaped(pl), ok -> c.check(ok && Level1Places.dispatchEscapes > before, "dispatch bay: deep in the trailer, you get out"))
				.run(() -> Headless.leave(pl));
	}

	private static void use(ServerLevel level, ServerPlayer p, BlockPos pos) {
		BlockState st = level.getBlockState(pos);
		Direction face = st.hasProperty(MasterPanelBlock.FACING) ? st.getValue(MasterPanelBlock.FACING) : Direction.NORTH;
		st.useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
	}
}
