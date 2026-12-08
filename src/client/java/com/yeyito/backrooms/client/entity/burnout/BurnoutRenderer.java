package com.yeyito.backrooms.client.entity.burnout;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yeyito.backrooms.entity.Burnout;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws the Burnout with the model, texture and animations cube exported (assets/backrooms/cube/entity/burnout.json).
 * Its broken filament glows dim orange all the time (the only part of it you see in the dark); while it winds up the
 * whole bulb and the inside of its shade flare white-hot, and while it burns out they stutter on and off.
 */
public class BurnoutRenderer extends MobRenderer<Burnout, BurnoutRenderState, BurnoutModel> {
	private static final RenderType FILAMENT = RenderTypes.eyes(BurnoutModel.GLOW_TEXTURE);
	private static final RenderType FLARE = RenderTypes.eyes(Identifier.fromNamespaceAndPath("backrooms", "textures/entity/burnout/burnout_flare.png"));

	/** The render state with whether the bulb is flaring (the generated state has only the animations). */
	public static class State extends BurnoutRenderState {
		public boolean flare;
	}

	public BurnoutRenderer(EntityRendererProvider.Context context) {
		super(context, new BurnoutModel(context.bakeLayer(BurnoutModel.LAYER)), 0.45F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return FILAMENT;
			}
		});
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, BurnoutRenderState state, float yRot, float xRot) {
				if (state instanceof State s && s.flare) super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
			}

			@Override
			public RenderType renderType() {
				return FLARE;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(BurnoutRenderState state) {
		return BurnoutModel.TEXTURE;
	}

	@Override
	public BurnoutRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Burnout entity, BurnoutRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.windupAnimationState.copyFrom(entity.windupAnimationState);
		state.strikeAnimationState.copyFrom(entity.strikeAnimationState);
		state.burnAnimationState.copyFrom(entity.burnAnimationState);
		byte s = entity.state();
		// burning: a stutter, like a bulb arcing as it dies
		if (state instanceof State st) st.flare = s == Burnout.WINDING || (s == Burnout.BURNING && ((entity.tickCount * 7 + entity.getId()) % 5) < 3)
				|| entity.strikeAnimationState.isStarted() && entity.strikeAnimationState.getTimeInMillis(entity.tickCount) < 200;
	}
}
