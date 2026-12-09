package com.yeyito.backrooms.client.entity.stoker;

import com.yeyito.backrooms.entity.Stoker;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws the Stoker with the model, texture and animations cube exported (assets/backrooms/cube/entity/stoker.json).
 * The slit in its mask glows: in a dark tunnel that line of orange is all you see of it.
 */
public class StokerRenderer extends MobRenderer<Stoker, StokerRenderState, StokerModel> {
	private static final RenderType GLOW = RenderTypes.eyes(StokerModel.GLOW_TEXTURE);

	public StokerRenderer(EntityRendererProvider.Context context) {
		super(context, new StokerModel(context.bakeLayer(StokerModel.LAYER)), 0.55F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return GLOW;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(StokerRenderState state) {
		return StokerModel.TEXTURE;
	}

	@Override
	public StokerRenderState createRenderState() {
		return new StokerRenderState();
	}

	@Override
	public void extractRenderState(Stoker entity, StokerRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.tapAnimationState.copyFrom(entity.tapAnimationState);
		state.turnAnimationState.copyFrom(entity.turnAnimationState);
		state.swingAnimationState.copyFrom(entity.swingAnimationState);
	}
}
