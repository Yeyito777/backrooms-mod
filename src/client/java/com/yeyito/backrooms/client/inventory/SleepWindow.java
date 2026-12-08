package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.sleep.Rest;
import com.yeyito.backrooms.sleep.Sleep;
import com.yeyito.backrooms.sleep.SleepQuality;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.inventory.Draw.*;

/**
 * Before sleeping (design/health/SLEEP.md): how well you would sleep here and why, how long for, and Sleep. Opens
 * over the paper-doll screen like a minigame, from the Health tab's Sleep button or a bed.
 */
public final class SleepWindow {
	static final int W = 220;
	private static final int ROW = 11;

	private final Player player;
	private final @Nullable BlockPos bed;
	private SleepQuality.Report report;
	private long at;
	boolean done;
	private int wx, wy, h;

	SleepWindow(Player player, @Nullable BlockPos bed) {
		this.player = player;
		this.bed = bed;
		this.report = SleepQuality.of(player, bed);
		this.at = Util.getMillis();
	}

	/** Tests: the report shown and the Sleep button's centre (absolute GUI px, valid after the first frame). */
	public SleepQuality.Report report() {
		return report;
	}

	public int[] sleepButton() {
		int[] b = buttons()[1];
		return new int[]{(b[0] + b[2]) / 2, (b[1] + b[3]) / 2};
	}

	static int tone(float v, boolean base) {
		if (base) return v >= 0.8f ? DollPalette.GOOD : v >= 0.55f ? DollPalette.WARN : DollPalette.BAD;
		return v >= 1 ? DollPalette.GOOD : v >= 0.8f ? DollPalette.WARN : DollPalette.BAD;
	}

	private int[][] buttons() {
		int y = wy + h - 22;
		return new int[][]{{wx + W - 112, y, wx + W - 62, y + 14}, {wx + W - 56, y, wx + W - 10, y + 14}};
	}

	void draw(GuiGraphicsExtractor g, Font f, DollPalette p, int sw, int sh, int mx, int my) {
		if (Util.getMillis() - at > 500) {
			report = SleepQuality.of(player, bed);
			at = Util.getMillis();
		}
		int rows = report.factors().size();
		h = 50 + rows * ROW + 30;
		wx = (sw - W) / 2;
		wy = (sh - h) / 2;
		g.fill(0, 0, sw, sh, 0xB0000000);
		frame(g, p, wx, wy, W, h, 0xF2080809);
		int x = wx + 12, xr = wx + W - 12, y = wy + 10;
		float q = report.quality();
		big(g, f, report.word(), x, y, tone(q, true));
		rtext(g, f, Math.round(q * 100) + "%", xr, y + 6, p.value());
		bar(g, p, x, y + 22, W - 24, q, tone(q, true), 3);
		y += 34;
		for (SleepQuality.Factor fa : report.factors()) {
			g.text(f, fa.label(), x, y, p.tan(), false);
			rtext(g, f, fa.note(), xr, y, tone(fa.value(), fa == report.factors().get(0)));
			y += ROW;
		}
		y += 6;
		divider(g, p, x, xr, y - 3);
		Rest r = Sleep.rest(player);
		String why = Sleep.refusal(player);
		String hours = why != null ? why : "About " + SleepQuality.hours(r.fatigue, q) + (SleepQuality.hours(r.fatigue, q) == 1 ? " hour" : " hours");
		text(g, f, hours, x, wy + h - 19, why != null ? p.tanDark() : p.tan());
		int[][] b = buttons();
		button(g, f, p, b[0], "Cancel", true, mx, my);
		button(g, f, p, b[1], "Sleep", why == null, mx, my);
	}

	private static void button(GuiGraphicsExtractor g, Font f, DollPalette p, int[] b, String s, boolean on, int mx, int my) {
		boolean hov = on && mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3];
		g.fill(b[0], b[1], b[2], b[3], hov ? 0xFF2A2418 : 0xFF141210);
		ring(g, b[0], b[1], b[2] - b[0], b[3] - b[1], on ? (hov ? p.gold() : p.goldDark()) : p.edge());
		ctext(g, f, s, (b[0] + b[2]) / 2, b[1] + 3, on ? (hov ? p.gold() : p.tan()) : p.tanDark());
	}

	void mouseClicked(double mx, double my, int button) {
		if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			done = true;
			return;
		}
		if (button != InputConstants.MOUSE_BUTTON_LEFT) return;
		int[][] b = buttons();
		if (in(b[0], mx, my) || !(mx >= wx && mx < wx + W && my >= wy && my < wy + h)) done = true;
		else if (in(b[1], mx, my) && Sleep.refusal(player) == null) sleep();
	}

	/** Lies down: the server starts the sleep; the screen closes. */
	void sleep() {
		ClientPlayNetworking.send(new Sleep.Start(Optional.ofNullable(bed)));
		com.yeyito.backrooms.client.sound.UiSounds.play(com.yeyito.backrooms.client.sound.UiSounds.SELECT);
		done = true;
		Minecraft.getInstance().gui.setScreen(null);
	}

	private static boolean in(int[] b, double mx, double my) {
		return mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3];
	}
}
