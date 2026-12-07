package com.yeyito.backrooms.client.text;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The aged paper page of the book screens (tools/gen_paper.py) and the ink page arrows on it. */
public final class Paper {
	public static final Identifier PAGE = Identifier.fromNamespaceAndPath("backrooms", "textures/gui/paper.png");
	public static final int W = 148, H = 180;
	/** Where the page sits in vanilla's 192 x 192 book image (its text runs from x 36 to 150, y 30 to 158). */
	public static final int DX = 19, DY = 4;
	public static final int INK = 0xFF2A2219, INK_FAINT = 0xFF8C7D63;

	private Paper() {}

	/** The page, given the top-left of vanilla's book image. */
	public static void page(GuiGraphicsExtractor g, int bookX, int bookY) {
		g.fill(bookX + DX + 2, bookY + DY + 3, bookX + DX + W + 2, bookY + DY + H + 3, 0x66000000);
		g.blit(RenderPipelines.GUI_TEXTURED, PAGE, bookX + DX, bookY + DY, 0, 0, W, H, W, H, W, H);
	}

	/** A page arrow in vanilla's 23 x 13 page button box: faint ink, dark while hovered. */
	public static void arrow(GuiGraphicsExtractor g, int x, int y, boolean forward, boolean hovered) {
		int col = hovered ? INK : INK_FAINT;
		int cy = y + 6, x0 = x + 5, x1 = x + 18;
		g.fill(x0, cy, x1, cy + 1, col);
		for (int i = 0; i < 4; i++) {
			int hx = forward ? x1 - 1 - i : x0 + i;
			g.fill(hx, cy - i, hx + 1, cy + i + 1, col);
		}
	}
}
