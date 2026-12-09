package com.yeyito.backrooms.client.entity.undertow;

import com.yeyito.backrooms.entity.Undertow;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Draws the Undertow with the model, texture and animations cube exported (assets/backrooms/cube/entity/undertow.json).
 * No glow and no shadow: under the water it is a pale shape on a dark floor.
 */
public class UndertowRenderer extends MobRenderer<Undertow, UndertowRenderState, UndertowModel> {
	public UndertowRenderer(EntityRendererProvider.Context context) {
		super(context, new UndertowModel(context.bakeLayer(UndertowModel.LAYER)), 0.0F);
	}

	@Override
	public Identifier getTextureLocation(UndertowRenderState state) {
		return UndertowModel.TEXTURE;
	}

	@Override
	public UndertowRenderState createRenderState() {
		return new UndertowRenderState();
	}

	@Override
	public void extractRenderState(Undertow entity, UndertowRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.lurkAnimationState.copyFrom(entity.lurkAnimationState);
		state.grabAnimationState.copyFrom(entity.grabAnimationState);
		state.holdAnimationState.copyFrom(entity.holdAnimationState);
		state.releaseAnimationState.copyFrom(entity.releaseAnimationState);
		state.yRot = 0;
		state.xRot = 0;
		// it drags itself slowly: play the hand-over-hand crawl in real time while it moves, not at the speed-driven rate
		var v = entity.getDeltaMovement();
		boolean moving = v.x * v.x + v.z * v.z > 1.0E-4;
		state.walkAnimationPos = moving ? state.ageInTicks : 0;
		state.walkAnimationSpeed = moving ? 1 : 0;
		// while it holds, the hauling arms are the only motion: no crawl cycle under them
		if (entity.state() >= Undertow.GRAB) state.walkAnimationSpeed = 0;
	}
}
