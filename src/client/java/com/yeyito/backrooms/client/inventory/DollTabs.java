package com.yeyito.backrooms.client.inventory;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;

import static com.yeyito.backrooms.client.inventory.Draw.*;
import static com.yeyito.backrooms.inventory.DollLayout.*;

/** Contents of the Health and Level tabs (design/inventory/paper-doll/2-3; the Codex is CodexTab). Coordinates are box-relative. */
final class DollTabs {
	private static final Identifier ORB = Identifier.fromNamespaceAndPath("backrooms", "doll/orb");

	private DollTabs() {}

	// ---------- Health ----------
	static void health(GuiGraphicsExtractor g, Font f, DollPalette p, Player player, int mx, int my) {
		if (HealthCard.patient != null) {
			patient(g, f, p, player, HealthCard.patient, mx, my);
			return;
		}
		Vitals v = Vitals.of(player);
		int ix = INNER_X, iw = INNER_W, oy = INNER_Y + 24;
		orb(g, ix + 24, oy, 21, v.bloodLitres() / Vitals.BLOOD_MAX, 0xFFC81E1E);
		orb(g, ix + iw - 24, oy, 21, v.sanity(), DollPalette.SANITY);
		ctext(g, f, "Blood", ix + 24, oy + 26, p.tan());
		ctext(g, f, String.format("%.1f L", v.bloodLitres()), ix + 24, oy + 36, p.value());
		ctext(g, f, "Sanity", ix + iw - 24, oy + 26, p.tan());
		ctext(g, f, Math.round(v.sanity() * 100) + "%", ix + iw - 24, oy + 36, DollPalette.SANITY);
		int cx0 = ix + 54, cw = iw - 108;
		String[][] rows = {
				{"Heart", v.bpm() + " bpm"},
				{"Pressure", v.systolic() + "/" + v.diastolic()},
				{"Oxygen", Math.round(v.oxygen() * 100) + "%"},
				{"Conscious", Math.round(v.conscious() * 100) + "%"}};
		int[] cols = {
				v.bpm() > 100 || v.bpm() < 50 ? DollPalette.WARN : p.value(),
				v.systolic() < 100 ? DollPalette.WARN : p.value(),
				v.oxygen() < 0.9f ? DollPalette.WARN : p.value(),
				v.conscious() < 0.9f ? DollPalette.WARN : p.value()};
		for (int j = 0; j < 4; j++) {
			text(g, f, rows[j][0], cx0, oy - 20 + j * 11, p.tan());
			rtext(g, f, rows[j][1], cx0 + cw, oy - 20 + j * 11, cols[j]);
		}
		int y = oy + 50;
		divider(g, p, ix, ix + iw, y);
		y += 7;
		int hw = (iw - 14) / 2;
		Object[][] bars = {
				{"Hunger", v.hunger(), Math.round(v.hunger() * 100) + "%", DollPalette.WARN},
				{"Thirst", v.thirst(), Math.round(v.thirst() * 100) + "%", 0xFF5AA8E8},
				{"Fatigue", v.fatigue(), Math.round(v.fatigue() * 100) + "%", v.fatigue() >= 0.8f ? DollPalette.BAD : v.fatigue() >= 0.5f ? DollPalette.WARN : p.tan()},
				{"Warmth", com.yeyito.backrooms.sleep.Warmth.comfort(v.warmthC()), Math.round(v.warmthC()) + " C",
						SleepWindow.tone(com.yeyito.backrooms.sleep.Warmth.comfort(v.warmthC()), false)}};
		for (int j = 0; j < 4; j++) {
			int x = ix + (j % 2) * (hw + 14), yy = y + (j / 2) * 18;
			text(g, f, (String) bars[j][0], x, yy, p.tan());
			rtext(g, f, (String) bars[j][2], x + hw, yy, p.value());
			bar(g, p, x, yy + 10, hw, (Float) bars[j][1], (Integer) bars[j][3], 3);
		}
		HealthCard.draw(g, f, p, player, mx, my);
		sleepButton(g, f, p, player, mx, my);
	}

	/**
	 * Someone else's Health tab (design/health/CARE.md): their blood and readings, how calm they are (a body: nothing),
	 * their card; no hunger, thirst, fatigue or warmth (you can't read those off someone). A body gets a Search button
	 * where Sleep would be.
	 */
	private static void patient(GuiGraphicsExtractor g, Font f, DollPalette p, Player player, net.minecraft.world.entity.LivingEntity who, int mx, int my) {
		com.yeyito.backrooms.health.Body b = HealthCard.bodyOf(who);
		boolean dead = !(who instanceof Player);
		int ix = INNER_X, iw = INNER_W, oy = INNER_Y + 24;
		orb(g, ix + 24, oy, 21, b.blood / Vitals.BLOOD_MAX, 0xFFC81E1E);
		ctext(g, f, "Blood", ix + 24, oy + 26, p.tan());
		ctext(g, f, String.format("%.1f L", b.blood), ix + 24, oy + 36, p.value());
		if (who instanceof Player other) {
			float calm = 1 - com.yeyito.backrooms.health.Care.panic(other);
			orb(g, ix + iw - 24, oy, 21, calm, DollPalette.SANITY);
			ctext(g, f, "Calm", ix + iw - 24, oy + 26, p.tan());
			ctext(g, f, Math.round(calm * 100) + "%", ix + iw - 24, oy + 36, DollPalette.SANITY);
		}
		int cx0 = ix + 54, cw = iw - 108;
		int bpm = dead ? 0 : b.heartRate(), sys = dead ? 0 : b.systolic();
		float conscious = dead ? 0 : b.conscious;
		String[][] rows = {
				{"Heart", dead ? "none" : bpm + " bpm"},
				{"Pressure", dead ? "none" : sys + "/" + b.diastolic()},
				{"Breathing", dead ? "no" : b.organs[com.yeyito.backrooms.health.Body.LUNGS] < 35 ? "laboured" : "yes"},
				{"Conscious", Math.round(conscious * 100) + "%"}};
		int[] cols = {
				dead || bpm > 100 || bpm < 50 ? DollPalette.WARN : p.value(),
				dead || sys < 100 ? DollPalette.WARN : p.value(),
				dead ? DollPalette.WARN : p.value(),
				conscious < 0.9f ? DollPalette.WARN : p.value()};
		for (int j = 0; j < 4; j++) {
			text(g, f, rows[j][0], cx0, oy - 20 + j * 11, p.tan());
			rtext(g, f, rows[j][1], cx0 + cw, oy - 20 + j * 11, cols[j]);
		}
		divider(g, p, ix, ix + iw, oy + 50);
		HealthCard.draw(g, f, p, player, mx, my);
		if (dead) button(g, f, p, "Search", null, mx, my);
	}

	// the Sleep button, bottom right of the Health tab
	private static final int SLEEP_W = 50, SLEEP_H = 14, SLEEP_Y = HealthCard.KIT_Y + 22;

	static int[] sleepButtonCentre(int left, int top) {
		return new int[]{left + INNER_X + INNER_W - SLEEP_W / 2, top + SLEEP_Y + SLEEP_H / 2};
	}

	static boolean onSleepButton(double mx, double my) {
		int x1 = INNER_X + INNER_W;
		return mx >= x1 - SLEEP_W && mx < x1 && my >= SLEEP_Y && my < SLEEP_Y + SLEEP_H;
	}

	private static void sleepButton(GuiGraphicsExtractor g, Font f, DollPalette p, Player player, int mx, int my) {
		button(g, f, p, "Sleep", com.yeyito.backrooms.sleep.Sleep.refusal(player), mx, my);
	}

	/** The button bottom right of the Health tab (Sleep; Search on a body). */
	private static void button(GuiGraphicsExtractor g, Font f, DollPalette p, String label, @org.jspecify.annotations.Nullable String why, int mx, int my) {
		int x1 = INNER_X + INNER_W, x0 = x1 - SLEEP_W;
		boolean hov = onSleepButton(mx, my);
		g.fill(x0, SLEEP_Y, x1, SLEEP_Y + SLEEP_H, hov ? 0xFF2A2418 : 0xFF141210);
		ring(g, x0, SLEEP_Y, SLEEP_W, SLEEP_H, hov ? p.gold() : why == null ? p.goldDark() : p.edge());
		ctext(g, f, label, (x0 + x1) / 2, SLEEP_Y + 3, why != null ? p.tanDark() : hov ? p.gold() : p.tan());
	}

	/** Liquid orb: drawn column by column with a slow surface wave, then the glass sprite on top. */
	static void orb(GuiGraphicsExtractor g, int cx, int cy, int r, float frac, int col) {
		frac = Math.max(0, Math.min(1, frac));
		int hi = lerp(col, 0xFFFFFFFF, 0.35f), lo = mul(col, 0.35f);
		int level = cy + r - (int) (2 * r * frac);
		double t = (Util.getMillis() % 100000L) / 1000.0 * 0.35;
		for (int x = cx - r; x <= cx + r; x++) {
			double dx = x - cx + 0.5;
			double half = Math.sqrt(Math.max(0, r * r - dx * dx));
			int top = (int) Math.ceil(cy - 0.5 - half), bot = (int) Math.floor(cy - 0.5 + half);
			if (bot < top) continue;
			int surf = level + (int) Math.round(Math.sin((x + t * 20) * 0.5));
			if (surf > top) g.fill(x, top, x + 1, Math.min(surf, bot + 1), 0xFF0A0808);
			int y0 = Math.max(top, surf);
			if (y0 <= bot) {
				float k0 = (y0 - (cy - r)) / (2f * r) * 0.9f, k1 = (bot - (cy - r)) / (2f * r) * 0.9f;
				g.fillGradient(x, y0, x + 1, bot + 1, lerp(hi, lo, k0), lerp(hi, lo, k1));
				if (y0 == surf) g.fill(x, y0, x + 1, y0 + 1, lerp(lerp(hi, lo, k0), 0xFFFFFFFF, 0.35f));
			}
		}
		g.blitSprite(RenderPipelines.GUI_TEXTURED, ORB, cx - 24, cy - 24, 48, 48);
	}

	// ---------- Level ----------
	static void level(GuiGraphicsExtractor g, Font f, DollPalette p, Player player, LevelInfo info) {
		int ix = INNER_X, iw = INNER_W, iy = INNER_Y;
		if (info.isLevel()) {
			int w = big(g, f, "LEVEL " + info.number(), ix, iy - 1, p.gold());
			text(g, f, info.name(), ix + w + 10, iy + 7, p.tan());
		} else {
			big(g, f, info.name().toUpperCase(java.util.Locale.ROOT), ix, iy - 1, p.gold());
		}
		int mx = ix, my = iy + 26, mw = LevelMapView.W, mh = LevelMapView.H;
		LevelMapView.draw(g, p, player, mx, my, info.exits());
		ring(g, mx - 1, my - 1, mw + 2, mh + 2, p.edge());
		ctext(g, f, "N", mx + mw - 7, my + 3, p.gold());
		// Exits found or heard of, then the ones still unknown.
		int y = iy + 196;
		for (LevelInfo.Exit e : info.exits()) {
			g.fill(ix, y + 2, ix + 4, y + 6, e.color());
			text(g, f, e.name(), ix + 8, y, p.value());
			if (!e.status().isEmpty()) rtext(g, f, e.status(), ix + iw, y, e.color());
			y += 11;
		}
		g.fill(ix, y + 2, ix + 4, y + 6, p.tanDark());
		text(g, f, "? ? ?", ix + 8, y, p.tanDark());
	}
}
