package com.yeyito.backrooms.client.entity.hauler;

import com.yeyito.backrooms.entity.Hauler;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws the Hauler with the model, texture and animations cube exported (assets/backrooms/cube/entity/hauler.json).
 * Its eyeshine glows (the one thing of it you see in the dark), and as many fuses poke out of its sack as it carries,
 * up to three.
 */
public class HaulerRenderer extends MobRenderer<Hauler, HaulerRenderState, HaulerModel> {
	private static final RenderType EYES = RenderTypes.eyes(HaulerModel.GLOW_TEXTURE);

	public static class State extends HaulerRenderState {
		public int carried;
	}

	/** The generated model, with the fuses in the sack shown by count. */
	public static class Model extends HaulerModel {
		public Model(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(HaulerRenderState state) {
			super.setupAnim(state);
			int n = state instanceof State s ? s.carried : 0;
			this.fuse1.visible = n >= 1;
			this.fuse2.visible = n >= 2;
			this.fuse3.visible = n >= 3;
		}
	}

	public HaulerRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(HaulerModel.LAYER)), 0.5F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(HaulerRenderState state) {
		return HaulerModel.TEXTURE;
	}

	@Override
	public HaulerRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Hauler entity, HaulerRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.pullAnimationState.copyFrom(entity.pullAnimationState);
		state.shoveAnimationState.copyFrom(entity.shoveAnimationState);
		if (state instanceof State s) s.carried = entity.carried();
	}
}
