package com.yeyito.backrooms.client.level;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Entering a level, L3 "Waking" (design/level-entry/): you slip through (the last frame smears toward the floor for two
 * frames), plain black while the level loads, then your eyes open on it: soft lids part from the middle and the blur
 * clears. No words; the level's name only lives in the Level tab. Extends vanilla's loading screen so the HUD stays
 * hidden and load updates still reach it.
 */
public class WakingScreen extends LevelLoadingScreen {
	private static final Identifier LAST = Identifier.fromNamespaceAndPath("backrooms", "waking_last_frame");
	private static final long FRAME_MS = 100, MIN_BLACK_MS = 1000;
	/** (how far the lids are open, blur) per frame at 10 fps; blur is a Gaussian sigma in 1920-wide pixels. */
	private static final float[][] OPEN = {{0.05f, 14}, {0.12f, 12}, {0.08f, 12}, {0.25f, 9}, {0.4f, 7}, {0.33f, 7}, {0.6f, 4}, {0.8f, 2.5f},
			{1.0f, 1}, {1.2f, 0}};

	private static boolean pending;
	private static int capture;
	private final int frame = capture;
	private static @Nullable DynamicTexture last;
	private static int lastW, lastH;
	private static long capturedAt = -1;

	private LevelLoadTracker tracker;
	private final long openedAt = Util.getMillis();
	private long openStart = -1;
	private long pinned = -1;
	private final boolean smear;

	/** smear: a dimension change, whose last frame slips away first; joining a world or server starts from black. */
	public WakingScreen(LevelLoadTracker tracker, Reason reason, boolean smear) {
		super(tracker, reason);
		this.tracker = tracker;
		this.smear = smear;
	}

	@Override
	public void update(LevelLoadTracker loadTracker, Reason reason) {
		super.update(loadTracker, reason);
		this.tracker = loadTracker;
	}

	/** Called as a dimension change starts, before the old level is dropped: keep its last frame for the smear. */
	public static void begin() {
		int id = ++capture;
		pending = true;
		capturedAt = -1;
		Minecraft mc = Minecraft.getInstance();
		var target = mc.gameRenderer.mainRenderTarget();
		int down = target.width % 2 == 0 && target.height % 2 == 0 ? 2 : 1;
		Screenshot.takeScreenshot(target, down, image -> {
			mc.execute(() -> {
				if (capture == id) store(mc, image);
				else image.close();   // the readback finished after the screen went away
			});
		});
	}

	private static void store(Minecraft mc, NativeImage image) {
		if (last != null && lastW == image.getWidth() && lastH == image.getHeight()) {
			last.setPixels(image);
			last.upload();
		} else {
			if (last != null) mc.getTextureManager().release(LAST);
			last = new DynamicTexture(() -> "backrooms waking", image);
			mc.getTextureManager().register(LAST, last);
		}
		lastW = image.getWidth();
		lastH = image.getHeight();
		capturedAt = Util.getMillis();
	}

	@Override
	public void removed() {
		super.removed();
		if (smear && frame == capture) releaseFrame(minecraft);
	}

	public static void releaseFrame(Minecraft mc) {
		capture++;
		pending = false;
		capturedAt = -1;
		if (last != null) {
			mc.getTextureManager().release(LAST);
			last = null;
		}
	}

	/** True once, for the loading screen a dimension change opens. */
	public static boolean consumePending() {
		boolean p = pending;
		pending = false;
		return p;
	}

	// ---------- timeline ----------
	private long now() {
		return pinned >= 0 ? openedAt + pinned : Util.getMillis();
	}

	/** Freeze the timeline at this many ms after opening (QA); negative releases it. */
	public void pin(long ms) {
		pinned = ms;
	}

	/** Ms after opening at which the eyes start to open, or -1 while still loading. */
	public long openStartMs() {
		return openStart < 0 ? -1 : openStart - openedAt;
	}

	public boolean hasLastFrame() {
		return capturedAt >= 0;
	}

	private float openFrame() {
		return openStart < 0 ? -1 : (now() - openStart) / (float) FRAME_MS;
	}

	/** Blur radius for the box blur this frame (3 box passes of radius r ~ a Gaussian of sigma r), 0 for none. */
	public static int blurRadius() {
		if (!(Minecraft.getInstance().gui.screen() instanceof WakingScreen w)) return 0;
		float f = w.openFrame();
		if (f < 0) return 0;
		float b = lerpKey(f, 1);
		return Math.round(b * Minecraft.getInstance().getWindow().getWidth() / 1920f);
	}

	private static float lerpKey(float f, int k) {
		if (f <= 0) return OPEN[0][k];
		int i = (int) f;
		if (i >= OPEN.length - 1) return OPEN[OPEN.length - 1][k];
		return OPEN[i][k] + (OPEN[i + 1][k] - OPEN[i][k]) * (f - i);
	}

	@Override
	public void tick() {
		if (openStart < 0 && tracker.isLevelReady()) openStart = Math.max(now(), openedAt + 2 * FRAME_MS + MIN_BLACK_MS);
		if (openStart >= 0 && openFrame() >= OPEN.length) onClose();
	}

	// ---------- drawing ----------
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		long t = now() - openedAt;
		float f = openFrame();
		if (f < 0 || now() < openStart) {
			g.fill(0, 0, width, height, 0xFF000000);
			int k = (int) (t / FRAME_MS) + 1;
			if (smear && k <= 2 && last != null && capturedAt >= 0) smear(g, k);
			return;
		}
		float o = lerpKey(f, 0);
		if (lerpKey(f, 1) >= 0.5f) g.blurBeforeThisStratum();
		lids(g, o);
		float shown = Math.min(1, 0.45f + 0.6f * o);
		if (shown < 1) g.fill(0, 0, width, height, Math.round((1 - shown) * 255) << 24);
	}

	/** One stretch toward the floor, then another, darker. */
	private void smear(GuiGraphicsExtractor g, int k) {
		int h = Math.round(height * (1 + 0.35f * k)), y = -Math.round(height * 0.30f * k);
		g.blit(RenderPipelines.GUI_TEXTURED, LAST, 0, y, 0, 0, width, h, lastW, lastH, lastW, lastH);
		g.fill(0, 0, width, height, Math.round(0.35f * k * 255) << 24);
	}

	/** Soft lids parting from the middle: clear within o - 0.25 of the half height, black beyond o. */
	private void lids(GuiGraphicsExtractor g, float o) {
		float half = height / 2f, c = height / 2f;
		float inner = Math.max(0, o - 0.25f);
		int edge = Math.round(c - o * half), soft = Math.round(c - inner * half);
		int innerAlpha = Math.round((1 - Math.min(o, 0.25f) / 0.25f) * 255);
		if (edge > 0) g.fill(0, 0, width, edge, 0xFF000000);
		g.fillGradient(0, edge, width, soft, 0xFF000000, innerAlpha << 24);
		int bEdge = height - edge, bSoft = height - soft;
		g.fillGradient(0, bSoft, width, bEdge, innerAlpha << 24, 0xFF000000);
		if (bEdge < height) g.fill(0, bEdge, width, height, 0xFF000000);
		if (innerAlpha > 0 && soft < bSoft) g.fill(0, soft, width, bSoft, innerAlpha << 24);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
	}
}
