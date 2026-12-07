package com.yeyito.backrooms.client.entity.dangler;

import com.yeyito.backrooms.entity.Dangler;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Draws the Dangler with the model, texture and animations cube exported (assets/backrooms/cube/entity/dangler.json). */
public class DanglerRenderer extends MobRenderer<Dangler, DanglerRenderState, DanglerModel> {

	public DanglerRenderer(EntityRendererProvider.Context context) {
		super(context, new DanglerModel(context.bakeLayer(DanglerModel.LAYER)), 0.0F);
	}

	@Override
	public Identifier getTextureLocation(DanglerRenderState state) {
		return DanglerModel.TEXTURE;
	}

	@Override
	public DanglerRenderState createRenderState() {
		return new DanglerRenderState();
	}

	@Override
	public void extractRenderState(Dangler entity, DanglerRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.reachAnimationState.copyFrom(entity.reachAnimationState);
		state.retractGrabAnimationState.copyFrom(entity.retractGrabAnimationState);
		state.retractAnimationState.copyFrom(entity.retractAnimationState);
		state.lowerAnimationState.copyFrom(entity.lowerAnimationState);
		// It dies hauling itself up into the ceiling (the retract plays), not keeling over on its side.
		state.deathTime = 0.0F;
	}
}
