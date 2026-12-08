package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.sleep.Warmth;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.InflaterInputStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The carried lights in the game (BACKROOMS_QA=lights): the flashlight's beam is real block light where it lands
 * and gone when switched off, dropped or taken to another dimension; charge drains, flickers and dies, and a battery
 * brings it back (right click when flat, or dropped onto it in the inventory); a glowstick cracks, lights in hand and
 * on the floor, and burns down; the lighter lights, warms, burns fuel, shuts when put away and lights a candle; a worn
 * lantern lights; a spare tube fixes a dead or flickering fixture; some fixtures generate dead (deterministically,
 * none at the spawn); an orphaned light clears itself; and closing the world saves no light blocks.
 */
final class LightsQa {
	private LightsQa() {}

	private static final int Y = Level0Layout.FLOOR_Y + 1;

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		LightsQa.ctx = ctx;
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("gamerule spawn_mobs false");
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Layout l = new Level0Layout(seed);
		int[] spawn = Level0.spawnColumn(seed);
		int[] dark = darkRun(l, spawn);
		if (dark == null) {
			ClickQa.check(false, "lights: a long unlit corridor near the spawn");
			return;
		}
		flashlight(ctx, world, dark);
		charge(ctx, world, dark);
		dimension(ctx, world, dark);
		glowstick(ctx, world, dark);
		lighter(ctx, world, dark);
		worn(ctx, world, dark);
		orphan(ctx, world, dark);
		tubes(ctx, world, l, spawn);
		generation(seed);
	}

	// ------------------------------------------------------------------ flashlight

	private static void flashlight(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark) {
		clear(world);
		standInDark(ctx, world, dark, 8);
		hand(world, new ItemStack(BackroomsItems.FLASHLIGHT));
		ctx.waitTicks(5);
		hud(ctx, false);
		Qa.shot(ctx, "lights-0-corridor-dark");
		hud(ctx, true);
		BlockPos target = world.getServer().computeOnServer(s -> aimCell(player(s)));
		int before = light(world, target);
		use(ctx);
		ctx.waitTicks(6);
		BlockPos beam = world.getServer().computeOnServer(s -> Lights.beamCell(player(s)));
		boolean shining = world.getServer().computeOnServer(s -> Lights.isShining(player(s)));
		int lit = beam == null ? -1 : light(world, beam);
		ClickQa.check(shining && beam != null, "lights: right click switches the flashlight on (isShining, beam at " + beam + ")");
		ClickQa.check(lit >= Lights.BEAM_LEVEL, "lights: block light where the beam lands is " + lit + ", was " + before);
		ClickQa.check(lightBlocksNear(world) <= 2, "lights: one beam and one spill cell, no more (" + lightBlocksNear(world) + ")");
		hud(ctx, false);
		Qa.shot(ctx, "lights-1-corridor-flashlight");
		hud(ctx, true);
		Qa.shot(ctx, "lights-1-corridor-flashlight-held");

		// swing the beam around: it follows, and leaves nothing behind
		for (int yaw = -120; yaw <= -60; yaw += 15) {
			world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ " + yaw + " 10");
			ctx.waitTicks(3);
		}
		ctx.waitTicks(4);
		ClickQa.check(lightBlocksNear(world) <= 2, "lights: after sweeping the beam, still only its own cells (" + lightBlocksNear(world) + ")");

		// the other hand works too
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.OFF_HAND, p.getMainHandItem().copy());
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		ctx.waitTicks(4);
		ClickQa.check(world.getServer().computeOnServer(s -> Lights.isShining(player(s))), "lights: the flashlight shines from the off hand");
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, p.getOffhandItem().copy());
			p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		});
		ctx.waitTicks(4);

		// off again
		BlockPos last = world.getServer().computeOnServer(s -> Lights.beamCell(player(s)));
		use(ctx);
		ctx.waitTicks(6);
		boolean off = !world.getServer().computeOnServer(s -> Lights.isShining(player(s)) || Lights.lit(player(s).getMainHandItem()));
		ClickQa.check(off, "lights: right click again switches it off");
		ClickQa.check(last != null && light(world, last) <= before, "lights: block light at the beam's spot back to " + (last == null ? -1 : light(world, last)) + " (was " + before + " before)");
		ClickQa.check(lightBlocksNear(world) == 0, "lights: no light blocks left after switching off (" + lightBlocksNear(world) + ")");

		// dropped while on: no light
		use(ctx);
		ctx.waitTicks(4);
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(30);
		boolean dropped = world.getServer().computeOnServer(s -> player(s).getMainHandItem().isEmpty() && !Lights.isShining(player(s)));
		ClickQa.check(dropped, "lights: a dropped flashlight stops shining");
		ClickQa.check(lightBlocksNear(world) == 0, "lights: no light blocks after dropping it (" + lightBlocksNear(world) + ")");
		killItems(world);

		// worn in the Light slot: simply on
		world.getServer().runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.LIGHT, new ItemStack(BackroomsItems.FLASHLIGHT)));
		ctx.waitTicks(6);
		BlockPos wornBeam = world.getServer().computeOnServer(s -> Lights.beamCell(player(s)));
		ClickQa.check(wornBeam != null && light(world, wornBeam) >= Lights.BEAM_LEVEL && world.getServer().computeOnServer(s -> Lights.isShining(player(s))),
				"lights: worn in the Light slot, the flashlight shines (" + (wornBeam == null ? -1 : light(world, wornBeam)) + ")");
		world.getServer().runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.LIGHT, ItemStack.EMPTY));
		ctx.waitTicks(4);
		ClickQa.check(lightBlocksNear(world) == 0, "lights: taken off, no light blocks left (" + lightBlocksNear(world) + ")");
	}

	private static void charge(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark) {
		clear(world);
		standInDark(ctx, world, dark, 8);
		// a full one drains a second of charge a second
		hand(world, new ItemStack(BackroomsItems.FLASHLIGHT));
		use(ctx);
		ctx.waitTicks(100);
		int used = world.getServer().computeOnServer(s -> player(s).getMainHandItem().getDamageValue());
		ClickQa.check(used >= 4 && used <= 6, "lights: 5 s on spends ~5 of " + Lights.FLASHLIGHT_CHARGE + " charge (" + used + ")");

		// nearly flat: it flickers, then dies
		world.getServer().runOnServer(s -> player(s).getMainHandItem().setDamageValue(Lights.FLASHLIGHT_CHARGE - 6));
		boolean flickered = false;
		for (int i = 0; i < 160; i++) {
			ctx.waitTick();
			boolean[] st = world.getServer().computeOnServer(s -> new boolean[] {Lights.isShining(player(s)), Lights.lit(player(s).getMainHandItem())});
			if (!st[0] && st[1]) flickered = true;
		}
		boolean dead = world.getServer().computeOnServer(s -> {
			ItemStack f = player(s).getMainHandItem();
			return !Lights.lit(f) && Lights.left(f) == 0 && !Lights.isShining(player(s));
		});
		ClickQa.check(flickered, "lights: a dying battery makes the beam flicker");
		ClickQa.check(dead, "lights: out of charge, the flashlight goes off");
		ClickQa.check(lightBlocksNear(world) == 0, "lights: dead, no light blocks left (" + lightBlocksNear(world) + ")");

		// flat, no battery: nothing; with one: a right click puts it in
		use(ctx);
		ctx.waitTicks(4);
		ClickQa.check(!world.getServer().computeOnServer(s -> Lights.isShining(player(s))), "lights: flat with no battery, it stays dark");
		world.getServer().runOnServer(s -> player(s).getInventory().setItem(20, new ItemStack(BackroomsItems.BATTERY, 2)));
		ctx.waitTicks(3);
		use(ctx);
		ctx.waitTicks(6);
		String fresh = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack f = p.getMainHandItem();
			if (f.getDamageValue() > 1) return "charge " + Lights.left(f);   // full, less the second it's been on
			if (p.getInventory().getItem(20).getCount() != 1) return "batteries left " + p.getInventory().getItem(20);
			return Lights.isShining(p) ? null : "not shining";
		});
		ClickQa.check(fresh == null, "lights: right click with a flat flashlight puts in a battery: full and on" + (fresh == null ? "" : " (" + fresh + ")"));
		use(ctx);
		ctx.waitTicks(3);

		// a battery dropped onto a part-used flashlight in the inventory tops it up
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			ItemStack f = new ItemStack(BackroomsItems.FLASHLIGHT);
			f.setDamageValue(300);
			p.getInventory().setItem(9, f);
			p.getInventory().setItem(10, new ItemStack(BackroomsItems.BATTERY, 2));
		});
		ctx.waitTicks(3);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		Qa.hoverInventorySlot(ctx, 9);
		Qa.shot(ctx, "lights-2-flashlight-charge-bar");
		click(ctx, 10);
		click(ctx, 9);
		ctx.waitTicks(3);
		String topped = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack f = p.getInventory().getItem(9);
			ItemStack cursor = p.containerMenu.getCarried();
			if (f.getDamageValue() != 0) return "charge " + Lights.left(f);
			return cursor.is(BackroomsItems.BATTERY) && cursor.getCount() == 1 ? null : "cursor " + cursor;
		});
		ClickQa.check(topped == null, "lights: a battery dropped onto the flashlight in the inventory recharges it" + (topped == null ? "" : " (" + topped + ")"));
		click(ctx, 10);
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
	}

	private static void dimension(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark) {
		clear(world);
		standInDark(ctx, world, dark, 8);
		hand(world, new ItemStack(BackroomsItems.FLASHLIGHT));
		use(ctx);
		ctx.waitTicks(6);
		BlockPos beam = world.getServer().computeOnServer(s -> Lights.beamCell(player(s)));
		world.getServer().runCommand("execute in minecraft:overworld run tp @p 0.5 120 0.5 0 60");
		ctx.waitTicks(20);
		String left = world.getServer().computeOnServer(s -> {
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			if (!Lights.cells(l0).isEmpty()) return "claims left in Level 0: " + Lights.cells(l0);
			if (beam != null && l0.getBlockState(beam).is(Lights.CARRIED_LIGHT)) return "light block left at " + beam.toShortString();
			return null;
		});
		ClickQa.check(beam != null && left == null, "lights: changing dimension leaves no light behind in Level 0" + (left == null ? "" : " (" + left + ")"));
		boolean there = world.getServer().computeOnServer(s -> Lights.isShining(player(s)) && player(s).level().dimension() != Level0.LEVEL);
		ClickQa.check(there, "lights: the flashlight still shines in the other dimension");
		standInDark(ctx, world, dark, 8);
		ctx.setScreen(() -> null);   // the arrival screen takes clicks while it's up
		ctx.waitTicks(5);
		use(ctx);
		ctx.waitTicks(4);
		ClickQa.check(lightBlocksNear(world) == 0, "lights: back in Level 0, nothing lit (" + lightBlocksNear(world) + ")");
	}

	// ------------------------------------------------------------------ glowstick

	private static void glowstick(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark) {
		clear(world);
		standInDark(ctx, world, dark, 30);
		hand(world, new ItemStack(BackroomsItems.GLOWSTICK, 3));
		use(ctx);
		ctx.waitTicks(6);
		String cracked = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack h = p.getMainHandItem();
			if (!h.is(BackroomsItems.GLOWSTICK) || !Lights.lit(h) || h.getCount() != 1) return "hand " + h;
			int unlit = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack s2 = p.getInventory().getItem(i);
				if (s2.is(BackroomsItems.GLOWSTICK) && !Lights.lit(s2)) unlit += s2.getCount();
			}
			return unlit == 2 ? null : "unlit left " + unlit;
		});
		ClickQa.check(cracked == null, "lights: right click cracks one glowstick into the hand, the other two stay whole" + (cracked == null ? "" : " (" + cracked + ")"));
		int eye = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, BlockPos.containing(player(s).getEyePosition())));
		ClickQa.check(eye >= Lights.GLOW_LEVEL, "lights: a cracked glowstick in hand lights the holder (" + eye + ")");
		Qa.shot(ctx, "lights-3-glowstick-held");
		ctx.waitTicks(45);
		int burnt = world.getServer().computeOnServer(s -> player(s).getMainHandItem().getDamageValue());
		ClickQa.check(burnt >= 2, "lights: the glowstick burns down (" + burnt + " of " + Lights.GLOW_SECONDS + " s gone)");

		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(8);
		// keep it on the floor (the player would pick it back up after 2 s)
		world.getServer().runOnServer(s -> s.getLevel(Level0.LEVEL).getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(8)).forEach(e -> e.setPickUpDelay(6000)));
		ctx.waitTicks(30);
		ItemEntity[] item = new ItemEntity[1];
		String onFloor = world.getServer().computeOnServer(s -> {
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			List<ItemEntity> items = l0.getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(8), e -> e.getItem().is(BackroomsItems.GLOWSTICK));
			if (items.size() != 1) return "glowsticks on the floor: " + items.size();
			item[0] = items.get(0);
			List<BlockPos> cells = Lights.cells(l0);
			if (cells.size() != 1) return "cells " + cells;
			int at = l0.getBrightness(LightLayer.BLOCK, cells.get(0));
			return at >= Lights.GLOW_LEVEL && cells.get(0).distSqr(item[0].blockPosition()) <= 1 ? null : "light " + at + " at " + cells.get(0) + ", item at " + item[0].blockPosition();
		});
		ClickQa.check(onFloor == null, "lights: a cracked glowstick lying on the floor glows there" + (onFloor == null ? "" : " (" + onFloor + ")"));
		if (item[0] != null) {
			ctx.getInput().lookAt(item[0].blockPosition());
			ctx.waitTicks(4);
			hud(ctx, false);
			Qa.shot(ctx, "lights-4-glowstick-floor");
			hud(ctx, true);
		}
		killItems(world);
		ctx.waitTicks(3);
		ClickQa.check(lightBlocksNear(world) == 0, "lights: the glowstick gone, no light left (" + lightBlocksNear(world) + ")");
	}

	// ------------------------------------------------------------------ lighter

	private static void lighter(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark) {
		clear(world);
		standInDark(ctx, world, dark, 8);
		hand(world, new ItemStack(BackroomsItems.LIGHTER));
		float cold = world.getServer().computeOnServer(s -> Warmth.feelsLike(player(s)));
		use(ctx);
		ctx.waitTicks(4);
		int eye = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, BlockPos.containing(player(s).getEyePosition())));
		float warm = world.getServer().computeOnServer(s -> Warmth.feelsLike(player(s)));
		ClickQa.check(world.getServer().computeOnServer(s -> Lights.lit(player(s).getMainHandItem())) && eye >= Lights.LIGHTER_LEVEL,
				"lights: right click lights the lighter, a small light at the holder (" + eye + ")");
		ClickQa.check(warm > cold + 1, "lights: a lit lighter in hand is a little warmth (" + cold + " -> " + warm + " C)");
		Qa.shot(ctx, "lights-5-lighter-held");
		ctx.waitTicks(60);
		int fuel = world.getServer().computeOnServer(s -> player(s).getMainHandItem().getDamageValue());
		ClickQa.check(fuel >= 2 && fuel <= 4, "lights: the lighter burns fuel while lit (" + fuel + " of " + Lights.LIGHTER_FUEL + ")");

		// put away (another hotbar slot): it shuts
		ctx.getInput().pressKey(o -> o.keyHotbarSlots[1]);
		ctx.waitTicks(25);
		boolean shut = world.getServer().computeOnServer(s -> !Lights.lit(player(s).getInventory().getItem(0)));
		ClickQa.check(shut, "lights: put away, the lighter shuts");
		ClickQa.check(lightBlocksNear(world) == 0, "lights: put away, no light left (" + lightBlocksNear(world) + ")");
		ctx.getInput().pressKey(o -> o.keyHotbarSlots[0]);
		ctx.waitTicks(3);

		// it lights a candle
		BlockPos candle = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos c = BlockPos.containing(p.getX() + 2, Y, p.getZ());
			s.getLevel(Level0.LEVEL).setBlock(c, Blocks.CANDLE.defaultBlockState(), 3);
			return c;
		});
		use(ctx);
		ctx.waitTicks(3);
		// aim low, at the candle itself (it's short)
		float pitch = (float) Math.toDegrees(Math.atan2(1.62 + 1 - 1.2, 2.0));
		world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ -90 " + pitch);
		ctx.waitTicks(4);
		use(ctx);
		ctx.waitTicks(4);
		boolean candleLit = world.getServer().computeOnServer(s -> {
			BlockState st = s.getLevel(Level0.LEVEL).getBlockState(candle);
			return st.is(Blocks.CANDLE) && st.getValue(CandleBlock.LIT);
		});
		ClickQa.check(candleLit, "lights: a lit lighter lights a candle");
		world.getServer().runOnServer(s -> s.getLevel(Level0.LEVEL).setBlock(candle, Blocks.AIR.defaultBlockState(), 3));

		// out of fuel: it won't light
		world.getServer().runOnServer(s -> {
			ItemStack lt = player(s).getMainHandItem();
			lt.remove(Lights.LIT);
			lt.setDamageValue(lt.getMaxDamage());
		});
		ctx.getInput().lookAt(new BlockPos(dark[0] + 12, Y + 1, dark[1]));
		use(ctx);
		ctx.waitTicks(4);
		ClickQa.check(!world.getServer().computeOnServer(s -> Lights.lit(player(s).getMainHandItem())), "lights: an empty lighter only sparks");
	}

	// ------------------------------------------------------------------ the Light slot

	private static void worn(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark) {
		clear(world);
		standInDark(ctx, world, dark, 8);
		world.getServer().runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.LIGHT, new ItemStack(Items.LANTERN)));
		ctx.waitTicks(4);
		int eye = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, BlockPos.containing(player(s).getEyePosition())));
		ClickQa.check(eye >= 12, "lights: a lantern worn in the Light slot lights around the player (" + eye + ")");
		hud(ctx, false);
		Qa.shot(ctx, "lights-6-lantern-worn");
		hud(ctx, true);
		world.getServer().runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.LIGHT, new ItemStack(Items.TORCH)));
		ctx.waitTicks(4);
		int torch = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, BlockPos.containing(player(s).getEyePosition())));
		ClickQa.check(torch >= 11 && torch < eye, "lights: a worn torch is a little dimmer (" + torch + ")");
		world.getServer().runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.LIGHT, GlowstickCrack.cracked()));
		ctx.waitTicks(4);
		int glow = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, BlockPos.containing(player(s).getEyePosition())));
		ClickQa.check(glow >= Lights.GLOW_LEVEL, "lights: a cracked glowstick worn in the Light slot glows (" + glow + ")");
		world.getServer().runOnServer(s -> player(s).getInventory().setItem(PlayerStorage.LIGHT, ItemStack.EMPTY));
		ctx.waitTicks(4);
		ClickQa.check(lightBlocksNear(world) == 0, "lights: the Light slot emptied, no light left (" + lightBlocksNear(world) + ")");
		// held torches light too
		hand(world, new ItemStack(Items.TORCH));
		ctx.waitTicks(4);
		ClickQa.check(lightBlocksNear(world) == 1, "lights: a held torch lights (" + lightBlocksNear(world) + " cell)");
		hand(world, ItemStack.EMPTY);
		ctx.waitTicks(4);
	}

	/** An unclaimed light block (as if left by a crash) clears itself. */
	private static void orphan(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark) {
		BlockPos at = new BlockPos(dark[0] + 3, Y + 1, dark[1]);
		world.getServer().runOnServer(s -> s.getLevel(Level0.LEVEL).setBlock(at, Lights.CARRIED_LIGHT.defaultBlockState(), 3));
		ctx.waitTicks(5);
		boolean placed = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(at).is(Lights.CARRIED_LIGHT));
		ctx.waitTicks(40);
		boolean gone = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(at).isAir());
		ClickQa.check(placed && gone, "lights: a stray light block no one claims clears itself");
	}

	// ------------------------------------------------------------------ fixtures

	private static void tubes(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Layout l, int[] spawn) {
		clear(world);
		int[] at = null;
		for (int r = 0; r < 60 && at == null; r++) {
			for (int x = spawn[0] - r; x <= spawn[0] + r && at == null; x++) {
				for (int z = spawn[1] - r; z <= spawn[1] + r && at == null; z++) {
					if (l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT && !l.wall(x, z) && !l.wall(x + 1, z) && !l.wall(x, z + 1)) at = new int[] {x, z};
				}
			}
		}
		if (at == null) {
			ClickQa.check(false, "lights: a fixture near the spawn");
			return;
		}
		BlockPos fixture = new BlockPos(at[0], Level0Layout.CEILING_Y, at[1]);
		world.getServer().runOnServer(s -> {
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			BlockState st = l0.getBlockState(fixture);
			l0.setBlock(fixture, st.setValue(FluorescentLightBlock.LIT, false).setValue(FluorescentLightBlock.FLICKER, 0)
					.setValue(FluorescentLightBlock.TUBE, FluorescentLightBlock.Tube.DEAD), 3);
		});
		Level0Qa.tp(ctx, world, at[0] + 0.5, at[1] + 2.5, 180, -40);
		ctx.getInput().lookAt(fixture);
		ctx.waitTicks(3);
		hud(ctx, false);
		Qa.shot(ctx, "lights-7-fixture-dead");
		hud(ctx, true);
		BlockPos under = fixture.below(2);
		int darkUnder = light(world, under);
		hand(world, new ItemStack(BackroomsItems.FLUORESCENT_TUBE, 3));
		use(ctx);
		ctx.waitTicks(6);
		String fixed = world.getServer().computeOnServer(s -> {
			BlockState st = s.getLevel(Level0.LEVEL).getBlockState(fixture);
			if (st.getValue(FluorescentLightBlock.TUBE) != FluorescentLightBlock.Tube.NEW || !st.getValue(FluorescentLightBlock.LIT)) return "fixture " + st;
			int n = player(s).getMainHandItem().getCount();
			return n == 2 ? null : "tubes left " + n;
		});
		int litUnder = light(world, under);
		ClickQa.check(fixed == null && litUnder > darkUnder, "lights: a tube fixes a dead fixture (light below " + darkUnder + " -> " + litUnder + ")" + (fixed == null ? "" : " " + fixed));
		hud(ctx, false);
		Qa.shot(ctx, "lights-8-fixture-fixed");
		hud(ctx, true);
		// a new tube is steady: no random ticks, flicker() is the only way it'd go out
		boolean steady = world.getServer().computeOnServer(s -> !s.getLevel(Level0.LEVEL).getBlockState(fixture).isRandomlyTicking());
		ClickQa.check(steady, "lights: a new tube doesn't flicker or die");
		// a steady worn one doesn't take a tube
		world.getServer().runOnServer(s -> {
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			l0.setBlock(fixture, l0.getBlockState(fixture).setValue(FluorescentLightBlock.TUBE, FluorescentLightBlock.Tube.WORN), 3);
		});
		use(ctx);
		ctx.waitTicks(4);
		ClickQa.check(world.getServer().computeOnServer(s -> player(s).getMainHandItem().getCount()) == 2, "lights: a steady fixture doesn't take a tube");
		// a flickering one does
		world.getServer().runOnServer(s -> {
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			FluorescentLightBlock.blackout(l0, fixture, l0.getBlockState(fixture), 100);   // mid-flicker, dark
		});
		use(ctx);
		ctx.waitTicks(4);
		boolean flickerFixed = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(fixture).getValue(FluorescentLightBlock.TUBE) == FluorescentLightBlock.Tube.NEW
				&& player(s).getMainHandItem().getCount() == 1);
		ClickQa.check(flickerFixed, "lights: a tube fixes a flickering fixture");
		// a dying flicker ends dark for good
		world.getServer().runOnServer(s -> {
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			l0.setBlock(fixture, l0.getBlockState(fixture).setValue(FluorescentLightBlock.TUBE, FluorescentLightBlock.Tube.WORN), 3);
			FluorescentLightBlock.die(l0, fixture, l0.getBlockState(fixture), l0.getRandom());
		});
		ctx.waitTicks(200);
		boolean died = world.getServer().computeOnServer(s -> {
			BlockState st = s.getLevel(Level0.LEVEL).getBlockState(fixture);
			return st.getValue(FluorescentLightBlock.TUBE) == FluorescentLightBlock.Tube.DEAD && !st.getValue(FluorescentLightBlock.LIT) && st.getValue(FluorescentLightBlock.FLICKER) == 0;
		});
		ClickQa.check(died, "lights: a tube's last flicker leaves it dead and dark");
		world.getServer().runOnServer(s -> {
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			l0.setBlock(fixture, l0.getBlockState(fixture).setValue(FluorescentLightBlock.TUBE, FluorescentLightBlock.Tube.WORN).setValue(FluorescentLightBlock.LIT, true), 3);
		});
	}

	/** Some fixtures generate dead, more where it's decayed, none near the spawn; the same for the same seed. */
	private static void generation(long seed) {
		Level0Layout a = new Level0Layout(seed), b = new Level0Layout(seed);
		int[] spawn = Level0.spawnColumn(seed);
		int lights = 0, dead = 0, nearDead = 0, differ = 0;
		for (int x = spawn[0] - 200; x <= spawn[0] + 200; x++) {
			for (int z = spawn[1] - 200; z <= spawn[1] + 200; z++) {
				if (a.ceiling(x, z) != Level0Layout.Ceiling.LIGHT) continue;
				lights++;
				BlockState st = FluorescentLightBlock.generated(a, x, z);
				if (st != FluorescentLightBlock.generated(b, x, z)) differ++;
				if (st.getValue(FluorescentLightBlock.TUBE) != FluorescentLightBlock.Tube.DEAD) continue;
				dead++;
				if (Math.abs(x - spawn[0]) <= 20 && Math.abs(z - spawn[1]) <= 20) nearDead++;
			}
		}
		double share = lights == 0 ? 0 : dead / (double) lights;
		System.out.println("[LightsQa] generated fixtures: " + lights + " lights, " + dead + " dead (" + Math.round(share * 1000) / 10.0 + "%)");
		ClickQa.check(share > 0.02 && share < 0.25, "lights: some Level 0 fixtures generate dead (" + Math.round(share * 1000) / 10.0 + "%)");
		ClickQa.check(nearDead == 0, "lights: none dead near the spawn (" + nearDead + ")");
		ClickQa.check(differ == 0, "lights: dead fixtures are the same for the same seed (" + differ + " differ)");
	}

	// ------------------------------------------------------------------ closing the world

	/** Light on, a glowstick on the floor and a lantern worn, then the world is closed: no light block is saved. */
	static void beforeClose(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		int[] dark = darkRun(new Level0Layout(seed), Level0.spawnColumn(seed));
		clear(world);
		standInDark(ctx, world, dark, 8);
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack f = new ItemStack(BackroomsItems.FLASHLIGHT);
			f.set(Lights.LIT, net.minecraft.util.Unit.INSTANCE);
			p.setItemInHand(InteractionHand.MAIN_HAND, f);
			p.getInventory().setItem(PlayerStorage.LIGHT, new ItemStack(Items.LANTERN));
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			l0.addFreshEntity(new ItemEntity(l0, p.getX() + 3, Y + 0.1, p.getZ(), GlowstickCrack.cracked()));
		});
		ctx.waitTicks(10);
		int cells = world.getServer().computeOnServer(s -> Lights.cells(s.getLevel(Level0.LEVEL)).size());
		ClickQa.check(cells == 3, "lights: before closing, beam + holder + floor glowstick are lit (" + cells + " cells)");
	}

	static void afterClose(TestWorldSave save) {
		List<String> found = new ArrayList<>();
		try (var files = Files.walk(save.getSaveDirectory())) {
			for (Path p : files.filter(f -> f.toString().endsWith(".mca")).toList()) scanRegion(p, found);
		} catch (IOException e) {
			found.add("read failed: " + e);
		}
		ClickQa.check(fixturesSeen > 0, "lights: the save scan reads Level 0's chunks (" + fixturesSeen + " sections with fixtures)");
		ClickQa.check(found.isEmpty(), "lights: the saved world holds no light blocks after closing it" + (found.isEmpty() ? "" : " " + found));
	}

	private static int fixturesSeen;

	private static void scanRegion(Path file, List<String> found) throws IOException {
		try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
			if (raf.length() < 8192) return;
			for (int i = 0; i < 1024; i++) {
				raf.seek(i * 4L);
				int loc = raf.readInt();
				int off = (loc >>> 8) * 4096;
				if (off == 0) continue;
				raf.seek(off);
				int len = raf.readInt();
				int type = raf.readByte();
				if (type != 2 || len <= 1) continue;
				byte[] data = new byte[len - 1];
				raf.readFully(data);
				CompoundTag chunk = NbtIo.read(new DataInputStream(new InflaterInputStream(new java.io.ByteArrayInputStream(data))));
				for (Tag sec : chunk.getListOrEmpty("sections")) {
					ListTag palette = ((CompoundTag) sec).getCompoundOrEmpty("block_states").getListOrEmpty("palette");
					for (Tag e : palette) {
						String name = e instanceof CompoundTag c ? c.getStringOr("Name", "") : e.asString().orElse("");
						if (name.startsWith("backrooms:carried_light")) found.add(file.getFileName() + "#" + i);
						if (name.startsWith("backrooms:fluorescent_light")) fixturesSeen++;
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ helpers

	private static final class GlowstickCrack {
		static ItemStack cracked() {
			return com.yeyito.backrooms.item.GlowstickItem.crack(new ItemStack(BackroomsItems.GLOWSTICK));
		}
	}

	/** A corridor 14+ columns long running east, every column of it (and the rows beside) in an unlit patch. */
	static int[] darkRun(Level0Layout l, int[] spawn) {
		for (int r = 4; r < 500; r += 1) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{spawn[0] + i, spawn[1] - r}, {spawn[0] + i, spawn[1] + r}, {spawn[0] - r, spawn[1] + i}, {spawn[0] + r, spawn[1] + i}};
				for (int[] c : cs) if (darkCorridor(l, c[0], c[1])) return c;
			}
		}
		return null;
	}

	private static boolean darkCorridor(Level0Layout l, int x, int z) {
		for (int dx = -4; dx <= 16; dx++) {
			if (dx >= 0 && l.wall(x + dx, z)) return false;
			for (int dz = -8; dz <= 8; dz++) if (!l.dark(x + dx, z + dz)) return false;
		}
		return true;
	}

	private static void standInDark(ClientGameTestContext ctx, TestSingleplayerContext world, int[] dark, float pitch) {
		Level0Qa.tp(ctx, world, dark[0] + 0.5, dark[1] + 0.5, -90, pitch);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static void clear(TestSingleplayerContext world) {
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) p.getInventory().setItem(i, ItemStack.EMPTY);
			p.getInventory().setSelectedSlot(0);
		});
		killItems(world);
	}

	private static void killItems(TestSingleplayerContext world) {
		world.getServer().runCommand("execute in backrooms:level_0 run kill @e[type=item]");
	}

	private static void hand(TestSingleplayerContext world, ItemStack stack) {
		world.getServer().runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, stack));
		ctx().waitTicks(5);   // the client has it in hand before any right click
	}

	private static ClientGameTestContext ctx;

	private static ClientGameTestContext ctx() {
		return ctx;
	}

	private static void use(ClientGameTestContext ctx) {
		ctx.getInput().pressKey(o -> o.keyUse);
		ctx.waitTicks(2);
	}

	private static void hud(ClientGameTestContext ctx, boolean on) {
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden() == on) mc.gui.hud.toggle(); });
		ctx.waitTicks(1);
	}

	private static int light(TestSingleplayerContext world, BlockPos pos) {
		return world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, pos));
	}

	/** Light blocks within 24 blocks of the player in Level 0 (the block scan, not the claim list). */
	private static int lightBlocksNear(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel l0 = s.getLevel(Level0.LEVEL);
			int n = 0;
			BlockPos c = p.level() == l0 ? p.blockPosition() : BlockPos.ZERO;
			for (BlockPos q : BlockPos.betweenClosed(c.offset(-24, -3, -24).atY(0), c.offset(24, 0, 24).atY(8))) {
				if (l0.getBlockState(q).is(Lights.CARRIED_LIGHT)) n++;
			}
			return n;
		});
	}

	private static BlockPos aimCell(ServerPlayer p) {
		var eye = p.getEyePosition();
		var end = eye.add(p.getViewVector(1).scale(Lights.BEAM_RANGE));
		var hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		return BlockPos.containing(hit.getLocation().subtract(p.getViewVector(1).scale(0.3)));
	}

	private static void click(ClientGameTestContext ctx, int invIndex) {
		ctx.runOnClient(mc -> {
			var menu = mc.player.inventoryMenu;
			for (var slot : menu.slots) {
				if (slot.container == mc.player.getInventory() && slot.getContainerSlot() == invIndex) {
					mc.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.PICKUP, mc.player);
					return;
				}
			}
			throw new IllegalStateException("no slot " + invIndex);
		});
		ctx.waitTicks(2);
	}
}
