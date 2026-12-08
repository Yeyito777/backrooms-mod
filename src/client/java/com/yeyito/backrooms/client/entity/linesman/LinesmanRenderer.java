package com.yeyito.backrooms.client.entity.linesman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yeyito.backrooms.entity.Linesman;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws the Linesman with the model, texture and animations cube exported (assets/backrooms/cube/entity/linesman.json),
 * hanging from the ceiling. A dim arc burns in its glass bell all the time (what you see of it in the dark); while it
 * lowers itself to discharge, the bell and the clamps flicker white-blue, steady at the discharge, and stutter while it
 * fries.
 */
public class LinesmanRenderer extends MobRenderer<Linesman, LinesmanRenderState, LinesmanModel> {
	private static final RenderType GLOW = RenderTypes.eyes(LinesmanModel.GLOW_TEXTURE);
	private static final RenderType ARC = RenderTypes.eyes(Identifier.fromNamespaceAndPath("backrooms", "textures/entity/linesman/linesman_arc.png"));

	public static class State extends LinesmanRenderState {
		public boolean arc;
	}

	public LinesmanRenderer(EntityRendererProvider.Context context) {
		super(context, new LinesmanModel(context.bakeLayer(LinesmanModel.LAYER)), 0.0F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return GLOW;
			}
		});
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, LinesmanRenderState state, float yRot, float xRot) {
				if (state instanceof State s && s.arc) super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
			}

			@Override
			public RenderType renderType() {
				return ARC;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(LinesmanRenderState state) {
		return LinesmanModel.TEXTURE;
	}

	@Override
	public LinesmanRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Linesman entity, LinesmanRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.lowerAnimationState.copyFrom(entity.lowerAnimationState);
		state.dischargeAnimationState.copyFrom(entity.dischargeAnimationState);
		state.fryAnimationState.copyFrom(entity.fryAnimationState);
		byte m = entity.mode();
		int flick = (entity.tickCount * 7 + entity.getId()) % 5;
		if (state instanceof State s) s.arc = m == Linesman.LOWERING && flick < 2 || m == Linesman.FRYING && flick < 3
				|| entity.dischargeAnimationState.isStarted() && entity.dischargeAnimationState.getTimeInMillis(entity.tickCount) < 250;
	}
}
