package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.level0.Level0Fixtures;
import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Custodian;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Custodian in the running game (BACKROOMS_QA=custodian): natural spawning refuses near the spawn and places one
 * out of sight 26-40 blocks off beyond 200 blocks (and never a second); in a test hall it pushes its bucket along a
 * route (wheels squeaking), ignores a clean player, swallows a dropped item and dries soaked carpet; a bleeding
 * player's trail turns it, it follows it swabbing the spots up, then winds up and strikes (not a kill); stepping back
 * during the wind-up makes it miss; once the bleeding stops it cleans up and goes back to its route; hitting it makes
 * it come for you; it dies dropping its key ring and what it swallowed; the key ring opens a locked door without a
 * sign and isn't used up, where a keycard can't. Then its Codex page.
 */
final class CustodianQa {
	private CustodianQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "custodian: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("difficulty normal");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		server.runOnServer(s -> Custodian.Trail.clear());
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);

		// ---- natural spawning: not near the spawn; out there, out of sight 26-40 blocks off; only one at a time
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		server.runCommand("gamemode survival @a");
		boolean nearRefused = server.computeOnServer(s -> !Custodian.mayPlace(level(s), player(s)));
		check(nearRefused, "natural spawning refuses within 200 blocks of the spawn");
		int fx = spawn[0] + 300, fz = spawn[1];
		Level0Qa.tp(ctx, world, fx + 0.5, fz + 0.5, 0, 0);
		ctx.waitTicks(40);
		String placed = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			if (!Custodian.mayPlace(level(s), p)) return "refused out there (" + (int) Custodian.fromSpawn(level(s), p.position()) + " from spawn)";
			for (int i = 0; i < 10; i++) {
				Custodian c = Custodian.spawnNear(level(s), p, level(s).getRandom());
				if (c == null) continue;
				double d = c.distanceTo(p);
				boolean seen = com.yeyito.backrooms.entity.Tenant.seen(p, c.blockPosition());
				boolean second = Custodian.mayPlace(level(s), p);
				c.discard();
				return d >= 25.5 && d <= 41 && !seen && !second ? "ok" : "bad: " + d + " seen " + seen + " second allowed " + second;
			}
			return "none placed";
		});
		check(placed.equals("ok"), "beyond 200 blocks it places one out of sight 26-40 blocks off, and no second (" + placed + ")");

		// ---- a test hall out there: 31 x 9, carpet, lights, wallpaper all round
		int x0 = fx - 15, z0 = fz - 4;
		hall(server, x0, z0);
		tp(ctx, world, x0 + 26.5, z0 + 4.5, 90, 10);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });

		// the route: it pushes the bucket along, wheels squeaking
		UUID a = summon(server, x0 + 3, z0 + 4, Direction.EAST);
		Vec3 start = server.computeOnServer(s -> get(s, a).position());
		StringBuilder track = new StringBuilder();
		boolean moved = poll(ctx, 200, () -> server.computeOnServer(s -> {
			Custodian c = get(s, a);
			if (c == null) return false;
			if (c.tickCount % 20 < 2) track.append(String.format(" %.1f,%.1f", c.getX() - x0, c.getZ() - z0));
			return c.position().distanceTo(start) > 4;
		}));
		int squeaks = server.computeOnServer(s -> get(s, a) == null ? 0 : get(s, a).squeaks);
		check(moved && squeaks > 0, "it pushes its bucket along a route, wheels squeaking (" + squeaks + " squeaks; moved " + moved + ":" + track + ")");
		face(ctx, server, a);
		Qa.shot(ctx, "custodian-0-route");

		// a clean player: it passes right by
		poll(ctx, 160, () -> false);
		int[] calm = server.computeOnServer(s -> new int[] {get(s, a).windups, get(s, a).strikes, get(s, a).state()});
		check(calm[0] == 0 && calm[1] == 0 && calm[2] == Custodian.ROUTE, "a clean player close by is ignored");

		// it cleans: a dropped item goes in the bucket, soaked carpet dries
		server.runOnServer(s -> {
			Custodian c = get(s, a);
			BlockPos f = c.blockPosition().below();
			for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level(s).setBlock(f.offset(dx, 0, dz), BackroomsBlocks.WET_CARPET.defaultBlockState(), 3);
		});
		// dropped in its way; if it was turning at the hall's end (the item behind it or against the wall), again ahead
		boolean swallowed = false;
		for (int drop = 0; drop < 3 && !swallowed; drop++) {
			server.runOnServer(s -> {
				Custodian c = get(s, a);
				for (ItemEntity old : level(s).getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(40), e -> e.getItem().is(BackroomsItems.ALMOND_WATER))) old.discard();
				Vec3 ahead = c.position().add(new Vec3(c.heading().getStepX(), 0, c.heading().getStepZ()).scale(1.5));
				level(s).addFreshEntity(new ItemEntity(level(s), ahead.x, ahead.y + 0.2, ahead.z, new ItemStack(BackroomsItems.ALMOND_WATER)));
			});
			swallowed = poll(ctx, 100, () -> server.computeOnServer(s -> get(s, a).bucket.stream().anyMatch(st -> st.is(BackroomsItems.ALMOND_WATER))));
		}
		check(swallowed, "a dropped item it passes goes into its bucket");
		boolean dried = poll(ctx, 60, () -> server.computeOnServer(s -> get(s, a).dried >= 3));
		int wetLeft = server.computeOnServer(s -> {
			int n = 0;
			for (BlockPos p : BlockPos.betweenClosed(x0, 0, z0, x0 + 30, 0, z0 + 8)) if (level(s).getBlockState(p).is(BackroomsBlocks.WET_CARPET)) n++;
			return n;
		});
		check(dried, "soaked carpet under it dries (" + server.computeOnServer(s -> get(s, a).dried) + " cells dried, " + wetLeft + " still wet)");

		// ---- blood: a trail from it to a bleeding player beyond its sight; it notices, follows, swabs, strikes
		server.runOnServer(s -> {
			Custodian c = get(s, a);
			c.setPos(x0 + 3.5, 1, z0 + 4.5);
			c.getNavigation().stop();
		});
		tp(ctx, world, x0 + 27.5, z0 + 4.5, 90, 10);
		server.runOnServer(s -> {
			bleed(player(s), 0.08f);
			long now = level(s).getGameTime();
			for (int i = 0; i <= 11; i++) Custodian.Trail.add(level(s), new Custodian.Trail.Spot(new Vec3(x0 + 5.5 + i * 2, 1, z0 + 4.5), now - 200 + i * 10, player(s).getUUID()));
		});
		int spots = server.computeOnServer(s -> Custodian.Trail.count());
		boolean noticed = poll(ctx, 60, () -> server.computeOnServer(s -> get(s, a).state() == Custodian.NOTICING || get(s, a).state() == Custodian.FOLLOWING));
		check(noticed, "a bleeding player's trail turns it from its route (it stops and lifts its head)");
		boolean swabbing = poll(ctx, 200, () -> server.computeOnServer(s -> get(s, a).mopped >= 3));
		int left = server.computeOnServer(s -> Custodian.Trail.count());
		check(swabbing && left < spots, "it follows the trail, swabbing the spots up (" + spots + " -> " + left + ")");
		boolean near = poll(ctx, 300, () -> {
			server.runOnServer(s -> bleed(player(s), 0.08f));
			return server.computeOnServer(s -> get(s, a).distanceTo(player(s)) < 11);
		});
		face(ctx, server, a);
		Qa.shot(ctx, "custodian-1-following" + (near ? "" : "-far"));
		boolean winding = poll(ctx, 400, () -> {
			server.runOnServer(s -> bleed(player(s), 0.08f));
			return server.computeOnServer(s -> get(s, a).state() == Custodian.WINDING);
		});
		check(winding, "it reaches the bleeder and raises its mop");
		if (winding) {
			face(ctx, server, a);
			Qa.shot(ctx, "custodian-2-windup");
		}
		boolean struck = poll(ctx, 40, () -> server.computeOnServer(s -> get(s, a).strikes > 0));
		check(struck && server.computeOnServer(s -> player(s).isAlive()), "it strikes, and one hit doesn't kill");
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/custodian")), "meeting it adds it to the Codex");

		// stepping back during the wind-up makes it miss
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		boolean again = poll(ctx, 120, () -> {
			server.runOnServer(s -> bleed(player(s), 0.08f));
			return server.computeOnServer(s -> get(s, a).state() == Custodian.WINDING);
		});
		int strikes = server.computeOnServer(s -> get(s, a).strikes);
		Vec3 cp = server.computeOnServer(s -> get(s, a).position());
		double away = cp.x > x0 + 15 ? cp.x - 7 : cp.x + 7;
		tp(ctx, world, away, cp.z, 90, 10);
		ctx.waitTicks(Custodian.WINDUP);
		int after = server.computeOnServer(s -> get(s, a).strikes);
		check(again && after == strikes, "stepping back out of reach during the wind-up makes it miss (" + (after - strikes) + " hits)");

		// the bleeding stops: it cleans up what is left and goes back to work, leaving the player alone
		server.runOnServer(s -> {
			stopBleeding(player(s));
			long now = level(s).getGameTime();
			Custodian c = get(s, a);
			for (int i = 1; i <= 3; i++) Custodian.Trail.add(level(s), new Custodian.Trail.Spot(c.position().add(0, 0, i * 1.0 - 2.0), now, player(s).getUUID()));
		});
		boolean back = poll(ctx, 400, () -> {
			server.runOnServer(s -> stopBleeding(player(s)));
			return server.computeOnServer(s -> get(s, a).state() == Custodian.ROUTE && Custodian.Trail.count() == 0);
		});
		check(back, "once the bleeding stops it mops up the rest and goes back to its route (" + server.computeOnServer(s -> Custodian.Trail.count()) + " spots left)");
		int w0 = server.computeOnServer(s -> get(s, a).windups);
		Vec3 cp2 = server.computeOnServer(s -> get(s, a).position());
		tp(ctx, world, cp2.x + (cp2.x > x0 + 15 ? -2 : 2), cp2.z, 90, 10);
		poll(ctx, 100, () -> false);
		check(server.computeOnServer(s -> get(s, a).windups) == w0, "a clean player standing beside it after that is left alone");

		// hitting it makes you a mess to it
		server.runOnServer(s -> {
			stopBleeding(player(s));
			get(s, a).hurtServer(level(s), level(s).damageSources().playerAttack(player(s)), 2f);
		});
		boolean angry = poll(ctx, 120, () -> {
			server.runOnServer(s -> stopBleeding(player(s)));
			return server.computeOnServer(s -> get(s, a).windups > w0);
		});
		check(angry, "hitting it makes it come for you");

		// it dies hard and drops its key ring and what it swallowed
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		String drops = server.computeOnServer(s -> {
			Custodian c = get(s, a);
			Vec3 at = c.position();
			c.hurtServer(level(s), level(s).damageSources().playerAttack(player(s)), 1000f);
			boolean ring = false, water = false;
			for (ItemEntity e : level(s).getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(4))) {
				if (e.getItem().is(BackroomsItems.KEY_RING)) ring = true;
				if (e.getItem().is(BackroomsItems.ALMOND_WATER)) water = true;
				e.discard();
			}
			return (c.isAlive() ? "alive " : "") + (ring ? "ring " : "") + (water ? "water" : "");
		});
		check(drops.equals("ring water"), "killed by a player it drops its key ring and spills its bucket (" + drops + ")");
		check(server.computeOnServer(s -> BackroomsEntities.CUSTODIAN.create(level(s), EntitySpawnReason.COMMAND).getMaxHealth()) >= 100,
				"it takes a lot of killing (120 health, armour)");

		// the key ring: opens a locked door without a sign and stays; a keycard can't open that door
		BlockPos door = new BlockPos(x0 + 10, 1, z0 - 1), door2 = new BlockPos(x0 + 20, 1, z0 - 1);
		server.runOnServer(s -> {
			for (BlockPos d : new BlockPos[] {door, door2}) {
				BlockState lower = Level0Fixtures.LOCKED_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
				level(s).setBlock(d, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
				level(s).setBlock(d.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
			}
		});
		String ring = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack keys = new ItemStack(BackroomsItems.KEY_RING);
			p.setItemInHand(InteractionHand.MAIN_HAND, keys);
			BlockState st = level(s).getBlockState(door);
			st.useItemOn(keys, level(s), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(door), Direction.SOUTH, door, false));
			boolean open = level(s).getBlockState(door).getValue(DoorBlock.OPEN);
			ItemStack card = new ItemStack(BackroomsItems.KEYCARD);
			p.setItemInHand(InteractionHand.MAIN_HAND, card);
			level(s).getBlockState(door2).useItemOn(card, level(s), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(door2), Direction.SOUTH, door2, false));
			boolean cardOpen = level(s).getBlockState(door2).getValue(DoorBlock.OPEN);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			return open + " " + keys.getCount() + " " + cardOpen + " " + card.getCount();
		});
		check(ring.equals("true 1 false 1"), "the key ring opens a locked door with no exit sign and isn't used up; a keycard can't (" + ring + ")");

		// its Codex page
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.CODEX));
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(1));
		ctx.runOnClient(mc -> CodexTab.select(1, "entities/custodian"));
		ctx.getInput().setCursorPos(1500, 1000);
		ctx.waitTicks(5);
		Qa.shot(ctx, "custodian-3-codex");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		server.runOnServer(s -> {
			stopBleeding(player(s));
			Custodian.Trail.clear();
		});
	}

	/** A closed hall with its floor at y 0: x0..x0+30 by z0..z0+8, four high, carpet, a row of lights, wallpaper round. */
	private static void hall(TestServerContext server, int x0, int z0) {
		String in = "execute in backrooms:level_0 run ";
		server.runCommand(in + "fill " + (x0 - 1) + " -1 " + (z0 - 1) + " " + (x0 + 31) + " 6 " + (z0 + 9) + " backrooms:wallpaper");
		server.runCommand(in + "fill " + x0 + " 1 " + z0 + " " + (x0 + 30) + " 4 " + (z0 + 8) + " air");
		server.runCommand(in + "fill " + x0 + " 0 " + z0 + " " + (x0 + 30) + " 0 " + (z0 + 8) + " backrooms:moist_carpet");
		server.runCommand(in + "fill " + x0 + " 5 " + z0 + " " + (x0 + 30) + " 5 " + (z0 + 8) + " backrooms:ceiling_tile");
		for (int x = x0 + 2; x <= x0 + 28; x += 4) server.runCommand(in + "setblock " + x + " 5 " + (z0 + 4) + " backrooms:fluorescent_light");
		server.runCommand("execute in backrooms:level_0 run kill @e[type=!player]");
	}

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_0 run tp @p " + x + " 1 " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(5);
	}

	private static void bleed(ServerPlayer p, float rate) {
		Health.body(p).part(BodyPart.LEFT_ARM).bleed = rate;
	}

	private static void stopBleeding(ServerPlayer p) {
		Body b = Health.body(p);
		for (BodyPart bp : BodyPart.ALL) {
			Part t = b.part(bp);
			t.bleed = 0;
			t.internal = 0;
		}
	}

	private static UUID summon(TestServerContext server, int x, int z, Direction heading) {
		return server.computeOnServer(s -> {
			Custodian c = BackroomsEntities.CUSTODIAN.create(level(s), EntitySpawnReason.COMMAND);
			c.setPos(x + 0.5, 1, z + 0.5);
			float yaw = heading.toYRot();
			c.setYRot(yaw);
			c.setYBodyRot(yaw);
			c.setYHeadRot(yaw);
			c.setPersistenceRequired();
			c.setHeading(heading);
			level(s).addFreshEntity(c);
			return c.getUUID();
		});
	}

	private static @Nullable Custodian get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof Custodian c ? c : null;
	}

	/** Turns the player's camera to its head. */
	private static void face(ClientGameTestContext ctx, TestServerContext server, UUID id) {
		float[] yp = server.computeOnServer(s -> {
			Custodian c = get(s, id);
			ServerPlayer p = player(s);
			if (c == null) return new float[] {p.getYRot(), 0};
			double dx = c.getX() - p.getX(), dz = c.getZ() - p.getZ(), dy = c.getY() + 1.6 - p.getEyeY();
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
			return new float[] {yaw, pitch};
		});
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ " + yp[0] + " " + yp[1]);
		ctx.waitTicks(3);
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
		return s.getLevel(Level0.LEVEL);
	}
}
