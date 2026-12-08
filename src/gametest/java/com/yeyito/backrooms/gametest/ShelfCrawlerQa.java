package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.ShelfCrawler;
import com.yeyito.backrooms.gametest.server.ShelfCrawlerTests;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Levels;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;

/**
 * The Shelf crawler in the running game (BACKROOMS_QA=shelf_crawler): lying flat on a rack top over a dark aisle, as a
 * player looks up at it and under a light; the top shelves rattling and dust coming down; then on the aisle floor after
 * the drop. Behaviour, aim and the ways out are checked headless (ShelfCrawlerTests); this keeps the pictures and the
 * Codex entry.
 */
final class ShelfCrawlerQa {
	private ShelfCrawlerQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "shelf crawler: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		boolean down = server.computeOnServer(s -> Levels.descend(player(s)));
		check(down, "down into Level 1");
		if (!down) return;
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		server.runCommand("gamerule spawn_mobs false");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level1Layout l = Level1.props(seed).layout();
		int[] here = server.computeOnServer(s -> new int[] {player(s).getBlockX(), player(s).getBlockZ()});
		int[] d = ShelfCrawlerTests.darkRacks(l, here[0], here[1]);
		check(d != null, "a dark racks district near the landing");
		if (d == null) return;
		tp(ctx, world, d[0] * 48 + 24.5, l.floorY(d[0] * 48 + 24, d[1] * 48 + 24) + 1, d[1] * 48 + 24.5, 0, 0);
		ShelfCrawlerTests.Aisle aisle = server.computeOnServer(s -> ShelfCrawlerTests.aisle(level(s), d));
		check(aisle != null, "a long aisle between the racks");
		if (aisle == null) return;

		// the player at the end of the aisle looking down it; it creeps into place over the aisle ahead
		Vec3 start = Vec3.atBottomCenterOf(aisle.start());
		tp(ctx, world, start.x, start.y, start.z, aisle.toward().toYRot(), 0);
		UUID id = server.computeOnServer(s -> {
			level(s).getEntities(BackroomsEntities.SHELF_CRAWLER, e -> true).forEach(Entity::discard);
			ShelfCrawler c = ShelfCrawler.place(level(s), aisle.top());
			if (c == null) return null;
			c.setPersistenceRequired();
			return c.getUUID();
		});
		check(id != null, "one placed on a rack top");
		if (id == null) return;
		boolean inPlace = poll(ctx, 300, () -> server.computeOnServer(s -> {
			ShelfCrawler c = get(s, id);
			return c != null && c.dropSpot() != null && c.blockPosition().equals(c.perchCell());
		}));
		check(inPlace, "it creeps along the rack tops into place over the aisle");
		if (!inPlace) return;
		BlockPos spot = server.computeOnServer(s -> get(s, id).dropSpot());
		Vec3 at = server.computeOnServer(s -> get(s, id).position());

		// 4 blocks short of the spot, standing still (not yet coming on), looking up at the rack top
		Vec3 back = Vec3.atBottomCenterOf(spot).subtract(Vec3.atLowerCornerOf(aisle.toward().getUnitVec3i()).scale(4));
		look(ctx, world, back, at.add(0, 0.3, 0));
		ctx.waitTicks(30);
		Qa.shot(ctx, "shelf_crawler-0-perched-dark");

		// a light by it for the picture (AI off, or it would flinch and creep away)
		BlockPos lamp = server.computeOnServer(s -> {
			get(s, id).setNoAi(true);
			BlockPos p = BlockPos.containing(at).above(2);
			level(s).setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12), 3);
			return p;
		});
		ctx.waitTicks(10);
		Qa.shot(ctx, "shelf_crawler-1-perched-lit");
		server.computeOnServer(s -> level(s).removeBlock(lamp, false));
		// the light gone (and its glow faded) before it wakes, or it would flinch at what is left of it
		boolean dark = poll(ctx, 60, () -> server.computeOnServer(s -> get(s, id).exposure() < ShelfCrawler.FLINCH_LIGHT));
		check(dark, "the rack top is dark again with the light gone");
		server.computeOnServer(s -> {
			get(s, id).setNoAi(false);
			return true;
		});
		ctx.waitTicks(4);

		// right by the spot: the top shelves rattle, dust comes down
		Vec3 close = Vec3.atBottomCenterOf(spot).subtract(Vec3.atLowerCornerOf(aisle.toward().getUnitVec3i()).scale(2));
		look(ctx, world, close, Vec3.atBottomCenterOf(spot).add(0, 3.2, 0).lerp(at, 0.5));
		boolean rattling = poll(ctx, 60, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).state() == ShelfCrawler.RATTLING));
		check(rattling, "standing by the spot sets the top shelves rattling");
		ctx.waitTicks(14);
		Qa.shot(ctx, "shelf_crawler-2-rattle");

		// and it comes down
		boolean landed = poll(ctx, 80, () -> server.computeOnServer(s -> get(s, id) != null && get(s, id).state() == ShelfCrawler.GROUND));
		check(landed, "it drops into the aisle");
		float hp = server.computeOnServer(s -> player(s).getHealth());
		check(hp > 0 && hp < 20, "the drop hurts, it doesn't kill (" + hp + ")");
		Vec3 onFloor = server.computeOnServer(s -> get(s, id).position());
		server.computeOnServer(s -> {
			get(s, id).setNoAi(true);
			return true;
		});
		Vec3 view = onFloor.subtract(Vec3.atLowerCornerOf(aisle.toward().getUnitVec3i()).scale(-3.5));
		look(ctx, world, view, onFloor.add(0, 0.4, 0));
		ctx.waitTicks(6);
		Qa.shot(ctx, "shelf_crawler-3-dropped");
		// up on the rack it is behind the top shelf from the aisle; down in the aisle it is met
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/shelf_crawler")), "meeting one adds it to the Codex");
		server.computeOnServer(s -> {
			level(s).getEntities(BackroomsEntities.SHELF_CRAWLER, e -> true).forEach(Entity::discard);
			player(s).setHealth(player(s).getMaxHealth());
			return true;
		});

		// the Codex entry: portrait and grid icon
		ctx.runOnClient(mc -> com.yeyito.backrooms.client.inventory.PaperDollScreen.openCodex(mc.player, "entities/shelf_crawler"));
		ctx.waitTicks(5);
		String sel = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.yeyito.backrooms.client.inventory.PaperDollScreen doll ? doll.codexSelected() : null);
		check("entities/shelf_crawler".equals(sel), "its Codex entry opens (" + sel + ")");
		Qa.shot(ctx, "shelf_crawler-4-codex");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	/** Stands at FEET looking at TARGET. */
	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, Vec3 feet, Vec3 target) {
		Vec3 eye = feet.add(0, 1.62, 0);
		Vec3 v = target.subtract(eye);
		float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z)));
		tp(ctx, world, feet.x, feet.y, feet.z, yaw, pitch);
	}

	private static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double y, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(4);
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, BooleanSupplier ok) {
		for (int i = 0; i < ticks; i += 2) {
			if (ok.getAsBoolean()) return true;
			ctx.waitTicks(2);
		}
		return ok.getAsBoolean();
	}

	private static ShelfCrawler get(MinecraftServer s, UUID id) {
		return level(s).getEntity(id) instanceof ShelfCrawler c ? c : null;
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level1.LEVEL);
	}
}
