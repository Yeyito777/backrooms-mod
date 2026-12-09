package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.entity.Shipment;
import com.yeyito.backrooms.entity.ShipmentData;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.world.Level1;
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
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Shipment in the running game (BACKROOMS_QA=shipment), at its own container in the yard. Its behaviour is headless
 * (ShipmentTests); this keeps what needs a screen: the sealed container in a flashlight's beam, the seal close up, the
 * doors open on it packed at the far end, close up as it comes, its drop (the Waybill) in hand, and its Codex page.
 */
final class ShipmentQa {
	private ShipmentQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "shipment: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		boolean down = server.computeOnServer(s -> Levels.descend(player(s)));
		check(down, "down into Level 1");
		if (!down) return;
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		server.runCommand("difficulty normal");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[] slot = server.computeOnServer(s -> {
			ShipmentData.get(level(s)).reset();
			return Level1.layout(level(s)).shipmentSlot();
		});
		check(slot != null, "the world has a slot for its container");
		if (slot == null) return;
		Direction f = ShipmentData.facing(slot);
		BlockPos door = server.computeOnServer(s -> ShipmentData.doorPos(level(s), slot));
		float yaw = f.getOpposite().toYRot();

		// ---- the sealed container, in a flashlight's beam ----
		Level1Qa.tp(ctx, world, door.getX() + 0.5 + f.getStepX() * 8, door.getZ() + 0.5 + f.getStepZ() * 8, yaw, 8);
		boolean stamped = poll(ctx, 120, () -> server.computeOnServer(s -> ShipmentData.get(level(s)).stage() == ShipmentData.SEALED));
		check(stamped, "its sealed container is in its slot when a player comes near");
		server.runOnServer(s -> {
			ItemStack light = new ItemStack(BackroomsItems.FLASHLIGHT);
			light.set(Lights.LIT, Unit.INSTANCE);
			player(s).setItemInHand(InteractionHand.MAIN_HAND, light);
		});
		server.runCommand("gamemode survival @a");
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		boolean knocked = poll(ctx, 300, () -> server.computeOnServer(s -> ShipmentData.get(level(s)).knocks > 0));
		check(knocked, "something knocks inside while the player stands near");
		Qa.shot(ctx, "shipment-0-sealed");

		// ---- the seal, close ----
		Level1Qa.tp(ctx, world, door.getX() + 0.5 + f.getStepX() * 2.4, door.getZ() + 0.5 + f.getStepZ() * 2.4, yaw, 22);
		ctx.waitTicks(5);
		Qa.shot(ctx, "shipment-1-seal");

		// ---- snapped: the doors open on it, packed at the far end ----
		boolean open = server.computeOnServer(s -> {
			ShipmentData d = ShipmentData.get(level(s));
			for (int i = 0; i < 3; i++) d.tug(level(s), player(s), false);
			return d.stage() == ShipmentData.OPEN;
		});
		check(open, "three pulls snap the seal and the doors open");
		Level1Qa.tp(ctx, world, door.getX() + 0.5 + f.getStepX() * 4, door.getZ() + 0.5 + f.getStepZ() * 4, yaw, 4);
		ctx.waitTicks(10);
		check(server.computeOnServer(s -> {
			Shipment w = get(s);
			return w != null && w.state() == Shipment.PACKED;
		}), "it is inside, packed");
		Qa.shot(ctx, "shipment-2-open");

		// ---- it tears free and comes ----
		boolean woke = poll(ctx, Shipment.WAKE_AFTER + 60, () -> server.computeOnServer(s -> get(s) != null && get(s).state() == Shipment.DELIVERING));
		check(woke, "it tears itself free");
		boolean close = poll(ctx, 300, () -> dist(server) >= 0 && dist(server) < 3.5);
		face(ctx, server);
		check(close, "it comes out of its container to the player (" + String.format("%.1f", dist(server)) + " blocks)");
		Qa.shot(ctx, "shipment-3-close");
		check(server.computeOnServer(s -> Codex.has(player(s), "entities/shipment")), "meeting it adds it to the Codex");

		// ---- killed, it leaves the Waybill ----
		boolean dropped = server.computeOnServer(s -> {
			Shipment w = get(s);
			if (w == null) return false;
			ServerPlayer p = player(s);
			w.hurtServer(level(s), p.damageSources().playerAttack(p), 1000);
			return true;
		});
		ctx.waitTicks(10);
		dropped &= server.computeOnServer(s -> {
			for (ItemEntity it : level(s).getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(16))) {
				if (it.getItem().is(BackroomsItems.WAYBILL)) {
					it.discard();
					return true;
				}
			}
			return false;
		});
		check(dropped, "killed by the player, it leaves the Waybill");
		check(server.computeOnServer(s -> ShipmentData.get(level(s)).stage() == ShipmentData.DONE), "killed, it is done for this world");
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.WAYBILL)));
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(5);
		Qa.shot(ctx, "shipment-4-waybill");

		// ---- its Codex page ----
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.CODEX));
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(1));
		ctx.runOnClient(mc -> CodexTab.select(1, "entities/shipment"));
		ctx.getInput().setCursorPos(1500, 1000);
		ctx.waitTicks(5);
		Qa.shot(ctx, "shipment-5-codex");
		ctx.setScreen(() -> null);
		server.runOnServer(s -> {
			player(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			for (Shipment w : level(s).getEntities(BackroomsEntities.SHIPMENT, e -> true)) w.discard();
			for (Burnout b : level(s).getEntities(BackroomsEntities.BURNOUT, e -> true)) b.discard();
			ShipmentData.get(level(s)).reset();
		});
		server.runCommand("gamemode creative @a");
	}

	// ---- helpers ----

	private static @Nullable Shipment get(MinecraftServer s) {
		var id = ShipmentData.get(level(s)).entity();
		return id != null && level(s).getEntity(id) instanceof Shipment w ? w : null;
	}

	private static double dist(TestServerContext server) {
		return server.computeOnServer(s -> get(s) == null ? -1.0 : get(s).distanceTo(player(s)));
	}

	/** Turns the player's camera to its head. */
	private static void face(ClientGameTestContext ctx, TestServerContext server) {
		float[] yp = server.computeOnServer(s -> {
			Shipment w = get(s);
			ServerPlayer p = player(s);
			if (w == null) return new float[] {p.getYRot(), 0};
			Vec3 to = w.position().add(0, 1.4, 0).subtract(p.getEyePosition());
			float yw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
			float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
			return new float[] {yw, pitch};
		});
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ " + yp[0] + " " + yp[1]);
		ctx.waitTicks(2);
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
