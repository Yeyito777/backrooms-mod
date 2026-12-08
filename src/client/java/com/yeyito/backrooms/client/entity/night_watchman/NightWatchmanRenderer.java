package com.yeyito.backrooms.client.entity.night_watchman;

import com.yeyito.backrooms.entity.NightWatchman;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws the Night Watchman with the model, texture and animations cube exported
 * (assets/backrooms/cube/entity/night_watchman.json). The lantern's lens is drawn full bright (its glow layer); the
 * lantern arm turns with the hood, so the lantern points where the beam does.
 */
public class NightWatchmanRenderer extends MobRenderer<NightWatchman, NightWatchmanRenderState, NightWatchmanModel> {
	private static final RenderType LENS = RenderTypes.eyes(NightWatchmanModel.GLOW_TEXTURE);

	/** The exported model, with the lantern arm following the head's turn. */
	static final class Model extends NightWatchmanModel {
		Model(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(NightWatchmanRenderState state) {
			super.setupAnim(state);
			this.rightArm.yRot += state.yRot * ((float) Math.PI / 180.0F) * 0.8F;
		}
	}

	public NightWatchmanRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(NightWatchmanModel.LAYER)), 0.5F);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return LENS;
			}
		});
	}

	@Override
	public Identifier getTextureLocation(NightWatchmanRenderState state) {
		return NightWatchmanModel.TEXTURE;
	}

	@Override
	public NightWatchmanRenderState createRenderState() {
		return new NightWatchmanRenderState();
	}

	@Override
	public void extractRenderState(NightWatchman entity, NightWatchmanRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.sweepAnimationState.copyFrom(entity.sweepAnimationState);
		state.foundAnimationState.copyFrom(entity.foundAnimationState);
		state.clockAnimationState.copyFrom(entity.clockAnimationState);
		state.windupAnimationState.copyFrom(entity.windupAnimationState);
		state.strikeAnimationState.copyFrom(entity.strikeAnimationState);
	}
}
