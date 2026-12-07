package com.yeyito.backrooms.client.entity.hummer;

import com.yeyito.backrooms.entity.Hummer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Draws the Hummer with the model, texture and animations cube exported (assets/backrooms/cube/entity/hummer.json). */
public class HummerRenderer extends MobRenderer<Hummer, HummerRenderState, HummerModel> {

	public HummerRenderer(EntityRendererProvider.Context context) {
		super(context, new HummerModel(context.bakeLayer(HummerModel.LAYER)), 0.2F);
	}

	@Override
	public Identifier getTextureLocation(HummerRenderState state) {
		return HummerModel.TEXTURE;
	}

	/** No shadow while it rests on the ceiling: it would fall on the floor three blocks below. */
	@Override
	protected float getShadowRadius(HummerRenderState state) {
		return state.restAnimationState.isStarted() ? 0.0F : super.getShadowRadius(state);
	}

	@Override
	public HummerRenderState createRenderState() {
		return new HummerRenderState();
	}

	@Override
	public void extractRenderState(Hummer entity, HummerRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.flyAnimationState.copyFrom(entity.flyAnimationState);
		state.hoverAnimationState.copyFrom(entity.hoverAnimationState);
		state.restAnimationState.copyFrom(entity.restAnimationState);
	}
}
