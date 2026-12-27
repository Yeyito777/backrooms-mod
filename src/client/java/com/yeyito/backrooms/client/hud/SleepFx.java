package com.yeyito.backrooms.client.hud;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.sleep.Rest;
import com.yeyito.backrooms.sleep.Sleep;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Sleep on screen (design/health/SLEEP.md): the lids close as you drop (at once when exhaustion drops you), the
 * dark shows "n/m hours", and they open slowly when the sleep is done, or snap open with a jolt (a lurch of the view,
 * a red flush, the heart). Very tired, the lids nod now and then. Jump gets up early.
 */
public final class SleepFx {
	private static float closed, prevClosed;
	private static int seenWakes = -1;
	private static int jolt;
	private static float nod;
	private static int nodIn = 200;
	private static final RandomSource RANDOM = RandomSource.create();

	private SleepFx() {}

	static void clear() {
		closed = prevClosed = nod = 0;
		seenWakes = -1;
		jolt = 0;
		nodIn = 200;
	}

	public static void init() {
		Sleep.openBed = pos -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) PaperDollScreen.openSleep(mc.player, pos);
		};
		ClientTickEvents.END_CLIENT_TICK.register(SleepFx::tick);
	}

	static @Nullable Rest rest(Minecraft mc) {
		LocalPlayer p = mc.player;
		return p == null ? null : p.getAttached(Sleep.REST);
	}

	private static void tick(Minecraft mc) {
		prevClosed = closed;
		Rest r = rest(mc);
		if (r == null || mc.player == null || !Health.shown(mc.player)) {
			closed = 0;
			jolt = 0;
			return;
		}
		if (seenWakes < 0) seenWakes = r.wakes;
		if (r.wakes != seenWakes) {
			seenWakes = r.wakes;
			if (r.jolted) {
				closed = prevClosed = 0;
				jolt = 30;
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT, 1.15f, 1.0f));
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_BREATH, 1.3f, 0.6f));
			}
		}
		if (r.asleep) {
			closed = r.forced ? 1 : Math.min(1, closed + 0.04f);
			if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.player.closeContainer();
			while (mc.options.keyJump.consumeClick()) ClientPlayNetworking.send(new Sleep.GetUp());
		} else {
			closed = Math.max(0, closed - 0.025f);
		}
		if (jolt > 0) {
			jolt--;
			float k = jolt / 30f;
			mc.player.setYRot(mc.player.getYRot() + (RANDOM.nextFloat() - 0.5f) * 6 * k);
			mc.player.setXRot(Math.max(-90, Math.min(90, mc.player.getXRot() + (RANDOM.nextFloat() - 0.5f) * 4 * k)));
		}
		// nodding off: very tired, the lids fall for a moment now and then
		nod = Math.max(0, nod - 0.04f);
		if (!r.asleep && r.fatigue >= 0.85f && --nodIn <= 0) {
			nodIn = 120 + RANDOM.nextInt(200) - Math.round((r.fatigue - 0.85f) * 600);
			nod = 0.75f + (r.fatigue - 0.85f) * 1.5f;
		}
	}

	/** Over the HUD: lids, the dark with the hours, the jolt's red flush. */
	public static void over(GuiGraphicsExtractor g, float partial) {
		Minecraft mc = Minecraft.getInstance();
		Rest r = rest(mc);
		if (r == null) return;
		int w = g.guiWidth(), h = g.guiHeight();
		float c = Math.max(prevClosed + (closed - prevClosed) * partial, Math.min(1, nod));
		if (c > 0) {
			float half = h / 2f;
			int edge = Math.round(c * half), soft = Math.round(Math.min(half, c * half + h * 0.12f));
			g.fill(0, 0, w, edge, 0xFF000000);
			g.fillGradient(0, edge, w, soft, 0xFF000000, 0x00000000);
			g.fillGradient(0, h - soft, w, h - edge, 0x00000000, 0xFF000000);
			g.fill(0, h - edge, w, h, 0xFF000000);
		}
		if (r.asleep && c >= 0.99f) {
			g.fill(0, 0, w, h, 0xFF000000);
			String s = (r.slept / Sleep.HOUR) + "/" + r.goalHours() + " hours";
			var f = mc.font;
			g.pose().pushMatrix();
			g.pose().translate(w / 2f, h / 2f - 8);
			g.pose().scale(2, 2);
			g.text(f, s, -f.width(s) / 2, 0, 0xFF9A8F7A, false);
			g.pose().popMatrix();
		}
		if (jolt > 0) {
			float k = jolt / 30f;
			g.fill(0, 0, w, h, Math.round(k * 70) << 24 | 0x6A0000);
			int a = Math.round(k * 230), d = Math.round(Math.min(w, h) * 0.35f);
			int red = a << 24 | 0x780000;
			g.fillGradient(0, 0, w, d, red, 0x00780000);
			g.fillGradient(0, h - d, w, h, 0x00780000, red);
			for (int i = 0; i < d; i += 2) {
				int al = Math.round(a * (1 - i / (float) d));
				g.fill(i, 0, i + 2, h, al << 24 | 0x780000);
				g.fill(w - i - 2, 0, w - i, h, al << 24 | 0x780000);
			}
		}
	}
}
