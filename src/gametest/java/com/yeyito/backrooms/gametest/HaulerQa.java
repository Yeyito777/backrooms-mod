package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Hauler;
import com.yeyito.backrooms.entity.Level1Spawner;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Levels;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The Hauler in the running game (BACKROOMS_QA=hauler): the pictures and what only a client shows. Behaviour (the
 * theft, running, shedding fuses, the shove, drops) and natural spawning are headless (HaulerTests). Here: it works
 * a lit district's breaker box (picture), the district goes dark and only its eyeshine shows (picture), the fuses it
 * carries poke out of its sack (picture, the count reaches the client), and meeting it puts it in the Codex.
 */
final class HaulerQa {
	private HaulerQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "hauler: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		boolean down = server.computeOnServer(s -> s.getPlayerList().getPlayers().get(0).level().dimension() == Level1.LEVEL || Levels.descend(player(s)));
		check(down, "down into Level 1");
		if (!down) return;
		ctx.waitTicks(20);
		server.runCommand("difficulty normal");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode spectator @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		clear(server);

		// a district near the player that is not a landing or a lift, its box lit
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		BlockPos box = server.computeOnServer(s -> {
			ServerLevel l = level(s);
			Level1Layout lay = Level1.layout(l);
			int hx = Level1Layout.district(here[0]), hz = Level1Layout.district(here[1]);
			for (int r = 1; r <= 3; r++)
				for (int dx = hx - r; dx <= hx + r; dx++)
					for (int dz = hz - r; dz <= hz + r; dz++)
						if (!lay.landing(dx, dz) && !lay.lift(dx, dz) && lay.kind(dx, dz) == Level1Layout.Kind.OPEN) return Hauler.boxOf(l, dx, dz);
			return null;
		});
		check(box != null, "an open district near the landing");
		if (box == null) return;
		tp(ctx, world, box.getX() + 0.5, box.getZ() + 0.5, 0, 0);
		BlockPos stand = server.computeOnServer(s -> {
			ServerLevel l = level(s);
			BlockState st = l.getBlockState(box);
			if (!(st.getBlock() instanceof BreakerBoxBlock)) return null;
			l.setBlock(box, st.setValue(BreakerBoxBlock.FUSES, st.getValue(BreakerBoxBlock.NEED)), 3);
			BreakerBoxBlock.turn(l, box, l.getBlockState(box), true);
			return Hauler.standCell(l, box);
		});
		check(stand != null, "the district's breaker box, lit, with room in front of it");
		if (stand == null) return;
		Direction f = server.computeOnServer(s -> BreakerBoxBlock.facing(level(s).getBlockState(box)));
		// the camera off to one side of the box, 5 blocks out, at eye height
		Direction side = f.getClockWise();
		double cx = stand.getX() + 0.5 + f.getStepX() * 3.5 + side.getStepX() * 3.0, cz = stand.getZ() + 0.5 + f.getStepZ() * 3.5 + side.getStepZ() * 3.0;
		tp(ctx, world, cx, cz, 0, 0);
		ctx.waitTicks(60);
		lookAt(server, box.getX() + 0.5, box.getY() - 0.3, box.getZ() + 0.5);

		// ---- at the box: it rears up and works both hands in ----
		int id = server.computeOnServer(s -> {
			Hauler h = BackroomsEntities.HAULER.create(level(s), EntitySpawnReason.COMMAND);
			h.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
			h.setPersistenceRequired();
			h.goFor(box);
			level(s).addFreshEntity(h);
			return h.getId();
		});
		boolean pulling = poll(ctx, 100, () -> mode(server, id) == Hauler.PULLING);
		check(pulling, "it goes to work at the box");
		ctx.waitTicks(12);
		boolean lit = server.computeOnServer(s -> Level1Power.get(level(s)).powered(level(s), box.getX(), box.getZ()));
		if (pulling) Qa.shot(ctx, "hauler-0-at-the-box");
		check(lit, "the district is still lit while it gets its fingers in");

		// ---- the handle goes, the lamps go out, the fuses come out ----
		// (held still once the box is empty: with only a spectator about it would carry its fuses off at once)
		boolean empty = poll(ctx, 200, () -> server.computeOnServer(s -> {
			boolean done = level(s).getBlockState(box).getValue(BreakerBoxBlock.FUSES) == 0 && !level(s).getBlockState(box).getValue(BreakerBoxBlock.POWERED);
			Hauler h = get(s, id);
			if (done && h != null) {
				h.setNoAi(true);
				// turned to the camera: in the dark its eyeshine is what shows
				double dx = cx - h.getX(), dz = cz - h.getZ();
				float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
				h.setYRot(yaw);
				h.yBodyRot = yaw;
				h.yHeadRot = yaw;
			}
			return done;
		}));
		check(empty, "it throws the handle and takes the fuses (the district goes dark)");
		int carried = server.computeOnServer(s -> get(s, id) == null ? -2 : get(s, id).carried());
		poll(ctx, 40, () -> ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Hauler h ? h.carried() : -1) == carried);
		int shown = ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof Hauler h ? h.carried() : -1);
		check(carried > 0 && shown == carried, "the client knows how many fuses it carries (" + shown + " of " + carried + ")");
		ctx.waitTicks(40);
		Qa.shot(ctx, "hauler-1-in-the-dark");

		// ---- a full sack: fuses poke out of its mouth (lit by a light block so the picture shows them) ----
		server.computeOnServer(s -> {
			Hauler h = get(s, id);
			if (h != null) {
				for (int i = h.carried(); i < 3; i++) h.stow(new ItemStack(BackroomsItems.FUSE));
				h.setYRot(f.getClockWise().toYRot());
				h.yBodyRot = h.getYRot();
				h.yHeadRot = h.getYRot();
				level(s).setBlock(h.blockPosition().above(2).relative(f), net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState(), 3);
			}
			return true;
		});
		tp(ctx, world, stand.getX() + 0.5 + f.getStepX() * 3.5 - side.getStepX() * 2.0, stand.getZ() + 0.5 + f.getStepZ() * 3.5 - side.getStepZ() * 2.0, 0, 0);
		lookAt(server, stand.getX() + 0.5, stand.getY() + 0.6, stand.getZ() + 0.5);
		ctx.waitTicks(20);
		Qa.shot(ctx, "hauler-2-full-sack");
		server.computeOnServer(s -> {
			level(s).removeBlock(stand.above(2).relative(f), false);
			return true;
		});

		// ---- met in person: into the Codex, and it runs ----
		// the lights back on (as a player would have them) so it is seen, not just its eyes
		server.computeOnServer(s -> {
			ServerLevel l = level(s);
			BlockState st = l.getBlockState(box);
			l.setBlock(box, st.setValue(BreakerBoxBlock.FUSES, st.getValue(BreakerBoxBlock.NEED)), 3);
			BreakerBoxBlock.turn(l, box, l.getBlockState(box), true);
			return true;
		});
		ctx.waitTicks(60);
		server.runCommand("gamemode survival @a");
		tp(ctx, world, stand.getX() + 0.5 + f.getStepX() * 3.5, stand.getZ() + 0.5 + f.getStepZ() * 3.5, 0, 0);
		lookAt(server, stand.getX() + 0.5, stand.getY() + 0.8, stand.getZ() + 0.5);
		boolean codex = poll(ctx, 100, () -> server.computeOnServer(s -> Codex.has(player(s), "entities/hauler")));
		check(codex, "meeting it adds it to the Codex");
		server.computeOnServer(s -> {
			Hauler h = get(s, id);
			if (h != null) h.setNoAi(false);
			return true;
		});
		boolean ran = poll(ctx, 60, () -> mode(server, id) == Hauler.FLEEING);
		check(ran, "seen up close, it runs");

		clear(server);
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	// ---- helpers ----

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		int y = world.getServer().computeOnServer(s -> Level1Spawner.floorY(level(s), (int) Math.floor(x), (int) Math.floor(z)));
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	private static void lookAt(TestServerContext server, double x, double y, double z) {
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ facing " + x + " " + y + " " + z);
	}

	private static void clear(TestServerContext server) {
		server.computeOnServer(s -> {
			for (Hauler h : level(s).getEntities(BackroomsEntities.HAULER, e -> true)) h.discard();
			return true;
		});
	}

	private static byte mode(TestServerContext server, int id) {
		return server.computeOnServer(s -> get(s, id) == null ? (byte) -1 : get(s, id).mode());
	}

	private static @Nullable Hauler get(MinecraftServer s, int id) {
		return level(s).getEntity(id) instanceof Hauler h ? h : null;
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 2) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(2);
		}
		return ok.getAsBoolean();
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level1.LEVEL);
	}
}
