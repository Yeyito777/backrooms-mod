package com.yeyito.backrooms.client.entity.boilerman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yeyito.backrooms.entity.Boilerman;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws the Boilerman with the model, texture and animations cube exported (assets/backrooms/cube/entity/boilerman.json).
 * Asleep it is dark plate like the boiler behind it; awake, its port and the grate of its heart glow.
 */
public class BoilermanRenderer extends MobRenderer<Boilerman, BoilermanRenderState, BoilermanModel> {
	private static final RenderType GLOW = RenderTypes.eyes(BoilermanModel.GLOW_TEXTURE);

	/** The render state with whether it is awake (the generated state has only the animations). */
	public static class State extends BoilermanRenderState {
		public boolean lit;
	}

	public BoilermanRenderer(EntityRendererProvider.Context context) {
		super(context, new BoilermanModel(context.bakeLayer(BoilermanModel.LAYER)), 1.2F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, BoilermanRenderState state, float yRot, float xRot) {
				if (state instanceof State s && s.lit) super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
			}

			@Override
			public RenderType renderType() {
				return GLOW;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(BoilermanRenderState state) {
		return BoilermanModel.TEXTURE;
	}

	@Override
	public BoilermanRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Boilerman entity, BoilermanRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.sleepAnimationState.copyFrom(entity.sleepAnimationState);
		state.wakeAnimationState.copyFrom(entity.wakeAnimationState);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.inhaleAnimationState.copyFrom(entity.inhaleAnimationState);
		state.breathAnimationState.copyFrom(entity.breathAnimationState);
		state.spentAnimationState.copyFrom(entity.spentAnimationState);
		if (state instanceof State s) s.lit = entity.state() != Boilerman.SLEEP || entity.codexPose;
	}
}
