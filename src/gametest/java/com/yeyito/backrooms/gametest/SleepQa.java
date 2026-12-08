package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.inventory.SleepWindow;
import com.yeyito.backrooms.sleep.Rest;
import com.yeyito.backrooms.sleep.Sleep;
import com.yeyito.backrooms.sleep.SleepQuality;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;

/** Sleep (design/health/SLEEP.md): the tab button, the preview, sleeping it through, a jolt, a bed, dropping from exhaustion. */
final class SleepQa {
	private SleepQa() {}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void rest(TestSingleplayerContext world, Consumer<Rest> edit) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Rest r = Sleep.rest(p).copy();
			edit.accept(r);
			p.setAttached(Sleep.REST, r);
		});
	}

	private static <T> T read(TestSingleplayerContext world, Function<Rest, T> f) {
		return world.getServer().computeOnServer(server -> f.apply(Sleep.rest(player(server))));
	}

	private static void waitFor(ClientGameTestContext ctx, TestSingleplayerContext world, Function<Rest, Boolean> f, int ticks, String what) {
		for (int i = 0; i < ticks; i++) {
			if (read(world, f)) return;
			ctx.waitTicks(1);
		}
		throw new AssertionError(what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty normal");
		ctx.waitTicks(5);
		rest(world, r -> r.fatigue = 0.05f);

		// not tired: the preview says so
		ctx.setScreen(() -> {
			PaperDollScreen s = new PaperDollScreen(Qa.mc().player);
			s.setTab(PaperDollScreen.Tab.HEALTH);
			return s;
		});
		ctx.waitTicks(3);
		rest(world, r -> r.fatigue = 0.9f);
		ctx.waitTicks(5);
		Qa.shot(ctx, "sleep-0-tab");
		int[] b = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).sleepButtonAt());
		click(ctx, b);
		if (window(ctx) == null) throw new AssertionError("the Sleep button opened no preview");
		Qa.shot(ctx, "sleep-1-preview");

		// what you lie on matters: wool beats stone
		float[] q = world.getServer().computeOnServer(server -> {
			ServerPlayer p = player(server);
			BlockPos below = p.blockPosition().below();
			var was = p.level().getBlockState(below);
			p.level().setBlockAndUpdate(below, Blocks.WOOL.white().defaultBlockState());
			float wool = SleepQuality.of(p, null).quality();
			p.level().setBlockAndUpdate(below, Blocks.STONE.defaultBlockState());
			float stone = SleepQuality.of(p, null).quality();
			p.level().setBlockAndUpdate(below, was);
			return new float[]{wool, stone};
		});
		if (!(q[0] > q[1] * 2)) throw new AssertionError("wool " + q[0] + " should sleep far better than stone " + q[1]);

		// sleep it through: the game runs fast, the hours count up, you wake rested
		int[] sb = ctx.computeOnClient(mc -> window(mc).sleepButton());
		click(ctx, sb);
		waitFor(ctx, world, r -> r.asleep, 40, "clicking Sleep did not put the player to sleep");
		ctx.waitTicks(30);
		Qa.shot(ctx, "sleep-2-asleep");
		// everyone asleep: the server sprints (the test harness ticks in lockstep, so here it can't actually race)
		if (!world.getServer().computeOnServer(server -> server.tickRateManager().isSprinting() && Sleep.sprinting))
			throw new AssertionError("everyone asleep but the game is not sprinting");
		// a short sleep to see one through
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Sleep.wake(p, false);
			Rest r = Sleep.rest(p).copy();
			r.fatigue = 0.15f;
			p.setAttached(Sleep.REST, r);
			Sleep.start(p, null, false);
		});
		int goal = read(world, r -> r.goal);
		if (goal != 2 * Sleep.HOUR) throw new AssertionError("fatigue 0.15 should sleep 2 hours, not " + goal);
		waitFor(ctx, world, r -> !r.asleep, 2600, "the sleep never ended");
		Rest after = read(world, r -> r);
		if (after.jolted) throw new AssertionError("a quiet sleep ended in a jolt");
		if (after.slept < goal) throw new AssertionError("woke after " + after.slept + " of " + goal + " ticks");
		if (after.fatigue > 0.02f) throw new AssertionError("still tired after sleeping: " + after.fatigue);
		ctx.waitTicks(30);
		if (world.getServer().computeOnServer(server -> Sleep.sprinting)) throw new AssertionError("still sprinting after waking");
		String chat = ctx.computeOnClient(mc -> {
			try {
				var f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
				f.setAccessible(true);
				StringBuilder out = new StringBuilder();
				for (Object m : (java.util.List<?>) f.get(mc.gui.hud.getChat())) out.append(((net.minecraft.client.multiplayer.chat.GuiMessage) m).content().getString()).append(" | ");
				return out.toString();
			} catch (ReflectiveOperationException e) {
				return "";
			}
		});
		if (chat.toLowerCase().contains("sprint")) throw new AssertionError("the sprint report reached chat: " + chat);
		Qa.shot(ctx, "sleep-3-woke");

		// a hostile mob close by jolts you awake
		rest(world, r -> r.fatigue = 0.8f);
		world.getServer().runOnServer(server -> Sleep.start(player(server), null, false));
		ctx.waitTicks(10);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			var z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			z.setPos(p.getX() + 2, p.getY(), p.getZ());
			z.setNoAi(true);
			z.addTag("sleepqa");
			p.level().addFreshEntity(z);
		});
		waitFor(ctx, world, r -> !r.asleep, 400, "a zombie two blocks away never woke the sleeper");
		if (!read(world, r -> r.jolted)) throw new AssertionError("woken by a zombie but not jolted");
		ctx.waitTicks(4);
		Qa.shot(ctx, "sleep-4-jolt");
		world.getServer().runCommand("kill @e[tag=sleepqa]");

		// a bed: the preview opens from using it, and it is the best surface
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			BlockPos at = p.blockPosition().relative(p.getDirection());
			var dir = p.getDirection();
			p.level().setBlockAndUpdate(at, Blocks.BED.red().defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, dir)
					.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
			p.level().setBlockAndUpdate(at.relative(dir), Blocks.BED.red().defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, dir)
					.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
		});
		ctx.waitTicks(5);
		BlockPos bed = world.getServer().computeOnServer(server -> player(server).blockPosition().relative(player(server).getDirection()));
		ctx.runOnClient(mc -> Sleep.openBed.accept(bed));
		ctx.waitTicks(5);
		SleepWindow w = window(ctx);
		if (w == null) throw new AssertionError("using a bed opened no preview");
		if (w.report().factors().getFirst().value() < 1) throw new AssertionError("the bed is not the surface");
		Qa.shot(ctx, "sleep-5-bed");
		ctx.setScreen(() -> null);

		// exhaustion drops you where you stand; jump gets up
		rest(world, r -> r.fatigue = 0.9995f);
		waitFor(ctx, world, r -> r.asleep && r.forced, 200, "exhaustion did not drop the player");
		ctx.waitTicks(10);
		Qa.shot(ctx, "sleep-6-dropped");
		ctx.getInput().pressKey(o -> o.keyJump);
		waitFor(ctx, world, r -> !r.asleep, 100, "jump did not get the player up");
		world.getServer().runCommand("difficulty peaceful");
	}

	private static SleepWindow window(net.minecraft.client.Minecraft mc) {
		return mc.gui.screen() instanceof PaperDollScreen s ? s.sleepWindow() : null;
	}

	private static SleepWindow window(ClientGameTestContext ctx) {
		return ctx.computeOnClient(SleepQa::window);
	}

	private static void click(ClientGameTestContext ctx, int[] p) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(p[0] * s, p[1] * s);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}
}
