package com.yeyito.backrooms.client.entity.plumber;

import com.yeyito.backrooms.entity.Plumber;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Draws the Plumber with the model, texture and animations cube exported (assets/backrooms/cube/entity/plumber.json). */
public class PlumberRenderer extends MobRenderer<Plumber, PlumberRenderState, PlumberModel> {
	public PlumberRenderer(EntityRendererProvider.Context context) {
		super(context, new PlumberModel(context.bakeLayer(PlumberModel.LAYER)), 0.5F);
	}

	@Override
	public Identifier getTextureLocation(PlumberRenderState state) {
		return PlumberModel.TEXTURE;
	}

	@Override
	public PlumberRenderState createRenderState() {
		return new PlumberRenderState();
	}

	@Override
	public void extractRenderState(Plumber entity, PlumberRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.tapAnimationState.copyFrom(entity.tapAnimationState);
		state.patchAnimationState.copyFrom(entity.patchAnimationState);
		state.listenAnimationState.copyFrom(entity.listenAnimationState);
		state.foundAnimationState.copyFrom(entity.foundAnimationState);
		state.windupAnimationState.copyFrom(entity.windupAnimationState);
		state.strikeAnimationState.copyFrom(entity.strikeAnimationState);
	}
}
