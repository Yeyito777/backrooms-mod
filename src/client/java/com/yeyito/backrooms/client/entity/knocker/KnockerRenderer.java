package com.yeyito.backrooms.client.entity.knocker;

import com.yeyito.backrooms.entity.Knocker;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws the Knocker with the model, texture and animations cube exported (assets/backrooms/cube/entity/knocker.json). */
public class KnockerRenderer extends MobRenderer<Knocker, KnockerRenderState, KnockerModel> {
	private static final RenderType EYES = RenderTypes.eyes(KnockerModel.GLOW_TEXTURE);

	public KnockerRenderer(EntityRendererProvider.Context context) {
		super(context, new KnockerModel(context.bakeLayer(KnockerModel.LAYER)), 0.0F);
		// Two dim milky eyes, full bright: out of a joint in a dark tunnel they are what you catch first.
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(KnockerRenderState state) {
		return KnockerModel.TEXTURE;
	}

	@Override
	public KnockerRenderState createRenderState() {
		return new KnockerRenderState();
	}

	@Override
	public void extractRenderState(Knocker entity, KnockerRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.lungeAnimationState.copyFrom(entity.lungeAnimationState);
		state.retractAnimationState.copyFrom(entity.retractAnimationState);
		// It never looks about: its head follows the body the animations bend; it dies slithering back in, no tilt.
		state.yRot = 0.0F;
		state.xRot = 0.0F;
		state.deathTime = 0.0F;
	}
}
