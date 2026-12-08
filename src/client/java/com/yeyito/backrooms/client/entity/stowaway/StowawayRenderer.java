package com.yeyito.backrooms.client.entity.stowaway;

import com.yeyito.backrooms.entity.Stowaway;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws the Stowaway with the model, texture and animations cube exported (assets/backrooms/cube/entity/stowaway.json).
 * Its two eye-beads shine dimly all the time: in the dark a nest is a pair of dull points low among the boxes.
 */
public class StowawayRenderer extends MobRenderer<Stowaway, StowawayRenderState, StowawayModel> {
	private static final RenderType EYES = RenderTypes.eyes(StowawayModel.GLOW_TEXTURE);

	public StowawayRenderer(EntityRendererProvider.Context context) {
		super(context, new StowawayModel(context.bakeLayer(StowawayModel.LAYER)), 0.35F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(StowawayRenderState state) {
		return StowawayModel.TEXTURE;
	}

	@Override
	public StowawayRenderState createRenderState() {
		return new StowawayRenderState();
	}

	@Override
	public void extractRenderState(Stowaway entity, StowawayRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.nestAnimationState.copyFrom(entity.nestAnimationState);
		state.riseAnimationState.copyFrom(entity.riseAnimationState);
		state.settleAnimationState.copyFrom(entity.settleAnimationState);
	}
}
