package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.NativeImage;
import com.yeyito.backrooms.client.level.ExploredMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * The Level tab's map (design/inventory/paper-doll/3-level.png): north up, 2 GUI px per block, centred on the player.
 * Walls are 1 px gold lines, seen floor a faint warm wash, both fading with distance from the player; the recent path
 * is a dotted line. The picture is a texture re-drawn at most five times a second; the arrow and markers go on top.
 */
final class LevelMapView {
	static final int W = 244, H = 160, PX = 2;
	private static final int FADE = 44, BG = 0xFF030303, TRAIL = 0xE8D8A8;
	private static final Identifier TEX = Identifier.fromNamespaceAndPath("backrooms", "dynamic/level_map");
	private static DynamicTexture texture;
	private static long bakedAt;
	private static int bakedVersion = -1, bakedX, bakedZ;
	private static DollPalette bakedPalette;

	private LevelMapView() {}

	/** Draws the map with its top-left at (x, y); the frame around it is the caller's. */
	static void draw(GuiGraphicsExtractor g, DollPalette p, Player player, int x, int y, List<LevelInfo.Exit> exits) {
		int px = player.getBlockX(), pz = player.getBlockZ();
		long now = Util.getMillis();
		boolean stale = bakedVersion != ExploredMap.version() || px != bakedX || pz != bakedZ || p != bakedPalette;
		if (texture == null || (stale && now - bakedAt >= 200)) bake(p, px, pz, now);
		g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y, 0, 0, W, H, W, H, W, H, 0xFFFFFFFF);
		// Markers and the arrow follow the baked centre so they stay on the picture between bakes.
		for (LevelInfo.Exit e : exits) {
			if (e.at() == null) continue;
			int ex = x + cx(e.at()[0] - bakedX) + 1, ey = y + cy(e.at()[1] - bakedZ) + 1;
			if (ex < x + 3 || ey < y + 4 || ex > x + W - 3 || ey > y + H - 4) continue;
			g.fill(ex - 2, ey - 3, ex + 3, ey + 4, e.color());
			g.fill(ex - 1, ey - 2, ex + 2, ey + 4, Draw.mul(e.color(), 0.25f));
		}
		arrow(g, x + W / 2, y + H / 2, player.getYRot());
	}

	/** Texel of a block's top-left corner, relative to the player's block. */
	private static int cx(int dx) {
		return W / 2 - 1 + dx * PX;
	}

	private static int cy(int dz) {
		return H / 2 - 1 + dz * PX;
	}

	private static void bake(DollPalette p, int px, int pz, long now) {
		if (texture == null) {
			texture = new DynamicTexture(() -> "Backrooms level map", W, H, true);
			Minecraft.getInstance().getTextureManager().register(TEX, texture);
		}
		NativeImage img = texture.getPixels();
		img.fillRect(0, 0, W, H, BG);
		int floor = p == DollPalette.LOW ? 0xFF2E2713 : 0xFF3A3118, wall = p.gold();
		int rx = W / (2 * PX) + 1, rz = H / (2 * PX) + 1;
		for (int dz = -rz; dz <= rz; dz++) {
			for (int dx = -rx; dx <= rx; dx++) {
				int x = px + dx, z = pz + dz;
				byte v = ExploredMap.at(x, z);
				if (v == ExploredMap.UNKNOWN) continue;
				double vis = Math.max(0, 1 - Math.sqrt(dx * dx + dz * dz) / FADE);
				float a = (float) (50 + 205 * vis) / 255f;
				int bg = blend(BG, floor, a * 0.45f), ink = blend(bg, wall, a);
				int tx = cx(dx), ty = cy(dz);
				for (int j = 0; j < PX; j++) for (int i = 0; i < PX; i++) put(img, tx + i, ty + j, bg);
				if (v != ExploredMap.WALL) continue;
				// A wall is a 1 px line through its corner texel, joined to the walls beside it; a lone pillar a dot.
				boolean e = ExploredMap.at(x + 1, z) == ExploredMap.WALL, s = ExploredMap.at(x, z + 1) == ExploredMap.WALL;
				boolean w = ExploredMap.at(x - 1, z) == ExploredMap.WALL, n = ExploredMap.at(x, z - 1) == ExploredMap.WALL;
				put(img, tx, ty, ink);
				if (e) put(img, tx + 1, ty, ink);
				if (s) put(img, tx, ty + 1, ink);
				if (!e && !s && !w && !n) {
					put(img, tx + 1, ty, ink);
					put(img, tx, ty + 1, ink);
					put(img, tx + 1, ty + 1, ink);
				}
			}
		}
		trail(img, px, pz);
		texture.upload();
		bakedAt = now;
		bakedVersion = ExploredMap.version();
		bakedX = px;
		bakedZ = pz;
		bakedPalette = p;
	}

	/** The recent path as dots every 3 px through block centres; teleports break the line. */
	private static void trail(NativeImage img, int px, int pz) {
		int[] prev = null;
		int step = 0;
		for (int[] pt : ExploredMap.trail()) {
			if (ExploredMap.isBreak(pt)) {
				prev = null;
				continue;
			}
			if (prev != null) {
				int x0 = cx(prev[0] - px) + 1, y0 = cy(prev[1] - pz) + 1, x1 = cx(pt[0] - px) + 1, y1 = cy(pt[1] - pz) + 1;
				int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
				for (int k = 1; k <= n; k++, step++) {
					if (step % 3 != 0) continue;
					int x = x0 + Math.round((x1 - x0) * k / (float) n), y = y0 + Math.round((y1 - y0) * k / (float) n);
					if (x >= 0 && y >= 0 && x < W && y < H) put(img, x, y, blend(img.getPixel(x, y), 0xFF000000 | TRAIL, 170 / 255f));
				}
			}
			prev = pt;
		}
	}

	private static void put(NativeImage img, int x, int y, int argb) {
		if (x >= 0 && y >= 0 && x < W && y < H) img.setPixel(x, y, argb);
	}

	private static int blend(int under, int over, float a) {
		int r = Math.round(((under >> 16) & 255) * (1 - a) + ((over >> 16) & 255) * a);
		int gg = Math.round(((under >> 8) & 255) * (1 - a) + ((over >> 8) & 255) * a);
		int b = Math.round((under & 255) * (1 - a) + (over & 255) * a);
		return 0xFF000000 | r << 16 | gg << 8 | b;
	}

	// ---------- the player arrow ----------

	private static final String[] NORTH = {"..o..", ".ooo.", "ooooo", "oo.oo"}, NORTH_EAST = {"...oo", ".oooo", "..ooo", "..o.o"};
	private static final String[][] ARROWS = new String[8][];

	static {
		for (int d = 0; d < 8; d++) {
			String[] a = d % 2 == 0 ? NORTH : NORTH_EAST;
			for (int k = 0; k < d / 2; k++) a = turn(a);
			ARROWS[d] = a;
		}
	}

	/** The white arrow pointing where the player faces, in 8 directions. */
	private static void arrow(GuiGraphicsExtractor g, int cx, int cy, float yaw) {
		// Minecraft yaw 180 faces north, 270 east: clockwise from north on a north-up map.
		String[] a = ARROWS[Math.floorMod(Math.round((yaw - 180f) / 45f), 8)];
		int h = a.length, w = a[0].length(), x0 = cx - w / 2, y0 = cy - h / 2;
		for (int j = 0; j < h; j++)
			for (int i = 0; i < w; i++)
				if (a[j].charAt(i) == 'o') g.fill(x0 + i, y0 + j, x0 + i + 1, y0 + j + 1, 0xFFFFFFFF);
	}

	/** The pattern turned a quarter clockwise. */
	private static String[] turn(String[] a) {
		int h = a.length, w = a[0].length();
		String[] out = new String[w];
		for (int i = 0; i < w; i++) {
			StringBuilder b = new StringBuilder();
			for (int j = h - 1; j >= 0; j--) b.append(a[j].charAt(i));
			out[i] = b.toString();
		}
		return out;
	}
}
