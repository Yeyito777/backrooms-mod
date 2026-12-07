package com.yeyito.backrooms.client.entity.tenant;

import com.yeyito.backrooms.entity.Tenant;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws the Tenant with the model, texture and animations cube exported (assets/backrooms/cube/entity/tenant.json). */
public class TenantRenderer extends MobRenderer<Tenant, TenantRenderState, TenantModel> {
	private static final RenderType EYES = RenderTypes.eyes(TenantModel.GLOW_TEXTURE);

	public TenantRenderer(EntityRendererProvider.Context context) {
		super(context, new TenantModel(context.bakeLayer(TenantModel.LAYER)), 0.4F);
		// Two dim pinpoint eyes, full bright like spider eyes: in the unlit corridor they are all you see.
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(TenantRenderState state) {
		return TenantModel.TEXTURE;
	}

	@Override
	public TenantRenderState createRenderState() {
		return new TenantRenderState();
	}

	@Override
	public void extractRenderState(Tenant entity, TenantRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.turnHeadAnimationState.copyFrom(entity.turnHeadAnimationState);
		state.turnHeadLeftAnimationState.copyFrom(entity.turnHeadLeftAnimationState);
		// The look-back turns carry their own head angles (200°, past straight back): head-look on top would undo them.
		if (entity.turn() != 0) {
			state.yRot = 0.0F;
			state.xRot = 0.0F;
		}
	}
}
