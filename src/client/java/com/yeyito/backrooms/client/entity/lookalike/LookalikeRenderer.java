package com.yeyito.backrooms.client.entity.lookalike;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yeyito.backrooms.entity.Lookalike;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/**
 * Draws the Lookalike in the skin of the player it copies (the cube model is the player model on the skin layout, with
 * wide and slim arms both; the skin's model type picks the pair), mirrored left to right like a reflection. With no
 * player to copy (the Codex's model), it wears the local player's skin.
 */
public class LookalikeRenderer extends MobRenderer<Lookalike, LookalikeRenderer.State, LookalikeRenderer.Model> {
	public LookalikeRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(LookalikeModel.LAYER)), 0.5F);
	}

	/** The generated render state plus the skin it wears. */
	public static class State extends LookalikeRenderState {
		public Identifier skin = LookalikeModel.TEXTURE;
		public boolean slim;
	}

	/** The generated model, showing the arm pair the skin asks for. */
	public static class Model extends LookalikeModel {
		public Model(net.minecraft.client.model.geom.ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(LookalikeRenderState state) {
			super.setupAnim(state);
			boolean slim = state instanceof State s && s.slim;
			this.rightArm.visible = this.leftArm.visible = !slim;
			this.rightArmSlim.visible = this.leftArmSlim.visible = slim;
		}
	}

	@Override
	public boolean shouldRender(Lookalike entity, Frustum culler, double camX, double camY, double camZ, float partialTicks) {
		return (entity.getId() < 0 || entity.drawn()) && super.shouldRender(entity, culler, camX, camY, camZ, partialTicks);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.skin;
	}

	@Override
	protected @Nullable RenderType getRenderType(State state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
		// no-cull: the mirror flips the winding; translucent for the skin's overlay layer, as players are drawn
		return isBodyVisible ? RenderTypes.entityTranslucent(getTextureLocation(state)) : super.getRenderType(state, isBodyVisible, forceTransparent, appearGlowing);
	}

	@Override
	protected void scale(State state, PoseStack poseStack) {
		poseStack.scale(-0.9375F, 0.9375F, 0.9375F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Lookalike entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.crouchAnimationState.copyFrom(entity.crouchAnimationState);
		state.swingAnimationState.copyFrom(entity.swingAnimationState);
		state.grabAnimationState.copyFrom(entity.grabAnimationState);
		// the x-flip mirrors a head turn too: turn it the other way so the head points where its yaw says
		state.yRot = -state.yRot;
		PlayerSkin skin = skinOf(entity.ownerId());
		state.skin = skin.body().texturePath();
		state.slim = skin.model() == PlayerModelType.SLIM;
	}

	/** The copied player's skin; the local player's when it copies no one this client knows. */
	static PlayerSkin skinOf(@Nullable UUID owner) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() != null && owner != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(owner);
			if (info != null) return info.getSkin();
		}
		if (mc.player != null) return mc.player.getSkin();
		return DefaultPlayerSkin.getDefaultSkin();
	}
}
