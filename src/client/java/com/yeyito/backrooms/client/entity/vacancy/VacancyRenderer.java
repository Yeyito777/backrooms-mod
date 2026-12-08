package com.yeyito.backrooms.client.entity.vacancy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yeyito.backrooms.entity.Vacancy;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;

/**
 * Draws the Vacancy: its heart (the model cube exported, assets/backrooms/cube/entity/vacancy.json) and, once the
 * room is sealed, its walls breathing. The skin is the room's own wallpaper and baseboard drawn over the inside faces
 * of its four walls, pinned at the corners, floor and ceiling and swelling into the room with each breath (most in
 * the middle of each wall, not at all round the heart). A wall coming in slides the skin across the gap before the
 * blocks land behind it.
 */
public class VacancyRenderer extends MobRenderer<Vacancy, VacancyRenderer.State, VacancyModel> {
	private static final Identifier WALLPAPER = Identifier.fromNamespaceAndPath("backrooms", "textures/block/wallpaper.png");
	private static final Identifier BASEBOARD = Identifier.fromNamespaceAndPath("backrooms", "textures/block/wallpaper_baseboard.png");
	private static final RenderType WALL = RenderTypes.entityCutout(WALLPAPER);
	private static final RenderType BASE = RenderTypes.entityCutout(BASEBOARD);
	/** Skin cells per block, each way. */
	private static final int SUB = 2;
	/** How far (blocks) the middle of a wall swells in at the top of a breath; more while it squeezes. */
	private static final float SWELL = 0.3F, SWELL_SQUEEZE = 0.42F;

	public static class State extends VacancyRenderState {
		public boolean skin;
		public int floor, heartSide, moving = -1;
		public float slide, swell;
		/** The inside face of each wall: z for north and south, x for west and east. */
		public final float[] plane = new float[4];
		/** Block light at each wall cell: [side][(along - first) * 4 + (y - floor - 1)]. */
		public final int[][] light = new int[4][];
		/** Whether the wall block behind each cell is there yet (a doorway grows shut block by block; the skin follows). */
		public final boolean[][] solid = new boolean[4][];
		public final int[] first = new int[4];
		public double heartAlong;
	}

	private static final RenderType GLOW = RenderTypes.eyes(VacancyModel.GLOW_TEXTURE);

	public VacancyRenderer(EntityRendererProvider.Context context) {
		super(context, new VacancyModel(context.bakeLayer(VacancyModel.LAYER)), 0.0F);
		// A faint wet sheen on the heart, full bright: it can still be found once the room's lights are out.
		this.addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
				collector.order(1).submitModel(this.getParentModel(), state, poseStack, GLOW, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			}
		});
	}

	@Override
	protected boolean shouldRenderLayers(State state) {
		return !state.isInvisible;
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return VacancyModel.TEXTURE;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(Vacancy entity, float partialTicks) {
		if (entity.lurking()) return super.getBoundingBoxForCulling(entity, partialTicks);
		int[] b = entity.bounds();
		int f = entity.floorY();
		return new AABB(b[0] - 1, f, b[1] - 1, b[2] + 2, f + 6, b[3] + 2);
	}

	@Override
	public void extractRenderState(Vacancy entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.beatAnimationState.copyFrom(entity.beatAnimationState);
		state.flinchAnimationState.copyFrom(entity.flinchAnimationState);
		state.dieAnimationState.copyFrom(entity.dieAnimationState);
		// It dies sagging out of the wall (the die animation), not keeling over.
		state.deathTime = 0.0F;
		Vacancy.Phase phase = entity.phase();
		state.skin = phase != Vacancy.Phase.LURE && !entity.inCodex();
		if (!state.skin) return;
		Level level = entity.level();
		float t = level.getGameTime() + partialTicks;
		int[] b = entity.bounds();
		state.floor = entity.floorY();
		state.heartSide = entity.heartSide();
		state.moving = entity.moving();
		float s = state.moving >= 0 ? Mth.clamp((t - entity.moveAt()) / Vacancy.SLIDE, 0.0F, 1.0F) : 0.0F;
		state.slide = s * s * (3.0F - 2.0F * s);
		state.plane[0] = b[1] + (state.moving == 0 ? state.slide : 0.0F);
		state.plane[1] = b[3] + 1 - (state.moving == 1 ? state.slide : 0.0F);
		state.plane[2] = b[0] + (state.moving == 2 ? state.slide : 0.0F);
		state.plane[3] = b[2] + 1 - (state.moving == 3 ? state.slide : 0.0F);
		state.swell = switch (phase) {
			case SEALED -> SWELL * (0.5F - 0.5F * Mth.cos(entity.breath(t) * Mth.TWO_PI));
			case SQUEEZE -> SWELL_SQUEEZE * (0.75F + 0.25F * Mth.sin(t * 0.7F));
			default -> 0.0F;
		};
		state.heartAlong = state.heartSide < 2 ? entity.getX() : entity.getZ();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int side = 0; side < 4; side++) {
			int lo = side < 2 ? b[0] : b[1], hi = side < 2 ? b[2] : b[3];
			int fixed = switch (side) {
				case 0 -> Mth.floor(state.plane[0] + 0.01F);
				case 1 -> Mth.floor(state.plane[1] - 0.01F);
				case 2 -> Mth.floor(state.plane[2] + 0.01F);
				default -> Mth.floor(state.plane[3] - 0.01F);
			};
			int n = (hi - lo + 1) * 4;
			if (state.light[side] == null || state.light[side].length != n) {
				state.light[side] = new int[n];
				state.solid[side] = new boolean[n];
			}
			int behind = fixed + (side == 0 || side == 2 ? -1 : 1);
			state.first[side] = lo;
			for (int a = lo; a <= hi; a++) {
				for (int y = 0; y < 4; y++) {
					if (side < 2) p.set(a, state.floor + 1 + y, fixed);
					else p.set(fixed, state.floor + 1 + y, a);
					state.light[side][(a - lo) * 4 + y] = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, p), level.getBrightness(LightLayer.SKY, p));
					if (side < 2) p.set(a, state.floor + 1 + y, behind);
					else p.set(behind, state.floor + 1 + y, a);
					state.solid[side][(a - lo) * 4 + y] = side == state.moving || !level.getBlockState(p).isAir();
				}
			}
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		if (state.skin && state.moving >= 0 && state.moving == state.heartSide) {
			int[] in = Vacancy.INWARD[state.moving];
			poseStack.translate(in[0] * state.slide, 0.0F, in[1] * state.slide);
		}
		super.submit(state, poseStack, collector, camera);
		poseStack.popPose();
		if (!state.skin) return;
		collector.submitCustomGeometry(poseStack, WALL, (pose, buffer) -> skin(state, pose, buffer, false));
		collector.submitCustomGeometry(poseStack, BASE, (pose, buffer) -> skin(state, pose, buffer, true));
	}

	/** The skin over all four walls: the baseboard row, or the wallpaper above it. */
	private static void skin(State st, PoseStack.Pose pose, VertexConsumer buffer, boolean base) {
		float y0 = st.floor + (base ? 1.0F : 2.0F), y1 = st.floor + (base ? 2.0F : 5.0F);
		for (int side = 0; side < 4; side++) {
			float a0 = side < 2 ? st.plane[2] : st.plane[0], a1 = side < 2 ? st.plane[3] : st.plane[1];
			int shade = side < 2 ? 204 : 153;
			float[] as = cuts(a0, a1), ys = cuts(y0, y1);
			for (int i = 0; i + 1 < as.length; i++) {
				for (int j = 0; j + 1 < ys.length; j++) {
					float aa = as[i], ab = as[i + 1], ya = ys[j], yb = ys[j + 1];
					float cellA = (float) Math.floor((aa + ab) * 0.5F), cellY = (float) Math.floor((ya + yb) * 0.5F);
					if (!solidAt(st, side, (int) cellA, (int) cellY)) continue;
					int light = lightAt(st, side, (int) cellA, (int) cellY);
					// u along the face as the block's own face runs; v down from the top of the block
					float ua = u(side, aa - cellA), ub = u(side, ab - cellA);
					float va = 1.0F - (ya - cellY), vb = 1.0F - (yb - cellY);
					vertex(st, side, pose, buffer, aa, ya, a0, a1, ua, va, shade, light);
					vertex(st, side, pose, buffer, ab, ya, a0, a1, ub, va, shade, light);
					vertex(st, side, pose, buffer, ab, yb, a0, a1, ub, vb, shade, light);
					vertex(st, side, pose, buffer, aa, yb, a0, a1, ua, vb, shade, light);
				}
			}
		}
	}

	/** Cuts [lo, hi] at every 1/SUB of a block. */
	private static float[] cuts(float lo, float hi) {
		int k0 = Mth.ceil(lo * SUB + 1.0E-3F), k1 = Mth.floor(hi * SUB - 1.0E-3F);
		int n = Math.max(0, k1 - k0 + 1);
		float[] out = new float[n + 2];
		out[0] = lo;
		for (int i = 0; i < n; i++) out[i + 1] = (float) (k0 + i) / SUB;
		out[n + 1] = hi;
		return out;
	}

	/** The inside of the north wall is its blocks' south faces (u with +x), south: north faces (u with -x), west: east faces (u with -z), east: west faces (u with +z). */
	private static float u(int side, float f) {
		return side == 0 || side == 3 ? f : 1.0F - f;
	}

	private static int lightAt(State st, int side, int along, int y) {
		int[] l = st.light[side];
		int i = (along - st.first[side]) * 4 + (y - st.floor - 1);
		if (l == null || l.length == 0) return LightCoordsUtil.pack(0, 0);
		return l[Mth.clamp(i, 0, l.length - 1)];
	}

	private static boolean solidAt(State st, int side, int along, int y) {
		boolean[] l = st.solid[side];
		int i = (along - st.first[side]) * 4 + (y - st.floor - 1);
		return l == null || i < 0 || i >= l.length || l[i];
	}

	private static void vertex(State st, int side, PoseStack.Pose pose, VertexConsumer buffer, float a, float y, float a0, float a1,
			float u, float v, int shade, int light) {
		float along = (a - a0) / Math.max(0.01F, a1 - a0), up = (y - st.floor - 1.0F) / 4.0F;
		float d = 0.006F + st.swell * Mth.sin(along * Mth.PI) * Mth.sin(up * Mth.PI) * heartMask(st, side, a, y);
		double wx, wz;
		switch (side) {
			case 0 -> { wx = a; wz = st.plane[0] + d; }
			case 1 -> { wx = a; wz = st.plane[1] - d; }
			case 2 -> { wx = st.plane[2] + d; wz = a; }
			default -> { wx = st.plane[3] - d; wz = a; }
		}
		buffer.addVertex(pose, (float) (wx - st.x), (float) (y - st.y), (float) (wz - st.z))
				.setColor(shade, shade, shade, 255)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}

	/** The skin lies flat round the heart (it bursts through there), easing in over about a block and a half. */
	private static float heartMask(State st, int side, float a, float y) {
		if (side != st.heartSide) return 1.0F;
		double da = a - st.heartAlong, dy = y - (st.floor + 2.5);
		double r = Math.sqrt(da * da / (1.1 * 1.1) + dy * dy / (1.5 * 1.5));
		float k = (float) Mth.clamp((r - 1.0) / 0.8, 0.0, 1.0);
		return k * k * (3.0F - 2.0F * k);
	}
}
