package com.yeyito.backrooms.client.entity.bellows;

import com.yeyito.backrooms.entity.Bellows;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Draws the Bellows with the model, texture and animations cube exported (assets/backrooms/cube/entity/bellows.json).
 * It doesn't tip over when it dies (its death animation sags it shut where it is), and casts no shadow: it fills the
 * end of the tunnel.
 */
public class BellowsRenderer extends MobRenderer<Bellows, BellowsRenderState, BellowsModel> {
	public BellowsRenderer(EntityRendererProvider.Context context) {
		super(context, new BellowsModel(context.bakeLayer(BellowsModel.LAYER)), 0.0F);
	}

	@Override
	public Identifier getTextureLocation(BellowsRenderState state) {
		return BellowsModel.TEXTURE;
	}

	@Override
	public BellowsRenderState createRenderState() {
		return new BellowsRenderState();
	}

	@Override
	public void extractRenderState(Bellows entity, BellowsRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.deathTime = 0.0F;
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.drawAnimationState.copyFrom(entity.drawAnimationState);
		state.blastAnimationState.copyFrom(entity.blastAnimationState);
		state.chokeAnimationState.copyFrom(entity.chokeAnimationState);
		state.deathAnimationState.copyFrom(entity.deathAnimationState);
	}
}
