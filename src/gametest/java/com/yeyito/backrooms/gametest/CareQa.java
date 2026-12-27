package com.yeyito.backrooms.gametest;

import com.mojang.authlib.GameProfile;
import com.yeyito.backrooms.client.inventory.Minigame;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Care;
import com.yeyito.backrooms.health.Corpses;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.health.Treatment;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Vitals;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.CameraType;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * Looking after each other (design/health/CARE.md), with a second player on the server: their Health tab opened by
 * using an empty hand on them, a panicked patient flinching in the wrap, lifting someone passed out over the shoulder
 * and setting them down, the body a death leaves, its card, searching it, and CPR. The rules are in the headless
 * CareTests; this keeps what needs a picture or the mouse.
 */
final class CareQa {
	private CareQa() {}

	private static final String NAME = "Friend";

	private static ServerPlayer me(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (!p.getGameProfile().name().equals(NAME)) return p;
		throw new IllegalStateException("no player");
	}

	private static ServerPlayer friend(MinecraftServer s) {
		ServerPlayer p = s.getPlayerList().getPlayerByName(NAME);
		if (p == null) throw new IllegalStateException("no friend");
		return p;
	}

	private static void edit(TestSingleplayerContext world, Consumer<Body> f) {
		world.getServer().runOnServer(s -> {
			ServerPlayer p = friend(s);
			f.accept(Health.body(p));
			Health.markDirty(p);
		});
	}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "care: " + what);
	}

	/** The friend on the client, or a body. */
	private static LivingEntity clientEntity(ClientGameTestContext ctx, int id) {
		return ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof LivingEntity le ? le : null);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty peaceful");
		world.getServer().runCommand("time set noon");
		// a second player, joined over an in-memory connection, standing in front of us
		record Guest(int id, Connection connection, EmbeddedChannel channel) {}
		Guest guest = world.getServer().computeOnServer(s -> {
			ServerPlayer me = me(s);
			ServerLevel level = me.level();
			CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000000c2"), NAME), false);
			ServerPlayer f = new ServerPlayer(s, level, cookie.gameProfile(), cookie.clientInformation());
			Connection connection = new Connection(PacketFlow.SERVERBOUND);
			EmbeddedChannel channel = new EmbeddedChannel(connection);
			s.getPlayerList().placeNewPlayer(connection, f, cookie);
			f.setGameMode(GameType.SURVIVAL);
			var look = net.minecraft.world.phys.Vec3.directionFromRotation(0, me.getYRot());
			f.teleportTo(level, me.getX() + look.x * 1.6, me.getY(), me.getZ() + look.z * 1.6, java.util.Set.of(), me.getYRot() + 180, 0, false);
			f.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			me.setXRot(20);
			return new Guest(f.getId(), connection, channel);
		});
		try {
			exercise(ctx, world, guest.id());
		} finally {
			// Removing just the player leaves Fabric tracking this connection and its entire integrated server.
			world.getServer().runOnServer(s -> {
				guest.channel().finishAndReleaseAll();
				guest.connection().handleDisconnection();
				check(s.getPlayerList().getPlayerByName(NAME) == null, "the test friend's connection closed");
			});
		}
		ctx.waitTicks(3);
	}

	private static void exercise(ClientGameTestContext ctx, TestSingleplayerContext world, int fid) {
		ctx.waitTicks(20);
		world.getServer().runOnServer(s -> {
			// hurt, scared: a deep cut on the arm, a broken leg, sanity slipping
			ServerPlayer f = friend(s);
			Body b = Health.body(f);
			Part arm = b.part(BodyPart.LEFT_ARM);
			arm.bleed = 0.14f;
			arm.skin = 30;
			arm.acute = 70;
			b.part(BodyPart.RIGHT_LEG).bone = Part.BROKEN;
			b.blood = 3.9f;
			Vitals.setSanity(f, 0.25f);
			Health.markDirty(f);
			var inv = me(s).getInventory();
			inv.setItem(9, new ItemStack(BackroomsItems.BANDAGE, 3));
			inv.setItem(10, new ItemStack(BackroomsItems.SUTURE_KIT, 2));
			inv.setItem(11, new ItemStack(BackroomsItems.SPLINT, 1));
			inv.setItem(12, new ItemStack(BackroomsItems.BLOOD_BAG, 2));
			inv.setItem(13, new ItemStack(BackroomsItems.ADRENALINE, 1));
			inv.setSelectedSlot(0);
		});
		ctx.waitTicks(30);
		float panic = ctx.computeOnClient(mc -> mc.level.getEntity(fid) instanceof net.minecraft.world.entity.player.Player p ? Care.panic(p) : -1f);
		check(panic > 0.5f, "the client sees the friend's panic (" + panic + ")");

		// an empty hand on them opens their Health tab
		aimAt(ctx, fid);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		boolean opened = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.patient() != null && s.patient().getId() == fid);
		check(opened, "using an empty hand on someone opens their Health tab");
		if (!opened) openPatient(ctx, fid);
		PaperDollScreen.selectPart(BodyPart.LEFT_ARM);
		ctx.waitTicks(3);
		Qa.shot(ctx, "care-1-patient");

		// At ordinary frame rates the limb starts at rest, peaks around 50 ms and eases back over 420 ms.
		check(Minigame.flinchWeight(0, 16) == 0 && Minigame.flinchWeight(50, 16) > 0.99f
				&& Math.abs(Minigame.flinchWeight(210, 16) - 0.323f) < 0.001f && Minigame.flinchWeight(420, 16) == 0,
				"the normal flinch follows the limb's rise and fall");
		check(Minigame.flinchWeight(0, 419) == 0 && Minigame.flinchWeight(0, 420) == 1
				&& Minigame.flinchWeight(0, 537) == 1 && Minigame.flinchWeight(537, 537) == 0,
				"even a renderer slower than the whole flinch shows the jerk for one frame");

		// their arm in the wrap: they flinch
		ctx.runOnClient(mc -> {
			PaperDollScreen doll = (PaperDollScreen) mc.gui.screen();
			doll.treat(BodyPart.LEFT_ARM, new ItemStack(BackroomsItems.BANDAGE), Treatment.WRAP);
			var peak = new PeakSample();
			ScreenEvents.beforeExtract(doll).register((screen, g, x, y, tick) -> peak.beforeDraw((PaperDollScreen) screen));
		});
		ctx.waitTick();
		check(minigame(ctx) != null, "the wrap opens on their arm");
		// These are offsets from actual rendered frames. Tremor alone cannot exceed 2.4 px per axis.
		double maxTremor = Math.hypot(2.4, 2.4);
		float least = Float.POSITIVE_INFINITY, most = 0;
		for (int i = 0; i < 80 && minigame(ctx) != null; i++) {
			float[] o = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).minigame().flinchOffset());
			float d = (float) Math.hypot(o[0], o[1]);
			if (d > 0) least = Math.min(least, d);
			if (d > 7 && most <= 7) ctx.takeScreenshot("care-2-flinch");
			most = Math.max(most, d);
			if (most > 7 && least <= maxTremor) break;
			ctx.waitTick();
		}
		check(least <= maxTremor && most > 7, "a panicked patient trembles then jerks their arm away (" + least + " to " + most + " px)");
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).minigame().stopForTests());
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);

		// out cold: sneak + empty hand lifts them over the shoulder
		edit(world, b -> {
			b.conscious = 0.01f;
			b.unconscious = true;
			b.organs[Body.BRAIN] = 20;   // stays under for the pictures
		});
		ctx.waitTicks(25);
		aimAt(ctx, fid);
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		ctx.getInput().releaseKey(o -> o.keyShift);
		boolean carried = world.getServer().computeOnServer(s -> friend(s).getVehicle() == me(s));
		check(carried, "sneak + use on someone out cold lifts them");
		boolean clientCarried = ctx.computeOnClient(mc -> com.yeyito.backrooms.health.Carry.carrying(mc.player));
		check(clientCarried, "the client sees them on the shoulder");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(10);
		Qa.shot(ctx, "care-3-carry-front");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(5);
		Qa.shot(ctx, "care-4-carry-back");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(5);
		Qa.shot(ctx, "care-5-carry-first-person");
		// sneak + use again: set them down
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		ctx.getInput().releaseKey(o -> o.keyShift);
		check(world.getServer().computeOnServer(s -> friend(s).getVehicle() == null), "sneak + use again sets them down");

		// dead: a body
		world.getServer().runOnServer(s -> {
			ServerPlayer f = friend(s);
			f.getInventory().setItem(0, new ItemStack(BackroomsItems.FLASHLIGHT));
			f.getInventory().setItem(38, new ItemStack(net.minecraft.world.item.Items.LEATHER_CHESTPLATE));
			Health.kill(f, Health.HEART);
		});
		ctx.waitTicks(20);
		int bodyId = world.getServer().computeOnServer(s -> {
			for (Entity e : me(s).level().getEntities((Entity) null, me(s).getBoundingBox().inflate(8), Corpses::is)) return e.getId();
			return -1;
		});
		check(bodyId >= 0, "a death leaves a body");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(10);
		Qa.shot(ctx, "care-6-body");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(3);

		// its card: the heart stopped, CPR on the tile; Search
		aimAt(ctx, bodyId);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(3);
		Qa.shot(ctx, "care-6b-body-close");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		boolean bodyCard = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.patient() instanceof Mannequin);
		check(bodyCard, "using an empty hand on a body opens its Health tab");
		if (!bodyCard) openPatient(ctx, bodyId);
		PaperDollScreen.selectPart(BodyPart.TORSO);
		ctx.waitTicks(3);
		Qa.shot(ctx, "care-7-body-card");
		int[] search = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).sleepButtonAt());
		clickAt(ctx, search);
		ctx.waitTicks(8);
		boolean searching = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.getMenu() instanceof net.minecraft.world.inventory.ChestMenu cm
				&& !cm.getContainer().isEmpty());
		check(searching, "Search opens what the body carried");
		Qa.shot(ctx, "care-8-search");
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);

		// CPR: thirty pushes in time, two breaths
		world.getServer().runOnServer(s -> {
			for (Entity e : me(s).level().getEntities((Entity) null, me(s).getBoundingBox().inflate(8), Corpses::is)) {
				Corpses.data(e).body.adrenaline = 0;
			}
		});
		openPatient(ctx, bodyId);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).treat(BodyPart.TORSO, ItemStack.EMPTY, Treatment.CPR));
		ctx.waitTicks(3);
		check(minigame(ctx) != null, "CPR opens on the body");
		for (int i = 0; i < 30 && minigame(ctx) != null; i++) {
			int[] m = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).minigame().cprMark());
			clickAt(ctx, m);
			if (i == 17) Qa.shot(ctx, "care-9-cpr");
			ctx.waitTicks(9);
		}
		int pushes = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.minigame() != null ? s.minigame().cprBreaths() : -2);
		check(pushes == 0, "after thirty pushes it's time for breaths (" + pushes + ")");
		for (int b = 0; b < 2 && minigame(ctx) != null; b++) {
			int[] m = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).minigame().cprMark());
			move(ctx, m[0], m[1]);
			ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(16);
			if (b == 0) Qa.shot(ctx, "care-10-breath");
			ctx.waitTicks(4);
			ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(4);
		}
		// either the heart started (the body is gone, the screen closed) or the next cycle begins
		boolean back = world.getServer().computeOnServer(s -> friend(s).isAlive());
		int after = ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.minigame() != null ? s.minigame().cprBreaths() : -2);
		check(back || after == -1, "two breaths end the cycle (" + after + ")");
		if (!back) {
			ctx.setScreen(() -> null);
			world.getServer().runOnServer(s -> {
				for (Entity e : me(s).level().getEntities((Entity) null, me(s).getBoundingBox().inflate(8), Corpses::is)) Corpses.revive(e);
			});
		}
		ctx.waitTicks(20);
		check(world.getServer().computeOnServer(s -> friend(s).isAlive() && friend(s).gameMode() == GameType.SURVIVAL
				&& Health.body(friend(s)).unconscious), "brought back: alive, out cold");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(10);
		Qa.shot(ctx, "care-11-revived");
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
	}

	/** A slow renderer can sample the onset and only the tail. Revisit the peak of that actual jerk once. */
	private static final class PeakSample {
		private boolean sampled;
		private long previous;

		void beforeDraw(PaperDollScreen doll) {
			Minigame game = doll.minigame();
			if (game == null || sampled) return;
			float[] o = game.flinchOffset();
			if (Math.hypot(o[0], o[1]) > 7) {
				sampled = true;
				return;
			}
			try {
				var at = Minigame.class.getDeclaredField("flinchAt");
				var last = Minigame.class.getDeclaredField("lastMs");
				var next = Minigame.class.getDeclaredField("nextFlinch");
				at.setAccessible(true);
				last.setAccessible(true);
				next.setAccessible(true);
				long start = at.getLong(game), end = last.getLong(game);
				boolean fromOnset = start != 0 && previous == start;
				previous = end;
				long age = end - start;
				if (!fromOnset || age <= 50 || age >= 420) return;
				long peak = Util.getMillis() - 50;
				next.setLong(game, peak + (next.getLong(game) - start));
				at.setLong(game, peak);
				sampled = true;
				System.out.println("[care-qa] sampling the missed peak after a rendered age of " + age + " ms");
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		}
	}

	private static void openPatient(ClientGameTestContext ctx, int id) {
		ctx.runOnClient(mc -> PaperDollScreen.openPatient(mc.player, (LivingEntity) mc.level.getEntity(id), ItemStack.EMPTY));
		ctx.waitTicks(3);
	}

	/** Turns to look at the middle of the entity's box. */
	private static void aimAt(ClientGameTestContext ctx, int id) {
		ctx.runOnClient(mc -> {
			Entity e = mc.level.getEntity(id);
			if (e == null) return;
			var eye = mc.player.getEyePosition();
			var to = e.getBoundingBox().getCenter().subtract(eye);
			float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
			float pitch = (float) Math.toDegrees(-Math.atan2(to.y, Math.hypot(to.x, to.z)));
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.yRotO = yaw;
			mc.player.xRotO = pitch;
		});
		ctx.waitTicks(3);
	}

	private static Minigame minigame(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s ? s.minigame() : null);
	}

	private static void move(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(1);
	}

	private static void clickAt(ClientGameTestContext ctx, int[] p) {
		move(ctx, p[0], p[1]);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
	}
}
