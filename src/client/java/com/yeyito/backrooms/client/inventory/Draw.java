package com.yeyito.backrooms.client.inventory;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.ChatFormatting;
import org.joml.Quaternionfc;
import org.joml.Vector2f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** Small drawing helpers shared by the doll screen and its tabs (mirrors design/tools/pdoll.py). */
final class Draw {
	static final Identifier GLOW = Identifier.fromNamespaceAndPath("backrooms", "textures/gui/doll_glow.png");

	private Draw() {}

	/** Entity previews take absolute screen coordinates and ignore the GUI pose, including the small-window scale. */
	static void entity(GuiGraphicsExtractor g, EntityRenderState state, float size, Vector3fc translation,
			Quaternionfc rotation, @Nullable Quaternionfc camera, int x0, int y0, int x1, int y1) {
		float fit = g.pose().m00();
		g.entity(state, size * fit, translation, rotation, camera,
				Math.round(x0 * fit), Math.round(y0 * fit), Math.round(x1 * fit), Math.round(y1 * fit));
	}

	static void ring(GuiGraphicsExtractor g, int x, int y, int w, int h, int col) {
		g.fill(x, y, x + w, y + 1, col);
		g.fill(x, y + h - 1, x + w, y + h, col);
		g.fill(x, y + 1, x + 1, y + h - 1, col);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, col);
	}

	/** Deferred tooltips also need the mouse in screen space. */
	static void tooltip(GuiGraphicsExtractor g, Font f, Component text, int mx, int my) {
		Vector2f at = g.pose().transformPosition(mx, my, new Vector2f());
		g.setTooltipForNextFrame(f, text, Math.round(at.x), Math.round(at.y));
	}

	/** Panel: near-black fill, black / dark-gold / inner rings, gold studs on the corners. */
	static void frame(GuiGraphicsExtractor g, DollPalette p, int x, int y, int w, int h, int bg) {
		g.fill(x, y, x + w, y + h, bg);
		ring(g, x, y, w, h, 0xFF000000);
		ring(g, x + 1, y + 1, w - 2, h - 2, p.goldDark());
		ring(g, x + 2, y + 2, w - 4, h - 4, p.ringIn());
		int[][] corners = {{x + 1, y + 1}, {x + w - 2, y + 1}, {x + 1, y + h - 2}, {x + w - 2, y + h - 2}};
		for (int[] c : corners) {
			g.fill(c[0] - 1, c[1], c[0] + 2, c[1] + 1, p.gold());
			g.fill(c[0], c[1] - 1, c[0] + 1, c[1] + 2, p.gold());
		}
	}

	/** Dark slot behind an 16 x 16 item at (x, y). */
	static void slot(GuiGraphicsExtractor g, DollPalette p, int x, int y) {
		g.fill(x - 1, y - 1, x + 17, y + 17, p.slotBg());
		ring(g, x - 1, y - 1, 18, 18, p.edge());
	}

	static void divider(GuiGraphicsExtractor g, DollPalette p, int x0, int x1, int y) {
		g.fill(x0, y, x1, y + 1, p.edge());
		int m = (x0 + x1) / 2;
		g.fill(m - 1, y, m + 2, y + 1, p.goldDark());
		g.fill(m, y - 1, m + 1, y + 2, p.goldDark());
	}

	static void text(GuiGraphicsExtractor g, Font f, String s, int x, int y, int col) {
		g.text(f, s, x, y, col, true);
	}

	static void rtext(GuiGraphicsExtractor g, Font f, String s, int xr, int y, int col) {
		g.text(f, s, xr - f.width(s), y, col, true);
	}

	static void ctext(GuiGraphicsExtractor g, Font f, String s, int xc, int y, int col) {
		g.text(f, s, xc - f.width(s) / 2, y, col, true);
	}

	static Component bold(String s) {
		return Component.literal(s).withStyle(ChatFormatting.BOLD);
	}

	/** Bold text at 2x, as the mockups' big() helper. */
	static int big(GuiGraphicsExtractor g, Font f, String s, int x, int y, int col) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(2, 2);
		g.text(f, bold(s), 0, 0, col, true);
		g.pose().popMatrix();
		return f.width(bold(s)) * 2;
	}

	/** Soft round light/shadow stretched over a box. */
	static void glow(GuiGraphicsExtractor g, int x, int y, int w, int h, int argb) {
		g.blit(RenderPipelines.GUI_TEXTURED, GLOW, x, y, 0, 0, w, h, 64, 64, 64, 64, argb);
	}

	static int lerp(int c1, int c2, float t) {
		int a = (int) ((c1 >>> 24) + ((c2 >>> 24) - (c1 >>> 24)) * t);
		int r = (int) ((c1 >> 16 & 255) + ((c2 >> 16 & 255) - (c1 >> 16 & 255)) * t);
		int gg = (int) ((c1 >> 8 & 255) + ((c2 >> 8 & 255) - (c1 >> 8 & 255)) * t);
		int b = (int) ((c1 & 255) + ((c2 & 255) - (c1 & 255)) * t);
		return a << 24 | r << 16 | gg << 8 | b;
	}

	static int mul(int c, float k) {
		int r = Math.min(255, (int) ((c >> 16 & 255) * k));
		int gg = Math.min(255, (int) ((c >> 8 & 255) * k));
		int b = Math.min(255, (int) ((c & 255) * k));
		return (c & 0xFF000000) | r << 16 | gg << 8 | b;
	}

	static int alpha(int c, int a) {
		return a << 24 | (c & 0xFFFFFF);
	}

	/** Labelled bar (Health tab): black box, edge ring, gradient fill, light top line. */
	static void bar(GuiGraphicsExtractor g, DollPalette p, int x, int y, int w, float frac, int col, int h) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
		ring(g, x - 1, y - 1, w + 2, h + 2, p.edge());
		g.fill(x, y, x + w, y + h, 0xFF121110);
		int f = (int) (w * Math.max(0, Math.min(1, frac)));
		if (f > 0) {
			g.fillGradient(x, y, x + f, y + h, mul(col, 1.15f), mul(col, 0.6f));
			g.fill(x, y, x + f, y + 1, alpha(lerp(col, 0xFFFFFFFF, 0.4f), 200));
		}
	}
}
