package com.yeyito.backrooms.client.hud;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.MedicalItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * What the body does to the view (design/health/HEALTH.md, 5-hud-low-blood.png): low blood blurs, dims and closes in
 * from the edges; a bleeding head runs red into the eyes; low consciousness swims and the lids droop; passing out
 * shuts them (the reverse of L3 Waking). Pain sways the aim.
 */
public final class HealthFx {
	private static float swayX, swayY;
	/** Passed out: how far the lids are open after coming to (0 shut, 1 open), a glimpse through them while coming
	 *  to, and the heart heard from inside. */
	private static float wake = 1, prevWake = 1, glimpse, prevGlimpse;
	private static int glimpseIn = 80, beatIn;
	private static boolean rising;
	private static final net.minecraft.util.RandomSource RANDOM = net.minecraft.util.RandomSource.create();

	private HealthFx() {}

	public static void clear() {
		swayX = swayY = glimpse = prevGlimpse = 0;
		wake = prevWake = 1;
		glimpseIn = 80;
		beatIn = 0;
		rising = false;
		AfflictionFx.clear();
		SleepFx.clear();
	}

	public static void init() {
		MedicalItem.openHealth = (p, s) -> PaperDollScreen.openHealth(p, s);
		com.yeyito.backrooms.client.render.HealthLayer.init();
		ClientTickEvents.END_CLIENT_TICK.register(HealthFx::tick);
		SleepFx.init();
		AfflictionFx.init();
	}

	static @Nullable Body body(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || !Health.shown(p)) return null;
		return p.getAttached(Health.BODY);
	}

	private static void tick(Minecraft mc) {
		Body b = body(mc);
		prevWake = wake;
		prevGlimpse = glimpse;
		if (b == null || !mc.player.isAlive()) {
			wake = prevWake = 1;
			glimpse = prevGlimpse = 0;
			return;
		}
		out(mc, b);
		if (b.unconscious && mc.gui.screen() != null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.player.closeContainer();
		// pain sways the aim: move the view by the change in a slow wobble so it never drifts
		float pain = b.pain() / 100f;
		float amp = pain > 0.3f ? (pain - 0.3f) * 2.2f : 0;
		if (b.conscious < 0.4f) amp += (0.4f - b.conscious) * 4;
		double t = Util.getMillis() / 1000.0;
		float nx = (float) (amp * (Math.sin(t * 1.3) + 0.5 * Math.sin(t * 2.9 + 1)));
		float ny = (float) (amp * 0.6 * (Math.sin(t * 1.7 + 2) + 0.5 * Math.sin(t * 3.3)));
		if (!b.unconscious && mc.gui.screen() == null && !com.yeyito.backrooms.sleep.Sleep.asleep(mc.player)) {
			mc.player.setYRot(mc.player.getYRot() + nx - swayX);
			mc.player.setXRot(Math.max(-90, Math.min(90, mc.player.getXRot() + ny - swayY)));
		}
		swayX = nx;
		swayY = ny;
	}

	/** Wake point: the server lets you come to at this much consciousness (Health.tick). */
	private static final float WAKE_AT = 0.35f;

	/** While out: whether you are coming to, glimpses through the lids as you get close, the heart from inside;
	 *  after: the lids open slowly instead of snapping. */
	private static void out(Minecraft mc, Body b) {
		if (!b.unconscious) {
			wake = Math.min(1, wake + 0.022f);
			glimpse = 0;
			return;
		}
		wake = 0;
		float air = mc.player.getMaxAirSupply() > 0 ? Math.max(0, mc.player.getAirSupply()) / (float) mc.player.getMaxAirSupply() : 1;
		// coming to only if what holds you under lets go far enough to wake; short of that you stay out, or slip
		rising = b.consciousTarget(b.oxygen(air)) >= WAKE_AT;
		float near = Math.min(1, b.conscious / WAKE_AT);
		glimpse = Math.max(0, glimpse - 0.07f);
		if (!rising || near <= 0.4f) glimpseIn = 12 + RANDOM.nextInt(10);
		else if (--glimpseIn <= 0) {
			glimpse = 0.5f + 0.5f * near;
			glimpseIn = Math.round(45 - 25 * near) + RANDOM.nextInt(12);
		}
		int bpm = b.heartRate();
		if (bpm > 0 && --beatIn <= 0) {
			beatIn = Math.max(8, 1200 / bpm);
			mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.yeyito.backrooms.health.BodySounds.HEARTBEAT, 0.8f, rising ? 0.5f : 0.35f));
		}
	}

	/** How far the consciousness has come back toward waking, 0-1 (tests). */
	public static float comingTo() {
		Body b = body(Minecraft.getInstance());
		return b == null ? 0 : Math.min(1, b.conscious / WAKE_AT);
	}

	/** Passed out with the lids shut (no glimpse through them). */
	public static boolean eyesShut() {
		Body b = body(Minecraft.getInstance());
		return b != null && b.unconscious && glimpse <= 0;
	}

	public static float glimpseNow() {
		return glimpse;
	}

	public static boolean risingNow() {
		return rising;
	}

	/** Blur radius for the low-blood view, 0 for none (read by WakingBlurMixin). */
	public static int blurRadius() {
		Minecraft mc = Minecraft.getInstance();
		Body b = body(mc);
		if (b == null) return 0;
		float v = b.volume(), k = Math.max(0, (0.55f - v) / 0.55f);
		k = Math.max(k, Math.max(0, (0.5f - b.conscious) * 1.2f));
		k = Math.max(k, (1 - wake) * 0.9f);   // coming to: the world swims back into focus
		return Math.round((k * 7 + AfflictionFx.blur()) * mc.getWindow().getWidth() / 1920f);
	}

	/** Under the HUD: blur, dimming and closing edges from blood loss; the red edge of a bleeding head. */
	public static void under(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Body b = body(mc);
		if (b == null) return;
		int w = g.guiWidth(), h = g.guiHeight();
		float v = b.volume(), k = Math.max(0, (0.55f - v) / 0.55f);
		if (blurRadius() > 0) g.blurBeforeThisStratum();
		if (k > 0) {
			g.fill(0, 0, w, h, Math.round(k * 0.45f * 255) << 24);
			edges(g, w, h, Math.round(Math.min(h, w) * (0.2f + 0.3f * k)), Math.round(k * 235), 0x000000);
		}
		float head = b.part(BodyPart.HEAD).bleed;
		if (head > 0.004f) {
			int a = Math.round(Math.min(1, 0.35f + head * 4) * 150);
			edges(g, w, h, Math.round(h * 0.18f), a, 0x7A0606);
		}
		AfflictionFx.under(g);
		lids(g);
	}

	/** Over the HUD: passed out, the dark (with a glimpse through the lids while coming to) and how far back you are. */
	public static void over(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Body b = body(mc);
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		if (b == null || !b.unconscious) {
			SleepFx.over(g, partial);
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		float near = Math.min(1, b.conscious / WAKE_AT);
		float gl = prevGlimpse + (glimpse - prevGlimpse) * partial;
		// the lids part a crack now and then as you come to
		float open = Math.min(1, gl) * (0.05f + 0.18f * near);
		float half = h / 2f;
		int edge = Math.round(half - open * half), soft = Math.round(half - Math.max(0, open * 0.4f) * half);
		g.fill(0, 0, w, edge, 0xFF000000);
		g.fill(0, h - edge, w, h, 0xFF000000);
		if (open > 0) {
			g.fillGradient(0, edge, w, soft, 0xFF000000, 0x60000000);
			g.fillGradient(0, h - soft, w, h - edge, 0x60000000, 0xFF000000);
			g.fill(0, soft, w, h - soft, 0x60000000);
		} else g.fill(0, edge, w, h - edge, 0xFF000000);
		// how far back: a thin line filling toward waking, warm while coming to, dark red while slipping
		int bw = Math.min(140, w / 3), bx = (w - bw) / 2, by = Math.round(h * 0.72f);
		int col = rising ? 0xFF9A8F7A : 0xFF7A2A26;
		g.fill(bx - 1, by - 1, bx + bw + 1, by + 3, 0xFF1A1816);
		g.fill(bx, by, bx + Math.round(bw * near), by + 2, col);
		var f = mc.font;
		String s = rising ? "Coming to" : "Fading";
		int pulse = rising ? 255 : 150 + (int) (60 * Math.sin(Util.getMillis() / 500.0));
		g.text(f, s, (w - f.width(s)) / 2, by + 8, pulse << 24 | (col & 0xFFFFFF), false);
	}

	/** The lids droop as consciousness fades (under the HUD, which stays readable until you pass out). */
	private static void lids(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Body b = body(mc);
		if (b == null) return;
		int w = g.guiWidth(), h = g.guiHeight();
		float w0 = prevWake + (wake - prevWake) * mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float eased = w0 * w0 * (3 - 2 * w0);
		if (b.unconscious) return;   // over() draws the dark, and any glimpse through it
		float open = Math.min(Math.min(1, b.conscious / 0.35f), eased);
		if (open >= 1) return;
		// a slow droop while fading
		open *= 0.85f + 0.15f * (float) Math.sin(Util.getMillis() / 700.0);
		float half = h / 2f;
		int edge = Math.round(half - open * half), soft = Math.round(half - Math.max(0, open - 0.25f) * half);
		g.fill(0, 0, w, edge, 0xFF000000);
		g.fillGradient(0, edge, w, soft, 0xFF000000, 0x00000000);
		g.fillGradient(0, h - soft, w, h - edge, 0x00000000, 0xFF000000);
		g.fill(0, h - edge, w, h, 0xFF000000);
	}

	private static void edges(GuiGraphicsExtractor g, int w, int h, int d, int a, int rgb) {
		int c = a << 24 | rgb, z = rgb;
		g.fillGradient(0, 0, w, d, c, z);
		g.fillGradient(0, h - d, w, h, z, c);
		for (int i = 0; i < d; i += 2) {
			int al = Math.round(a * (1 - i / (float) d));
			g.fill(i, 0, i + 2, h, al << 24 | rgb);
			g.fill(w - i - 2, 0, w - i, h, al << 24 | rgb);
		}
	}
}
