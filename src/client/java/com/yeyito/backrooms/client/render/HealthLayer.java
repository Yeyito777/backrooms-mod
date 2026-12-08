package com.yeyito.backrooms.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Part;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/**
 * Treatments and blood on the player model, in the world and on the paper doll (HEALTH.md: other players see your
 * splint). Each overlay is a 64x64 skin-layout texture from design/tools/health_model.py; lost limbs are hidden by
 * PlayerModelHealthMixin.
 */
public final class HealthLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	/** The player's body, copied onto the render state (AvatarRendererHealthMixin). */
	public static final RenderStateDataKey<Body> BODY = RenderStateDataKey.create(() -> "backrooms:body");
	private static final Identifier[][] TEX = new Identifier[BodyPart.ALL.length][4];
	private static final String[] KINDS = {"dressing", "splint", "tourniquet", "blood"};

	static {
		for (BodyPart bp : BodyPart.ALL) {
			for (int k = 0; k < 4; k++) TEX[bp.ordinal()][k] = Identifier.fromNamespaceAndPath("backrooms", "textures/entity/health/" + bp.id + "_" + KINDS[k] + ".png");
		}
	}

	public HealthLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	public static void init() {
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new HealthLayer(avatar));
		});
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		Body b = state.getData(BODY);
		if (b == null || state.isInvisible || state.isSpectator) return;
		for (BodyPart bp : BodyPart.ALL) {
			Part t = b.part(bp);
			if (t.lost()) continue;
			boolean limb = bp.limb();
			if (t.bleed > 0.02f && t.dressing < 0.3f) draw(pose, collector, light, state, bp, 3);
			// a soiled dressing shows yellowed and stained
			if (t.dressed()) renderColoredCutoutModel(getParentModel(), TEX[bp.ordinal()][0], pose, collector, light, state, t.soiled() ? 0xFFB09A6C : -1, 1);
			if (limb && t.splint) draw(pose, collector, light, state, bp, 1);
			if (limb && t.tourniquet > 0) draw(pose, collector, light, state, bp, 2);
		}
	}

	private void draw(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, BodyPart bp, int kind) {
		renderColoredCutoutModel(getParentModel(), TEX[bp.ordinal()][kind], pose, collector, light, state, -1, 1);
	}
}
