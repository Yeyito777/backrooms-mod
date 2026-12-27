package com.yeyito.backrooms.client.hud;

import com.yeyito.backrooms.health.Afflictions;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.BodySounds;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.sleep.Sleep;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;

/**
 * Hits and bad moodles on screen (design/health/AFFLICTIONS.md). A hit reddens the edge on the side of the part it
 * landed on and kicks the view; cuts and bites spatter blood on the screen that runs and fades; a bone breaking
 * flashes white, a blow to the head flashes and the ears ring with the view blurred. Low blood or a racing heart is
 * heard. Cold shivers the view, nausea sways it, tiredness blurs it in waves, thirst dims the edges, fever burns at
 * them.
 */
public final class AfflictionFx {
	private record Edge(int part, float strength, long born) {}
	private record Blot(float fx, float fy, float r, long born, long seed) {}

	private static final List<Edge> EDGES = new ArrayList<>();
	private static final List<Blot> BLOTS = new ArrayList<>();
	private static final RandomSource RANDOM = RandomSource.create();
	private static long flashAt = -1;
	private static float flash;
	private static int shake, concussBlur;
	private static float shakeAmp;
	private static float offX, offY;
	private static long nextBeat;
	private static int coldLevel = -1, coldIn;

	private AfflictionFx() {}

	static void clear() {
		EDGES.clear();
		BLOTS.clear();
		flashAt = -1;
		flash = shakeAmp = offX = offY = 0;
		shake = concussBlur = coldIn = 0;
		nextBeat = 0;
		coldLevel = -1;
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Afflictions.Hurt.TYPE, (h, ctx) -> hurt(h));
		ClientTickEvents.END_CLIENT_TICK.register(AfflictionFx::tick);
	}

	/** Tests: blood blots on the screen now. */
	public static int blots() {
		return BLOTS.size();
	}

	/** Cold level, refreshed once a second (it scans for heat nearby). */
	public static int cold() {
		return coldLevel;
	}

	private static void hurt(Afflictions.Hurt h) {
		long now = Util.getMillis();
		float s = Math.min(1, 0.25f + h.damage() / 8);
		EDGES.add(new Edge(h.part(), s, now));
		shake = 10;
		shakeAmp = Math.max(shakeAmp, 0.6f + h.damage() * 0.35f);
		int kind = h.kind();
		boolean wound = kind == 0 || kind == 1 || kind == 2 || kind == 6;   // CUT, PIERCE, BITE, BLAST
		if ((h.flags() & Afflictions.BLEED) != 0 && wound) {
			int n = Math.min(9, 2 + Math.round(h.damage() / 1.5f));
			for (int i = 0; i < n; i++) BLOTS.add(blot(h.part(), now + i * 15L));
		}
		Minecraft mc = Minecraft.getInstance();
		if ((h.flags() & Afflictions.FRACTURE) != 0) {
			flashAt = now;
			flash = 0.55f;
			shake = 16;
			shakeAmp = Math.max(shakeAmp, 4);
		}
		if ((h.flags() & Afflictions.DISLOCATE) != 0) {
			flashAt = now;
			flash = Math.max(flash, 0.3f);
		}
		if ((h.flags() & Afflictions.CONCUSS) != 0) {
			flashAt = now;
			flash = 0.85f;
			concussBlur = 120;
			mc.getSoundManager().play(SimpleSoundInstance.forUI(BodySounds.RING, 1.0f, 0.35f));
		}
		while (BLOTS.size() > 40) BLOTS.removeFirst();
	}

	/** A blood blot near the edge the hit came from (fractions of the screen). */
	private static Blot blot(int part, long born) {
		float x, y;
		float a = RANDOM.nextFloat(), b = RANDOM.nextFloat() * 0.28f;
		BodyPart bp = part < 0 ? null : BodyPart.ALL[part];
		if (bp == BodyPart.HEAD) { x = a; y = b; }
		else if (bp == BodyPart.RIGHT_ARM) { x = 1 - b; y = 0.15f + a * 0.7f; }
		else if (bp == BodyPart.LEFT_ARM) { x = b; y = 0.15f + a * 0.7f; }
		else if (bp == BodyPart.RIGHT_LEG || bp == BodyPart.LEFT_LEG) { x = bp == BodyPart.RIGHT_LEG ? 0.5f + a * 0.5f : a * 0.5f; y = 1 - b; }
		else {
			int side = RANDOM.nextInt(4);
			x = side == 0 ? b : side == 1 ? 1 - b : a;
			y = side == 2 ? b : side == 3 ? 1 - b : a;
		}
		return new Blot(x, y, 4 + RANDOM.nextFloat() * 9, born, RANDOM.nextLong());
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || !Health.shown(p)) {
			EDGES.clear();
			BLOTS.clear();
			offX = offY = 0;
			return;
		}
		Body b = p.getAttached(Health.BODY);
		if (b == null) return;
		if (--coldIn <= 0) {
			coldIn = 20;
			coldLevel = Afflictions.cold(p);
		}
		if (concussBlur > 0) concussBlur--;
		boolean asleep = Sleep.asleep(p) || b.unconscious || !p.isAlive();
		// the view: a hit's kick, the cold's shiver, nausea's sway (moved by the change, so it never drifts)
		double t = Util.getMillis() / 1000.0;
		float nx = 0, ny = 0;
		if (shake > 0) {
			float k = shake / 16f * shakeAmp;
			nx += (RANDOM.nextFloat() - 0.5f) * k;
			ny += (RANDOM.nextFloat() - 0.5f) * k * 0.7f;
			if (--shake == 0) shakeAmp = 0;
		}
		if (coldLevel >= 1) {
			float k = 0.12f * coldLevel;
			nx += (float) Math.sin(t * 41) * k + (RANDOM.nextFloat() - 0.5f) * k;
			ny += (float) Math.sin(t * 37 + 1) * k * 0.6f;
		}
		int sick = Afflictions.nauseous(b);
		if (sick >= 0) {
			float k = 0.9f * (sick + 1);
			nx += (float) (Math.sin(t * 0.7) + 0.4 * Math.sin(t * 1.9)) * k;
			ny += (float) Math.sin(t * 0.9 + 2) * k * 0.5f;
		}
		if (!asleep && mc.gui.screen() == null) {
			p.setYRot(p.getYRot() + nx - offX);
			p.setXRot(Math.max(-90, Math.min(90, p.getXRot() + ny - offY)));
		}
		offX = nx;
		offY = ny;
		// the heart, heard when blood runs low, it races, or it is failing (then it stumbles: early beats, skipped ones)
		int bpm = b.heartRate();
		float v = b.volume(), heart = b.organs[com.yeyito.backrooms.health.Body.HEART];
		if (!asleep && (v < 0.5f || bpm >= 125 || heart < 70) && bpm > 0) {
			long now = Util.getMillis();
			if (now >= nextBeat) {
				long gap = 60000L / Math.max(40, bpm);
				float uneven = heart < 35 ? 0.45f : heart < 70 ? 0.2f : 0;
				if (uneven > 0 && RANDOM.nextFloat() < uneven) gap = (long) (gap * (RANDOM.nextBoolean() ? 0.55f : 1.7f));
				nextBeat = now + gap;
				boolean skip = heart < 35 && RANDOM.nextFloat() < 0.2f;
				float vol = Math.max(heart < 70 ? 0.45f : 0.25f, Math.min(1, (0.5f - v) * 2.2f + (bpm - 115) / 70f));
				if (!skip) mc.getSoundManager().play(SimpleSoundInstance.forUI(BodySounds.HEARTBEAT, 1.0f, vol));
			}
		}
	}

	/** Extra blur (1920-wide px): a ringing head, waves of tiredness, a parched head. */
	public static float blur() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return 0;
		float r = concussBlur > 0 ? Math.min(1, concussBlur / 40f) * 6 : 0;
		int tired = Afflictions.tired(mc.player);
		if (tired >= 2) {
			double w = Math.sin(Util.getMillis() / 1000.0 * 0.5);
			r = Math.max(r, (float) Math.pow(Math.max(0, w), 6) * (tired == 3 ? 5 : 3));
		}
		if (Afflictions.thirsty(mc.player) >= 3) r = Math.max(r, 1.5f);
		return r;
	}

	/** Under the HUD: hit edges, blood on the screen, thirst and fever at the edges, flashes. */
	public static void under(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) return;
		Body b = p.getAttached(Health.BODY);
		if (b == null) return;
		int w = g.guiWidth(), h = g.guiHeight();
		long now = Util.getMillis();
		if (Afflictions.thirsty(p) >= 3) edges(g, w, h, Math.round(h * 0.3f), 120, 0x000000, -1);
		int fever = Afflictions.feverish(b);
		if (fever >= 2) {
			float pulse = 0.6f + 0.4f * (float) Math.sin(now / 900.0);
			edges(g, w, h, Math.round(h * 0.25f), Math.round((fever == 3 ? 110 : 70) * pulse), 0xC8500A, -1);
		}
		EDGES.removeIf(e -> now - e.born() > 900);
		for (Edge e : EDGES) {
			float k = e.strength() * (1 - (now - e.born()) / 900f);
			edges(g, w, h, Math.round(Math.min(w, h) * 0.3f), Math.round(k * 200), 0x8A0000, e.part());
		}
		BLOTS.removeIf(o -> now - o.born() > 6000);
		for (Blot o : BLOTS) drawBlot(g, w, h, o, now);
		if (flashAt >= 0) {
			float k = flash * (1 - (now - flashAt) / 350f);
			if (k <= 0) flashAt = -1;
			else g.fill(0, 0, w, h, Math.round(k * 255) << 24 | 0xFFFFFF);
		}
	}

	private static void drawBlot(GuiGraphicsExtractor g, int w, int h, Blot o, long now) {
		long age = now - o.born();
		if (age < 0) return;
		float a = age < 4500 ? 1 : 1 - (age - 4500) / 1500f;
		int col = Math.round(a * 200) << 24 | 0x6A0608, dark = Math.round(a * 220) << 24 | 0x3A0204;
		int cx = Math.round(o.fx() * w), cy = Math.round(o.fy() * h);
		RandomSource r = RandomSource.create(o.seed());
		int rad = Math.round(o.r());
		for (int dy = -rad; dy <= rad; dy++) {
			int half = (int) Math.round(Math.sqrt(rad * rad - dy * dy) * (0.85 + 0.3 * r.nextFloat()));
			g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, dy > rad / 3 ? dark : col);
		}
		// a few spatters around it
		for (int i = 0; i < 7; i++) {
			int sx = cx + Math.round((r.nextFloat() - 0.5f) * rad * 5), sy = cy + Math.round((r.nextFloat() - 0.5f) * rad * 5);
			int sr = 1 + r.nextInt(3);
			g.fill(sx, sy, sx + sr, sy + sr, col);
		}
		// it runs down
		int runs = 1 + r.nextInt(2);
		for (int i = 0; i < runs; i++) {
			int rx = cx + Math.round((r.nextFloat() - 0.5f) * rad);
			int len = Math.round(Math.min(1, age / 2500f) * (8 + r.nextInt(30)));
			g.fill(rx, cy, rx + 2, cy + len, col);
			g.fill(rx - 1, cy + len, rx + 3, cy + len + 3, dark);
		}
	}

	/** A soft edge in a colour: all four sides (part -1, the torso) or the side a part is on. */
	private static void edges(GuiGraphicsExtractor g, int w, int h, int d, int a, int rgb, int part) {
		if (a <= 0) return;
		BodyPart bp = part < 0 ? null : BodyPart.ALL[part];
		boolean top = bp == null || bp == BodyPart.HEAD || bp == BodyPart.TORSO;
		boolean bottom = bp == null || bp == BodyPart.RIGHT_LEG || bp == BodyPart.LEFT_LEG || bp == BodyPart.TORSO;
		boolean left = bp == null || bp == BodyPart.LEFT_ARM || bp == BodyPart.LEFT_LEG || bp == BodyPart.TORSO;
		boolean right = bp == null || bp == BodyPart.RIGHT_ARM || bp == BodyPart.RIGHT_LEG || bp == BodyPart.TORSO;
		if (bp == BodyPart.TORSO) a = Math.round(a * 0.7f);
		int c = Math.min(255, a) << 24 | rgb, z = rgb;
		if (top) g.fillGradient(0, 0, w, d, c, z);
		if (bottom) g.fillGradient(0, h - d, w, h, z, c);
		for (int i = 0; i < d; i += 2) {
			int al = Math.round(Math.min(255, a) * (1 - i / (float) d));
			if (left) g.fill(i, 0, i + 2, h, al << 24 | rgb);
			if (right) g.fill(w - i - 2, 0, w - i, h, al << 24 | rgb);
		}
	}
}
