package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Tenant;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Tenant's behaviour read off the server (moved from TenantQa sections 1-5, which keep their pictures): frozen
 * while watched, moving once unwatched, frozen again on the next look; closing in at about 5 blocks/s, winding up,
 * striking the torso or an arm without killing; a look during the wind-up cancels the strike. In a lit corridor built
 * well off the spawn, with its own environment so no other test's player is near to watch it.
 */
public class TenantTests {
	private record S(double x, double z, boolean watched, int windups, int strikes) {}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 1200)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.level0(helper);
		int[] spawn = Level0.spawnColumn(Headless.seed(helper));
		int x0 = spawn[0] + 200, z0 = spawn[1] + 200, y = Level0Layout.FLOOR_Y + 1;
		Headless.loadChunks(l, x0 + 11, z0 + 4, 48);
		// Load the generated crates before /fill replaces them, or the chunk tries to attach their loot to wallpaper.
		for (BlockPos pos : BlockPos.betweenClosed(x0, 1, z0, x0 + 22, 4, z0 + 8))
			if (l.getBlockState(pos).hasBlockEntity()) l.getBlockEntity(pos);
		// the client QA's corridor: 21 x 7 inside walls, lit (interior x0+1..x0+21, z0+1..z0+7)
		cmd(helper, "fill " + x0 + " 1 " + z0 + " " + (x0 + 22) + " 1 " + (z0 + 8) + " backrooms:wallpaper_baseboard");
		cmd(helper, "fill " + x0 + " 2 " + z0 + " " + (x0 + 22) + " 3 " + (z0 + 8) + " backrooms:wallpaper");
		cmd(helper, "fill " + (x0 + 1) + " 1 " + (z0 + 1) + " " + (x0 + 21) + " 3 " + (z0 + 7) + " air");
		cmd(helper, "fill " + x0 + " 4 " + z0 + " " + (x0 + 22) + " 4 " + (z0 + 8) + " backrooms:ceiling_tile");
		for (int i = 0; i < 5; i++) cmd(helper, "setblock " + (x0 + 3 + i * 4) + " 4 " + (z0 + 4) + " backrooms:fluorescent_light");
		AABB room = new AABB(x0, 0, z0, x0 + 23, 6, z0 + 9);
		l.getEntities(BackroomsEntities.TENANT, e -> true).forEach(Entity::discard);

		ServerPlayer[] p = {Headless.player(helper, l, x0 + 2.5, y, z0 + 4.5)};
		S[] s = new S[4];
		List<double[]> track = new ArrayList<>();
		int[] t = {0, -1, -1};   // tick, wind-up tick, strike tick
		float[][] body = new float[4][];
		float[] hp = new float[1];
		Steps steps = new Steps(helper, c);
		// the whole corridor entity-ticking first (the client QA's tp waits for the chunks the same way)
		steps.waitFor(300, () -> l.isPositionEntityTicking(BlockPos.containing(x0 + 1, y, z0 + 4)) && l.isPositionEntityTicking(BlockPos.containing(x0 + 21, y, z0 + 4)),
				ready -> c.check(ready, "tenant: the corridor is loaded and ticking"));
		// ---- 1. frozen while watched ----
		steps.then(() -> {
			summon(helper, x0 + 19.5, y, z0 + 4.5);
			look(p[0], x0 + 19.5, 1.5, z0 + 4.5);
		}).idle(11).then(() -> s[0] = state(l, room)).idle(60).then(() -> {
			s[1] = state(l, room);
			c.check(s[0] != null && s[1] != null && s[1].watched() && dist(s[0], s[1]) < 0.02, "tenant: doesn't move while watched (3 s, moved " + fmt(s[0], s[1]) + ")");
			// ---- 2. moves while unwatched ----
			face(p[0], 90);
		}).waitFor(101, () -> {
			S now = state(l, room);
			if (now != null && dist(s[1], now) > 1.5) s[2] = now;
			return s[2] != null;
		}, moved -> {
			c.check(moved && !s[2].watched(), "tenant: moves once the player looks away (moved " + fmt(s[1], s[2]) + ")");
			// ---- 3. frozen again on the next look ----
			S now = state(l, room);
			if (now != null) look(p[0], now.x(), 1.5, now.z());
		}).idle(3).then(() -> s[3] = state(l, room)).idle(40).then(() -> {
			S c2 = state(l, room);
			c.check(c2 != null && c2.watched() && dist(s[3], c2) < 0.02, "tenant: freezes again the moment it's looked at (moved " + fmt(s[3], c2) + " in 2 s)");
			// ---- 4. closes in at about 5 blocks/s, winds up, strikes, doesn't kill (a fresh player at full health) ----
			l.getEntities(BackroomsEntities.TENANT, e -> true).forEach(Entity::discard);
			Headless.leave(p[0]);
			p[0] = Headless.player(helper, l, x0 + 4.5, y, z0 + 4.5);
			face(p[0], 90);
			hp[0] = p[0].getHealth();
			body[0] = body(p[0]);
			summon(helper, x0 + 11.5, y, z0 + 4.5);
		}).waitFor(161, () -> {
			t[0]++;
			S now = state(l, room);
			if (now == null) return false;
			track.add(new double[] {t[0], now.x(), now.z()});
			if (t[1] < 0 && now.windups() > 0) t[1] = t[0];
			if (now.strikes() > 0) t[2] = t[0];
			return t[2] >= 0;
		}, struck -> {
			double speed = 0;
			for (int i = 5; i < track.size(); i++) {
				double[] a = track.get(i), b = track.get(i - 5);
				speed = Math.max(speed, Math.hypot(a[1] - b[1], a[2] - b[2]) / ((a[0] - b[0]) / 20.0));
			}
			c.check(speed > 3.5 && speed < 5.6, "tenant: closes in faster than a walk, slower than a sprint (" + String.format("%.1f", speed) + " blocks/s)");
			c.check(t[1] >= 0, "tenant: winds up when adjacent and unwatched");
			c.check(t[1] >= 0 && t[2] >= 0 && t[2] - t[1] >= Tenant.WINDUP - 1, "tenant: strikes after its wind-up (" + (t[2] - t[1]) + " ticks between the sound and the hit)");
		}).idle(5).then(() -> {
			float[] b1 = body(p[0]);
			String hurt = "";
			boolean elsewhere = false;
			for (BodyPart bp : BodyPart.values()) {
				if (b1[bp.ordinal()] >= body[0][bp.ordinal()]) continue;
				hurt += (hurt.isEmpty() ? "" : ", ") + bp + " " + String.format("%.0f", body[0][bp.ordinal()] - b1[bp.ordinal()]);
				if (bp != BodyPart.TORSO && bp != BodyPart.RIGHT_ARM && bp != BodyPart.LEFT_ARM) elsewhere = true;
			}
			c.check(!hurt.isEmpty() && !elsewhere, "tenant: the strike wounds the torso or an arm (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
			c.check(p[0].isAlive() && p[0].getHealth() > 0, "tenant: one strike doesn't kill from full (hearts " + p[0].getHealth() + " of " + hp[0] + ")");
			// ---- 5. a look during the wind-up cancels the strike ----
			l.getEntities(BackroomsEntities.TENANT, e -> true).forEach(Entity::discard);
			Headless.leave(p[0]);
			p[0] = Headless.player(helper, l, x0 + 4.5, y, z0 + 4.5);
			face(p[0], 90);
			body[1] = body(p[0]);
			s[0] = null;
			summon(helper, x0 + 6.8, y, z0 + 4.5);
		}).waitFor(80, () -> {
			S now = state(l, room);
			if (now != null && now.windups() > 0) s[0] = now;
			return s[0] != null;
		}, wound -> {
			if (wound) look(p[0], s[0].x(), 1.5, s[0].z());
		}).idle(31).then(() -> {
			S after = state(l, room);
			float[] b3 = body(p[0]);
			boolean unhurt = true;
			for (int i = 0; i < b3.length; i++) if (b3[i] < body[1][i] - 0.5f) unhurt = false;
			c.check(s[0] != null && after != null && after.strikes() == 0 && unhurt && after.watched(),
					"tenant: turning round during its wind-up stops the strike (strikes " + (after == null ? "?" : after.strikes()) + ", new wounds " + !unhurt + ")");
		}).run(() -> {
			Headless.leave(p[0]);
			l.getEntities(BackroomsEntities.TENANT, e -> true).forEach(Entity::discard);
		});
	}

	private static void cmd(GameTestHelper helper, String c) {
		Headless.command(helper, "execute in backrooms:level_0 run " + c);
	}

	private static void summon(GameTestHelper helper, double x, double y, double z) {
		cmd(helper, "summon backrooms:tenant " + x + " " + y + " " + z + " {PersistenceRequired:1b,Rotation:[90f,0f]}");
	}

	/** Turns the player to look at a point (as the client QA's tp ... facing does). */
	private static void look(ServerPlayer p, double x, double y, double z) {
		p.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(x, y, z));
		p.setYHeadRot(p.getYRot());
	}

	private static void face(ServerPlayer p, float yaw) {
		p.setYRot(yaw);
		p.setXRot(0);
		p.setYHeadRot(yaw);
	}

	private static S state(ServerLevel l, AABB room) {
		List<Tenant> list = l.getEntities(BackroomsEntities.TENANT, room, Entity::isAlive);
		if (list.isEmpty()) return null;
		Tenant t = list.get(0);
		return new S(t.getX(), t.getZ(), t.isWatched(), t.windups, t.strikes);
	}

	/** Skin + muscle of each body part (BodyPart order), to see where a hit landed. */
	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}

	private static double dist(S a, S b) {
		return a == null || b == null ? Double.NaN : Math.hypot(a.x() - b.x(), a.z() - b.z());
	}

	private static String fmt(S a, S b) {
		return String.format("%.2f blocks", dist(a, b));
	}
}
