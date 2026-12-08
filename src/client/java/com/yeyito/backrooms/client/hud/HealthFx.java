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

	private HealthFx() {}

	public static void init() {
		MedicalItem.openHealth = (p, s) -> PaperDollScreen.openHealth(p, s);
		com.yeyito.backrooms.client.render.HealthLayer.init();
		ClientTickEvents.END_CLIENT_TICK.register(HealthFx::tick);
		SleepFx.init();
		AfflictionFx.init();
	}

	static @Nullable Body body(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || !Health.active(p)) return null;
		return p.getAttached(Health.BODY);
	}

	private static void tick(Minecraft mc) {
		Body b = body(mc);
		if (b == null) return;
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

	/** Blur radius for the low-blood view, 0 for none (read by WakingBlurMixin). */
	public static int blurRadius() {
		Minecraft mc = Minecraft.getInstance();
		Body b = body(mc);
		if (b == null || mc.gui.screen() != null) return 0;
		float v = b.volume(), k = Math.max(0, (0.55f - v) / 0.55f);
		k = Math.max(k, Math.max(0, (0.5f - b.conscious) * 1.2f));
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

	/** Over the HUD: passed out, nothing shows. */
	public static void over(GuiGraphicsExtractor g) {
		Body b = body(Minecraft.getInstance());
		if (b != null && b.unconscious) g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
		else SleepFx.over(g, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
	}

	/** The lids droop as consciousness fades (under the HUD, which stays readable until you pass out). */
	private static void lids(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Body b = body(mc);
		if (b == null) return;
		int w = g.guiWidth(), h = g.guiHeight();
		float open = b.unconscious ? 0 : Math.min(1, b.conscious / 0.35f);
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
