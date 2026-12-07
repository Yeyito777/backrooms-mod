package com.yeyito.backrooms.client.entity.sop;

import com.yeyito.backrooms.entity.Sop;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Draws the Sop with the model, texture and animations cube exported (assets/backrooms/cube/entity/sop.json). It
 * takes on the floor's look: lying on soaked carpet its rug top is wet_carpet itself (sop_soaked.png), elsewhere it
 * is a wet patch with a moist rim (sop.png). {@link Sop#soakedLook} picks one each time it lies down.
 */
public class SopRenderer extends MobRenderer<Sop, SopRenderer.State, SopModel> {
	public static final Identifier SOAKED_TEXTURE = Identifier.fromNamespaceAndPath("backrooms", "textures/entity/sop/sop_soaked.png");

	public static class State extends SopRenderState {
		public boolean soaked;
	}

	public SopRenderer(EntityRendererProvider.Context context) {
		super(context, new SopModel(context.bakeLayer(SopModel.LAYER)), 0.0F);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.soaked ? SOAKED_TEXTURE : SopModel.TEXTURE;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Sop entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.soaked = entity.soakedLook;
		state.dormantAnimationState.copyFrom(entity.dormantAnimationState);
		state.riseAnimationState.copyFrom(entity.riseAnimationState);
		state.crawlAnimationState.copyFrom(entity.crawlAnimationState);
		state.flattenAnimationState.copyFrom(entity.flattenAnimationState);
	}
}
