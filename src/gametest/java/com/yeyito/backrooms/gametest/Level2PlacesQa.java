package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.PressureDoorBlock;
import com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks;
import com.yeyito.backrooms.block.level2.places.MasterValveBlock;
import com.yeyito.backrooms.block.level2.places.OutfallBarsBlock;
import com.yeyito.backrooms.client.inventory.LevelInfo;
import com.yeyito.backrooms.client.level.KnownExits;
import com.yeyito.backrooms.client.menu.EscapedScreen;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2LandmarkBlocks;
import com.yeyito.backrooms.world.Level2Landmarks;
import com.yeyito.backrooms.world.Level2Landmarks.Kind;
import com.yeyito.backrooms.world.Level2Landmarks.Site;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Places;
import com.yeyito.backrooms.world.Level2Pressure;
import com.yeyito.backrooms.world.Place;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * BACKROOMS_QA=level2places: Level 2's places and its three landmark exits in the running game. Finds the nearest of
 * each place to the middle and shoots {@code places-<id>} for its Codex entry ({@code python3 tools/codex_places.py}
 * bakes them), then walks the exits: down the storm drain's slope, under the wall and out through the bars; the
 * overseer's master valve setting the sector's lines live and the boiler room's door lifting; and the surface hatch's
 * ladder to the daylight, each ending in the escape screen and Go outside. Places that don't generate are logged.
 */
final class Level2PlacesQa {
	private Level2PlacesQa() {}

	private static final int RINGS = 16;
	private static final int F = Level2Layout.FLOOR_Y;

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "level2places: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level2Layout l = Level2.layout(seed);
		Level2Landmarks marks = Level2Landmarks.of(l);
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode spectator @p");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		StringBuilder log = new StringBuilder();
		int shot = 0;
		for (Place place : Place.of(Level2.ID.getPath())) {
			double[] v = view(l, marks, place);
			if (v == null) {
				log.append(place.id()).append(": none near the middle\n");
				continue;
			}
			// the dark ones (the collapsed tunnel has no light, the drain and the junction a bulb that may be dead): as by a lamp
			// in your hand (a light block at the eye)
			String lamp = "execute in backrooms:level_2 run setblock " + (int) Math.floor(v[0]) + " " + ((int) Math.floor(v[1]) + 1) + " " + (int) Math.floor(v[2]);
			boolean dark = place == Place.COLLAPSED_TUNNEL || place == Place.OUTFALL || place == Place.FLOODED_JUNCTION;
			look(ctx, world, v);
			if (dark) server.runCommand(lamp + " minecraft:light[level=13]");   // once its chunk is loaded
			ctx.waitTicks(40);
			Qa.shot(ctx, "places-" + place.id());
			if (dark) server.runCommand(lamp + " minecraft:air");
			shot++;
			log.append(place.id()).append(" (").append(l.region((int) v[0], (int) v[2])).append("), shot from ")
					.append(Math.round(v[0])).append(' ').append(Math.round(v[1])).append(' ').append(Math.round(v[2])).append('\n');
		}
		System.out.println("[level2places-qa]\n" + log);
		check(shot >= 10, "shot the places that generate (" + shot + ")");

		Site out = marks.nearest(Kind.OUTFALL, 0, 0, RINGS);
		check(out != null, "a storm drain near the middle");
		if (out != null) outfall(ctx, world, out);
		Site office = marks.nearest(Kind.OVERSEER_OFFICE, 0, 0, RINGS);
		check(office != null, "an overseer's office within " + RINGS + " sectors");
		if (office != null) master(ctx, world, l, office);
		Site hatch = hatchSite(marks);
		check(hatch != null, "the world has a surface hatch");
		if (hatch != null) hatch(ctx, world, hatch);
		server.runCommand("gamemode creative @p");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	static @Nullable Site hatchSite(Level2Landmarks marks) {
		int[] hs = marks.hatchSector();
		if (hs == null) return null;
		for (Site s : marks.sector(hs[0], hs[1])) if (s.kind() == Kind.SURFACE_HATCH) return s;
		return null;
	}

	// ---- the pictures ----

	/** {eye x, feet y, z, look-at x, y, z} for a place's picture, or null when there's none near the middle. */
	private static double @Nullable [] view(Level2Layout l, Level2Landmarks marks, Place place) {
		if (place == Place.MANIFOLD) return manifold(l);
		Kind kind = null;
		for (Kind k : Kind.values()) if (Place.of(k) == place) kind = k;
		if (kind == null) return null;
		Site s = kind == Kind.SURFACE_HATCH ? hatchSite(marks) : marks.nearest(kind, 0, 0, RINGS);
		if (s == null) return null;
		int L = s.length(), B = s.breadth();
		return switch (kind) {
			// from behind one row of pumps, across the sump's grating to the other
			case PUMP_ROOM -> frame(s, 1, 2, F + 1, L - 3, 11, F + 1.2);
			// from a corner, down into the water
			case FLOODED_JUNCTION -> frame(s, 6, 6, F + 1.4, 3, 3, F - 0.5);
			// from the dead end's back wall, down the slope into the water
			case OUTFALL -> {
				int[] e = Level2LandmarkBlocks.runXZ(s, 0, 0), t = Level2LandmarkBlocks.runXZ(s, 7, 0);
				yield new double[] {e[0] + 0.5, F + 1, e[1] + 0.5, t[0] + 0.5, F - 2.5, t[1] + 0.5};
			}
			case LOCKER_ROOM -> frame(s, 1, B / 2, F + 1, L - 2, B / 2, F + 1.4);
			case GAUGE_HALL -> frame(s, 3, 2, F + 1, L / 2, B - 2, F + 3);
			// from the rim walkway's corner, out over the water between the pillars
			case CISTERN -> frame(s, 1, 1, F + 1, 10, 10, F - 1);
			case COLLAPSED_TUNNEL -> collapsed(l, marks, s);
			// from off to the side away from the coal, up at the iron front, its doors and the stack
			case FURNACE -> frame(s, (s.variant() & 1) == 0 ? L - 4 : 3, 2, F + 1, 7, 8, F + 3);
			// from the desk's far side, at the master valve on its back wall
			case OVERSEER_OFFICE -> {
				int[] vu = Level2LandmarkBlocks.valveUV(s);
				yield frame(s, L - 3, 2, F + 1, vu[0], vu[1], F + 2.5);
			}
			// at the foot of the shaft, up the ladder into the light
			case SURFACE_HATCH -> frame(s, 3, 3, F + 1, 3, 1, F + 10);
		};
	}

	/** The nearest manifold to the middle, from one end of its hall down the long axis. */
	private static double @Nullable [] manifold(Level2Layout l) {
		int G = Level2Layout.GRID;
		for (int r = 0; r < 64; r++)
			for (int i = -r; i <= r; i++)
				for (int j = -r; j <= r; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
					int x = i * G + 4, z = j * G + 4;
					int[] m = l.manifoldRect(x, z);
					if (!l.manifold(x, z) || m == null) continue;
					// from one end of the hall, down its long axis and up toward the deck
					boolean alongX = m[2] - m[0] >= m[3] - m[1];
					int ex = alongX ? m[0] + 2 : (m[0] + m[2]) / 2, ez = alongX ? (m[1] + m[3]) / 2 : m[1] + 2;
					int tx = alongX ? m[2] - 2 : ex, tz = alongX ? ez : m[3] - 2;
					return new double[] {ex + 0.5, l.floorY(ex, ez) + 1, ez + 0.5, tx + 0.5, 6.5, tz + 0.5};
				}
		return null;
	}

	/** From two blocks outside the first doorway found, in along it. */
	private static double @Nullable [] collapsed(Level2Layout l, Level2Landmarks marks, Site s) {
		for (int x = s.x0(); x <= s.x1(); x++)
			for (int z = s.z0(); z <= s.z1(); z++) {
				int[] d = marks.doorway(s, x, z);
				if (d == null || d[1] != 0) continue;
				int[] st = new int[][] {{-1, 0}, {0, -1}, {1, 0}, {0, 1}}[d[0]];
				return new double[] {x + 0.5 + st[0] * 2, F + 1, z + 0.5 + st[1] * 2, x + 0.5 - st[0] * 6, F + 1.6, z + 0.5 - st[1] * 6};
			}
		return null;
	}

	private static double[] frame(Site s, int eu, int ev, double eyeFeet, int tu, int tv, double toY) {
		int[] e = s.xz(eu, ev), t = s.xz(tu, tv);
		return new double[] {e[0] + 0.5, eyeFeet, e[1] + 0.5, t[0] + 0.5, toY, t[1] + 0.5};
	}

	/** Stands at v's eye looking at v's target. */
	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, double[] v) {
		double dx = v[3] - v[0], dy = v[4] - (v[1] + 1.62), dz = v[5] - v[2];
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		tp(ctx, world, v[0], v[1], v[2], yaw, pitch);
		ctx.waitTicks(20);
	}

	private static float yaw(int[] from, int[] to) {
		return (float) Math.toDegrees(Math.atan2(-(to[0] - from[0]), to[1] - from[1]));
	}

	// ---- the exits ----

	/** Rare: down the dead end's slope, under the wall and along the culvert, through the broken bars. */
	private static void outfall(ClientGameTestContext ctx, TestSingleplayerContext world, Site s) {
		var server = world.getServer();
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:water_breathing 60 0 true");
		int[] top = Level2LandmarkBlocks.runXZ(s, 0, 0), down = Level2LandmarkBlocks.runXZ(s, 7, 0);
		tp(ctx, world, top[0] + 0.5, F + 1, top[1] + 0.5, yaw(top, down), 30);
		check(poll(ctx, 60, () -> known(ctx, "Storm drain")), "seeing the storm drain's culvert puts it on the Level tab");
		Qa.shot(ctx, "level2places-0-outfall-slope");
		// the bars: whole but for a gap low down in the middle
		int[] bar = Level2LandmarkBlocks.runXZ(s, Level2LandmarkBlocks.BARS_A, 0);
		BlockPos gap = new BlockPos(bar[0], Level2LandmarkBlocks.OUTFALL_BED + 1, bar[1]);
		BlockState gapState = state(world, gap);
		check(gapState.is(Level2PlaceBlocks.OUTFALL_BARS) && gapState.getValue(OutfallBarsBlock.BROKEN), "the bars are broken low in the middle");
		BlockState whole = state(world, gap.above(2));
		check(whole.is(Level2PlaceBlocks.OUTFALL_BARS) && !whole.getValue(OutfallBarsBlock.BROKEN), "and whole above");
		int[] in = Level2LandmarkBlocks.runXZ(s, 12, 0), near = Level2LandmarkBlocks.runXZ(s, 18, 0);
		tp(ctx, world, in[0] + 0.5, Level2LandmarkBlocks.OUTFALL_BED + 1, in[1] + 0.5, yaw(in, near), 0);
		Qa.shot(ctx, "level2places-1-outfall-under");
		tp(ctx, world, near[0] + 0.5, Level2LandmarkBlocks.OUTFALL_BED + 1, near[1] + 0.5, yaw(in, near), 5);
		check(!server.computeOnServer(sv -> Run.escaped(player(sv))), "short of the bars isn't out yet");
		Qa.shot(ctx, "level2places-2-outfall-bars");
		int before = Level2Places.outfallEscapes;
		int[] past = Level2LandmarkBlocks.runXZ(s, Level2LandmarkBlocks.BARS_A + 1, 0);
		tp(ctx, world, past[0] + 0.5, Level2LandmarkBlocks.OUTFALL_BED + 1, past[1] + 0.5, yaw(in, near), 0);
		ending(ctx, world, () -> Level2Places.outfallEscapes == before + 1, "through the bars brings up the ending", "level2places-3-outfall");
	}

	/** Legendary: the master valve sets every line of the sector live, and the boiler room's door lifts. */
	private static void master(ClientGameTestContext ctx, TestSingleplayerContext world, Level2Layout l, Site s) {
		var server = world.getServer();
		server.runCommand("gamemode survival @p");
		int[] vu = Level2LandmarkBlocks.valveUV(s);
		int[] vx = s.xz(vu[0], vu[1]), stand = s.xz(vu[0], vu[1] - 2);
		BlockPos valve = new BlockPos(vx[0], F + 2, vx[1]);
		Level2Layout.Sector sec = l.sectorAt(vx[0], vx[1]);
		// every line dead to start, as if nothing had been done in the sector
		server.runOnServer(sv -> {
			Level2Pressure p = Level2Pressure.get(level(sv));
			for (int i = 0; i < 3; i++) p.set(sec, i, false, 0);
		});
		tp(ctx, world, stand[0] + 0.5, F + 1, stand[1] + 0.5, yaw(stand, vx), 20);
		check(poll(ctx, 60, () -> known(ctx, "Master valve")), "seeing the master valve puts it on the Level tab");
		check(state(world, valve).is(Level2PlaceBlocks.MASTER_VALVE) && !state(world, valve).getValue(MasterValveBlock.OPEN), "the master valve starts shut");
		Qa.shot(ctx, "level2places-4-master-shut");
		int before = Level2Places.masterTurns;
		use(ctx, valve);
		check(state(world, valve).getValue(MasterValveBlock.OPEN) && Level2Places.masterTurns == before + 1, "a hand on the master valve opens it");
		boolean live = server.computeOnServer(sv -> {
			Level2Pressure p = Level2Pressure.get(level(sv));
			for (int i = 0; i < 3; i++) if (!p.live(sec, i)) return false;
			return true;
		});
		check(live, "every line of the sector goes live");
		ctx.waitTicks(20);
		Qa.shot(ctx, "level2places-5-master-open");
		use(ctx, valve);
		check(state(world, valve).getValue(MasterValveBlock.OPEN), "the master valve won't go back");
		// the boiler room's door: stand in front of it while the pressure comes up
		Level2Layout.Door door = null;
		for (Level2Layout.Door d : sec.doors) if (d.line() < 0) door = d;
		check(door != null, "the sector has a boiler door");
		if (door == null) return;
		Level2Layout.Door bd = door;
		int[] c = sec.boilerCentre();
		int sx = Integer.signum(bd.x() - c[0]), sz = Integer.signum(bd.z() - c[1]);
		int[] at = bd.alongX() ? new int[] {bd.x() + sx * 5, bd.z()} : new int[] {bd.x(), bd.z() + sz * 5};
		tp(ctx, world, at[0] + 0.5, F + 1, at[1] + 0.5, yaw(at, new int[] {bd.x(), bd.z()}), 0);
		BlockPos dp = new BlockPos(bd.x(), F + 1, bd.z());
		check(poll(ctx, 300, () -> {
			BlockState st = state(world, dp);
			return st.is(Level2Blocks.PRESSURE_DOOR) && st.getValue(PressureDoorBlock.LIFT) == 3;
		}), "the boiler room's door lifts");
		ctx.waitTicks(20);
		Qa.shot(ctx, "level2places-6-boiler-door");
	}

	/** Mythical, once per world: the surface hatch's ladder up into daylight. */
	private static void hatch(ClientGameTestContext ctx, TestSingleplayerContext world, Site s) {
		var server = world.getServer();
		server.runCommand("gamemode survival @p");
		int[] at = s.xz(6, 6), ladder = s.xz(3, 2);
		tp(ctx, world, at[0] + 0.5, F + 1, at[1] + 0.5, yaw(at, ladder), -20);
		check(poll(ctx, 60, () -> known(ctx, "Surface hatch")), "seeing the hatch's ladder puts it on the Level tab");
		BlockPos lid = new BlockPos(s.xz(2, 5)[0], Level2LandmarkBlocks.SHAFT_TOP, s.xz(2, 5)[1]);
		check(state(world, lid).is(Level2PlaceBlocks.SURFACE_HATCH), "the hatch's lid is at the top of the shaft");
		int[] foot = s.xz(3, 3);
		tp(ctx, world, foot[0] + 0.5, F + 1, foot[1] + 0.5, yaw(foot, ladder), -75);
		Qa.shot(ctx, "level2places-7-hatch-up");
		tp(ctx, world, foot[0] + 0.5, Level2LandmarkBlocks.SHAFT_TOP - 8, foot[1] + 0.5, yaw(foot, ladder), -60);
		check(!server.computeOnServer(sv -> Run.escaped(player(sv))), "halfway up isn't out yet");
		Qa.shot(ctx, "level2places-8-hatch-climb");
		int before = Level2Places.hatchEscapes;
		tp(ctx, world, foot[0] + 0.5, Level2LandmarkBlocks.SHAFT_TOP - 2, foot[1] + 0.5, yaw(foot, ladder), -30);
		ending(ctx, world, () -> Level2Places.hatchEscapes == before + 1, "the top of the ladder brings up the ending", "level2places-9-hatch");
	}

	private static void ending(ClientGameTestContext ctx, TestSingleplayerContext world, BooleanSupplier counted, String what, String name) {
		var server = world.getServer();
		boolean screen = poll(ctx, 60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof EscapedScreen));
		check(screen && counted.getAsBoolean(), what);
		check(server.computeOnServer(sv -> Run.escaped(player(sv))), "the player is marked out");
		ctx.waitTicks(30);
		Qa.shot(ctx, name + "-ending");
		ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof EscapedScreen e) e.skip(); });
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof EscapedScreen e) e.menu().activate(e.outside); });
		check(poll(ctx, 200, () -> dimension(world) == Level.OVERWORLD), "Go outside wakes you in the overworld");
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(20);
		Qa.shot(ctx, name + "-outside");
		server.runOnServer(sv -> {
			player(sv).setAttached(Run.ESCAPED, 0);
			player(sv).setAttached(Run.DEEPEST, 0);
			player(sv).setPortalCooldown(0);
		});
	}

	// ---- helpers ----

	private static boolean known(ClientGameTestContext ctx, String name) {
		List<LevelInfo.Exit> rows = ctx.computeOnClient(mc -> KnownExits.rows(mc.level.dimension().identifier()));
		return rows.stream().anyMatch(r -> r.name().equals(name));
	}

	private static void use(ClientGameTestContext ctx, BlockPos pos) {
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
		ctx.waitTicks(10);
	}

	private static BlockState state(TestSingleplayerContext world, BlockPos pos) {
		return world.getServer().computeOnServer(s -> level(s).getBlockState(pos));
	}

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double y, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_2 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	private static net.minecraft.resources.ResourceKey<Level> dimension(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> player(s).level().dimension());
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level2.LEVEL);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}
}
