package com.yeyito.backrooms.client.entity.sop;

import com.yeyito.backrooms.entity.Sop;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Draws the Sop with the model, texture and animations cube exported (assets/backrooms/cube/entity/sop.json). */
public class SopRenderer extends MobRenderer<Sop, SopRenderState, SopModel> {

	public SopRenderer(EntityRendererProvider.Context context) {
		super(context, new SopModel(context.bakeLayer(SopModel.LAYER)), 0.0F);
	}

	@Override
	public Identifier getTextureLocation(SopRenderState state) {
		return SopModel.TEXTURE;
	}

	@Override
	public SopRenderState createRenderState() {
		return new SopRenderState();
	}

	@Override
	public void extractRenderState(Sop entity, SopRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.dormantAnimationState.copyFrom(entity.dormantAnimationState);
		state.riseAnimationState.copyFrom(entity.riseAnimationState);
		state.crawlAnimationState.copyFrom(entity.crawlAnimationState);
		state.flattenAnimationState.copyFrom(entity.flattenAnimationState);
	}
}
