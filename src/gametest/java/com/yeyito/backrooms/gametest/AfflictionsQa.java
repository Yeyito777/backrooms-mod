package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.hud.AfflictionFx;
import com.yeyito.backrooms.health.Afflictions;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.sleep.Rest;
import com.yeyito.backrooms.sleep.Sleep;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** What hits and bad moodles do (design/health/AFFLICTIONS.md): the screen on a cut, a break, a blow to the head; the needs slowing you; retching. */
final class AfflictionsQa {
	private AfflictionsQa() {}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void body(TestSingleplayerContext world, Consumer<Body> edit) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			edit.accept(Health.body(p));
			Health.markDirty(p);
		});
	}

	private static void reset(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			p.setAttached(Health.BODY, new Body());
			p.setAttached(Sleep.REST, new Rest());
			p.getFoodData().setFoodLevel(20);
			Vitals.setThirst(p, 20);
			p.setTicksFrozen(0);
		});
		ctx.waitTicks(30);
	}

	/** Lands the effect of a hit (before -> after) through the real hit path, for the screen. */
	private static void fx(TestSingleplayerContext world, Damage.Kind kind, float dmg, BodyPart where, Consumer<Body> wound) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Body b = Health.body(p), before = b.copy();
			wound.accept(b);
			Health.markDirty(p);
			Afflictions.hit(p, kind, dmg, where, before, b);
		});
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty normal");
		ctx.waitTicks(5);
		reset(ctx, world);

		// a real cut to the right arm: blood on the screen on that side
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			var z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			z.setPos(p.getX() + 1, p.getY(), p.getZ());
			p.setInvulnerableTime(0);
			Damage.aimed(() -> p.hurtServer(p.level(), p.damageSources().mobAttack(z), 7), Damage.Kind.CUT, BodyPart.RIGHT_ARM);
		});
		ctx.waitTicks(6);
		int blots = ctx.computeOnClient(mc -> AfflictionFx.blots());
		if (blots == 0) throw new AssertionError("a bleeding cut left no blood on the screen");
		Qa.shot(ctx, "afflict-0-cut");
		ctx.waitTicks(40);
		Qa.shot(ctx, "afflict-1-cut-runs");
		reset(ctx, world);

		// a bone breaking: white flash and a lurch; a blow to the head: flash, blur, ringing
		fx(world, Damage.Kind.BLUNT, 9, BodyPart.LEFT_LEG, b -> b.part(BodyPart.LEFT_LEG).bone = com.yeyito.backrooms.health.Part.BROKEN);
		ctx.waitTicks(2);
		Qa.shot(ctx, "afflict-2-fracture");
		reset(ctx, world);
		fx(world, Damage.Kind.BLUNT, 8, BodyPart.HEAD, b -> b.part(BodyPart.HEAD).concussion = 3000);
		ctx.waitTicks(12);
		Qa.shot(ctx, "afflict-3-concussion");
		reset(ctx, world);

		// needs slow you: exhausted, starving, parched, frozen
		float base = world.getServer().computeOnServer(server -> (float) player(server).getAttributeValue(Attributes.MOVEMENT_SPEED));
		float mine0 = world.getServer().computeOnServer(server -> (float) player(server).getAttributeValue(Attributes.BLOCK_BREAK_SPEED));
		world.getServer().runOnServer(server -> {
			ServerPlayer p = player(server);
			Rest r = Sleep.rest(p).copy();
			r.fatigue = 0.95f;
			p.setAttached(Sleep.REST, r);
			p.getFoodData().setFoodLevel(2);
			Vitals.setThirst(p, 2);
		});
		ctx.waitTicks(30);
		float slow = world.getServer().computeOnServer(server -> (float) player(server).getAttributeValue(Attributes.MOVEMENT_SPEED));
		float mine1 = world.getServer().computeOnServer(server -> (float) player(server).getAttributeValue(Attributes.BLOCK_BREAK_SPEED));
		if (!(slow < base * 0.8f)) throw new AssertionError("exhausted, starving and parched but moving at " + slow + " of " + base);
		if (!(mine1 < mine0 * 0.6f)) throw new AssertionError("exhausted, starving and parched but mining at " + mine1 + " of " + mine0);
		if (world.getServer().computeOnServer(server -> Afflictions.canSprint(player(server)))) throw new AssertionError("exhausted and parched but can sprint");
		ctx.waitTicks(40);
		Qa.shot(ctx, "afflict-4-exhausted-parched");
		reset(ctx, world);

		// nausea: retching costs food and water
		body(world, b -> b.part(BodyPart.HEAD).concussion = 3000);
		world.getServer().runOnServer(server -> Afflictions.retchNow(player(server)));
		ctx.waitTicks(3);
		int food = world.getServer().computeOnServer(server -> player(server).getFoodData().getFoodLevel());
		int thirst = world.getServer().computeOnServer(server -> Vitals.thirst(player(server)));
		if (food != 17 || thirst != 19) throw new AssertionError("retching left food " + food + ", thirst " + thirst);
		Qa.shot(ctx, "afflict-5-retch");
		reset(ctx, world);

		// cold and fever
		world.getServer().runOnServer(server -> player(server).setTicksFrozen(400));
		ctx.waitTicks(40);
		int cold = ctx.computeOnClient(mc -> AfflictionFx.cold());
		if (cold < 2) throw new AssertionError("frozen but cold level " + cold);
		Qa.shot(ctx, "afflict-6-cold");
		reset(ctx, world);
		body(world, b -> {
			b.part(BodyPart.LEFT_ARM).infection = 90;
			b.part(BodyPart.LEFT_ARM).skin = 40;
		});
		ctx.waitTicks(20);
		Qa.shot(ctx, "afflict-7-fever");
		reset(ctx, world);

		// failing organs: the heart drops the pressure and fogs you, the stomach turns, the lungs stop a sprint
		int sys0 = world.getServer().computeOnServer(server -> Health.body(player(server)).systolic());
		body(world, b -> {
			b.organs[Body.HEART] = 15;
			b.organs[Body.STOMACH] = 25;
			b.organs[Body.LUNGS] = 25;
		});
		ctx.waitTicks(10);
		String organs = world.getServer().computeOnServer(server -> {
			Body b = Health.body(player(server));
			if (b.systolic() > sys0 - 12) return "failing heart kept pressure " + b.systolic() + " (was " + sys0 + ")";
			if (b.consciousTarget(1) > 0.8f) return "failing heart left consciousness target " + b.consciousTarget(1);
			if (Afflictions.nauseous(b) < 1) return "failing stomach but nausea " + Afflictions.nauseous(b);
			if (Health.canSprint(b)) return "failing lungs but can sprint";
			return null;
		});
		if (organs != null) throw new AssertionError(organs);
		reset(ctx, world);
		world.getServer().runCommand("difficulty peaceful");
	}
}
