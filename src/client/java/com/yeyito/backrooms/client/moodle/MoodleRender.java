package com.yeyito.backrooms.client.moodle;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Status effects E1 "Corner row" (design/effects/): moodles in a row in the bottom-left corner, level with the
 * hotbar. In game: icons only, low-importance ones hidden. With an inventory open: all of them, and hovering one
 * shows its name and line to the right of the row (no box). Shapes match design/tools/effects.py.
 */
public final class MoodleRender {
	public static final int SIZE = 18, STRIDE = 20, LEFT = 6;
	private static final int[] BAD_FILL = {0x1E1B1D, 0x5E1C20, 0xA42024, 0xE02C2C};
	private static final int[] GOOD_FILL = {0x1E4524, 0x3C9644};
	private static final int RING = 0xD6D4D0, RING_LO = 0x8C8A88, RING_OFF = 0x343230;
	private static final String[] CIRCLE = {
			"......kkkkkk......",
			"....kkwwwwwwkk....",
			"...kwwffffffwwk...",
			"..kwffffffffffwk..",
			".kwffffffffffffwk.",
			".kwffffffffffffwk.",
			"kwffffffffffffffwk",
			"kwffffffffffffffwk",
			"kwffffffffffffffwk",
			"kwffffffffffffffwk",
			"kwffffffffffffffwk",
			"kwffffffffffffffwk",
			".kwffffffffffffwk.",
			".kwffffffffffffwk.",
			"..kwffffffffffwk..",
			"...kwwffffffwwk...",
			"....kkwwwwwwkk....",
			"......kkkkkk......"};
	private static final String[] SQUARE = new String[18];
	static {
		SQUARE[0] = SQUARE[17] = "..kkkkkkkkkkkkkk..";
		SQUARE[1] = SQUARE[16] = ".kwwwwwwwwwwwwwwk.";
		for (int i = 2; i < 16; i++) SQUARE[i] = "kwffffffffffffffwk";
	}

	private MoodleRender() {}

	/** In game, from the HUD (replaces vanilla's effect boxes in the top-right). */
	public static void hud(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (mc.gui.screen() != null && mc.gui.screen().showsActiveEffects()) return;   // the screen draws them itself
		List<Moodles.Shown> list = Moodles.current(mc.player).stream().filter(Moodles.Shown::important).toList();
		row(g, mc.font, list, g.guiHeight() - 21, Integer.MIN_VALUE, Integer.MIN_VALUE);
	}

	/** With an inventory open: every moodle, hover to read one. */
	public static void inventory(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		row(g, mc.font, Moodles.current(mc.player), g.guiHeight() - 21, mouseX, mouseY);
	}

	private static void row(GuiGraphicsExtractor g, Font font, List<Moodles.Shown> list, int y, int mouseX, int mouseY) {
		Moodles.Shown hovered = null;
		for (int i = 0; i < list.size(); i++) {
			int x = LEFT + i * STRIDE;
			boolean hov = mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE;
			if (hov) hovered = list.get(i);
			draw(g, x, hov ? y - 1 : y, list.get(i));
		}
		if (hovered != null) {
			int tx = LEFT + list.size() * STRIDE + 4;
			g.text(font, hovered.name(), tx, y, 0xFFFFFFFF);
			if (!hovered.line().getString().isEmpty()) g.text(font, hovered.line(), tx, y + 10, 0xFFAAAAAA);
		}
	}

	/** One 18x18 moodle: circle (bad) or rounded square (good), fill by level, light ring (drains if timed). */
	public static void draw(GuiGraphicsExtractor g, int x, int y, Moodles.Shown s) {
		String[] mask = s.good() ? SQUARE : CIRCLE;
		int fill = (s.good() ? GOOD_FILL : BAD_FILL)[s.level()];
		float timer = s.timer();
		for (int r = 0; r < SIZE; r++) {
			float t = r / 17f;
			int fc = lerp(lerp(fill, 0xFFFFFF, 0.10f), mul(fill, 0.78f), t);
			int rc = lerp(RING, RING_LO, t);
			String row = mask[r];
			int c = 0;
			while (c < SIZE) {
				char ch = row.charAt(c);
				if (ch == 'w' && timer >= 0) {
					double ang = (Math.toDegrees(Math.atan2(c - 8.5, -(r - 8.5))) + 360) % 360;
					g.fill(x + c, y + r, x + c + 1, y + r + 1, 0xFF000000 | (ang <= timer * 360 ? rc : RING_OFF));
					c++;
					continue;
				}
				int e = c;
				while (e < SIZE && row.charAt(e) == ch) e++;
				if (ch != '.') g.fill(x + c, y + r, x + e, y + r + 1, 0xFF000000 | (ch == 'k' ? 0 : ch == 'f' ? fc : rc));
				c = e;
			}
		}
		if (s.kind() != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, s.kind().sprite(), x + 4, y + 4, 11, 11);
		else if (s.effect() != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(s.effect()), x + 3, y + 3, 12, 12);
	}

	private static int lerp(int a, int b, float t) {
		int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
		int gg = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | gg << 8 | bl;
	}

	private static int mul(int c, float k) {
		return Math.min(255, (int) ((c >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((c >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((c & 255) * k));
	}
}
