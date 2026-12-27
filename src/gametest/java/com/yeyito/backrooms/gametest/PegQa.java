package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.health.Treatment;
import com.yeyito.backrooms.item.BackroomsItems;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;

/** Limping and the peg leg (BACKROOMS_QA=peg): fitting rules, standing on a peg, the card and doll, the limp and the peg in the world. */
final class PegQa {
	private PegQa() {}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void body(TestSingleplayerContext world, Consumer<Body> edit) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			edit.accept(Health.body(p));
			Health.markDirty(p);
		});
	}

	private static <T> T read(TestSingleplayerContext world, java.util.function.Function<Body, T> f) {
		return world.getServer().computeOnServer(server -> f.apply(Health.body(player(server))));
	}

	private static int pegsCarried(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(server -> player(server).getInventory().countItem(BackroomsItems.PEG_LEG));
	}

	private static void open(ClientGameTestContext ctx, BodyPart part) {
		ctx.setScreen(() -> {
			PaperDollScreen s = new PaperDollScreen(Qa.mc().player);
			s.setTab(PaperDollScreen.Tab.HEALTH);
			return s;
		});
		PaperDollScreen.selectPart(part);
		ctx.waitTicks(3);
	}

	private static void treat(ClientGameTestContext ctx, BodyPart part, ItemStack stack, int action) {
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof PaperDollScreen s) s.treat(part, stack, action);
		});
	}

	private static void walk(ClientGameTestContext ctx, String shot, int... at) {
		ctx.getInput().holdKey(o -> o.keyUp);
		int t = 0;
		for (int i = 0; i < at.length; i++) {
			ctx.waitTicks(at[i] - t);
			t = at[i];
			Qa.shot(ctx, shot + "-" + (char) ('a' + i));
			t += 2;
		}
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.waitTicks(10);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty peaceful");
		// a clear, lit floor to walk on
		world.getServer().runCommand("execute as @p at @s run fill ~-12 ~ ~-12 ~12 ~3 ~12 minecraft:air");
		world.getServer().runCommand("execute as @p at @s run fill ~-12 ~-1 ~-12 ~12 ~-1 ~12 minecraft:oak_planks");
		world.getServer().runCommand("execute as @p at @s run fill ~-12 ~3 ~-12 ~12 ~3 ~12 minecraft:light");
		world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 10");
		world.getServer().runCommand("effect give @p minecraft:saturation infinite 0 true");
		body(world, b -> {
			b.painkillers = 24000;
			for (Part t : b.parts) t.acute = 0;
		});
		world.getServer().runOnServer(server -> {
			var inv = player(server).getInventory();
			for (int i = 0; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
			inv.setItem(9, new ItemStack(BackroomsItems.PEG_LEG));
			inv.setItem(10, new ItemStack(BackroomsItems.SPLINT, 4));
			inv.setItem(11, new ItemStack(BackroomsItems.BANDAGE, 4));
		});
		ctx.waitTicks(10);

		// refused on a healthy leg, both by the rule the card shows and by the server
		ItemStack peg = new ItemStack(BackroomsItems.PEG_LEG);
		String no = read(world, b -> Treatment.refusal(b, BodyPart.RIGHT_LEG, Treatment.FIT, peg));
		if (!"Only on a lost leg.".equals(no)) throw new AssertionError("fitting a healthy leg: " + no);
		if (!"Only on a lost leg.".equals(read(world, b -> Treatment.refusal(b, BodyPart.TORSO, Treatment.FIT, peg))))
			throw new AssertionError("fitting a torso was not refused");
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new Treatment.Treat(BodyPart.RIGHT_LEG.ordinal(), Treatment.FIT,
				BuiltInRegistries.ITEM.getKey(BackroomsItems.PEG_LEG), 1, 0)));
		ctx.waitTicks(8);
		if (read(world, b -> b.part(BodyPart.RIGHT_LEG).peg) || pegsCarried(world) != 1) throw new AssertionError("a peg went onto a healthy leg");

		// a lost leg still bleeding: not yet
		body(world, b -> {
			Part l = b.part(BodyPart.LEFT_LEG);
			l.bone = Part.LOST;
			l.skin = 0;
			l.muscle = 0;
			l.bleed = 0.1f;
		});
		ctx.waitTicks(5);
		if (!"Let the stump close first.".equals(read(world, b -> Treatment.refusal(b, BodyPart.LEFT_LEG, Treatment.FIT, peg))))
			throw new AssertionError("fitting a bleeding stump was not refused");
		if (!read(world, Health::crawling)) throw new AssertionError("one lost leg and no peg should crawl");
		body(world, b -> b.part(BodyPart.LEFT_LEG).bleed = 0);
		ctx.waitTicks(10);

		// A quick close and reopen on the same limb must not carry a fitting into the next screen.
		open(ctx, BodyPart.LEFT_LEG);
		treat(ctx, BodyPart.LEFT_LEG, peg, Treatment.FIT);
		ctx.setScreen(() -> null);
		open(ctx, BodyPart.LEFT_LEG);
		long reopened = Util.getMillis();
		ctx.waitFor(mc -> Util.getMillis() - reopened > 2200, 400);
		if (read(world, b -> b.part(BodyPart.LEFT_LEG).peg) || pegsCarried(world) != 1)
			throw new AssertionError("the old card fitted a peg after it was closed");

		// fit it from the card: a two second strap-up, then it is on, the item is used and you stand
		open(ctx, BodyPart.LEFT_LEG);
		// The strap uses elapsed time. Sixteen test ticks can already take over two seconds on a slow renderer.
		long started = Util.getMillis();
		treat(ctx, BodyPart.LEFT_LEG, peg, Treatment.FIT);
		if (read(world, b -> b.part(BodyPart.LEFT_LEG).peg)) throw new AssertionError("the peg went on at once, not after the strap-up");
		ctx.waitFor(mc -> Util.getMillis() - started >= 500, 400);
		Qa.shot(ctx, "peg-0-fitting");
		ctx.waitFor(mc -> {
			Body b = mc.player.getAttached(Health.BODY);
			return b != null && b.part(BodyPart.LEFT_LEG).peg;
		}, 400);
		if (Util.getMillis() - started < 2000) throw new AssertionError("the peg went on before the strap-up ended");
		if (!read(world, b -> b.part(BodyPart.LEFT_LEG).peg)) throw new AssertionError("the peg was not fitted");
		if (pegsCarried(world) != 0) throw new AssertionError("fitting did not use the peg leg");
		if (read(world, Health::crawling)) throw new AssertionError("still crawling on a peg");
		if (!"Already fitted.".equals(read(world, b -> Treatment.refusal(b, BodyPart.LEFT_LEG, Treatment.FIT, peg))))
			throw new AssertionError("a second peg was not refused");
		ctx.waitTicks(10);
		Qa.shot(ctx, "peg-1-card");
		ctx.setScreen(() -> null);
		ctx.waitTicks(20);
		Pose pose = ctx.computeOnClient(mc -> mc.player.getPose());
		if (pose != Pose.STANDING) throw new AssertionError("standing on a peg, but the pose is " + pose);
		// you can run on a peg (owner Dec 11: never sprinting was too punishing)
		ctx.getInput().holdKey(o -> o.keySprint);
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.waitTicks(10);
		boolean ran = ctx.computeOnClient(mc -> mc.player.isSprinting());
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.getInput().releaseKey(o -> o.keySprint);
		ctx.waitTicks(10);
		if (!ran) throw new AssertionError("can't sprint on a peg");

		// taking it off (the peg icon by the part's name) gives it back
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new Treatment.Treat(BodyPart.LEFT_LEG.ordinal(), Treatment.FIT,
				BuiltInRegistries.ITEM.getKey(BackroomsItems.PEG_LEG), 1, 0)));
		ctx.waitTicks(8);
		if (read(world, b -> b.part(BodyPart.LEFT_LEG).peg) || pegsCarried(world) != 1) throw new AssertionError("unfitting did not return the peg");
		body(world, b -> b.part(BodyPart.LEFT_LEG).peg = true);
		world.getServer().runCommand("clear @p backrooms:peg_leg");

		// the peg in the world, standing and walking (third person, from the front)
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(15);
		Qa.shot(ctx, "peg-2-world-standing");
		walk(ctx, "peg-3-world-walking", 12, 17, 22);

		// a broken, splinted leg (the other one whole): the limp
		body(world, b -> {
			Part l = b.part(BodyPart.LEFT_LEG);
			l.bone = Part.OK;
			l.peg = false;
			l.skin = 100;
			l.muscle = 100;
			Part r = b.part(BodyPart.RIGHT_LEG);
			r.bone = Part.BROKEN;
			r.splint = true;
			r.splintQ = 0.7f;
			for (Part t : b.parts) t.acute = 0;
		});
		world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~-6");
		ctx.waitTicks(15);
		walk(ctx, "peg-4-limp", 12, 15, 18, 21);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(5);

		// the doll with the peg on
		body(world, b -> {
			Part r = b.part(BodyPart.RIGHT_LEG);
			r.bone = Part.OK;
			r.splint = false;
			Part l = b.part(BodyPart.LEFT_LEG);
			l.bone = Part.LOST;
			l.skin = 0;
			l.muscle = 0;
			l.peg = true;
		});
		ctx.waitTicks(10);
		open(ctx, BodyPart.LEFT_LEG);
		Qa.shot(ctx, "peg-5-doll");
		ctx.setScreen(() -> null);
	}
}
