package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.Minigame;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The health system (design/health/HEALTH.md): damage landing on parts, the card, every minigame, the view, a death. */
final class HealthQa {
	private HealthQa() {}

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

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty normal");   // peaceful zeroes mob hits
		world.getServer().runCommand("time set noon");
		ctx.waitTicks(5);

		// real damage lands on parts and drains blood; the hearts follow the blood
		world.getServer().runCommand("damage @p 8 minecraft:fall");
		ctx.waitTicks(15);
		float legs = read(world, b -> b.part(BodyPart.RIGHT_LEG).muscle + b.part(BodyPart.LEFT_LEG).muscle);
		float blood = read(world, b -> b.blood);
		if (legs >= 200) throw new AssertionError("a fall did not hurt the legs");
		if (blood >= Body.BLOOD_FULL) throw new AssertionError("a fall took no blood");
		float hearts = world.getServer().computeOnServer(server -> player(server).getHealth());
		if (Math.abs(hearts - 20 * (blood - 2.5f) / 2.5f) > 0.6f) throw new AssertionError("hearts " + hearts + " don't mirror blood " + blood);
		// a creature's aimed hit (Damage.aimed) lands where it was aimed, as the kind it asked for
		String aimed = world.getServer().computeOnServer(server -> {
			ServerPlayer p = player(server);
			var zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			zombie.setPos(p.getX() + 1, p.getY(), p.getZ());
			for (int i = 0; i < 1; i++) {   // one hit: vanilla's hurt cooldown swallows a second
				p.setInvulnerableTime(0);
				float before = Health.body(p).part(BodyPart.RIGHT_ARM).skin;
				boolean hurt = com.yeyito.backrooms.health.Damage.aimed(() -> p.hurtServer(p.level(), p.damageSources().mobAttack(zombie), 3),
						com.yeyito.backrooms.health.Damage.Kind.CUT, BodyPart.RIGHT_ARM);
				float after = Health.body(p).part(BodyPart.RIGHT_ARM).skin;
				if (after >= before) return "hit " + i + " hurt=" + hurt + " skin " + before + " -> " + after;
			}
			return null;
		});
		if (aimed != null) throw new AssertionError("an aimed hit did not land on the aimed part: " + aimed);
		world.getServer().runCommand("damage @p 5 minecraft:player_attack");
		world.getServer().runCommand("damage @p 4 minecraft:arrow");
		ctx.waitTicks(15);

		// a set of injuries to show
		body(world, b -> {
			b.blood = 3.9f;
			Part arm = b.part(BodyPart.RIGHT_ARM);
			arm.bone = Part.BROKEN;
			arm.bleed = 0.12f;
			arm.skin = 30;
			arm.muscle = 55;
			Part leg = b.part(BodyPart.LEFT_LEG);
			leg.bone = Part.DISLOCATED;
			leg.infection = 55;
			leg.skin = 40;
			Part torso = b.part(BodyPart.TORSO);
			torso.shards = 2;
			torso.bleed = 0.03f;
			b.organs[Body.LUNGS] = 64;
			b.part(BodyPart.HEAD).concussion = 3000;
			Part left = b.part(BodyPart.LEFT_ARM);
			left.tourniquet = 2000;
			left.bleed = 0.2f;
			left.dressing = 0.6f;
			left.dressAge = 1;
		});
		world.getServer().runOnServer(server -> {
			var inv = player(server).getInventory();
			for (int i = 0; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
			int i = 0;
			for (var item : new net.minecraft.world.item.Item[]{BackroomsItems.BANDAGE, BackroomsItems.SUTURE_KIT, BackroomsItems.SPLINT,
					BackroomsItems.TOURNIQUET, BackroomsItems.ANTISEPTIC, BackroomsItems.PAINKILLERS, BackroomsItems.TWEEZERS,
					BackroomsItems.BLOOD_BAG, BackroomsItems.FIRST_AID_KIT, BackroomsItems.CLOTH_SCRAP}) {
				inv.setItem(9 + i++, new ItemStack(item, item.getDefaultMaxStackSize() > 1 ? 3 : 1));
			}
			inv.setItem(9 + i, new ItemStack(Items.IRON_SWORD));
			inv.setItem(10 + i, new ItemStack(BackroomsItems.BOX_CUTTER));
		});
		ctx.waitTicks(15);
		Qa.shot(ctx, "health-0-hud");

		ctx.setScreen(() -> {
			PaperDollScreen s = new PaperDollScreen(Qa.mc().player);
			s.setTab(PaperDollScreen.Tab.HEALTH);
			return s;
		});
		PaperDollScreen.selectPart(BodyPart.RIGHT_ARM);
		ctx.waitTicks(5);
		Qa.shot(ctx, "health-1-right-arm");
		PaperDollScreen.selectPart(BodyPart.TORSO);
		Qa.shot(ctx, "health-2-torso");
		PaperDollScreen.selectPart(BodyPart.LEFT_LEG);
		Qa.shot(ctx, "health-3-left-leg");
		PaperDollScreen.selectPart(BodyPart.LEFT_ARM);
		Qa.shot(ctx, "health-4-left-arm");

		// steady hands for the minigames
		body(world, b -> {
			for (Part t : b.parts) t.acute = 0;
			b.painkillers = 12000;
		});
		ctx.waitTicks(12);

		// Wrap: carry the band over the arm and round the back where the guide points, pulling it across mid-pass
		start(ctx, BodyPart.RIGHT_ARM, new ItemStack(BackroomsItems.BANDAGE), Treatment.WRAP);
		int[] r = rect(ctx);
		move(ctx, r[0] + 30, r[1] + r[3] + 24);
		Qa.shot(ctx, "health-5a-wrap-start");
		ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		for (int i = 0; i < 16 && minigame(ctx) != null; i++) {
			int[] t = wrapTarget(ctx);
			if (i == 4) {
				move(ctx, (t[0] + r[0] + r[2] / 2) / 2, r[1] + r[3] / 3);
				Qa.shot(ctx, "health-5b-wrap-pulling");
			}
			if (i == 5) {
				move(ctx, t[0] - 10, r[1] + r[3] + 30);
				Qa.shot(ctx, "health-5c-wrap-round-back");
			}
			wrapStroke(ctx, r);
		}
		ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(8);
		float dressing = read(world, b -> b.part(BodyPart.RIGHT_ARM).dressing);
		if (dressing < 0.9f) throw new AssertionError("wrap did not dress the arm: " + dressing);

		// and round the torso, which stands: the band goes side to side
		body(world, b -> b.part(BodyPart.TORSO).bleed = 0.05f);
		ctx.waitTicks(3);
		start(ctx, BodyPart.TORSO, new ItemStack(BackroomsItems.BANDAGE), Treatment.WRAP);
		ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		r = rect(ctx);
		for (int i = 0; i < 2; i++) wrapStroke(ctx, r);
		move(ctx, r[0] + r[2] / 3, r[1] + r[3] / 2 + 16);
		Qa.shot(ctx, "health-5d-wrap-torso");
		for (int i = 0; i < 8 && minigame(ctx) != null; i++) wrapStroke(ctx, r);
		ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(8);
		if (read(world, b -> b.part(BodyPart.TORSO).dressing) < 0.9f) throw new AssertionError("wrap did not dress the torso");
		body(world, b -> b.part(BodyPart.TORSO).bleed = 0);

		// Stitch: click the points along the cut (steady hands: the broken arm alone shakes them past the 5 px a stitch allows)
		body(world, b -> {
			for (Part t : b.parts) t.acute = 0;
			b.adrenaline = 1200;
		});
		ctx.waitTicks(3);
		start(ctx, BodyPart.RIGHT_ARM, new ItemStack(BackroomsItems.SUTURE_KIT), Treatment.STITCH);
		for (int i = 0; i < 3; i++) clickAt(ctx, stitch(ctx, i));
		Qa.shot(ctx, "health-6-stitch");
		for (int i = 3; i < 5; i++) clickAt(ctx, stitch(ctx, i));
		ctx.waitTicks(8);
		if (!read(world, b -> b.part(BodyPart.RIGHT_ARM).stitched)) throw new AssertionError("stitching did not close the cut");

		// Splint: pull the break straight, lay the board along the bone, tie it on at the three marks
		start(ctx, BodyPart.RIGHT_ARM, new ItemStack(BackroomsItems.SPLINT), Treatment.SPLINT);
		int[] sp = splint(ctx);
		if (stage(ctx) != 0) throw new AssertionError("a broken arm's splint should start by pulling it straight");
		Qa.shot(ctx, "health-6a-splint-bent");
		move(ctx, sp[0] + 50, sp[1] + 18);
		ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		move(ctx, sp[0] + 50, sp[1] + 10);
		move(ctx, sp[0] + 60, sp[1] + 1);
		// Hands shake (by pain and the clock), so hold it out far along the line and keep nudging until it reads
		// straight: 100 px out, a 3-4 px shake is under the 2.5 degrees it allows.
		for (int t = 0; t < 40 && stage(ctx) == 0; t++) move(ctx, sp[0] + 100 + (t & 1), sp[1]);
		ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		if (stage(ctx) != 1) throw new AssertionError("pulling it in line did not straighten the arm: stage " + stage(ctx));
		move(ctx, sp[2] + 12, sp[3] - 3);
		Qa.shot(ctx, "health-6b-splint-board");
		clickAt(ctx, new int[]{sp[2] + 3, sp[3] + 1});
		ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		if (stage(ctx) != 2) throw new AssertionError("the board was not laid");
		sp = splint(ctx);
		for (int i = 0; i < 3; i++) {
			move(ctx, sp[4 + i], sp[7] - 12);
			ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			if (i == 2) {
				move(ctx, sp[4 + i] + 6, (sp[7] + sp[8]) / 2);
				Qa.shot(ctx, "health-6c-splint-tie");
			}
			move(ctx, sp[4 + i] + 2, sp[8] + 12);
			ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(1);
		}
		ctx.waitTicks(8);
		if (!read(world, b -> b.part(BodyPart.RIGHT_ARM).splint)) throw new AssertionError("splint not applied");
		float q = read(world, b -> b.part(BodyPart.RIGHT_ARM).splintQ);
		if (q < 0.65f) throw new AssertionError("a careful splint came out poor: " + q);
		// a knit bone keeps its splint (stiff) until it is taken off, and the splint comes back
		body(world, b -> b.part(BodyPart.RIGHT_ARM).boneHeal = 0.999f);
		ctx.waitTicks(20);
		if (read(world, b -> b.part(BodyPart.RIGHT_ARM).bone) != Part.OK || !read(world, b -> b.part(BodyPart.RIGHT_ARM).splint))
			throw new AssertionError("the splint should stay on the knit arm");
		if (read(world, b -> b.part(BodyPart.RIGHT_ARM).crooked)) throw new AssertionError("a well splinted break set crooked");
		PaperDollScreen.selectPart(BodyPart.RIGHT_ARM);
		ctx.waitTicks(3);
		Qa.shot(ctx, "health-6d-knit-splint");
		start(ctx, BodyPart.RIGHT_ARM, ItemStack.EMPTY, Treatment.UNSPLINT);
		ctx.waitTicks(8);
		if (read(world, b -> b.part(BodyPart.RIGHT_ARM).splint)) throw new AssertionError("the splint did not come off");
		int splints = world.getServer().computeOnServer(server -> player(server).getInventory().countItem(BackroomsItems.SPLINT));
		if (splints < 3) throw new AssertionError("taking the splint off did not give it back: " + splints);
		// break it again for the rest of the walk (and a crooked knit: no splint)
		body(world, b -> {
			b.part(BodyPart.RIGHT_ARM).bone = Part.BROKEN;
			b.part(BodyPart.RIGHT_ARM).boneHeal = 0.999f;
		});
		ctx.waitTicks(20);
		if (!read(world, b -> b.part(BodyPart.RIGHT_ARM).crooked)) throw new AssertionError("an unsplinted break did not set crooked");
		body(world, b -> b.part(BodyPart.RIGHT_ARM).splint = true);

		// a dressing left on goes bad, shows soiled, and comes off by hand
		body(world, b -> b.part(BodyPart.RIGHT_ARM).dressAge = com.yeyito.backrooms.health.Health.DRESSING_FRESH + 5);
		ctx.waitTicks(15);
		if (!read(world, b -> b.part(BodyPart.RIGHT_ARM).soiled())) throw new AssertionError("an old dressing should be soiled");
		float inf0 = read(world, b -> b.part(BodyPart.RIGHT_ARM).infection);
		ctx.waitTicks(60);
		if (read(world, b -> b.part(BodyPart.RIGHT_ARM).infection) <= inf0) throw new AssertionError("a soiled dressing did not breed infection");
		PaperDollScreen.selectPart(BodyPart.RIGHT_ARM);
		ctx.waitTicks(3);
		Qa.shot(ctx, "health-6e-soiled-dressing");
		start(ctx, BodyPart.RIGHT_ARM, new ItemStack(BackroomsItems.BANDAGE), Treatment.WRAP);   // refused: the old one first
		if (minigame(ctx) != null) throw new AssertionError("wrapping over a soiled dressing should be refused");
		start(ctx, BodyPart.RIGHT_ARM, ItemStack.EMPTY, Treatment.UNDRESS);
		ctx.waitTicks(8);
		if (read(world, b -> b.part(BodyPart.RIGHT_ARM).dressed())) throw new AssertionError("the dressing did not come off");
		body(world, b -> b.part(BodyPart.RIGHT_ARM).infection = 0);

		PaperDollScreen.selectPart(BodyPart.RIGHT_ARM);
		Qa.shot(ctx, "health-7-treated-arm");

		// Set the joint by hand (pain low enough)
		body(world, b -> {
			for (Part t : b.parts) t.acute = 0;
			b.painkillers = 6000;
			b.sedatives = 6000;   // the earlier hits are random; keep pain under the hand limit whatever they did
		});
		ctx.waitTicks(12);
		start(ctx, BodyPart.LEFT_LEG, ItemStack.EMPTY, Treatment.SET);
		r = rect(ctx);
		Qa.shot(ctx, "health-8-set");
		for (int i = 0; i < 10 && minigame(ctx) != null; i++) {
			r = rect(ctx);
			clickAt(ctx, new int[]{r[0] + r[2] * 5 / 12 + 30, r[1] + r[3] / 2 + 6});
		}
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);

		if (read(world, b -> b.part(BodyPart.LEFT_LEG).bone) == Part.DISLOCATED) throw new AssertionError("the joint was not set");

		// Pull a shard, too fast by hand: it tears (the joint hits hurt; let that settle)
		body(world, b -> {
			for (Part t : b.parts) t.acute = 0;
			b.part(BodyPart.LEFT_LEG).bone = Part.OK;   // a hit may have cracked it (5% each); not this test's concern
		});
		ctx.waitTicks(12);
		reopen(ctx);
		start(ctx, BodyPart.TORSO, ItemStack.EMPTY, Treatment.PULL);
		r = rect(ctx);
		int ax = r[0] + r[2] / 2, ay = r[1] + r[3] / 2;
		move(ctx, ax, ay - 12);
		ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		move(ctx, ax, ay - 16);
		move(ctx, ax, ay - 22);
		move(ctx, ax, ay - 28);
		Qa.shot(ctx, "health-9-pull");
		move(ctx, ax, ay - 60);
		ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(8);
		if (read(world, b -> b.part(BodyPart.TORSO).shards) != 1) throw new AssertionError("pulling did not take a shard out: "
				+ read(world, b -> "shards=" + b.part(BodyPart.TORSO).shards + " pain=" + b.pain()) + " game=" + minigame(ctx));

		// Saw: amputate the infected leg with the sword
		start(ctx, BodyPart.LEFT_LEG, new ItemStack(Items.IRON_SWORD), Treatment.SAW);
		r = rect(ctx);
		int sx = sawLine(ctx);
		move(ctx, sx, r[1]);
		ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		for (int i = 0; i < 8; i++) {
			move(ctx, sx, r[1] + r[3]);
			move(ctx, sx, r[1]);
		}
		Qa.shot(ctx, "health-10-saw");
		int swordStrokes = 8;
		for (int i = 0; i < 20 && minigame(ctx) != null; i++, swordStrokes++) {
			move(ctx, sx, r[1] + r[3]);
			move(ctx, sx, r[1]);
		}
		ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(8);
		if (!read(world, b -> b.part(BodyPart.LEFT_LEG).lost())) throw new AssertionError("sawing did not take the leg");

		// the box cutter cuts too, at about a third of the pace (#backrooms:amputates)
		start(ctx, BodyPart.RIGHT_ARM, new ItemStack(BackroomsItems.BOX_CUTTER), Treatment.SAW);
		if (minigame(ctx) == null) throw new AssertionError("the box cutter opened no saw minigame");
		r = rect(ctx);
		sx = sawLine(ctx);
		move(ctx, sx, r[1]);
		ctx.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		int cutterStrokes = 0;
		for (; cutterStrokes < 80 && minigame(ctx) != null; cutterStrokes++) {
			move(ctx, sx, r[1] + r[3]);
			move(ctx, sx, r[1]);
		}
		ctx.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(8);
		System.out.println("[health-qa] saw strokes: sword " + swordStrokes + ", box cutter " + cutterStrokes);
		if (!read(world, b -> b.part(BodyPart.RIGHT_ARM).lost())) throw new AssertionError("the box cutter did not take the arm (" + cutterStrokes + " strokes)");
		if (cutterStrokes < swordStrokes * 2) throw new AssertionError("the box cutter cut as fast as a sword: " + cutterStrokes + " strokes vs " + swordStrokes);
		body(world, b -> b.part(BodyPart.RIGHT_ARM).bleed = 0);
		PaperDollScreen.selectPart(BodyPart.LEFT_LEG);
		Qa.shot(ctx, "health-11-lost-leg");
		ctx.setScreen(() -> null);
		ctx.waitTicks(10);
		Qa.shot(ctx, "health-12-crawling");

		// the view: low blood, then passing out
		body(world, b -> {
			b.blood = 3.05f;
			b.part(BodyPart.HEAD).bleed = 0.1f;
			b.part(BodyPart.HEAD).concussion = 0;
			for (Part t : b.parts) t.acute = 0;
			b.adrenaline = 1800;
			b.conscious = 0.62f;
		});
		ctx.waitTicks(20);
		Qa.shot(ctx, "health-13-low-blood");
		body(world, b -> {
			b.conscious = 0.01f;
			b.organs[Body.BRAIN] = 30;
		});
		ctx.waitTicks(20);
		Qa.shot(ctx, "health-14-unconscious");

		// a death with its own cause
		body(world, b -> b.organs[Body.HEART] = 0);
		ctx.waitTicks(40);
		Qa.shot(ctx, "health-15-death");
	}

	private static void reopen(ClientGameTestContext ctx) {
		ctx.setScreen(() -> {
			PaperDollScreen s = new PaperDollScreen(Qa.mc().player);
			s.setTab(PaperDollScreen.Tab.HEALTH);
			return s;
		});
		ctx.waitTicks(3);
	}

	private static void start(ClientGameTestContext ctx, BodyPart part, ItemStack stack, int action) {
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof PaperDollScreen s) s.treat(part, stack, action);
		});
		ctx.waitTicks(3);
		boolean bodyWide = action == Treatment.TOURNIQUET || action == Treatment.DISINFECT || action == Treatment.KIT
				|| action == Treatment.UNDRESS || action == Treatment.UNSPLINT || Treatment.refusal(read(ctx, part), part, action, stack) != null;
		if (!bodyWide && minigame(ctx) == null) throw new AssertionError("no minigame for action " + action + " on " + part
				+ ": " + ctx.computeOnClient(mc -> {
					Body b = mc.player.getAttached(Health.BODY);
					return Treatment.refusal(b, part, action, stack) + " pain=" + b.pain() + " painkillers=" + b.painkillers;
				}));
	}

	private static Minigame minigame(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s ? s.minigame() : null);
	}

	private static int[] rect(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.minigame() != null ? s.minigame().limbRect() : new int[6]);
	}

	private static Body read(ClientGameTestContext ctx, BodyPart part) {
		return ctx.computeOnClient(mc -> mc.player.getAttached(Health.BODY));
	}

	private static int[] splint(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).minigame().splintPoints());
	}

	private static int stage(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.minigame() != null ? s.minigame().splintStage() : -1);
	}

	private static int[] wrapTarget(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.minigame() != null ? s.minigame().wrapTarget() : new int[2]);
	}

	/**
	 * Carries the band over the next edge: to the guide's point (10 px past the edge), then on out, a few px at a time,
	 * until the pass registers. This body's pain and panic shake the hand by up to ~10 px, so the guide's point alone
	 * sometimes falls short, and a cursor that stays put sends no more drags.
	 */
	private static void wrapStroke(ClientGameTestContext ctx, int[] r) {
		int n0 = wrapPasses(ctx);
		int[] t = wrapTarget(ctx);
		boolean acrossY = t[1] < r[1] || t[1] > r[1] + r[3];   // the band crosses the limb's top/bottom edge (else its side)
		int sign = acrossY ? (t[1] < r[1] + r[3] / 2 ? -1 : 1) : (t[0] < r[0] + r[2] / 2 ? -1 : 1);
		for (int k = 0; k < 8; k++) {
			int out = sign * 4 * k;
			move(ctx, t[0] + (acrossY ? 0 : out), t[1] + (acrossY ? out : 0));
			if (minigame(ctx) == null || wrapPasses(ctx) > n0) return;
		}
	}

	private static int wrapPasses(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.minigame() != null ? s.minigame().wrapPasses() : -1);
	}

	private static int[] stitch(ClientGameTestContext ctx, int i) {
		return ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).minigame().stitchPoint(i));
	}

	private static int sawLine(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).minigame().sawLine());
	}

	private static void move(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(1);
	}

	private static void clickAt(ClientGameTestContext ctx, int[] p) {
		move(ctx, p[0], p[1]);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}
}
