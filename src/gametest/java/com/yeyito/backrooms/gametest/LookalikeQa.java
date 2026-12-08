package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Level0Spawner;
import com.yeyito.backrooms.entity.Lookalike;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * The Lookalike in the game (BACKROOMS_QA=lookalike). In a long lit hall with a parallel side corridor behind
 * doorways, built off the spawn: it waits unnoticed, is noticed (sanity), mirrors the player (stands still with them,
 * steps aside with them, turns its head the mirrored way, crouches, swings), wears the player's skin; walking toward
 * it brings it on until the mirror breaks and it walks out of sight; ignoring it brings the next sighting a band
 * nearer; behind you it follows in step, stops when you stop, breathes, then grabs (survivable, blind, sanity); a look
 * during the breath catches it; your blows come back at half; killed by a player it drops the Noclip Compass. Then
 * natural spawning: only in DEAD/OLD regions and only for survival players, at the far band, lit, in the player's line
 * of sight but off their screen; the measured placement rate goes into the rarity arithmetic.
 */
final class LookalikeQa {
	private LookalikeQa() {}

	private record S(double x, double y, double z, Lookalike.Phase phase, int stage, int sightings, int broken, int ignored,
			int grabs, int blows, int steps, float headYaw, boolean crouch, float hp, double gap, boolean visible) {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		boolean wasCreative = world.getServer().computeOnServer(s -> player(s).isCreative());
		String difficulty = world.getServer().computeOnServer(s -> s.getWorldData().getDifficulty().getSerializedName());
		com.yeyito.backrooms.health.Body bodyIn = world.getServer().computeOnServer(s -> Health.body(player(s)).copy());
		float sanityIn = world.getServer().computeOnServer(s -> Vitals.sanity(player(s)));
		cmd(world, "gamerule spawn_mobs false");
		cmd(world, "difficulty normal");
		clear(ctx, world);

		// a hall 96 x 5 (interior x0+1..x0+96, z0+1..z0+5), lit; a parallel corridor z0+7..z0+9 behind 2-wide doorways
		// every 8 blocks in the hall's south wall: somewhere out of sight is always a few steps away
		int x0 = spawn[0] + 260, z0 = spawn[1] - 260;
		int y = Level0Layout.FLOOR_Y + 1;
		Level0Qa.tp(ctx, world, x0 + 4.5, z0 + 3.5, 90, 0);
		cmd(world, "fill " + x0 + " 0 " + z0 + " " + (x0 + 97) + " 0 " + (z0 + 10) + " backrooms:moist_carpet");
		cmd(world, "fill " + x0 + " 1 " + z0 + " " + (x0 + 97) + " 1 " + (z0 + 10) + " backrooms:wallpaper_baseboard");
		cmd(world, "fill " + x0 + " 2 " + z0 + " " + (x0 + 97) + " 3 " + (z0 + 10) + " backrooms:wallpaper");
		cmd(world, "fill " + (x0 + 1) + " 1 " + (z0 + 1) + " " + (x0 + 96) + " 3 " + (z0 + 5) + " air");
		cmd(world, "fill " + (x0 + 1) + " 1 " + (z0 + 7) + " " + (x0 + 96) + " 3 " + (z0 + 9) + " air");
		for (int d = 6; d <= 94; d += 8) cmd(world, "fill " + (x0 + d) + " 1 " + (z0 + 6) + " " + (x0 + d + 1) + " 3 " + (z0 + 6) + " air");
		cmd(world, "fill " + x0 + " 4 " + z0 + " " + (x0 + 97) + " 4 " + (z0 + 10) + " backrooms:ceiling_tile");
		for (int i = 0; i < 24; i++) {
			cmd(world, "setblock " + (x0 + 3 + i * 4) + " 4 " + (z0 + 3) + " backrooms:fluorescent_light");
			cmd(world, "setblock " + (x0 + 3 + i * 4) + " 4 " + (z0 + 8) + " backrooms:fluorescent_light");
		}
		cmd(world, "kill @e[type=item]");
		cmd(world, "gamemode survival @p");
		ctx.waitTicks(20);

		// ---- 0. up close: drawn on the client in the player's skin, mirrored ----
		Level0Qa.tp(ctx, world, x0 + 4.5, z0 + 3.5, -90, 0);
		summon(world, x0 + 9.5, y, z0 + 3.5);
		ctx.waitTicks(20);
		look(ctx, world, x0 + 9.5, 1.5, z0 + 3.5);
		ctx.waitTicks(10);
		String drawn = ctx.computeOnClient(mc -> {
			Lookalike l = clientOne(mc);
			return l == null ? "not on the client" : l.phase() + " drawn " + l.drawn() + " at " + fmt(l.getX() - mc.player.getX()) + " " + fmt(l.getY() - mc.player.getY());
		});
		ClickQa.check(drawn.contains("drawn true"), "lookalike: drawn on the client (" + drawn + ")");
		hud(ctx, false);
		Qa.shot(ctx, "lookalike-0-close");
		hud(ctx, true);
		clear(ctx, world);

		// ---- 1. waits, unnoticed, while the player looks away ----
		Level0Qa.tp(ctx, world, x0 + 4.5, z0 + 3.5, 90, 0);
		float sanity0 = sanity(world);
		summon(world, x0 + 34.5, y, z0 + 3.5);
		ctx.waitTicks(30);
		S a = state(world);
		ClickQa.check(a != null && a.phase() == Lookalike.Phase.POSTED && a.sightings() == 0,
				"lookalike: stands unnoticed while the player looks away (" + (a == null ? "none" : a.phase()) + ")");

		// ---- 2. noticed: a sighting, sanity, the mirror starts; it wears the player's skin ----
		look(ctx, world, x0 + 34.5, 1.6, z0 + 3.5);
		S b = poll(ctx, world, 20, s -> s.phase() == Lookalike.Phase.MIRROR);
		float sanity1 = sanity(world);
		ClickQa.check(b != null && b.sightings() == 1, "lookalike: noticed when looked at (" + (b == null ? "never" : b.phase() + ", sightings " + b.sightings()) + ")");
		ClickQa.check(sanity0 - sanity1 > Lookalike.SANITY_SIGHTING - 0.01 && sanity0 - sanity1 < Lookalike.SANITY_SIGHTING + 0.02,
				"lookalike: a sighting costs sanity (" + String.format("%.3f -> %.3f", sanity0, sanity1) + ")");
		boolean skin = ctx.computeOnClient(mc -> {
			Lookalike l = clientOne(mc);
			if (l == null || mc.player == null) return false;
			var r = mc.getEntityRenderDispatcher().getRenderer(l);
			var st = r.createRenderState(l, 1.0F);
			return st instanceof com.yeyito.backrooms.client.entity.lookalike.LookalikeRenderer.State ls
					&& ls.skin.equals(mc.player.getSkin().body().texturePath());
		});
		ClickQa.check(skin, "lookalike: wears the player's own skin");

		// ---- 3. still while the player is still ----
		S c0 = state(world);
		ctx.waitTicks(30);
		S c1 = state(world);
		ClickQa.check(c1.phase() == Lookalike.Phase.MIRROR && dist(c0, c1) < 0.05, "lookalike: stands still while the player stands still (moved " + fmt(dist(c0, c1)) + ")");

		// ---- 4. steps aside with the player ----
		Vec3 p0 = playerPos(world);
		ctx.getInput().holdKey(o -> o.keyLeft);
		ctx.waitTicks(8);
		ctx.getInput().releaseKey(o -> o.keyLeft);
		ctx.waitTicks(15);
		Vec3 p1 = playerPos(world);
		S c2 = state(world);
		double pdz = p1.z - p0.z, ldz = c2.z() - c1.z(), ldx = c2.x() - c1.x();
		ClickQa.check(Math.abs(pdz) > 0.5 && Math.abs(ldz - pdz) < 0.35 && Math.abs(ldx) < 0.35,
				"lookalike: steps aside the same way the player does (player " + fmt(pdz) + " in z, it " + fmt(ldz) + " in z, " + fmt(ldx) + " in x)");

		// ---- 5. turns its head the mirrored way ----
		world.getServer().runCommand("execute in backrooms:level_0 as @p at @s run tp @s ~ ~ ~ ~25 ~");
		ctx.waitTicks(4);
		float pyaw = world.getServer().computeOnServer(s -> player(s).getYHeadRot());
		S c3 = state(world);
		float err = Mth.wrapDegrees(c3.headYaw() + pyaw);
		ClickQa.check(Math.abs(err) < 4, "lookalike: turns its head as the player's reflection would (player " + fmt(pyaw) + "°, it " + fmt(c3.headYaw()) + "°)");
		look(ctx, world, c3.x(), 1.6, c3.z());

		// ---- 6. crouches and swings with the player ----
		ctx.getInput().holdKey(o -> o.keyShift);
		S cr = poll(ctx, world, 20, S::crouch);
		ctx.waitTicks(3);
		boolean crouchAnim = ctx.computeOnClient(mc -> clientOne(mc) != null && clientOne(mc).crouchAnimationState.isStarted());
		hud(ctx, false);
		Qa.shot(ctx, "lookalike-1-crouch");
		hud(ctx, true);
		ctx.getInput().releaseKey(o -> o.keyShift);
		ctx.waitTicks(10);
		ClickQa.check(cr != null && crouchAnim && !state(world).crouch(), "lookalike: crouches when the player crouches, stands when they stand");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		boolean swung = false;
		for (int t = 0; t < 15 && !swung; t++) {
			ctx.waitTicks(1);
			swung = ctx.computeOnClient(mc -> clientOne(mc) != null && clientOne(mc).swingAnimationState.isStarted());
		}
		ClickQa.check(swung, "lookalike: swings when the player swings");

		// ---- 7. walk toward it: it comes too, then the mirror breaks and it walks out of sight ----
		S d0 = state(world);
		Vec3 pw0 = playerPos(world);
		look(ctx, world, d0.x(), 1.6, d0.z());
		ctx.getInput().holdKey(o -> o.keyUp);
		S broke = null, before = d0;
		for (int t = 0; t < 200 && broke == null; t++) {
			ctx.waitTicks(1);
			S s = state(world);
			if (s == null) break;
			if (s.phase() == Lookalike.Phase.LEAVING) broke = s;
			else before = s;
		}
		ctx.getInput().releaseKey(o -> o.keyUp);
		Vec3 pw1 = playerPos(world);
		double came = d0.x() - before.x(), walked = pw1.x - pw0.x;
		ClickQa.check(walked > 2 && came > walked * 0.6, "lookalike: walks toward the player as they walk toward it (player " + fmt(walked) + ", it " + fmt(came) + ")");
		ClickQa.check(broke != null && broke.gap() < d0.gap() * 0.62, "lookalike: breaks the mirror as the gap closes (gap " + fmt(d0.gap()) + " -> " + (broke == null ? "never" : fmt(broke.gap())) + ")");
		S last = broke, gone = null;
		for (int t = 0; t < 300 && broke != null && gone == null; t++) {
			ctx.waitTicks(1);
			S s = state(world);
			if (s == null) break;
			if (t % 4 == 0 && s.phase() == Lookalike.Phase.LEAVING) look(ctx, world, s.x(), 1.6, s.z());
			if (t == 12) {
				hud(ctx, false);
				Qa.shot(ctx, "lookalike-2-leaving");
				hud(ctx, true);
			}
			if (s.phase() == Lookalike.Phase.AWAY) gone = s;
			else last = s;
		}
		ClickQa.check(gone != null && last != null && !last.visible(), "lookalike: walks out of the player's sight, then is gone (last seen at z " + (last == null ? "?" : fmt(last.z() - z0)) + ", visible " + (last != null && last.visible()) + ")");
		ClickQa.check(gone != null && gone.broken() == 1 && gone.stage() == 0, "lookalike: walking toward it pushes it back (stage " + (gone == null ? "?" : gone.stage()) + ")");
		ClickQa.check(gone != null && invisibleOnClient(ctx), "lookalike: isn't drawn while away");

		// ---- 8. ignore it: it goes when you look away and comes back a band nearer ----
		Level0Qa.tp(ctx, world, x0 + 2.5, z0 + 3.5, 90, 0);
		serverDo(world, l -> l.qaNext(0));
		S post0 = poll(ctx, world, 200, s -> s.phase() == Lookalike.Phase.POSTED);
		ClickQa.check(post0 != null && post0.gap() >= Lookalike.BANDS[0][0] - 0.8 && post0.gap() <= Lookalike.BANDS[0][1] + 0.8 && post0.visible(),
				"lookalike: a far sighting stands 26-36 blocks off in the player's line of sight (" + (post0 == null ? "none" : fmt(post0.gap())) + ")");
		if (post0 != null) look(ctx, world, post0.x(), 1.6, post0.z());
		S seen0 = poll(ctx, world, 20, s -> s.phase() == Lookalike.Phase.MIRROR);
		int t0 = ctx.computeOnClient(mc -> clientOne(mc) == null ? -1 : clientOne(mc).tickCount);
		ctx.waitTicks(10);
		String srv = world.getServer().computeOnServer(s -> {
			Lookalike l = one(s);
			return l == null ? "none" : "server id " + l.getId() + " " + l.phase() + " " + fmt(l.getX()) + "," + fmt(l.getZ());
		});
		String farDrawn = ctx.computeOnClient(mc -> {
			Lookalike l = clientOne(mc);
			int n = 0;
			for (var e : mc.level.entitiesForRendering()) if (e instanceof Lookalike) n++;
			return l == null ? "not on the client" : l.phase() + " drawn " + l.drawn() + " " + fmt(l.distanceTo(mc.player)) + " blocks; client id "
					+ l.getId() + " of " + n + " at " + fmt(l.getX()) + "," + fmt(l.getZ()) + " ticks " + t0 + "->" + l.tickCount + " ticking " + mc.level.isTickingEntity(l);
		}) + "; " + srv;
		ClickQa.check(farDrawn.contains("drawn true"), "lookalike: a far sighting is drawn (" + farDrawn + ")");
		hud(ctx, false);
		Qa.shot(ctx, "lookalike-3-far");
		hud(ctx, true);
		face(ctx, world, 90);
		S ign = poll(ctx, world, 60, s -> s.phase() == Lookalike.Phase.AWAY);
		ClickQa.check(seen0 != null && ign != null && ign.stage() == 1 && ign.ignored() == 1,
				"lookalike: looking away and leaving it brings it a band nearer (stage " + (ign == null ? "?" : ign.stage()) + ")");
		String bands = "";
		boolean bandsOk = true;
		for (int st = 1; st < Lookalike.BEHIND_STAGE; st++) {
			final int stage = st;
			serverDo(world, l -> l.qaNext(stage));
			S ps = poll(ctx, world, 200, s -> s.phase() == Lookalike.Phase.POSTED);
			boolean ok = ps != null && ps.gap() >= Lookalike.BANDS[st][0] - 0.8 && ps.gap() <= Lookalike.BANDS[st][1] + 0.8 && ps.visible()
					&& !onScreenNow(world);
			bandsOk &= ok;
			bands += (bands.isEmpty() ? "" : ", ") + (ps == null ? "none" : fmt(ps.gap()));
		}
		ClickQa.check(bandsOk, "lookalike: each nearer sighting stands in its band, in line of sight, off screen (" + bands + ")");
		if (ign != null) {
			// a near sighting from in front, for the record
			S near = state(world);
			if (near != null) {
				look(ctx, world, near.x(), 1.6, near.z());
				ctx.waitTicks(5);
				hud(ctx, false);
				Qa.shot(ctx, "lookalike-4-near");
				hud(ctx, true);
			}
		}
		clear(ctx, world);

		// ---- 9. behind: in step with the player, still when they stop, breath, then the grab ----
		heal(ctx, world);
		setSanity(world, 0.9F);
		Level0Qa.tp(ctx, world, x0 + 16.5, z0 + 3.5, -90, 0);
		summon(world, x0 + 50.5, y, z0 + 3.5);
		ctx.waitTicks(5);
		serverDo(world, l -> l.qaNext(Lookalike.BEHIND_STAGE));
		S bh = poll(ctx, world, 200, s -> s.phase() == Lookalike.Phase.BEHIND);
		ClickQa.check(bh != null && bh.x() < x0 + 16.5 && bh.gap() > 8.5 && bh.gap() < 14.6,
				"lookalike: after four ignored sightings it is behind the player, 9-14 blocks back (" + (bh == null ? "none" : fmt(bh.gap())) + ")");
		float hpBefore = hp(world);
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.waitTicks(40);
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.waitTicks(6);
		S st0 = state(world);
		ctx.waitTicks(30);
		S st1 = state(world);
		ClickQa.check(st0 != null && st1 != null && st0.steps() > 0 && dist(bh, st0) > 3 && dist(st0, st1) < 0.15,
				"lookalike: follows in step with footsteps and stops when the player stops (" + (st0 == null ? "?" : st0.steps() + " steps, came " + fmt(dist(bh, st0)) + ", then " + fmt(dist(st0, st1)) + " while still") + ")");
		ctx.getInput().holdKey(o -> o.keyUp);
		S gr = poll(ctx, world, 400, s -> s.phase() == Lookalike.Phase.GRAB);
		ctx.getInput().releaseKey(o -> o.keyUp);
		float sanityG0 = sanity(world);
		ClickQa.check(gr != null && gr.gap() < 2.0, "lookalike: catches up with a player who walks on without looking back (" + (gr == null ? "never" : "gap " + fmt(gr.gap())) + ")");
		int[] grabTick = {-1};
		boolean gone2 = false;
		for (int t = 0; t < 120 && !gone2; t++) {
			ctx.waitTicks(1);
			S s = state(world);
			if (s == null) gone2 = true;
			else if (s.grabs() > 0 && grabTick[0] < 0) {
				grabTick[0] = t;
				hud(ctx, false);
				Qa.shot(ctx, "lookalike-5-grab");
				hud(ctx, true);
			}
		}
		float hpAfter = hp(world);
		boolean blind = world.getServer().computeOnServer(s -> player(s).hasEffect(MobEffects.BLINDNESS));
		float sanityG1 = sanity(world);
		ClickQa.check(grabTick[0] >= Lookalike.WINDUP - 3, "lookalike: a breath first, the grab " + grabTick[0] + " ticks later");
		ClickQa.check(hpAfter < hpBefore && hpAfter > 10, "lookalike: the grab hurts but doesn't come near killing (health " + fmt(hpBefore) + " -> " + fmt(hpAfter) + ")");
		ClickQa.check(sanityG0 - sanityG1 > Lookalike.SANITY_GRAB - 0.02, "lookalike: the grab costs a lot of sanity (" + String.format("%.3f -> %.3f", sanityG0, sanityG1) + ")");
		ClickQa.check(gone2, "lookalike: gone after the grab, the encounter over (blind " + blind + ")");

		// ---- 10. a look during the breath catches it; close, it stays caught; your blows come back at half ----
		heal(ctx, world);
		ctx.waitTicks(40);
		Level0Qa.tp(ctx, world, x0 + 16.5, z0 + 3.5, -90, 0);
		summon(world, x0 + 50.5, y, z0 + 3.5);
		ctx.waitTicks(5);
		serverDo(world, l -> l.qaNext(Lookalike.BEHIND_STAGE));
		poll(ctx, world, 200, s -> s.phase() == Lookalike.Phase.BEHIND);
		ctx.getInput().holdKey(o -> o.keyUp);
		S gr2 = poll(ctx, world, 500, s -> s.phase() == Lookalike.Phase.GRAB);
		ctx.getInput().releaseKey(o -> o.keyUp);
		if (gr2 != null) look(ctx, world, gr2.x(), 1.5, gr2.z());
		S caught = poll(ctx, world, 10, s -> s.phase() == Lookalike.Phase.MIRROR);
		ctx.waitTicks(Lookalike.WINDUP + 5);
		S held = state(world);
		ClickQa.check(caught != null && held != null && held.grabs() == 0 && held.phase() == Lookalike.Phase.MIRROR,
				"lookalike: turning round during the breath catches it, no grab (" + (held == null ? "gone" : held.phase() + ", grabs " + held.grabs()) + ")");
		hud(ctx, false);
		Qa.shot(ctx, "lookalike-6-caught");
		hud(ctx, true);
		heal(ctx, world);
		ctx.waitTicks(30);
		float hp0 = hp(world);
		world.getServer().computeOnServer(s -> {
			Lookalike l = one(s);
			ServerPlayer p = player(s);
			if (l != null) l.hurtServer((ServerLevel) l.level(), p.damageSources().playerAttack(p), 4.0F);
			return null;
		});
		ctx.waitTicks(3);
		float hp1 = hp(world);
		S hit = state(world);
		ClickQa.check(hit != null && hit.blows() == 1 && hp0 - hp1 > 0.3 && hp0 - hp1 < 4.5,
				"lookalike: a 4-point hit on it comes back as a 2-point blow (player " + fmt(hp0) + " -> " + fmt(hp1) + ", it " + (hit == null ? "?" : fmt(hit.hp())) + ")");
		ClickQa.check(hit != null && hit.phase() == Lookalike.Phase.MIRROR, "lookalike: caught close, a hit doesn't drive it off");
		heal(ctx, world);
		ctx.waitTicks(30);
		int compassBefore = world.getServer().computeOnServer(s -> player(s).getInventory().countItem(BackroomsItems.NOCLIP_COMPASS));
		String killed = world.getServer().computeOnServer(s -> {
			Lookalike l = one(s);
			ServerPlayer p = player(s);
			if (l == null) return "none to kill";
			l.hurtServer((ServerLevel) l.level(), p.damageSources().playerAttack(p), 20.0F);
			return l.getRemovalReason() + " dying " + l.isDeadOrDying() + " by " + (l.getLastHurtByPlayer() == null ? "nobody" : "player")
					+ " invulnerable " + l.isInvulnerable() + " phase " + l.phase() + " mob_drops " + ((ServerLevel) l.level()).getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_DROPS);
		});
		ctx.waitTicks(40);
		String near = world.getServer().computeOnServer(s -> {
			StringBuilder nb = new StringBuilder();
			for (ItemEntity it : s.getLevel(Level0.LEVEL).getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(32)))
				nb.append(it.getItem().getItem()).append(' ');
			return nb.toString();
		});
		boolean compass = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			// it dies where it stood, often well down the hall (the mirror point), so look as far as the report does
			for (ItemEntity it : s.getLevel(Level0.LEVEL).getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(32)))
				if (it.getItem().is(BackroomsItems.NOCLIP_COMPASS)) return true;
			return p.getInventory().countItem(BackroomsItems.NOCLIP_COMPASS) > compassBefore; // walked over and picked up
		});
		boolean alive = world.getServer().computeOnServer(s -> player(s).isAlive());
		S after = state(world);
		ClickQa.check(compass && alive && after == null, "lookalike: killed by the player it drops the Noclip Compass, and the player lives (compass "
				+ compass + ", alive " + alive + ", health " + fmt(hp(world)) + ", it " + (after == null ? "dead" : after.phase() + " " + fmt(after.hp())) + "; " + killed + "; items near: " + near + ")");
		cmd(world, "kill @e[type=item]");

		// ---- 11. natural spawning: DEAD and OLD regions only, survival only, the far band ----
		clear(ctx, world);
		heal(ctx, world);
		Level0Spawner.Rule rule = Level0Spawner.rules().stream().filter(r -> r.type() == BackroomsEntities.LOOKALIKE).findFirst().orElse(null);
		ClickQa.check(rule != null && rule.cap() == 1 && rule.period() == Lookalike.PERIOD, "lookalike: has a natural-spawn rule, one at a time, a try every 60 s");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		boolean plainRefused = world.getServer().computeOnServer(s -> {
			ServerLevel l = s.getLevel(Level0.LEVEL);
			for (int i = 0; i < 10; i++) if (Lookalike.spawnFor(l, player(s), l.getRandom()) != null) return false;
			return true;
		});
		ClickQa.check(plainRefused, "lookalike: never at the spawn (a PLAIN region)");
		// how much of Level 0 is quiet (DEAD/OLD), within 300 and 800 blocks of the spawn: the rarity arithmetic's share
		Level0Layout lay = new Level0Layout(seed);
		int[] in = new int[2], all = new int[2];
		for (int dx = -800; dx <= 800; dx += 8) {
			for (int dz = -800; dz <= 800; dz += 8) {
				double r = Math.hypot(dx, dz);
				if (r > 800) continue;
				Level0Layout.Region g = lay.region(spawn[0] + dx, spawn[1] + dz);
				boolean q = g == Level0Layout.Region.DEAD || g == Level0Layout.Region.OLD;
				for (int k = 0; k < 2; k++) if (r <= (k == 0 ? 300 : 800)) { all[k]++; if (q) in[k]++; }
			}
		}
		ClickQa.check(in[1] > 0, "lookalike: DEAD/OLD share of Level 0: " + (in[0] * 100 / all[0]) + "% within 300 blocks, " + (in[1] * 100 / all[1]) + "% within 800");
		List<int[]> quiet = quietSpots(seed, spawn, 10);
		ClickQa.check(quiet.size() >= 6, "lookalike: found " + quiet.size() + " spots in DEAD/OLD regions to test");
		int tries = 0, placed = 0, good = 0;
		String bad = "";
		for (int[] q : quiet) {
			Level0Qa.tp(ctx, world, q[0] + 0.5, q[1] + 0.5, (float) (q[0] * 37 % 360), 0);
			ctx.waitTicks(10);
			for (int k = 0; k < 3; k++) {
				tries++;
				final int kk = k;
				String r = world.getServer().computeOnServer(s -> {
					ServerLevel l = s.getLevel(Level0.LEVEL);
					ServerPlayer p = player(s);
					p.setYRot(p.getYRot() + kk * 120);
					p.setYHeadRot(p.getYRot());
					BlockPos c = Lookalike.findPost(l, p, Lookalike.BANDS[0][0], Lookalike.BANDS[0][1], l.getRandom());
					if (c == null) return "none";
					return postOk(l, p, c, Lookalike.BANDS[0]);
				});
				if (!r.equals("none")) placed++;
				if (r.equals("ok")) good++;
				else if (!r.equals("none")) bad = r;
			}
		}
		ClickQa.check(placed > 0 && good == placed, "lookalike: far sightlines stand 26-36 blocks off, lit, in line of sight, off screen (" + good + "/" + placed + (bad.isEmpty() ? "" : "; " + bad) + ")");
		ClickQa.check(tries > 0, "lookalike: a far sightline is there on " + placed + " of " + tries + " looks round in DEAD/OLD regions (" + (tries == 0 ? 0 : placed * 100 / tries) + "%)");
		if (!quiet.isEmpty()) {
			int[] q = quiet.get(0);
			Level0Qa.tp(ctx, world, q[0] + 0.5, q[1] + 0.5, 0, 0);
			cmd(world, "gamemode creative @p");
			boolean creativeRefused = world.getServer().computeOnServer(s -> {
				ServerLevel l = s.getLevel(Level0.LEVEL);
				for (int i = 0; i < 6; i++) if (Lookalike.spawnFor(l, player(s), l.getRandom()) != null) return false;
				return true;
			});
			ClickQa.check(creativeRefused, "lookalike: never for a creative player");
			cmd(world, "gamemode survival @p");
			boolean ruled = false;
			for (int i = 0; i < 400 && !ruled && rule != null; i++) {
				ruled = world.getServer().computeOnServer(s -> {
					ServerLevel l = s.getLevel(Level0.LEVEL);
					return rule.trySpawn(l, player(s), l.getRandom());
				});
			}
			S st = state(world);
			ClickQa.check(ruled && st != null && st.phase() == Lookalike.Phase.AWAY, "lookalike: the spawn rule starts an encounter, away at first");
			// the first sighting comes by itself once a sightline is there (the player turns round now and then)
			S first = null;
			for (int t = 0; t < 1200 && first == null; t += 20) {
				first = poll(ctx, world, 20, x -> x.phase() == Lookalike.Phase.POSTED);
				if (first == null) face(ctx, world, (t * 7) % 360);
			}
			String fr = first == null ? "none" : world.getServer().computeOnServer(s -> {
				Lookalike l = one(s);
				return l == null ? "gone" : postOk(s.getLevel(Level0.LEVEL), player(s), l.blockPosition(), Lookalike.BANDS[0]);
			});
			ClickQa.check("ok".equals(fr), "lookalike: its first sighting stands at the far band, lit, in sight but off screen (" + fr + ")");
			if (first != null) {
				look(ctx, world, first.x(), 1.6, first.z());
				poll(ctx, world, 20, x -> x.phase() == Lookalike.Phase.MIRROR);
				ctx.waitTicks(8);
				hud(ctx, false);
				Qa.shot(ctx, "lookalike-7-natural");
				hud(ctx, true);
			}
		}

		// ---- 12. the Codex entry: met by now, its portrait and grid icon in the player's own skin ----
		clear(ctx, world);
		boolean met = ctx.computeOnClient(mc -> com.yeyito.backrooms.client.inventory.ClientCodex.found().contains("entities/lookalike"));
		ClickQa.check(met, "lookalike: meeting it adds it to the Codex");
		ctx.runOnClient(mc -> com.yeyito.backrooms.client.inventory.PaperDollScreen.openCodex(mc.player, "entities/lookalike"));
		ctx.waitTicks(5);
		String sel = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.yeyito.backrooms.client.inventory.PaperDollScreen d ? d.codexSelected() : null);
		ClickQa.check("entities/lookalike".equals(sel), "lookalike: its Codex entry opens (" + sel + ")");
		Qa.shot(ctx, "lookalike-8-codex");
		ctx.setScreen(() -> null);

		cmd(world, "gamemode " + (wasCreative ? "creative" : "survival") + " @p");
		cmd(world, "difficulty " + difficulty);
		world.getServer().computeOnServer(s -> {
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				p.setAttached(Health.BODY, bodyIn.copy());
				p.setHealth(p.getMaxHealth());
				p.removeEffect(MobEffects.BLINDNESS);
				Vitals.setSanity(p, sanityIn);
			}
			return null;
		});
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
	}

	/** Room-interior columns in DEAD or OLD regions (well inside, weight > 0.5), spread out, nearest the spawn first. */
	private static List<int[]> quietSpots(long seed, int[] spawn, int want) {
		Level0Layout l = new Level0Layout(seed);
		List<int[]> out = new ArrayList<>();
		for (int r = 120; r < 1200 && out.size() < want; r += 24) {
			for (int a = 0; a < 16 && out.size() < want; a++) {
				int x = spawn[0] + (int) (Math.cos(a * Math.PI / 8) * r), z = spawn[1] + (int) (Math.sin(a * Math.PI / 8) * r);
				Level0Layout.Region g = l.region(x, z);
				if ((g != Level0Layout.Region.DEAD && g != Level0Layout.Region.OLD) || l.regionWeight(x, z) < 0.5) continue;
				if (l.wall(x, z) || l.room(x, z) == null) continue;
				boolean far = true;
				for (int[] o : out) far &= Math.hypot(o[0] - x, o[1] - z) > 60;
				if (far) out.add(new int[] {x, z});
			}
		}
		return out;
	}

	/** "ok" if cell C is a fair sighting for player P in BAND: in the band, seen, off screen, lit; else what's wrong. */
	private static String postOk(ServerLevel l, ServerPlayer p, BlockPos c, double[] band) {
		double dd = Math.hypot(c.getX() + 0.5 - p.getX(), c.getZ() + 0.5 - p.getZ());
		boolean seen = Lookalike.seen(p, c);
		Vec3 to = new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5).subtract(p.getEyePosition()).normalize();
		boolean off = to.dot(p.getLookAngle()) < 0.35;
		int light = l.getBrightness(LightLayer.BLOCK, c.above());
		boolean ok = dd >= band[0] - 0.8 && dd <= band[1] + 0.8 && seen && off && light >= 6;
		return ok ? "ok" : "dist " + String.format("%.1f", dd) + " seen " + seen + " off " + off + " light " + light;
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static Lookalike one(net.minecraft.server.MinecraftServer s) {
		var list = s.getLevel(Level0.LEVEL).getEntities(BackroomsEntities.LOOKALIKE, e -> e.isAlive());
		return list.isEmpty() ? null : list.get(0);
	}

	private static Lookalike clientOne(net.minecraft.client.Minecraft mc) {
		if (mc.level == null) return null;
		for (var e : mc.level.entitiesForRendering()) if (e instanceof Lookalike l && l.isAlive()) return l;
		return null;
	}

	private static boolean invisibleOnClient(ClientGameTestContext ctx) {
		ctx.waitTicks(3);
		return ctx.computeOnClient(mc -> {
			Lookalike l = clientOne(mc);
			return l == null || !l.drawn();
		});
	}

	private static void serverDo(TestSingleplayerContext world, java.util.function.Consumer<Lookalike> f) {
		world.getServer().computeOnServer(s -> {
			Lookalike l = one(s);
			if (l != null) f.accept(l);
			return null;
		});
	}

	private static boolean onScreenNow(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			Lookalike l = one(s);
			ServerPlayer p = player(s);
			if (l == null) return false;
			Vec3 to = l.position().add(0, 1, 0).subtract(p.getEyePosition()).normalize();
			return to.dot(p.getLookAngle()) > 0.34;
		});
	}

	private static S state(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> {
			Lookalike l = one(s);
			if (l == null) return null;
			ServerPlayer p = player(s);
			double gap = Math.sqrt(l.distanceToSqr(p.getX(), l.getY(), p.getZ()));
			return new S(l.getX(), l.getY(), l.getZ(), l.phase(), l.stage(), l.sightings, l.broken, l.ignored, l.grabs, l.blows, l.steps,
					l.getYHeadRot(), l.isCrouchingLikeOwner(), l.getHealth(), gap, Lookalike.seen(p, l.blockPosition()));
		});
	}

	private static S poll(ClientGameTestContext ctx, TestSingleplayerContext world, int ticks, java.util.function.Predicate<S> until) {
		for (int t = 0; t < ticks; t++) {
			S s = state(world);
			if (s != null && until.test(s)) return s;
			ctx.waitTicks(1);
		}
		S s = state(world);
		return s != null && until.test(s) ? s : null;
	}

	private static Vec3 playerPos(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> player(s).position());
	}

	private static float sanity(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> Vitals.sanity(player(s)));
	}

	private static void setSanity(TestSingleplayerContext world, float v) {
		world.getServer().computeOnServer(s -> {
			Vitals.setSanity(player(s), v);
			return null;
		});
	}

	private static float hp(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(s -> player(s).getHealth());
	}

	private static void clear(ClientGameTestContext ctx, TestSingleplayerContext world) {
		cmd(world, "kill @e[type=backrooms:lookalike]");
		ctx.waitTicks(30);
	}

	private static void cmd(TestSingleplayerContext world, String c) {
		world.getServer().runCommand("execute in backrooms:level_0 run " + c);
	}

	private static void summon(TestSingleplayerContext world, double x, double y, double z) {
		cmd(world, "summon backrooms:lookalike " + x + " " + y + " " + z);
	}

	private static void look(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double y, double z) {
		world.getServer().runCommand("execute in backrooms:level_0 as @p at @s run tp @s ~ ~ ~ facing " + x + " " + y + " " + z);
		ctx.waitTicks(1);
	}

	private static void face(ClientGameTestContext ctx, TestSingleplayerContext world, float yaw) {
		world.getServer().runCommand("execute in backrooms:level_0 as @p at @s run tp @s ~ ~ ~ " + yaw + " 0");
		ctx.waitTicks(1);
	}

	private static void heal(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("effect give @p minecraft:instant_health 1 4 true");
		ctx.waitTicks(15);
	}

	private static void hud(ClientGameTestContext ctx, boolean show) {
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden() == show) mc.gui.hud.toggle(); });
	}

	private static double dist(S a, S b) {
		return a == null || b == null ? Double.NaN : Math.hypot(a.x() - b.x(), a.z() - b.z());
	}

	private static String fmt(double v) {
		return String.format("%.2f", v);
	}
}
