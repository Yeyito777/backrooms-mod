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
	/** Whose limb it is: someone else (a player or a body), or null for your own. */
	private final net.minecraft.world.entity.@org.jspecify.annotations.Nullable LivingEntity patient;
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
	// splint: stage 0 pull a break straight, 1 lay the board along the bone, 2 tie it on at three marks
	private int sStage;
	private float bend, boardQ;
	private boolean bending;
	private int boardX, boardY;
	private final float[] ties = {-1, -1, -1};
	private int tieFrom;
	private double tieU0;
	private static final float[] TIE_AT = {0.2f, 0.5f, 0.8f};

	Minigame(int action, BodyPart part, ItemStack tool, Player player) {
		this(action, part, tool, player, null);
	}

	Minigame(int action, BodyPart part, ItemStack tool, Player player, net.minecraft.world.entity.@org.jspecify.annotations.Nullable LivingEntity patient) {
		this.action = action;
		this.part = part;
		this.tool = tool.copyWithCount(1);
		this.player = player;
		this.patient = patient;
		Body b = body();
		this.saw = sent = b.part(part).saw;
		if (action == Treatment.SPLINT) {
			sStage = b.part(part).bone == com.yeyito.backrooms.health.Part.BROKEN ? 0 : 1;
			bend = (random.nextBoolean() ? 1 : -1) * (18 + random.nextFloat() * 10);
		}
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

	/** The one whose limb this is. */
	private net.minecraft.world.entity.LivingEntity subject() {
		return patient != null ? patient : player;
	}

	/** Their body (the patient's, else your own). */
	private Body body() {
		return HealthCard.bodyOf(subject());
	}

	private String guide() {
		return switch (action) {
			case Treatment.WRAP -> "Drag the dressing round and round the limb.";
			case Treatment.STITCH -> "Click along the cut.";
			case Treatment.SET -> "Strike it home; each hit hurts.";
			case Treatment.PULL -> tool.isEmpty() ? "Pull the shard slowly, or it tears." : "Draw the shard out.";
			case Treatment.SAW -> "Saw through the limb.";
			case Treatment.SPLINT -> sStage == 0 ? "Pull the limb straight." : sStage == 1 ? "Lay the splint along the bone." : "Tie it on at the marks.";
			case Treatment.CPR -> breaths < 0 ? "Push on the chest in time with the ring." : "Breathe into them: hold on the mouth, then let go.";
			default -> "";
		};
	}

	// ---------- the limb from the skin ----------
	/** Front faces: {base u, v, overlay u, v} and size in skin px. */
	private int[] face() {
		boolean slim = subject() instanceof net.minecraft.client.entity.ClientAvatarEntity cp && cp.getSkin().model() == PlayerModelType.SLIM;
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
		if (subject() instanceof net.minecraft.client.entity.ClientAvatarEntity cp) return cp.getSkin().body().texturePath();
		return Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");
	}

	/** Lays the limb out: arms and legs lie along the window (shoulder or hip on the left), head and torso stand. */
	private void layout(int sw, int sh) {
		wx = (sw - W) / 2;
		wy = (sh - H) / 2;
		if (action == Treatment.CPR) {
			// the torso upright with the head above it, small enough for both
			lw = 48;
			lh = 72;
			lx = wx + (W - lw) / 2;
			ly = wy + 20 + 48;
			return;
		}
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
		long now = Util.getMillis();
		flinch(now);
		shake(mx, my);
		g.fill(0, 0, sw, sh, 0xB0000000);
		frame(g, p, wx, wy, W, H, 0xF2080809);
		// everything on the patient moves with their flinch; the window and your hand don't
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		if (action == Treatment.CPR) {
			drawCpr(g, p, now);
			g.pose().popMatrix();
			ctext(g, font, guide(), wx + W / 2, wy + H - 20, p.tan());
			g.fill((int) (smx + ox) - 1, (int) (smy + oy) - 1, (int) (smx + ox) + 2, (int) (smy + oy) + 2, alpha(p.gold(), 220));
			lastMs = now;
			return;
		}
		int cutY = ly + lh / 2;
		if (action == Treatment.WRAP) {
			if (Float.isNaN(anchorU)) anchorU = woundU()[0] + hw() * 0.2f;
			if (anchorSide < 0) liveBand(g);   // round the back: the limb hides it
		}
		if (action == Treatment.SET) drawSet(g, p);
		else if (action == Treatment.SPLINT && sStage == 0) drawBent(g, p, now);
		else drawLimb(g, lx, ly, lw, lh, 0, face()[5]);
		Body b = body();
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
			case Treatment.SPLINT -> drawSplint(g, p, now);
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
		g.pose().popMatrix();
		ctext(g, font, guide(), wx + W / 2, wy + H - 20, p.tan());
		// the tool: the held stack, at the shaking hand (the splint: the board itself while it is being laid)
		int hx = (int) (smx + ox), hy = (int) (smy + oy);
		if (action == Treatment.SPLINT) {
			if (sStage == 1) board(g, hx, hy, false);
			else if (tieFrom == 0) g.fill(hx - 1, hy - 1, hx + 2, hy + 2, alpha(p.gold(), 220));
		} else if (!tool.isEmpty()) g.item(tool, hx - 8, hy - 8);
		else g.fill(hx - 1, hy - 1, hx + 2, hy + 2, alpha(p.gold(), 220));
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
		cloth(g, sx(anchorU, edge), sy(anchorU, edge), (float) smx, (float) smy, hw());
	}

	/** A strip of cloth pulled from (x0, y0) to (x1, y1). */
	private void cloth(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float width) {
		float len = (float) Math.hypot(x1 - x0, y1 - y0);
		if (len < 1) return;
		float tight = Math.max(0, Math.min(1, (len - 30) / 220f));
		float half = width * (1 - 0.45f * tight);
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

	// ---------- splint ----------
	private int splintK() {
		return lh / face()[4];
	}

	/** Where the break is: the upper five rows stay, the rest is knocked out of line round this point. */
	private int pivotX() {
		return lx + 5 * splintK();
	}

	private int boardLen() {
		return lw - 20;
	}

	private int tieX(int i) {
		return boardX + Math.round((TIE_AT[i] - 0.5f) * boardLen());
	}

	/** Tests: {pivot x, y, board ghost centre x, y, tie mark x 0..2 (after the board is laid), limb top, bottom}. */
	public int[] splintPoints() {
		return new int[]{pivotX(), ly + lh / 2, lx + lw / 2, ly + lh / 2, tieX(0), tieX(1), tieX(2), ly, ly + lh};
	}

	public int splintStage() {
		return sStage;
	}

	/** The break out of line: the upper part at home, the lower part swung round the break, its place outlined. */
	private void drawBent(GuiGraphicsExtractor g, DollPalette p, long now) {
		int[] f = face();
		int k = splintK(), upper = 5, lower = f[5] - upper, hx = pivotX(), py = ly + lh / 2;
		int pulse = 120 + (int) (100 * (0.5 + 0.5 * Math.sin(now / 160.0)));
		for (int x = hx; x < lx + lw; x += 5) {
			g.fill(x, ly - 1, x + 3, ly, alpha(p.gold(), pulse));
			g.fill(x, ly + lh, x + 3, ly + lh + 1, alpha(p.gold(), pulse));
		}
		for (int y = ly; y < ly + lh; y += 5) g.fill(lx + lw, y, lx + lw + 1, y + 3, alpha(p.gold(), pulse));
		drawLimb(g, lx, ly, upper * k, lh, 0, upper);
		g.pose().pushMatrix();
		g.pose().translate(hx, py);
		g.pose().rotate((float) Math.toRadians(bend));
		g.pose().translate(0, -lh / 2f);
		drawLimbSegment(g, f, k, upper, lower);
		g.pose().popMatrix();
		// the break: a swollen, bloody knot
		RandomSource r = RandomSource.create(5);
		for (int i = 0; i < 14; i++) {
			int x = hx - 4 + r.nextInt(9), y = py - lh / 3 + r.nextInt(lh * 2 / 3);
			g.fill(x, y, x + 2, y + 2, i % 3 == 0 ? 0xC0B01418 : 0x806A2A50);
		}
		// which way it goes: arrows at the far end, toward the outline
		int len = lower * k, tipX = hx + Math.round(len * (float) Math.cos(Math.toRadians(bend)));
		int tipY = py + Math.round(len * (float) Math.sin(Math.toRadians(bend)));
		int dir = bend > 0 ? -1 : 1;
		float phase = (now % 900) / 900f;
		for (int i = 0; i < 3; i++) {
			int a = (int) (60 + 150 * Math.max(0, 1 - Math.abs(i / 2f - phase) * 2.2f));
			chevron(g, tipX - 8, tipY + dir * (lh / 2 + 6 + i * 6), dir, alpha(p.gold(), a));
		}
	}

	private void drawSplint(GuiGraphicsExtractor g, DollPalette p, long now) {
		if (sStage == 0) return;
		int pulse = 120 + (int) (100 * (0.5 + 0.5 * Math.sin(now / 160.0)));
		int gx = lx + lw / 2, gy = ly + lh / 2, half = boardLen() / 2;
		if (sStage == 1) {
			// where the board goes: along the bone, over the limb
			for (int x = gx - half; x < gx + half; x += 6) {
				g.fill(x, gy - 7, x + 3, gy - 6, alpha(p.gold(), pulse));
				g.fill(x, gy + 6, x + 3, gy + 7, alpha(p.gold(), pulse));
			}
			g.fill(gx - half, gy - 7, gx - half + 1, gy + 7, alpha(p.gold(), pulse));
			g.fill(gx + half - 1, gy - 7, gx + half, gy + 7, alpha(p.gold(), pulse));
			return;
		}
		board(g, boardX, boardY, true);
		int next = -1;
		for (int i = 0; i < 3; i++) {
			int x = tieX(i);
			if (ties[i] >= 0) {
				layBand(g, x, x, 4);
				// the knot on top
				g.fill(x - 3, ly - 4, x + 4, ly, CLOTH_FOLD);
				g.fill(x - 2, ly - 5, x + 3, ly - 1, CLOTH);
				g.fill(x - 1, ly - 4, x + 2, ly - 2, CLOTH_SEAM);
			} else {
				if (next < 0) next = i;
				for (int y = ly - 2; y < ly + lh + 2; y += 4) g.fill(x, y, x + 1, y + 2, alpha(p.gold(), i == next ? pulse : 70));
			}
		}
		if (tieFrom != 0) {
			int edge = tieFrom < 0 ? ly : ly + lh;
			cloth(g, (float) tieU0, edge, (float) smx, (float) smy, 4);
		} else if (next >= 0) {
			float phase = (now % 900) / 900f;
			for (int k = 0; k < 3; k++) {
				int a = (int) (60 + 150 * Math.max(0, 1 - Math.abs(k / 2f - phase) * 2.2f));
				chevron(g, tieX(next), ly - 5 - k * 6, -1, alpha(p.gold(), a));
			}
		}
	}

	/** A splint board: a length of wood with grain, laid (over the limb) or carried at the cursor. */
	private void board(GuiGraphicsExtractor g, int cx, int cy, boolean laid) {
		int half = boardLen() / 2, x0 = cx - half, x1 = cx + half;
		if (laid) g.fill(x0 + 1, cy + 6, x1 + 1, cy + 8, 0x60000000);
		g.fill(x0, cy - 6, x1, cy + 6, 0xFFB07C48);
		g.fill(x0, cy - 6, x1, cy - 5, 0xFFD09A62);
		g.fill(x0, cy + 5, x1, cy + 6, 0xFF70482A);
		g.fill(x0, cy - 6, x0 + 1, cy + 6, 0xFF70482A);
		g.fill(x1 - 1, cy - 6, x1, cy + 6, 0xFF70482A);
		RandomSource r = RandomSource.create(3);
		for (int i = 0; i < 7; i++) {
			int y = cy - 4 + r.nextInt(9), a = x0 + 2 + r.nextInt(boardLen() / 2), len = 10 + r.nextInt(boardLen() / 2);
			g.fill(a, y, Math.min(x1 - 2, a + len), y + 1, 0xFF8A5E34);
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
		Body own = HealthCard.own(player);
		float pain = own.pain() / 100f;
		double t = Util.getMillis() / 1000.0;
		double amp = 0.5 + 6 * pain * pain + (bending ? 2.5 : 0);
		// your own state: panic, and a head going light from blood loss
		float panic = com.yeyito.backrooms.health.Care.panic(player);
		amp += 5 * panic * panic;
		amp += 4 * Math.max(0, 0.6f - own.conscious);
		// cold hands and a sick, tired body shake too
		amp += 1.2 * Math.max(0, com.yeyito.backrooms.client.hud.AfflictionFx.cold());
		amp += 0.8 * Math.max(0, com.yeyito.backrooms.health.Afflictions.tired(player) - 1);
		amp += 0.8 * Math.max(0, com.yeyito.backrooms.health.Afflictions.feverish(own) - 1);
		// in the limb's frame: a patient who flinches moves the limb out from under the hand
		smx = mx - ox + amp * (Math.sin(t * 7.1) * 0.6 + Math.sin(t * 13.7 + 1) * 0.4);
		smy = my - oy + amp * (Math.cos(t * 6.3) * 0.6 + Math.sin(t * 11.9 + 2) * 0.4);
	}

	// ---------- the patient ----------
	/** Where the patient's flinch has the limb (GUI px), and the flinch in progress. */
	private float ox, oy, fdx, fdy;
	private long flinchAt, nextFlinch;

	/** The patient's panic (0 for yourself, a body, or someone out cold). */
	private float patientPanic() {
		return patient instanceof Player pp ? com.yeyito.backrooms.health.Care.panic(pp) : 0;
	}

	/**
	 * Someone awake and panicked doesn't hold still (CARE.md): the limb trembles, and now and then they jerk it away
	 * and it eases back, more often and further the worse their panic. Out cold or dead they lie still.
	 */
	private void flinch(long now) {
		float panic = patientPanic();
		if (panic < 0.05f) {
			ox = oy = 0;
			nextFlinch = 0;
			return;
		}
		if (nextFlinch == 0) nextFlinch = now + flinchDelay(panic);
		if (now >= nextFlinch) {
			flinchAt = now;
			double a = random.nextDouble() * Math.PI * 2;
			float m = 5 + 16 * panic;
			fdx = (float) Math.cos(a) * m;
			fdy = (float) Math.sin(a) * m * 0.7f;
			nextFlinch = now + flinchDelay(panic);
			if (panic > 0.4f && patient != null) {
				patient.level().playLocalSound(patient.getX(), patient.getY(), patient.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_HURT,
						net.minecraft.sounds.SoundSource.PLAYERS, 0.25f, 0.9f + random.nextFloat() * 0.2f, false);
			}
		}
		float k = flinchWeight(now - flinchAt, now - lastMs);
		double s = now / 1000.0, tremor = 2.4 * panic;
		ox = (float) (fdx * k + tremor * Math.sin(s * 23.0) * Math.cos(s * 5.1));
		oy = (float) (fdy * k + tremor * Math.sin(s * 19.0 + 1.3));
	}

	/** At slower than one frame per flinch, the onset and next sample would both be at rest. */
	public static float flinchWeight(long ageMs, long frameMs) {
		if (ageMs == 0 && frameMs >= 420) return 1;
		float t = ageMs / 420f;
		return t < 0.12f ? t / 0.12f : t < 1 ? (1 - (t - 0.12f) / 0.88f) * (1 - (t - 0.12f) / 0.88f) : 0;
	}

	private long flinchDelay(float panic) {
		return (long) (350 + random.nextFloat() * (2800 - 2100 * panic));
	}

	/** Tests: the patient's current flinch offset {x, y}. */
	public float[] flinchOffset() {
		return new float[]{ox, oy};
	}

	// ---------- CPR ----------
	/** Target beat: 110 compressions a minute. */
	private static final long BEAT = 545;
	private int pushes, breaths = -1;
	private float breathQ;
	private long lastPush, holdAt = -1;
	private final List<Long> beats = new ArrayList<>();

	private int[] mark() {
		return breaths < 0 ? new int[]{lx + lw / 2, ly + Math.round(lh * 0.42f)} : new int[]{lx + lw / 2, ly - 12};
	}

	/** Tests: where to press now (the chest, or the mouth when it's time for breaths), absolute GUI px. */
	public int[] cprMark() {
		int[] m = mark();
		return new int[]{Math.round(m[0] + ox), Math.round(m[1] + oy)};
	}

	/** Tests: stop as Esc does. */
	public void stopForTests() {
		stop();
	}

	public int cprPushes() {
		return pushes;
	}

	public int cprBreaths() {
		return breaths;
	}

	private void drawCpr(GuiGraphicsExtractor g, DollPalette p, long now) {
		int[] f = face();
		Identifier tex = skin();
		boolean pressed = breaths < 0 && now - lastPush < 120;
		float rise = breaths >= 0 && holdAt >= 0 ? Math.min(1, (now - holdAt) / 1000f) : 0;
		int sink = pressed ? 3 : 0, swell = Math.round(rise * 3);
		// head above, torso below; the chest sinks under a push and swells with a breath
		g.blit(RenderPipelines.GUI_TEXTURED, tex, lx, ly - 48, 8, 8, 48, 48, 8, 8, 64, 64);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, lx, ly - 48, 40, 8, 48, 48, 8, 8, 64, 64);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, lx - swell, ly + sink, f[0], f[1], lw + 2 * swell, lh - sink, f[4], f[5], 64, 64);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, lx - swell, ly + sink, f[2], f[3], lw + 2 * swell, lh - sink, f[4], f[5], 64, 64);
		g.fill(lx, ly - 48, lx + lw, ly + lh, 0x30000010);   // grey, cold
		int[] m = mark();
		if (breaths < 0) {
			// the ring closes in on the mark on the beat, counted from the last push
			float phase = lastPush == 0 ? (now % BEAT) / (float) BEAT : Math.min(1.4f, (now - lastPush) / (float) BEAT);
			int rad = Math.max(3, Math.round(18 - 14 * Math.min(1, phase)));
			int col = phase >= 0.85f && phase <= 1.15f ? p.gold() : alpha(p.tan(), 150);
			circle(g, m[0], m[1], rad, col);
			g.fill(m[0] - 1, m[1] - 1, m[0] + 2, m[1] + 2, alpha(p.gold(), 200));
			// thirty pips: the compressions of this cycle
			int px0 = wx + (W - 30 * 5) / 2, py = wy + H - 34;
			for (int i = 0; i < 30; i++) g.fill(px0 + i * 5, py, px0 + i * 5 + 3, py + 3, i < pushes ? p.gold() : alpha(p.tan(), 70));
		} else {
			int rad = holdAt >= 0 ? Math.max(3, Math.round(4 + 12 * Math.min(1.6f, (now - holdAt) / 1000f))) : 5;
			int col = holdAt >= 0 && now - holdAt > 1600 ? DollPalette.BAD : holdAt >= 0 && now - holdAt >= 700 ? p.gold() : alpha(p.tan(), 150);
			circle(g, m[0], m[1], rad, col);
			int px0 = wx + (W - 2 * 9) / 2, py = wy + H - 34;
			for (int i = 0; i < 2; i++) g.fill(px0 + i * 9, py, px0 + i * 9 + 6, py + 3, i < breaths ? p.gold() : alpha(p.tan(), 70));
		}
		// a trace across the window: a blip for every push, flat between
		int tx0 = wx + 12, tx1 = wx + W - 12, ty = wy + 14;
		beats.removeIf(t -> now - t > 3000);
		for (int x = tx0; x < tx1; x++) {
			long at = now - (long) ((tx1 - x) / (float) (tx1 - tx0) * 3000);
			int y = ty;
			for (long b : beats) {
				long d = at - b;
				if (d >= 0 && d < 90) y = ty - (int) Math.round(Math.sin(d / 90.0 * Math.PI) * 7);
			}
			g.fill(x, y, x + 1, y + 1, alpha(0xFF6FBF73, x > tx1 - 4 ? 255 : 150));
		}
	}

	private static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int col) {
		int n = Math.max(12, r * 5);
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
			g.fill(x, y, x + 1, y + 1, col);
		}
	}

	private void cprPress() {
		long now = Util.getMillis();
		int[] m = mark();
		double d = Math.hypot(smx - m[0], smy - m[1]);
		if (breaths >= 0) {
			if (d <= 12) holdAt = now;
			return;
		}
		if (d > 14) return;
		float timing = lastPush == 0 || now - lastPush > 1500 ? 0.8f : 1 - Math.min(1, Math.abs(now - lastPush - BEAT) / 300f);
		float q = timing * (d <= 6 ? 1 : 0.7f);
		lastPush = now;
		beats.add(now);
		pushes++;
		// Ten pushes take longer than the server's three-second grace period between compressions.
		HealthCard.send(part, action, tool, q, 1);
		player.playSound(net.minecraft.sounds.SoundEvents.WOOL_STEP, 0.6f, 0.55f + q * 0.2f);
		if (pushes >= com.yeyito.backrooms.health.Corpses.CYCLE) {
			breaths = 0;
			breathQ = 0;
		}
	}

	private void cprRelease() {
		if (breaths < 0 || holdAt < 0) return;
		long held = Util.getMillis() - holdAt;
		holdAt = -1;
		int[] m = mark();
		if (held < 250 || Math.hypot(smx - m[0], smy - m[1]) > 16) return;
		breathQ += 1 - Math.min(1, Math.abs(held - 1000) / 800f);
		breaths++;
		player.playSound(net.minecraft.sounds.SoundEvents.PLAYER_BREATH, 0.5f, 0.8f);
		if (breaths >= 2) {
			HealthCard.send(part, action, tool, breathQ / 2, 0);   // the cycle is done: the server rolls for the heart
			breaths = -1;
			pushes = 0;
			lastPush = 0;
		}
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
			case Treatment.CPR -> cprPress();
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
			case Treatment.SPLINT -> {
				if (sStage == 0) bending = smx > pivotX() - 6;
				else if (sStage == 1) {
					int gx = lx + lw / 2, gy = ly + lh / 2;
					double dx = Math.abs(smx - gx), dy = Math.abs(smy - gy);
					if (dx <= 30 && dy <= 10) {
						boardX = (int) Math.round(smx);
						boardY = (int) Math.round(smy);
						boardQ = (float) Math.max(0.2, Math.min(1, 1 - dx / 70 - dy / 28));
						sStage = 2;
						sound(net.minecraft.sounds.SoundEvents.WOOD_PLACE, 1.1f);
					}
				} else {
					tieFrom = smy < ly - 2 ? -1 : smy > ly + lh + 2 ? 1 : 0;
					tieU0 = smx;
				}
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
			case Treatment.SPLINT -> {
				if (sStage == 0 && bending) {
					int hx = pivotX(), py = ly + lh / 2;
					bend = (float) Math.max(-40, Math.min(40, Math.toDegrees(Math.atan2(smy - py, Math.max(8, smx - hx)))));
					if (Math.abs(bend) < 2.5f) {
						bend = 0;
						bending = false;
						sStage = 1;
						player.playSound(com.yeyito.backrooms.health.BodySounds.CRACK, 0.35f, 0.7f);
					}
				} else if (sStage == 2 && tieFrom != 0 && (tieFrom < 0 ? smy > ly + lh + 3 : smy < ly - 3)) {
					int best = -1;
					for (int i = 0; i < 3; i++) {
						if (ties[i] < 0 && Math.abs(smx - tieX(i)) < 16 && (best < 0 || Math.abs(smx - tieX(i)) < Math.abs(smx - tieX(best)))) best = i;
					}
					if (best >= 0) {
						ties[best] = (float) Math.max(0.3, Math.min(1, 1 - Math.abs(smx - tieX(best)) / 36 - Math.abs(smx - tieU0) / 90));
						player.playSound(com.yeyito.backrooms.health.BodySounds.SNUG, 0.5f, 1.15f);
						if (tied() == 3) finish();
					}
					tieFrom = -tieFrom;
					tieU0 = smx;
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
				saw = Math.min(1, saw + (float) Math.abs(smy - lastY) / 900f * Treatment.sawSpeed(tool));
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
		if (action == Treatment.CPR) cprRelease();
		held = false;
		grabbing = false;
		bending = false;
		tieFrom = 0;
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
			case Treatment.SPLINT -> {
				if (tied() > 0) HealthCard.send(part, action, tool, splintQuality() * tied() / 3f, 0);
			}
			default -> {}
		}
		done = true;
	}

	private int tied() {
		int n = 0;
		for (float t : ties) if (t >= 0) n++;
		return n;
	}

	/** How well it went on: laid along the bone, tied tight at the marks (a break is pulled straight to get this far). */
	private float splintQuality() {
		float sum = 0;
		int n = 0;
		for (float t : ties) {
			if (t < 0) continue;
			sum += t;
			n++;
		}
		return n == 0 ? 0 : boardQ * sum / n;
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
			case Treatment.SPLINT -> HealthCard.send(part, action, tool, splintQuality(), 0);
			default -> {}
		}
		done = true;
	}

	private void sound(net.minecraft.sounds.SoundEvent s, float pitch) {
		player.playSound(s, 0.5f, pitch);
	}
}
