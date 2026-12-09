package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level1.ExpressDoorBlock;
import com.yeyito.backrooms.block.level1.ExpressLiftBlockEntity;
import com.yeyito.backrooms.block.level1.Level1PlaceBlocks;
import com.yeyito.backrooms.block.level1.MasterPanelBlock;
import com.yeyito.backrooms.client.inventory.LevelInfo;
import com.yeyito.backrooms.client.level.KnownExits;
import com.yeyito.backrooms.client.menu.EscapedScreen;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Landmarks;
import com.yeyito.backrooms.world.Level1Landmarks.Kind;
import com.yeyito.backrooms.world.Level1Landmarks.Site;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Places;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
import com.yeyito.backrooms.world.Levels;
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

/**
 * BACKROOMS_QA=level1places: Level 1's places and its exits ladder in the running game. Finds the nearest of each
 * place from the middle of the level and shoots {@code places-<id>} for its Codex entry (the district powered first
 * where it would be dark; {@code python3 tools/codex_places.py} bakes them), then walks the three landmark exits: a
 * crowbar pries a sump's grate and stepping into the water goes to Level 2; the control room's master panel lights its
 * sector, the express lift under the deck is called, boarded and goes down; and last the dispatch bay, where climbing
 * into the truck brings up the ending. Places that don't generate yet are logged and skipped.
 */
final class Level1PlacesQa {
	private Level1PlacesQa() {}

	private static final int RINGS = 30;

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "level1places: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level1Props props = Level1.props(seed);
		Level1Landmarks marks = props.landmarks();
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode spectator @p");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		StringBuilder log = new StringBuilder();
		int shot = 0;
		for (Place place : Place.of(Level1.ID.getPath())) {
			double[] v = view(props, place);
			if (v == null) {
				log.append(place.id()).append(": none (not generating)\n");
				continue;
			}
			look(ctx, world, v);
			power(world, (int) v[6], (int) v[7]);   // once its chunks are loaded: the lamps come on in a sweep
			ctx.waitTicks(60);
			Qa.shot(ctx, "places-" + place.id());
			shot++;
			int[] at = {(int) v[6], (int) v[7]};
			log.append(place.id()).append(" in district ").append(Level1Layout.district(at[0])).append(' ').append(Level1Layout.district(at[1]))
					.append(", shot from ").append(Math.round(v[0])).append(' ').append(Math.round(v[1])).append(' ').append(Math.round(v[2])).append('\n');
		}
		System.out.println("[level1places-qa]\n" + log);
		Site room = marks.nearest(Kind.BREAK_ROOM, 0, 0, RINGS);
		if (room != null) {
			int[] o = Level1Landmarks.roomOrigin(room);
			int n = Level1Landmarks.ROOM_HI - Level1Landmarks.ROOM_LO;
			boolean way = server.computeOnServer(sv -> {
				for (int b = 0; b <= Level1Landmarks.ROOM_APRON; b++) {
					int[] c = room.xz(o[0] + n / 2, o[1] + n + b);
					BlockPos feet = new BlockPos(c[0], props.layout().floorY(c[0], c[1]) + 1, c[1]);
					if (!level(sv).getBlockState(feet).getCollisionShape(level(sv), feet).isEmpty()
							|| !level(sv).getBlockState(feet.above()).getCollisionShape(level(sv), feet.above()).isEmpty()) return false;
				}
				return true;
			});
			check(way, "the break room's door opens onto clear floor");
		}
		check(shot >= 7, "shot the places that generate (" + shot + ")");

		boolean deeper = Levels.get(2) != null;
		Site sump = marks.nearest(Kind.SUMP, 0, 0, RINGS);
		check(sump != null, "a sump near the middle");
		if (sump != null) sump(ctx, world, props, sump, deeper);
		Site control = marks.nearest(Kind.CONTROL_ROOM, 0, 0, RINGS);
		check(control != null, "a control room near the middle");
		if (control != null) control(ctx, world, props, control, deeper);
		Site bay = marks.dispatch();
		check(bay != null, "the world has a dispatch bay");
		if (bay != null) dispatch(ctx, world, props, bay);
		server.runCommand("gamemode creative @p");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	// ---- the pictures ----

	/**
	 * Where to shoot a place from: {eye x, feet y, z, look-at x, y, z} plus the column {x, z} whose district to power,
	 * or null when it doesn't generate near the middle.
	 */
	private static double @org.jspecify.annotations.Nullable [] view(Level1Props props, Place place) {
		Level1Landmarks marks = props.landmarks();
		Level1Layout l = props.layout();
		Kind kind = switch (place) {
			case SUMP -> Kind.SUMP;
			case BREAK_ROOM -> Kind.BREAK_ROOM;
			case COLLAPSED_AISLE -> Kind.COLLAPSED_AISLE;
			case TRAILER_CAMP -> Kind.TRAILER_CAMP;
			case SORTING_LINE -> Kind.SORTING_LINE;
			case OVERFLOW -> Kind.OVERFLOW;
			case CONTROL_ROOM -> Kind.CONTROL_ROOM;
			case DISPATCH_BAY -> Kind.DISPATCH_BAY;
			default -> null;
		};
		if (place == Place.LIT_DISTRICT) {
			int[] d = litDistrict(props);
			if (d == null) return null;
			int x0 = d[0] * Level1Layout.DISTRICT, z0 = d[1] * Level1Layout.DISTRICT;
			return frame(l, x0 + 6, z0 + 6, 2.6, x0 + 30, z0 + 30, 2, x0 + 24, z0 + 24);
		}
		if (kind == null) return null;   // the container yard: scripts/qa level1shapes shoots it (level1world-shape-yard)
		Site s = marks.nearest(kind, 0, 0, RINGS);
		if (s == null) return null;
		switch (kind) {
			case SUMP -> {
				int[] c = Level1Landmarks.sumpCentre(s);
				return frame(l, c[0] + 5, c[1] + 4, 2.4, c[0], c[1], 0, c[0], c[1]);
			}
			case BREAK_ROOM -> {
				// just inside the door, over the table to the fridge
				int[] o = Level1Landmarks.roomOrigin(s);
				int n = Level1Landmarks.ROOM_HI - Level1Landmarks.ROOM_LO;
				int[] eye = s.xz(o[0] + n / 2 + 1, o[1] + n - 1), to = s.xz(o[0] + 2, o[1] + 1);
				return frame(l, eye[0], eye[1], 1.9, to[0], to[1], 0.8, eye[0], eye[1]);
			}
			case COLLAPSED_AISLE -> {
				// down the way through under the first leaning pair, from the cross aisle before it
				boolean alongX = l.racksAlongX(s.dx(), s.dz());
				int across = s.variant() % 2 == 0 ? 9 : 40;
				int[] eye = local(s, alongX, 3, across), to = local(s, alongX, 30, across);
				return frame(l, eye[0], eye[1], 1.7, to[0], to[1], 1.2, eye[0], eye[1]);
			}
			case OVERFLOW -> {
				int x0 = s.dx() * Level1Layout.DISTRICT, z0 = s.dz() * Level1Layout.DISTRICT;
				return frame(l, x0 + 27, z0 + 22, 1.7, x0 + 8, z0 + 22, 1.6, x0 + 27, z0 + 22);
			}
			case CONTROL_ROOM -> {
				int[] eye = s.xz(31, 27), to = s.xz(38, 43);
				return frame(l, eye[0], eye[1], 1.8, to[0], to[1], 4.5, to[0], to[1]);
			}
			case DISPATCH_BAY -> {
				int[] eye = s.xz(Level1Landmarks.TRUCK_U0 - 3, Level1Landmarks.DOCK_V - 7), to = s.xz(Level1Landmarks.TRUCK_U0 + 2, Level1Landmarks.DOCK_V + 2);
				return frame(l, eye[0], eye[1], 1.8, to[0], to[1], 1.8, to[0], to[1]);
			}
			case TRAILER_CAMP -> {
				// from the camp outside, at the door and its window
				return frame(l, s.x0() + 8, s.z0() + 9, 1.7, s.x0() + 3, s.z0() + 5, 1.4, s.x0() + 8, s.z0() + 9);
			}
			case SORTING_LINE -> {
				// beside the feed, down the running belt
				int x0 = s.dx() * Level1Layout.DISTRICT, z0 = s.dz() * Level1Layout.DISTRICT;
				int ex = x0 + Level1Landmarks.LINE_U0 + 1, ez = z0 + Level1Landmarks.LINE_V + 3;
				return frame(l, ex, ez, 1.8, x0 + Level1Landmarks.LINE_U0 + 16, z0 + Level1Landmarks.LINE_V, 0.6, ex, ez);
			}
		}
		return null;
	}

	private static int[] local(Site s, boolean alongX, int along, int across) {
		int x0 = s.dx() * Level1Layout.DISTRICT, z0 = s.dz() * Level1Layout.DISTRICT;
		return alongX ? new int[] {x0 + along, z0 + across} : new int[] {x0 + across, z0 + along};
	}

	private static double[] frame(Level1Layout l, int ex, int ez, double eyeUp, int tx, int tz, double toUp, int px, int pz) {
		return new double[] {ex + 0.5, l.floorY(ex, ez) + eyeUp - 1.62 + 1, ez + 0.5, tx + 0.5, l.floorY(tx, tz) + 1 + toUp, tz + 0.5, px, pz};
	}

	/** The nearest district to the middle lit when the world was made that isn't a landing. */
	private static int @org.jspecify.annotations.Nullable [] litDistrict(Level1Props props) {
		Level1Layout l = props.layout();
		for (int r = 1; r <= RINGS; r++)
			for (int i = -r; i <= r; i++)
				for (int j = -r; j <= r; j++)
					if (Math.max(Math.abs(i), Math.abs(j)) == r && l.litAtStart(i, j) && !l.landing(i, j)
							&& props.landmarks().district(i, j) == null)
						return new int[] {i, j};
		return null;
	}

	private static void power(TestSingleplayerContext world, int x, int z) {
		world.getServer().runOnServer(s -> {
			ServerLevel level = level(s);
			int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
			Level1Power.get(level).set(level, dx, dz, true, new BlockPos(x, Level1Layout.FLOOR_Y + 1, z));
		});
	}

	/** Stands at v's eye looking at v's target. */
	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, double[] v) {
		double dx = v[3] - v[0], dy = v[4] - (v[1] + 1.62), dz = v[5] - v[2];
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		tp(ctx, world, v[0], v[1], v[2], yaw, pitch);
		ctx.waitTicks(20);
	}

	// ---- the exits ----

	/** Rare: a crowbar pries the grate up, and stepping into the water goes down. */
	private static void sump(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Props props, Site s, boolean deeper) {
		var server = world.getServer();
		Level1Layout l = props.layout();
		int[] c = Level1Landmarks.sumpCentre(s);
		int floor = l.floorY(c[0], c[1]);
		BlockPos grate = new BlockPos(c[0], floor, c[1]);
		server.runCommand("gamemode survival @p");
		tp(ctx, world, c[0] + 2.5, floor + 1, c[1] + 0.5, 90, 60);
		check(poll(ctx, 60, () -> known(ctx, "Sump")), "seeing a sump puts it on the Level tab");
		check(server.computeOnServer(sv -> level(sv).getBlockState(grate).is(Level1PlaceBlocks.SUMP_GRATE)), "the sump starts grated");
		use(ctx, grate);
		check(state(world, grate).is(Level1PlaceBlocks.SUMP_GRATE), "a bare hand only rattles the grate");
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:crowbar");
		ctx.waitTicks(5);
		use(ctx, grate);
		ctx.waitTicks(10);
		boolean open = server.computeOnServer(sv -> {
			for (int i = -1; i <= 1; i++)
				for (int j = -1; j <= 1; j++)
					if (level(sv).getBlockState(grate.offset(i, 0, j)).is(Level1PlaceBlocks.SUMP_GRATE)) return false;
			return true;
		});
		check(open, "the crowbar pries the whole grate off");
		Qa.shot(ctx, "level1places-0-sump-open");
		int before = Level1Places.sumpDescents;
		server.runOnServer(sv -> player(sv).setPortalCooldown(0));
		tp(ctx, world, c[0] + 0.5, floor + 1, c[1] + 0.5, 0, 60);
		if (!deeper) return;
		check(poll(ctx, 100, () -> Level1Places.sumpDescents == before + 1 && !dimension(world).equals(Level1.LEVEL)),
				"stepping into the sump's water goes down (" + dimension(world).identifier() + ")");
		ctx.waitTicks(40);
		world.getConnection().waitForChunksRender();
		Qa.shot(ctx, "level1places-1-sump-below");
	}

	/** Legendary: the master panel lights the sector, and the express lift under the deck goes down. */
	private static void control(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Props props, Site s, boolean deeper) {
		var server = world.getServer();
		Level1Layout l = props.layout();
		int[] pc = s.xz(Level1Landmarks.PANEL_U, Level1Landmarks.OFFICE_V1 - 1);
		int floor = l.floorY(pc[0], pc[1]);
		BlockPos panel = new BlockPos(pc[0], floor + Level1Landmarks.DECK_Y + 2, pc[1]);
		server.runOnServer(sv -> player(sv).setPortalCooldown(0));
		server.runCommand("gamemode survival @p");
		// the district dark: the panel is dead
		server.runOnServer(sv -> Level1Power.get(level(sv)).set(level(sv), s.dx(), s.dz(), false, panel));
		int[] stand = s.xz(Level1Landmarks.PANEL_U, Level1Landmarks.OFFICE_V1 - 3);
		Direction toPanel = Direction.from2DDataValue(s.facing(0));
		tp(ctx, world, stand[0] + 0.5, floor + Level1Landmarks.DECK_Y + 1, stand[1] + 0.5, toPanel.toYRot(), 10);
		check(server.computeOnServer(sv -> level(sv).getBlockState(panel).is(Level1PlaceBlocks.MASTER_PANEL)), "the master panel is on the office's back wall");
		use(ctx, panel);
		check(!state(world, panel).getValue(MasterPanelBlock.THROWN), "in the dark the master panel won't throw");
		Qa.shot(ctx, "level1places-2-panel-dead");
		server.runOnServer(sv -> Level1Power.get(level(sv)).set(level(sv), s.dx(), s.dz(), true, panel));
		ctx.waitTicks(30);
		use(ctx, panel);
		check(state(world, panel).getValue(MasterPanelBlock.THROWN), "powered, the master panel throws");
		int sx = Math.floorDiv(s.dx(), Level1Layout.SECTOR) * Level1Layout.SECTOR, sz = Math.floorDiv(s.dz(), Level1Layout.SECTOR) * Level1Layout.SECTOR;
		boolean lit = server.computeOnServer(sv -> {
			Level1Power p = Level1Power.get(level(sv));
			for (int i = 0; i < Level1Layout.SECTOR; i++)
				for (int j = 0; j < Level1Layout.SECTOR; j++)
					if (!p.powered(l, sx + i, sz + j)) return false;
			return Level1Places.get(level(sv)).thrown(panel.getX(), panel.getZ());
		});
		check(lit, "the thrown panel powers every district of its sector");
		ctx.waitTicks(40);
		Qa.shot(ctx, "level1places-3-panel-thrown");
		// out over the floor from the office's front windows
		int[] front = s.xz(36, Level1Landmarks.OFFICE_V0 + 3), far = s.xz(30, 10);
		double[] out = {front[0] + 0.5, floor + Level1Landmarks.DECK_Y + 1, front[1] + 0.5, far[0] + 0.5, floor + 3, far[1] + 0.5};
		look(ctx, world, out);
		Qa.shot(ctx, "level1places-4-sector-lit");

		// the express lift: called, boarded, down
		int[] cb = s.xz(Level1Landmarks.XLIFT_U0 + 3, Level1Landmarks.XLIFT_V0 - 2);
		BlockPos call = new BlockPos(cb[0], floor + 2, cb[1]);
		int[] dp = s.xz(Level1Landmarks.XLIFT_U0 + 1, Level1Landmarks.XLIFT_V0 - 1);
		BlockPos door = new BlockPos(dp[0], floor + 1, dp[1]);
		int[] at = s.xz(Level1Landmarks.XLIFT_U0 + 1, Level1Landmarks.XLIFT_V0 - 4);
		Direction toLift = Direction.from2DDataValue(s.facing(0));
		tp(ctx, world, at[0] + 0.5, floor + 1, at[1] + 0.5, toLift.toYRot(), 8);
		check(poll(ctx, 60, () -> known(ctx, "Express lift")), "seeing the express lift's call button puts it on the Level tab");
		check(state(world, call).is(Level1PlaceBlocks.EXPRESS_CALL), "the express lift's call button is by its doors");
		use(ctx, call);
		check(poll(ctx, 40, () -> state(world, door).getValue(ExpressDoorBlock.OPEN)), "called, the express lift's doors open");
		Qa.shot(ctx, "level1places-5-express-open");
		int before = ExpressLiftBlockEntity.descents;
		int[] car = Level1Landmarks.expressLift(s);
		tp(ctx, world, car[0] + 0.5, floor + 1, car[1] + 0.5, toLift.getOpposite().toYRot(), 0);
		check(poll(ctx, 60, () -> !state(world, door).getValue(ExpressDoorBlock.OPEN)), "the doors close on the rider");
		Qa.shot(ctx, "level1places-6-express-car");
		check(poll(ctx, 200, () -> ExpressLiftBlockEntity.descents == before + 1), "the express lift goes down");
		if (!deeper) return;
		check(poll(ctx, 40, () -> !dimension(world).equals(Level1.LEVEL)), "the rider is below (" + dimension(world).identifier() + ")");
		ctx.waitTicks(40);
		world.getConnection().waitForChunksRender();
		Qa.shot(ctx, "level1places-7-express-below");
	}

	/** Mythical, once per world: the dispatch bay's truck is the way out. */
	private static void dispatch(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Props props, Site s) {
		var server = world.getServer();
		double[] stand = props.landmarks().dispatchStand();
		server.runOnServer(sv -> player(sv).setPortalCooldown(0));
		server.runCommand("gamemode survival @p");
		tp(ctx, world, stand[0], stand[1], stand[2], (float) stand[3], 5);
		check(poll(ctx, 60, () -> known(ctx, "Dispatch bay")), "seeing the dispatch bay puts it on the Level tab");
		Qa.shot(ctx, "level1places-8-dispatch-stand");
		int before = Level1Places.dispatchEscapes;
		int[] mouth = Level1Landmarks.truck(s), deep = s.xz(Level1Landmarks.TRUCK_U0 + 1, Level1Landmarks.TRUCK_V1 - 1);
		int floor = props.layout().floorY(mouth[0], mouth[1]);
		tp(ctx, world, mouth[0] + 0.5, floor + 1, mouth[1] + 0.5, (float) stand[3], 0);
		check(!server.computeOnServer(sv -> Run.escaped(player(sv))), "the trailer's mouth isn't the way out yet");
		Qa.shot(ctx, "level1places-9-in-the-trailer");
		tp(ctx, world, deep[0] + 0.5, floor + 1, deep[1] + 0.5, (float) stand[3], 0);
		boolean screen = poll(ctx, 60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof EscapedScreen));
		check(screen && Level1Places.dispatchEscapes == before + 1, "deep in the truck brings up the ending");
		check(server.computeOnServer(sv -> Run.escaped(player(sv))), "the player is marked out");
		ctx.waitTicks(30);
		Qa.shot(ctx, "level1places-10-ending");
		ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof EscapedScreen e) e.skip(); });
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof EscapedScreen e) e.menu().activate(e.outside); });
		check(poll(ctx, 200, () -> dimension(world) == Level.OVERWORLD), "Go outside wakes you in the overworld");
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(40);
		Qa.shot(ctx, "level1places-11-outside");
		server.runOnServer(sv -> {
			player(sv).setAttached(Run.ESCAPED, 0);
			player(sv).setAttached(Run.DEEPEST, 0);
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
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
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
		return s.getLevel(Level1.LEVEL);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}
}
