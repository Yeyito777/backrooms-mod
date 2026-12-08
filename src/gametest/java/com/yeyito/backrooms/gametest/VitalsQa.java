package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Provisions;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * BACKROOMS_QA=vitals: thirst and sanity drains (fast-forwarded through Vitals.tick), dying of thirst, every food
 * and drink's effect and leftover, the thermos's sips, filling a bottle at a puddle, and a real drink in hand.
 */
final class VitalsQa {
	private VitalsQa() {}

	private static final List<String> FAILS = new ArrayList<>();

	private static void check(boolean ok, String what) {
		System.out.println("[vitals-qa] " + (ok ? "ok   " : "FAIL ") + what);
		if (!ok) FAILS.add(what);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static void ticks(ServerPlayer p, int n) {
		for (int i = 0; i < n; i++) Vitals.tick(p);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("difficulty normal");
		server.runCommand("gamerule natural_health_regeneration false");
		Level0Qa.toDark(ctx, world, false);

		// Thirst: 3000 idle ticks = one half drop; 600 sprinting ticks = one more (plus 0.2 idle).
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(p.level().dimension() == Level0.LEVEL, "player is in Level 0");
			int light = p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
			check(!Vitals.inDark(p), "spawn is lit (light " + light + ")");
			Vitals.setThirst(p, 20);
			Vitals.setSanity(p, 1);
			Vitals.resetClocks(p);
			ticks(p, 2995);
			check(Vitals.thirst(p) == 20, "thirst holds for 2995 idle ticks: " + Vitals.thirst(p));
			ticks(p, 10);
			check(Vitals.thirst(p) == 19, "thirst 19 after 3005 idle ticks: " + Vitals.thirst(p));
			float s1 = Vitals.sanity(p);
			check(Math.abs(s1 - (1 - 3005 * Vitals.SANITY_LIT)) < 0.004f, "lit sanity drain over 3005 ticks: " + s1);
			p.setSprinting(true);
			ticks(p, 600);
			p.setSprinting(false);
			check(Vitals.thirst(p) == 18, "sprinting 600 ticks costs a half drop: " + Vitals.thirst(p));
			// Dying of thirst: 1 damage per 80 ticks at 0, from the backrooms:thirst damage type.
			p.setHealth(20);
			Vitals.setThirst(p, 0);
			for (int i = 0; i < 400; i++) {
				Vitals.tick(p);
				p.damageCooldownTime = 0;   // the hit cooldown counts down in the real entity tick, which isn't running here
			}
			check(Math.abs(p.getHealth() - 15) < 0.01f, "thirst 0 hurts 1 per 4 s: health " + p.getHealth());
			check(p.getLastDamageSource() != null && p.getLastDamageSource().is(Vitals.THIRST_DAMAGE), "damage type is backrooms:thirst");
			Vitals.setThirst(p, 6);
			Vitals.setSanity(p, 0.45f);
			p.setHealth(20);
		});
		ctx.waitTicks(10);
		Qa.shot(ctx, "vitals-1-thirsty-paranoid");

		// Sanity in the dark: 1200 ticks = 0.1.
		Level0Qa.toDark(ctx, world, true);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(Vitals.inDark(p), "dark patch reads dark (light " + p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition())) + ")");
			Vitals.setSanity(p, 1);
			Vitals.resetClocks(p);
			ticks(p, 1200);
			check(Math.abs(Vitals.sanity(p) - 0.9f) < 0.004f, "dark sanity drain over 1200 ticks: " + Vitals.sanity(p));
			// Breaking point: an episode within two minutes, darkness without an icon.
			Vitals.setSanity(p, 0.08f);
			p.removeAllEffects();
			ticks(p, 2400);
			var dark = p.getEffect(MobEffects.DARKNESS);
			check(dark != null && !dark.showIcon(), "low sanity brings a hidden darkness episode");
			Vitals.setSanity(p, 0.08f);
		});
		ctx.waitTicks(30);
		Qa.shot(ctx, "vitals-2-breaking");
		Level0Qa.toDark(ctx, world, false);

		// Each food and drink, consumed server-side: stats and the leftover in hand.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.removeAllEffects();
			p.getInventory().clearContent();
			drink(p, BackroomsItems.BOTTLED_WATER, 8, 0, BackroomsItems.EMPTY_BOTTLE);
			drink(p, BackroomsItems.ALMOND_WATER, 6, 0.3f, BackroomsItems.EMPTY_BOTTLE);
			drink(p, BackroomsItems.ENERGY_DRINK, 4, 0, BackroomsItems.EMPTY_CAN);
			check(p.hasEffect(MobEffects.SPEED), "energy drink gives speed");
			drink(p, BackroomsItems.DIRTY_WATER, 5, 0, BackroomsItems.EMPTY_BOTTLE);
			int sick = 0;
			for (int i = 0; i < 30; i++) {
				p.removeEffect(MobEffects.HUNGER);
				Vitals.setThirst(p, 0);
				consume(p, new ItemStack(BackroomsItems.DIRTY_WATER));
				if (p.hasEffect(MobEffects.HUNGER)) sick++;
			}
			check(sick > 0 && sick < 30, "dirty water sometimes sickens (" + sick + "/30)");
			eat(p, BackroomsItems.CANNED_FOOD, 6, 0, BackroomsItems.EMPTY_CAN);
			eat(p, BackroomsItems.ENERGY_BAR, 4, 0, null);
			eat(p, BackroomsItems.MOTH_JELLY, 3, 0.15f, null);
			p.getFoodData().setFoodLevel(20);
			Vitals.setSanity(p, 0.5f);
			ItemStack jelly = new ItemStack(BackroomsItems.MOTH_JELLY);
			p.setItemInHand(InteractionHand.MAIN_HAND, jelly);
			check(jelly.use(p.level(), p, InteractionHand.MAIN_HAND) != InteractionResult.FAIL, "moth jelly can be eaten when full");
			p.stopUsingItem();

			// Thermos: three sips, stays in hand, then refuses.
			ItemStack thermos = new ItemStack(BackroomsItems.THERMOS);
			p.setItemInHand(InteractionHand.MAIN_HAND, thermos);
			for (int i = 0; i < Provisions.THERMOS_SIPS; i++) {
				Vitals.setThirst(p, 0);
				check(thermos.use(p.level(), p, InteractionHand.MAIN_HAND) != InteractionResult.FAIL, "thermos sip " + (i + 1) + " starts");
				p.stopUsingItem();
				ItemStack res = thermos.finishUsingItem(p.level(), p);
				check(res == thermos && res.is(BackroomsItems.THERMOS) && Vitals.thirst(p) == 5, "thermos sip " + (i + 1) + ": thirst " + Vitals.thirst(p));
			}
			check(thermos.getDamageValue() == Provisions.THERMOS_SIPS, "thermos empty after its sips");
			check(thermos.use(p.level(), p, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "empty thermos refuses");

			// Water at full thirst is refused (the use-item hook the client and server both run).
			Vitals.setThirst(p, 20);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.BOTTLED_WATER));
			check(UseItemCallback.EVENT.invoker().interact(p, p.level(), InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "water refused at full thirst");
			Vitals.setThirst(p, 4);
			check(UseItemCallback.EVENT.invoker().interact(p, p.level(), InteractionHand.MAIN_HAND) == InteractionResult.PASS, "water allowed when thirsty");
			p.getInventory().clearContent();
			p.getInventory().setItem(0, new ItemStack(BackroomsItems.BOTTLED_WATER, 2));
			p.getInventory().setSelectedSlot(0);
			Vitals.resetClocks(p);
		});
		ctx.waitTicks(5);

		// A real drink through the use key: animation mid-way, then thirst up and an empty bottle beside the rest.
		ctx.getInput().holdKey(o -> o.keyUse);
		ctx.waitTicks(16);
		Qa.shot(ctx, "vitals-3-drinking");
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(o -> o.keyUse);
		ctx.waitTicks(5);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(Vitals.thirst(p) == 12, "drinking in hand: thirst " + Vitals.thirst(p));
			check(p.getInventory().getItem(0).is(BackroomsItems.BOTTLED_WATER) && p.getInventory().getItem(0).getCount() == 1, "one water left in hand");
			check(p.getInventory().countItem(BackroomsItems.EMPTY_BOTTLE) == 1, "empty bottle kept");
		});

		// A bottle filled at a puddle, by a real right-click looking down at it.
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level0Layout l = new Level0Layout(seed);
		int[] spawn = Level0.spawnColumn(seed);
		int[] puddle = null;
		for (int r = 0; r < 300 && puddle == null; r++) {
			for (int dx = -r; dx <= r && puddle == null; dx++) for (int dz = -r; dz <= r && puddle == null; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
				int x = spawn[0] + dx, z = spawn[1] + dz;
				if (l.floor(x, z) == Level0Layout.Floor.PUDDLE && !l.wall(x, z)) puddle = new int[] {x, z};
			}
		}
		check(puddle != null, "a puddle near the spawn");
		if (puddle != null) {
			Level0Qa.tp(ctx, world, puddle[0] + 0.5, puddle[1] + 0.5, 0, 90);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.getInventory().clearContent();
				p.getInventory().setItem(0, new ItemStack(BackroomsItems.EMPTY_BOTTLE, 3));
				p.getInventory().setSelectedSlot(0);
			});
			ctx.waitTicks(5);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitTicks(10);
			Qa.shot(ctx, "vitals-4-puddle-fill");
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				check(p.getInventory().countItem(BackroomsItems.DIRTY_WATER) == 1 && p.getInventory().countItem(BackroomsItems.EMPTY_BOTTLE) == 2,
						"puddle fills one bottle with dirty water");
			});
		}

		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().clearContent();
			Vitals.setThirst(p, 20);
			Vitals.setSanity(p, 1);
		});
		System.out.println("[vitals-qa] " + (FAILS.isEmpty() ? "ALL OK" : FAILS.size() + " FAILED: " + FAILS));
		if (!FAILS.isEmpty()) throw new AssertionError("vitals QA: " + FAILS);
	}

	private static void consume(ServerPlayer p, ItemStack stack) {
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		ItemStack res = stack.finishUsingItem(p.level(), p);
		p.setItemInHand(InteractionHand.MAIN_HAND, res);
	}

	private static void drink(ServerPlayer p, Item item, int thirst, float sanity, Item empty) {
		Vitals.setThirst(p, 2);
		Vitals.setSanity(p, 0.5f);
		ItemStack stack = new ItemStack(item);
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		check(stack.use(p.level(), p, InteractionHand.MAIN_HAND) != InteractionResult.FAIL, item + " starts drinking");
		p.stopUsingItem();
		consume(p, stack);
		check(Vitals.thirst(p) == 2 + thirst, item + ": thirst " + Vitals.thirst(p) + " (want " + (2 + thirst) + ")");
		check(Math.abs(Vitals.sanity(p) - (0.5f + sanity)) < 0.001f, item + ": sanity " + Vitals.sanity(p));
		ItemStack left = p.getMainHandItem();
		check(empty == null ? left.isEmpty() : left.is(empty), item + " leaves " + left);
	}

	private static void eat(ServerPlayer p, Item item, int food, float sanity, Item empty) {
		p.getFoodData().setFoodLevel(4);
		Vitals.setSanity(p, 0.5f);
		Vitals.setThirst(p, 10);
		ItemStack stack = new ItemStack(item);
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		check(stack.use(p.level(), p, InteractionHand.MAIN_HAND) != InteractionResult.FAIL, item + " starts eating");
		p.stopUsingItem();
		consume(p, stack);
		check(p.getFoodData().getFoodLevel() == 4 + food, item + ": food " + p.getFoodData().getFoodLevel());
		check(Math.abs(Vitals.sanity(p) - (0.5f + sanity)) < 0.001f, item + ": sanity " + Vitals.sanity(p));
		check(Vitals.thirst(p) == 10, item + " leaves thirst alone");
		ItemStack left = p.getMainHandItem();
		check(empty == null ? left.isEmpty() : left.is(empty), item + " leaves " + left);
	}
}
