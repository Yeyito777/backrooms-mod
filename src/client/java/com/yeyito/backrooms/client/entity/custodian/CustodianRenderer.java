package com.yeyito.backrooms.client.entity.custodian;

import com.yeyito.backrooms.entity.Custodian;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Draws the Custodian with the model, texture and animations cube exported (assets/backrooms/cube/entity/custodian.json). */
public class CustodianRenderer extends MobRenderer<Custodian, CustodianRenderState, CustodianModel> {
	public CustodianRenderer(EntityRendererProvider.Context context) {
		super(context, new CustodianModel(context.bakeLayer(CustodianModel.LAYER)), 0.6F);
	}

	@Override
	public Identifier getTextureLocation(CustodianRenderState state) {
		return CustodianModel.TEXTURE;
	}

	@Override
	public CustodianRenderState createRenderState() {
		return new CustodianRenderState();
	}

	@Override
	public void extractRenderState(Custodian entity, CustodianRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.noticeAnimationState.copyFrom(entity.noticeAnimationState);
		state.mopAnimationState.copyFrom(entity.mopAnimationState);
		state.windupAnimationState.copyFrom(entity.windupAnimationState);
		state.strikeAnimationState.copyFrom(entity.strikeAnimationState);
	}
}
