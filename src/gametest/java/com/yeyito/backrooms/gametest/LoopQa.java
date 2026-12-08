package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level0.Level0Exits;
import com.yeyito.backrooms.block.level0.LockedDoorBlock;
import com.yeyito.backrooms.client.inventory.LevelInfo;
import com.yeyito.backrooms.client.level.KnownExits;
import com.yeyito.backrooms.client.menu.EscapedScreen;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import com.yeyito.backrooms.world.Levels;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=loop: the run's ways on (design/LOOP.md). A thin wall hides at full sanity and bleeds below half (the
 * Level tab then lists it); walking into it takes you down a level. A keycard opens an exit-signed locked door and
 * stepping into the doorway takes you down. The Key to the Exit on a door brings up "You got out.", and Go outside
 * wakes you in the overworld. Until Level 1 exists, a stand-in level 1 (the overworld) catches the descents.
 */
final class LoopQa {
	private LoopQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Props props = new Level0Props(new Level0Layout(seed));
		if (Levels.get(1) == null) {
			Levels.register(1, Level.OVERWORLD, (level, sd, from) -> {
				level.getChunk(0, 0);
				return new Levels.Landing(new Vec3(0.5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0.5), 0);
			});
		}
		// exits found by earlier QA runs in a world of the same name would show before they're found
		ctx.runOnClient(mc -> {
			try (var files = java.nio.file.Files.walk(mc.gameDirectory.toPath().resolve("backrooms").resolve("exits"))) {
				files.filter(java.nio.file.Files::isRegularFile).forEach(f -> f.toFile().delete());
			} catch (java.io.IOException ignored) {
			}
		});
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty peaceful");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		try {
			spawnNote(ctx, world, props, seed);
			thinWall(ctx, world, props, seed);
			keycardDoor(ctx, world, props, seed);
			exitKey(ctx, world, props, seed);
		} finally {
			ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		}
	}

	// ---- the note by the spawn ----

	private static void spawnNote(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, long seed) {
		int[] spawn = Level0.spawnColumn(seed);
		int[] at = null;
		for (int dx = -3; dx <= 3 && at == null; dx++) for (int dz = -3; dz <= 3; dz++) if (props.looseNote(spawn[0] + dx, spawn[1] + dz) >= 0) { at = new int[] {spawn[0] + dx, spawn[1] + dz}; break; }
		ClickQa.check(at != null, "loop: a note lies within 3 blocks of the spawn");
		if (at == null) return;
		BlockPos pos = new BlockPos(at[0], props.layout().floorY(at[0], at[1]) + 1, at[1]);
		boolean placed = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(pos).is(Level0Exits.LOOSE_NOTE));
		ClickQa.check(placed, "loop: the generator put the note on the carpet at " + at[0] + "," + at[1]);
		double dx = at[0] - spawn[0], dz = at[1] - spawn[1];
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, yaw, 45);
		Qa.shot(ctx, "loop-0-spawn-note");
		world.getServer().runCommand("clear @p backrooms:note");
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
		boolean got = poll(ctx, 40, () -> world.getServer().computeOnServer(s -> player(s).getInventory().countItem(BackroomsItems.NOTE) == 1
				&& s.getLevel(Level0.LEVEL).getBlockState(pos).isAir()));
		ClickQa.check(got, "loop: using the note picks it up as a Note");
		world.getServer().runCommand("clear @p backrooms:note");
	}

	// ---- thin wall ----

	private static void thinWall(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, long seed) {
		int[] spawn = Level0.spawnColumn(seed);
		int[] t = nearestThin(props, spawn);
		ClickQa.check(t != null, "loop: a thin wall within 300 blocks of the spawn");
		if (t == null) return;
		Direction open = props.layout().wall(t[0] + 1, t[1]) ? Direction.SOUTH : Direction.EAST;
		if (props.layout().wall(t[0] + open.getStepX() * 2, t[1] + open.getStepZ() * 2)) open = open.getOpposite();
		int sx = t[0] + open.getStepX() * 2, sz = t[1] + open.getStepZ() * 2;
		float yaw = open.getOpposite().toYRot();
		BlockPos base = new BlockPos(t[0], props.layout().floorY(t[0], t[1]) + 1, t[1]);
		setSanity(world, 1f);
		Level0Qa.tp(ctx, world, sx + 0.5, sz + 0.5, yaw, 10);
		boolean placed = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(base).is(Level0Exits.THIN_WALL));
		ClickQa.check(placed, "loop: the generator put a thin wall at " + t[0] + "," + t[1]);
		ctx.waitTicks(60);
		ClickQa.check(exitRows(ctx).stream().noneMatch(e -> e.name().equals("Thin wall")), "loop: at full sanity the thin wall stays hidden");
		Qa.shot(ctx, "loop-1-thin-wall-sane");

		setSanity(world, 0.3f);
		boolean seen = poll(ctx, 200, () -> exitRows(ctx).stream().anyMatch(e -> e.name().equals("Thin wall")));
		ClickQa.check(seen, "loop: below half sanity the thin wall bleeds and the Level tab lists it");
		Qa.shot(ctx, "loop-2-thin-wall-revealed");

		ctx.getInput().holdKey(o -> o.keyUp);
		boolean down = poll(ctx, 100, () -> dimension(world) == Level.OVERWORLD || Levels.number(dimension(world)) == 1);
		ctx.getInput().releaseKey(o -> o.keyUp);
		ClickQa.check(down, "loop: walking into the thin wall takes you down a level (now in " + dimension(world).identifier() + ")");
		ClickQa.check(world.getServer().computeOnServer(s -> Run.deepest(player(s))) >= 1, "loop: the run records level 1 reached");
		Qa.shot(ctx, "loop-3-thin-wall-through");
		setSanity(world, 1f);
		back(ctx, world);
	}

	private static int[] nearestThin(Level0Props props, int[] from) {
		for (int r = 1; r < 300; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) if (props.thin(c[0], c[1])) return c;
			}
		}
		return null;
	}

	// ---- keycard door ----

	private static void keycardDoor(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, long seed) {
		int[] spawn = Level0.spawnColumn(seed);
		BlockPos door = signedDoor(ctx, world, props, spawn);
		ClickQa.check(door != null, "loop: an exit-signed locked door near the spawn");
		if (door == null) return;
		Direction through = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(door).getValue(DoorBlock.FACING));
		int sx = door.getX() + through.getStepX() * 2, sz = door.getZ() + through.getStepZ() * 2;
		if (props.layout().wall(sx, sz) || !props.clear(sx, sz)) {
			through = through.getOpposite();
			sx = door.getX() + through.getStepX() * 2;
			sz = door.getZ() + through.getStepZ() * 2;
		}
		Level0Qa.tp(ctx, world, sx + 0.5, sz + 0.5, through.getOpposite().toYRot(), 15);
		Qa.shot(ctx, "loop-4-exit-door");
		world.getServer().runCommand("item replace entity @p weapon.mainhand with backrooms:keycard");
		ctx.waitTicks(5);
		use(ctx, door);
		boolean open = poll(ctx, 40, () -> world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(door).getValue(DoorBlock.OPEN)));
		ClickQa.check(open, "loop: a keycard opens the exit-signed door");
		ClickQa.check(world.getServer().computeOnServer(s -> player(s).getMainHandItem().isEmpty()), "loop: the keycard is spent");
		ClickQa.check(exitRows(ctx).stream().anyMatch(e -> e.name().equals("Exit door")), "loop: the Level tab lists the exit door");
		Qa.shot(ctx, "loop-5-exit-door-open");
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + (door.getX() + 0.5) + " " + door.getY() + " " + (door.getZ() + 0.5));
		boolean down = poll(ctx, 60, () -> dimension(world) != Level0.LEVEL);
		ClickQa.check(down, "loop: stepping into the open door takes you down a level");
		back(ctx, world);
		boolean shut = poll(ctx, LockedDoorBlock.OPEN_TICKS + 100,
				() -> !world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(door).getValue(DoorBlock.OPEN)));
		ClickQa.check(shut, "loop: the door shuts and locks again");
	}

	private static BlockPos signedDoor(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] from) {
		for (int r = 1; r < 200; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) {
					if (props.layout().wall(c[0], c[1])) continue;
					int y = props.layout().floorY(c[0], c[1]) + 1;
					Level0Props.Prop p = props.column(c[0], c[1])[y];
					if (p == null || p.kind() != Level0Props.Kind.LOCKED_DOOR_LOWER) continue;
					BlockPos pos = new BlockPos(c[0], y, c[1]);
					Level0Qa.tp(ctx, world, c[0] + 0.5 + 3, c[1] + 0.5, 0, 0);
					if (world.getServer().computeOnServer(s -> LockedDoorBlock.signedExit(s.getLevel(Level0.LEVEL), pos))) return pos;
				}
			}
		}
		return null;
	}

	// ---- the ending ----

	private static void exitKey(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, long seed) {
		BlockPos door = signedDoor(ctx, world, props, Level0.spawnColumn(seed));
		if (door == null) return;
		Direction through = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(door).getValue(DoorBlock.FACING));
		int sx = door.getX() + through.getStepX() * 2, sz = door.getZ() + through.getStepZ() * 2;
		if (props.layout().wall(sx, sz) || !props.clear(sx, sz)) {
			through = through.getOpposite();
			sx = door.getX() + through.getStepX() * 2;
			sz = door.getZ() + through.getStepZ() * 2;
		}
		Level0Qa.tp(ctx, world, sx + 0.5, sz + 0.5, through.getOpposite().toYRot(), 15);
		world.getServer().runCommand("item replace entity @p weapon.mainhand with backrooms:exit_key");
		ctx.waitTicks(5);
		use(ctx, door);
		boolean screen = poll(ctx, 40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof EscapedScreen));
		ClickQa.check(screen, "loop: the Key to the Exit on a door brings up the ending");
		ClickQa.check(world.getServer().computeOnServer(s -> Run.escaped(player(s)) && player(s).getAbilities().invulnerable),
				"loop: the player is marked out and can't be hurt while the ending is up");
		ctx.waitTicks(30);
		Qa.shot(ctx, "loop-6-ending-flood");
		ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof EscapedScreen e) e.skip(); });
		ctx.waitTicks(5);
		Qa.shot(ctx, "loop-7-ending");
		ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof EscapedScreen e) e.menu().activate(e.outside); });
		boolean outside = poll(ctx, 200, () -> dimension(world) == Level.OVERWORLD
				&& world.getServer().computeOnServer(s -> player(s).getAttachedOrElse(Run.ESCAPED, 0) == 2));
		ClickQa.check(outside, "loop: Go outside wakes you in the overworld");
		ClickQa.check(!world.getServer().computeOnServer(s -> player(s).getAbilities().invulnerable), "loop: outside, the player can be hurt again");
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(60);
		Qa.shot(ctx, "loop-8-outside");
		// leave the world as a run in Level 0 again for whatever runs next
		world.getServer().runOnServer(s -> {
			player(s).setAttached(Run.ESCAPED, 0);
			player(s).setAttached(Run.DEEPEST, 0);
		});
		back(ctx, world);
	}

	// ---- helpers ----

	private static void use(ClientGameTestContext ctx, BlockPos pos) {
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
		ctx.waitTicks(10);
	}

	private static void back(ClientGameTestContext ctx, TestSingleplayerContext world) {
		int[] spawn = Level0.spawnColumn(world.getServer().computeOnServer(s -> s.overworld().getSeed()));
		world.getServer().runOnServer(s -> player(s).setPortalCooldown(0));
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		world.getServer().runOnServer(s -> player(s).setPortalCooldown(0));
	}

	private static void setSanity(TestSingleplayerContext world, float v) {
		world.getServer().runOnServer(s -> Vitals.setSanity(player(s), v));
	}

	private static List<LevelInfo.Exit> exitRows(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> KnownExits.rows(mc.level.dimension().identifier()));
	}

	private static net.minecraft.resources.ResourceKey<Level> dimension(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> player(s).level().dimension());
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 5) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return ok.getAsBoolean();
	}
}
