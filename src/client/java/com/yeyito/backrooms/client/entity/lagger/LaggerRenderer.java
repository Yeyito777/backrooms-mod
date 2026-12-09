package com.yeyito.backrooms.client.entity.lagger;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yeyito.backrooms.entity.Lagger;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Draws the Lagger with the model, texture and animations cube exported (assets/backrooms/cube/entity/lagger.json).
 * The model hangs under a pipe, sole up; dropped on the floor it is turned over, sole down. Its creep plays in real
 * time while it moves (it moves too slowly for the walk cycle's usual speed-driven playback).
 */
public class LaggerRenderer extends MobRenderer<Lagger, LaggerRenderer.State, LaggerModel> {
	/** The exported render state plus whether it lies on the floor (LaggerRenderState is generated). */
	public static class State extends LaggerRenderState {
		public boolean fallen;
	}

	/** Height (blocks) of the turn-over pivot: halfway between the sole (5 px up) and the floor. */
	private static final float FLIP = 2.5F / 16.0F;

	public LaggerRenderer(EntityRendererProvider.Context context) {
		super(context, new LaggerModel(context.bakeLayer(LaggerModel.LAYER)), 0.0F);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return LaggerModel.TEXTURE;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Lagger entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.clingAnimationState.copyFrom(entity.clingAnimationState);
		state.flinchAnimationState.copyFrom(entity.flinchAnimationState);
		state.letGoAnimationState.copyFrom(entity.letGoAnimationState);
		state.walkAnimationPos = entity.creeping() ? state.ageInTicks : 0;
		state.walkAnimationSpeed = entity.creeping() ? 1 : 0;
		state.yRot = 0;
		state.xRot = 0;
		state.fallen = entity.fallen();
	}

	@Override
	protected void setupRotations(State state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.fallen) {
			poseStack.translate(0, FLIP, 0);
			poseStack.rotateDegrees(Axis.ZP, 180.0F);
			poseStack.translate(0, -FLIP, 0);
		}
	}
}
