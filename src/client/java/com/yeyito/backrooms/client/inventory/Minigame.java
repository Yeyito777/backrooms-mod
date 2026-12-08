package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Treatment;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;

import static com.yeyito.backrooms.client.inventory.Draw.*;

/**
 * A hand treatment on screen, as in Casualties: Unknown (design/health/2-wrap.png, 4-minigames.png, 6-amputate.png):
 * the screen dims, a window shows the limb large, cut from the player's own skin (front face, base layer with the
 * outer layer on top), and one line of guide under it. The tool is only the stack on the cursor. Pain shakes the
 * hand. Esc or right-click stops early and keeps what was done.
 */
public final class Minigame {
	static final int W = 296, H = 172;
	private static final int STITCHES = 5;
	/** Wrap: the most passes over the front before it ends anyway, and how much of the wound counts as covered. */
	private static final int WRAP_MAX = 8;
	private static final float WRAP_DONE = 0.92f;
	private static final int CLOTH = 0xFFE8E2CE, CLOTH_WEFT = 0xFFE1DAC5, CLOTH_SEAM = 0xFF9C927E, CLOTH_LIT = 0xFFF6F2E6,
			CLOTH_FOLD = 0xFFB4AA94;

	final int action;
	final BodyPart part;
	final ItemStack tool;
	private final Player player;
	private final RandomSource random = RandomSource.create();
	boolean done;

	// layout (absolute GUI px), set each frame
	private int wx, wy, lx, ly, lw, lh;
	private boolean held;
	private double smx, smy;   // the shaken cursor
	private double lastY = Double.NaN;
	private long lastMs;

	// wrap: the part as a cylinder seen from the front; u runs along it, v across. The band is pinned at anchorU on one
	// edge (side +1: the v-max edge) and runs to the roll in the hand; carried past the far edge it lays a pass, over the
	// front from the v-max edge, round the back from the v-min edge. Passes are {u0, u1, front 1/0}.
	private final List<float[]> passes = new ArrayList<>();
	private float anchorU = Float.NaN;
	private int anchorSide = 1;
	private double prevX = Double.NaN, prevY;
	private float unrolled;
	// stitch
	private int stitched, misses;
	// set
	private float offX = 11, offY = 16, angle = 14;
	private int hits;
	// pull
	private boolean grabbing;
	private float pulled, tear;
	// saw
	private float saw, sent;

	Minigame(int action, BodyPart part, ItemStack tool, Player player) {
		this.action = action;
		this.part = part;
		this.tool = tool.copyWithCount(1);
		this.player = player;
		Body b = HealthCard.body(player);
		this.saw = sent = b.part(part).saw;
	}

	/** Tests: the limb's rectangle {x, y, w, h} and the window's {x, y}, absolute GUI px (valid after the first frame). */
	public int[] limbRect() {
		return new int[]{lx, ly, lw, lh, wx, wy};
	}

	/** Tests: stitch point i, the saw line's x, the shard's anchor. */
	public int[] stitchPoint(int i) {
		return new int[]{stitchX(i), ly + lh / 2};
	}

	public int sawLine() {
		return sawX();
	}

	public boolean done() {
		return done;
	}

	private String guide() {
		return switch (action) {
			case Treatment.WRAP -> "Drag the dressing round and round the limb.";
			case Treatment.STITCH -> "Click along the cut.";
			case Treatment.SET -> "Strike it home; each hit hurts.";
			case Treatment.PULL -> tool.isEmpty() ? "Pull the shard slowly, or it tears." : "Draw the shard out.";
			case Treatment.SAW -> "Saw through the limb.";
			default -> "";
		};
	}

	// ---------- the limb from the skin ----------
	/** Front faces: {base u, v, overlay u, v} and size in skin px. */
	private int[] face() {
		boolean slim = player instanceof AbstractClientPlayer cp && cp.getSkin().model() == PlayerModelType.SLIM;
		int aw = slim ? 3 : 4;
		return switch (part) {
			case HEAD -> new int[]{8, 8, 40, 8, 8, 8};
			case TORSO -> new int[]{20, 20, 20, 36, 8, 12};
			case RIGHT_ARM -> new int[]{44, 20, 44, 36, aw, 12};
			case LEFT_ARM -> new int[]{36, 52, 52, 52, aw, 12};
			case RIGHT_LEG -> new int[]{4, 20, 4, 36, 4, 12};
			case LEFT_LEG -> new int[]{20, 52, 4, 52, 4, 12};
		};
	}

	private Identifier skin() {
		if (player instanceof AbstractClientPlayer cp) return cp.getSkin().body().texturePath();
		return Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");
	}

	/** Lays the limb out: arms and legs lie along the window (shoulder or hip on the left), head and torso stand. */
	private void layout(int sw, int sh) {
		wx = (sw - W) / 2;
		wy = (sh - H) / 2;
		int[] f = face();
		int k = part.limb() ? 13 : part == BodyPart.HEAD ? 11 : 8;
		if (part.limb()) {
			lw = f[5] * k;
			lh = f[4] * k;
		} else {
			lw = f[4] * k;
			lh = f[5] * k;
		}
		lx = wx + (W - lw) / 2;
		ly = wy + 14 + (H - 40 - lh) / 2;
	}

	private void drawLimb(GuiGraphicsExtractor g, int x, int y, int w, int h, int fromRow, int rows) {
		int[] f = face();
		Identifier tex = skin();
		if (part.limb()) {
			// rotate a quarter turn counter-clockwise: the top of the limb (shoulder, hip) ends up on the left
			int k = h / f[4];
			g.pose().pushMatrix();
			g.pose().translate(x, y + h);
			g.pose().rotate((float) (-Math.PI / 2));
			g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, f[0], f[1] + fromRow, h, rows * k, f[4], rows, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, f[2], f[3] + fromRow, h, rows * k, f[4], rows, 64, 64);
			g.pose().popMatrix();
		} else {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, f[0], f[1], w, h, f[4], f[5], 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, f[2], f[3], w, h, f[4], f[5], 64, 64);
		}
	}

	// ---------- frame ----------
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int sw, int sh, int mx, int my) {
		layout(sw, sh);
		shake(mx, my);
		long now = Util.getMillis();
		g.fill(0, 0, sw, sh, 0xB0000000);
		frame(g, p, wx, wy, W, H, 0xF2080809);
		int cutY = ly + lh / 2;
		if (action == Treatment.WRAP) {
			if (Float.isNaN(anchorU)) anchorU = woundU()[0] + hw() * 0.2f;
			if (anchorSide < 0) liveBand(g);   // round the back: the limb hides it
		}
		switch (action) {
			case Treatment.SET -> drawSet(g, p);
			default -> drawLimb(g, lx, ly, lw, lh, 0, face()[5]);
		}
		Body b = HealthCard.body(player);
		if (action == Treatment.WRAP || action == Treatment.STITCH || action == Treatment.PULL) {
			// the wound across the middle
			int bleedDots = (int) Math.min(14, 3 + b.part(part).bleed * 60);
			RandomSource r = RandomSource.create(part.ordinal() * 31L);
			g.fill(lx + lw / 6, cutY - 1, lx + lw * 5 / 6, cutY + 2, 0xFF5A0608);
			g.fill(lx + lw / 6, cutY, lx + lw * 5 / 6, cutY + 1, 0xFF9C1418);
			for (int i = 0; i < bleedDots; i++) {
				int x = lx + lw / 6 + r.nextInt(lw * 2 / 3), y = cutY - 8 + r.nextInt(16);
				g.fill(x, y, x + 2, y + 2, 0xFFB01418);
			}
		}
		switch (action) {
			case Treatment.WRAP -> drawWrap(g, p, b.part(part).bleed, now);
			case Treatment.STITCH -> {
				for (int i = 0; i < STITCHES; i++) {
					int x = stitchX(i);
					if (i < stitched) {
						for (int d = -4; d <= 4; d++) {
							g.fill(x + d, cutY + d, x + d + 1, cutY + d + 1, 0xFF161212);
							g.fill(x + d, cutY - d, x + d + 1, cutY - d + 1, 0xFF161212);
						}
					} else g.fill(x - 1, cutY - 5, x + 1, cutY - 3, i == stitched ? 0xFFD2C8A0 : 0x80D2C8A0);
				}
			}
			case Treatment.PULL -> {
				int ax = lx + lw / 2, ay = cutY;
				int lift = Math.round(pulled);
				// one glass shard standing in the wound, drawn out upward
				int shardH = 30, shardW = 8;
				for (int y = 0; y < shardH; y++) {
					int half = Math.max(1, Math.round(shardW / 2f * (y + 2) / (float) shardH));
					int top = ay - lift - shardH + y + 6;
					g.fill(ax - half - 1, top, ax + half + 1, top + 1, 0xFF0A0606);
					g.fill(ax - half, top, ax + half, top + 1, y < 4 ? 0xFFF0FAFF : 0xFFB4DCEC);
					g.fill(ax - half, top, ax - half + 1, top + 1, 0xFFFFFFFF);
					g.fill(ax + half - 1, top, ax + half, top + 1, 0xFF7AA8C0);
				}
				g.fill(ax - 6, ay, ax + 6, ay + 3, 0xFF5A0608);
				if (tear > 0) {
					RandomSource r = RandomSource.create(7);
					for (int i = 0; i < Math.min(20, tear * 40); i++) {
						int x = ax - 10 + r.nextInt(20), y = ay - 4 + r.nextInt(10);
						g.fill(x, y, x + 2, y + 2, 0xFFB01418);
					}
				}
				// dotted path out
				for (int i = 0; i < 6; i++) g.fill(ax, ay - lift - shardH - 4 - i * 6, ax + 1, ay - lift - shardH - 2 - i * 6, alpha(p.tan(), 140));
			}
			case Treatment.SAW -> {
				int x = sawX();
				for (int y = ly - 8; y < ly + lh + 8; y += 4) g.fill(x, y, x + 1, y + 2, alpha(p.gold(), 200));
				int cut = Math.round(lh * saw);
				g.fill(x - 1, ly, x + 2, ly + cut, 0xFF6A0A0C);
				RandomSource r = RandomSource.create(11);
				for (int i = 0; i < saw * 30; i++) {
					int bx = x - 12 + r.nextInt(24), by = ly - 6 + r.nextInt(lh + 12);
					g.fill(bx, by, bx + 2, by + 2, 0xFFB01418);
				}
				int bw = 80;
				bar(g, p, wx + (W - bw) / 2, wy + H - 34, bw, saw, DollPalette.BAD, 2);
			}
			default -> {}
		}
		ctext(g, font, guide(), wx + W / 2, wy + H - 20, p.tan());
		// the tool: the held stack, at the shaking hand
		if (!tool.isEmpty()) g.item(tool, (int) smx - 8, (int) smy - 8);
		else g.fill((int) smx - 1, (int) smy - 1, (int) smx + 2, (int) smy + 2, alpha(p.gold(), 220));
		lastMs = now;
	}

	// ---------- wrap ----------
	private boolean upright() {
		return !part.limb();
	}

	private int uMin() {
		return upright() ? ly : lx;
	}

	private int uMax() {
		return upright() ? ly + lh : lx + lw;
	}

	private int vMin() {
		return upright() ? lx : ly;
	}

	private int vMax() {
		return upright() ? lx + lw : ly + lh;
	}

	/** Half the band's width. */
	private float hw() {
		return part == BodyPart.HEAD ? 12 : 15;
	}

	/** The stretch of u the wound covers (the cut and the blood round it). */
	private float[] woundU() {
		int cutY = ly + lh / 2;
		return upright() ? new float[]{cutY - 9, cutY + 9} : new float[]{lx + lw / 6f, lx + lw * 5 / 6f};
	}

	private double cu() {
		return upright() ? smy : smx;
	}

	private double cv() {
		return upright() ? smx : smy;
	}

	private int fronts() {
		int n = 0;
		for (float[] q : passes) if (q[2] > 0) n++;
		return n;
	}

	/** Where a front pass crosses the cut line: halfway along it. */
	private static float mid(float[] q) {
		return (q[0] + q[1]) / 2;
	}

	/** The first spot of the wound no front pass covers, or NaN when it is all covered. */
	private float gap() {
		float[] w = woundU();
		float x = w[0], hw = hw();
		for (boolean moved = true; moved; ) {
			moved = false;
			for (float[] q : passes) {
				if (q[2] == 0) continue;
				float a = mid(q) - hw, z = mid(q) + hw;
				if (a <= x + 0.5f && z > x + 0.5f) {
					x = z;
					moved = true;
				}
			}
		}
		return x >= w[1] ? Float.NaN : x;
	}

	/** How much of the wound the front passes cover, 0..1. */
	public float coverage() {
		float[] w = woundU();
		float hw = hw(), covered = 0;
		List<float[]> iv = new ArrayList<>();
		for (float[] q : passes) if (q[2] > 0) iv.add(new float[]{Math.max(w[0], mid(q) - hw), Math.min(w[1], mid(q) + hw)});
		iv.sort((a, z) -> Float.compare(a[0], z[0]));
		float end = w[0];
		for (float[] i : iv) {
			if (i[1] <= end) continue;
			covered += i[1] - Math.max(i[0], end);
			end = i[1];
		}
		return covered / (w[1] - w[0]);
	}

	/** Where the band should cross the far edge next (u): a front pass whose middle lands just past the gap, or a back
	 *  pass that comes round to start the next one. */
	private float targetU() {
		float hw = hw(), g = gap();
		float[] w = woundU();
		float c = Float.isNaN(g) ? w[1] - hw * 0.5f : Math.min(g + hw * 0.7f, w[1] + hw * 0.2f);
		float u = anchorSide > 0 ? 2 * c - anchorU : c - hw * 0.3f;
		return Math.max(uMin() + hw * 0.5f, Math.min(uMax() - hw * 0.5f, u));
	}

	/** Tests: a screen point just past the edge the band should be carried over next. */
	public int[] wrapTarget() {
		float u = targetU(), v = anchorSide > 0 ? vMin() - 10 : vMax() + 10;
		return new int[]{sx(u, v), sy(u, v)};
	}

	public int wrapPasses() {
		return passes.size();
	}

	private int sx(float u, float v) {
		return Math.round(upright() ? v : u);
	}

	private int sy(float u, float v) {
		return Math.round(upright() ? u : v);
	}

	/** One row of a band: u from a to b at v. */
	private void span(GuiGraphicsExtractor g, int a, int b, int v, int col) {
		if (b <= a) return;
		if (upright()) g.fill(v, a, v + 1, b, col);
		else g.fill(a, v, b, v + 1, col);
	}

	private void drawWrap(GuiGraphicsExtractor g, DollPalette p, float bleed, long now) {
		float hw = hw();
		int h = Math.round(hw), cutY = ly + lh / 2;
		float[] w = woundU();
		// the loose end, pinned under the first pass
		float u0 = passes.isEmpty() ? anchorU : passes.get(0)[0];
		fold(g, u0, vMax(), 1, 5);
		// folds where the band goes round an edge
		for (float[] q : passes) fold(g, q[1], q[2] > 0 ? vMin() : vMax(), q[2] > 0 ? -1 : 1, 3);
		// the passes over the front, the latest on top, the blood soaking through less with every layer under it
		int i = 0;
		for (float[] q : passes) {
			if (q[2] == 0) continue;
			int below = 0;
			for (int j = 0; j < i; j++) {
				float[] e = frontPass(j);
				if (Math.abs(mid(e) - mid(q)) < hw) below++;
			}
			layBand(g, q[0], q[1], h);
			boolean onWound = mid(q) + hw > w[0] && mid(q) - hw < w[1];
			if (onWound && bleed > 0) {
				RandomSource r = RandomSource.create(i * 977L + part.ordinal());
				int dots = Math.round(Math.min(10, 2 + bleed * 50) / (1 + below * 1.5f));
				for (int d = 0; d < dots; d++) {
					float t = r.nextFloat();
					float v = upright() ? vMin() + (vMax() - vMin()) * (0.17f + 0.66f * t) : cutY - 5 + r.nextInt(11);
					float cu = q[0] + (q[1] - q[0]) * (vMax() - v) / (vMax() - vMin());
					float u = upright() ? cutY - 4 + r.nextInt(9) : cu - hw + 3 + r.nextFloat() * (2 * hw - 6);
					if (Math.abs(u - cu) > hw - 2) continue;
					int x = sx(u, v), y = sy(u, v);
					g.fill(x, y, x + 2, y + 2, d % 3 == 0 ? 0xC8B01418 : 0x90A0141A);
				}
			}
			i++;
		}
		if (done) return;
		// where to carry it next: a ghost of the next pass over the front, and arrows past the far edge
		float tu = targetU();
		int pulse = 120 + (int) (100 * (0.5 + 0.5 * Math.sin(now / 160.0)));
		if (anchorSide > 0) {
			for (int v = vMin(); v < vMax(); v++) {
				float c = anchorU + (tu - anchorU) * (vMax() - v) / (float) (vMax() - vMin());
				int a = Math.round(c - hw), z = Math.round(c + hw);
				span(g, a, z, v, alpha(CLOTH, 34));
				if ((v - vMin()) / 3 % 2 == 1) continue;
				span(g, a, a + 2, v, alpha(p.gold(), pulse));
				span(g, z - 2, z, v, alpha(p.gold(), pulse));
			}
		}
		int dir = anchorSide > 0 ? -1 : 1, edge = anchorSide > 0 ? vMin() : vMax();
		float phase = (now % 900) / 900f;
		for (int k = 0; k < 3; k++) {
			int a = (int) (60 + 150 * Math.max(0, 1 - Math.abs(k / 2f - phase) * 2.2f));
			chevron(g, Math.round(tu), edge + dir * (5 + k * 6), dir, alpha(p.gold(), a));
		}
		if (anchorSide > 0) liveBand(g);   // over the front: on top
		int bw = 80;
		bar(g, p, wx + (W - bw) / 2, wy + H - 34, bw, coverage() / WRAP_DONE, DollPalette.GOOD, 2);
	}

	private float[] frontPass(int n) {
		for (float[] q : passes) if (q[2] > 0 && n-- == 0) return q;
		throw new IllegalStateException();
	}

	/** A pass over the front: from u0 on the v-max edge to u1 on the v-min edge, row by row, gauze with a lit leading
	 *  edge, a seam on the trailing one and a shadow on whatever it covers. */
	private void layBand(GuiGraphicsExtractor g, float u0, float u1, int h) {
		boolean lean = u1 > u0;
		for (int v = vMin(); v < vMax(); v++) {
			float c = u0 + (u1 - u0) * (vMax() - v) / (float) (vMax() - vMin());
			int a = Math.round(c) - h, z = Math.round(c) + h;
			span(g, lean ? a - 2 : z, lean ? a : z + 2, v, 0x50000000);
			span(g, a, z, v, (v - vMin()) % 4 == 0 ? CLOTH_WEFT : CLOTH);
			span(g, lean ? z - 1 : a, lean ? z : a + 1, v, CLOTH_LIT);
			span(g, lean ? a : z - 1, lean ? a + 1 : z, v, CLOTH_SEAM);
			span(g, a + h / 2, a + h / 2 + 1, v, 0x18000000);
			span(g, z - h / 2, z - h / 2 + 1, v, 0x18000000);
		}
	}

	/** The band rounding an edge: a short darker lip just past it. */
	private void fold(GuiGraphicsExtractor g, float u, int edge, int dir, int depth) {
		int h = Math.round(hw());
		for (int d = 0; d < depth; d++) {
			int v = dir > 0 ? edge + d : edge - 1 - d;
			int shrink = d * 2;
			span(g, Math.round(u) - h + shrink, Math.round(u) + h - shrink, v, d == 0 ? CLOTH_FOLD : mul(CLOTH_FOLD, 0.8f));
		}
	}

	private void chevron(GuiGraphicsExtractor g, int u, int v, int dir, int col) {
		for (int i = -4; i <= 4; i++) {
			int vv = v + dir * (4 - Math.abs(i));
			int x = sx(u + i, vv), y = sy(u + i, vv);
			g.fill(x, y, x + 1, y + 1, col);
			x = sx(u + i, vv - dir);
			y = sy(u + i, vv - dir);
			g.fill(x, y, x + 1, y + 1, col);
		}
	}

	/** The band from where it is pinned to the roll in the hand; it narrows and pales as it is pulled tight. */
	private void liveBand(GuiGraphicsExtractor g) {
		int edge = anchorSide > 0 ? vMax() : vMin();
		float x0 = sx(anchorU, edge), y0 = sy(anchorU, edge);
		float x1 = (float) smx, y1 = (float) smy;
		float len = (float) Math.hypot(x1 - x0, y1 - y0);
		if (len < 1) return;
		float tight = Math.max(0, Math.min(1, (len - 30) / 220f));
		float half = hw() * (1 - 0.45f * tight);
		int col = lerp(CLOTH, CLOTH_LIT, tight * 0.6f);
		float dx = x1 - x0, dy = y1 - y0;
		boolean alongX = Math.abs(dx) >= Math.abs(dy);
		float spread = half * len / Math.abs(alongX ? dx : dy);
		int a = Math.round(alongX ? Math.min(x0, x1) : Math.min(y0, y1)), z = Math.round(alongX ? Math.max(x0, x1) : Math.max(y0, y1));
		for (int m = a; m <= z; m++) {
			float c = alongX ? y0 + dy * (m - x0) / dx : x0 + dx * (m - y0) / dy;
			int lo = Math.round(c - spread), hi = Math.round(c + spread);
			if (alongX) {
				g.fill(m, lo, m + 1, hi, col);
				g.fill(m, lo, m + 1, lo + 1, CLOTH_SEAM);
				g.fill(m, hi - 1, m + 1, hi, CLOTH_FOLD);
				if (tight > 0.3f) g.fill(m, Math.round(c), m + 1, Math.round(c) + 1, alpha(CLOTH_SEAM, (int) (tight * 120)));
			} else {
				g.fill(lo, m, hi, m + 1, col);
				g.fill(lo, m, lo + 1, m + 1, CLOTH_SEAM);
				g.fill(hi - 1, m, hi, m + 1, CLOTH_FOLD);
				if (tight > 0.3f) g.fill(Math.round(c), m, Math.round(c) + 1, m + 1, alpha(CLOTH_SEAM, (int) (tight * 120)));
			}
		}
	}

	private int stitchX(int i) {
		return lx + lw / 6 + (int) ((lw * 2 / 3f) * (i + 0.5f) / STITCHES);
	}

	private int sawX() {
		return lx + Math.round(lw * 0.3f);
	}

	/** Upper part at home, the lower part knocked out of its place with the place outlined. */
	private void drawSet(GuiGraphicsExtractor g, DollPalette p) {
		int[] f = face();
		int k = lh / f[4], upper = 5, lower = f[5] - upper;
		drawLimb(g, lx, ly, upper * k, lh, 0, upper);
		int hx = lx + upper * k;
		for (int x = hx; x < hx + lower * k; x += 5) {
			g.fill(x, ly - 1, x + 3, ly, alpha(p.gold(), 200));
			g.fill(x, ly + lh, x + 3, ly + lh + 1, alpha(p.gold(), 200));
		}
		for (int y = ly; y < ly + lh; y += 5) g.fill(hx + lower * k, y, hx + lower * k + 1, y + 3, alpha(p.gold(), 200));
		g.pose().pushMatrix();
		g.pose().translate(hx + offX, ly + offY);
		g.pose().rotate((float) Math.toRadians(angle));
		drawLimbSegment(g, f, k, upper, lower);
		g.pose().popMatrix();
	}

	private void drawLimbSegment(GuiGraphicsExtractor g, int[] f, int k, int fromRow, int rows) {
		Identifier tex = skin();
		g.pose().pushMatrix();
		g.pose().translate(0, f[4] * k);
		g.pose().rotate((float) (-Math.PI / 2));
		g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, f[0], f[1] + fromRow, f[4] * k, rows * k, f[4], rows, 64, 64);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, f[2], f[3] + fromRow, f[4] * k, rows * k, f[4], rows, 64, 64);
		g.pose().popMatrix();
	}

	private void shake(double mx, double my) {
		float pain = HealthCard.body(player).pain() / 100f;
		double t = Util.getMillis() / 1000.0;
		double amp = 0.5 + 6 * pain * pain;
		// cold hands and a sick, tired body shake too
		amp += 1.2 * Math.max(0, com.yeyito.backrooms.client.hud.AfflictionFx.cold());
		amp += 0.8 * Math.max(0, com.yeyito.backrooms.health.Afflictions.tired(player) - 1);
		amp += 0.8 * Math.max(0, com.yeyito.backrooms.health.Afflictions.feverish(HealthCard.body(player)) - 1);
		smx = mx + amp * (Math.sin(t * 7.1) * 0.6 + Math.sin(t * 13.7 + 1) * 0.4);
		smy = my + amp * (Math.cos(t * 6.3) * 0.6 + Math.sin(t * 11.9 + 2) * 0.4);
	}

	// ---------- input ----------
	void mouseClicked(double mx, double my, int button) {
		shake(mx, my);
		if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) return;
		if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) {
			stop();
			return;
		}
		held = true;
		switch (action) {
			case Treatment.STITCH -> {
				int cutY = ly + lh / 2, x = stitchX(stitched);
				if (Math.abs(smx - x) <= 5 && Math.abs(smy - cutY) <= 5) {
					stitched++;
					sound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.3f);
					if (stitched >= STITCHES) finish();
				} else misses++;
			}
			case Treatment.SET -> {
				int[] f = face();
				int k = lh / f[4];
				double hx = lx + 5 * k + offX, hy = ly + offY;
				if (smx >= hx - 4 && smx <= hx + 7 * k + 4 && smy >= hy - 6 && smy <= hy + lh + 8) {
					hits++;
					float keep = 0.3f + random.nextFloat() * 0.35f;
					offX *= keep;
					offY *= keep;
					angle *= keep;
					sound(net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f);
					if (Math.hypot(offX, offY) < 2.5f) {
						offX = offY = angle = 0;
						finish();
					} else if (hits >= 10) finish();
				}
			}
			case Treatment.WRAP -> {
				prevX = smx;
				prevY = smy;
			}
			case Treatment.PULL -> {
				int ax = lx + lw / 2, ay = ly + lh / 2 - Math.round(pulled);
				grabbing = Math.abs(smx - ax) < 12 && smy > ay - 30 && smy < ay + 6;
			}
			default -> {}
		}
		lastY = smy;
	}

	void mouseDragged(double mx, double my) {
		if (!held) return;
		shake(mx, my);
		switch (action) {
			case Treatment.WRAP -> {
				if (!Double.isNaN(prevX)) {
					float step = (float) Math.hypot(smx - prevX, smy - prevY);
					unrolled += step;
					if (unrolled > 34) {
						unrolled = 0;
						player.playSound(com.yeyito.backrooms.health.BodySounds.UNROLL, 0.35f, 0.85f + Math.min(0.4f, step / 60f) + random.nextFloat() * 0.1f);
					}
				}
				prevX = smx;
				prevY = smy;
				double v = cv();
				if (anchorSide > 0 ? v < vMin() - 3 : v > vMax() + 3) {
					boolean front = anchorSide > 0;
					float u = (float) Math.max(uMin(), Math.min(uMax(), cu()));
					passes.add(new float[]{anchorU, u, front ? 1 : 0});
					anchorU = u;
					anchorSide = -anchorSide;
					player.playSound(com.yeyito.backrooms.health.BodySounds.SNUG, 0.5f, front ? 1.05f : 0.9f);
					if (front && (coverage() >= WRAP_DONE && fronts() >= 2 || fronts() >= WRAP_MAX)) finish();
				}
			}
			case Treatment.PULL -> {
				if (!grabbing || Double.isNaN(lastY)) break;
				double dy = lastY - smy;
				if (dy > 0) {
					pulled += (float) dy;
					if (tool.isEmpty() && dy > 4) tear += (float) (dy - 4) / 60f;
				}
				if (pulled >= 40) finish();
			}
			case Treatment.SAW -> {
				if (Double.isNaN(lastY) || Math.abs(smx - sawX()) > 10) break;
				saw = Math.min(1, saw + (float) Math.abs(smy - lastY) / 900f);
				if (saw - sent >= 0.1f) {
					HealthCard.send(part, action, tool, saw - sent, 0);
					sent = saw;
					sound(net.minecraft.sounds.SoundEvents.PLAYER_HURT, 0.9f);
				}
				if (saw >= 1) finish();
			}
			default -> {}
		}
		lastY = smy;
	}

	void mouseReleased() {
		held = false;
		grabbing = false;
		prevX = Double.NaN;
		lastY = Double.NaN;
	}

	void stop() {
		switch (action) {
			case Treatment.WRAP -> {
				if (fronts() > 0) HealthCard.send(part, action, tool, Math.min(1, coverage() / WRAP_DONE), 0);
			}
			case Treatment.STITCH -> {
				if (stitched > 0) HealthCard.send(part, action, tool, stitched / (float) STITCHES, 0);
			}
			case Treatment.SET -> {
				if (hits > 0) HealthCard.send(part, action, tool, 0, hits);
			}
			case Treatment.PULL -> {
				if (pulled > 4) HealthCard.send(part, action, tool, Math.min(1, tear), 0);
			}
			case Treatment.SAW -> {
				if (saw > sent) HealthCard.send(part, action, tool, saw - sent, 0);
			}
			default -> {}
		}
		done = true;
	}

	private void finish() {
		switch (action) {
			case Treatment.WRAP -> HealthCard.send(part, action, tool, Math.min(1, coverage() / WRAP_DONE), 0);
			case Treatment.STITCH -> HealthCard.send(part, action, tool, 1, 0);
			case Treatment.SET -> HealthCard.send(part, action, tool, offX == 0 && offY == 0 ? 1 : 0, hits);
			case Treatment.PULL -> HealthCard.send(part, action, tool, Math.min(1, tear), 1);
			case Treatment.SAW -> {
				if (saw > sent) HealthCard.send(part, action, tool, 1, 0);
			}
			default -> {}
		}
		done = true;
	}

	private void sound(net.minecraft.sounds.SoundEvent s, float pitch) {
		player.playSound(s, 0.5f, pitch);
	}
}
