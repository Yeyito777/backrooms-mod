package com.yeyito.backrooms.client.entity.shipment;

import com.yeyito.backrooms.entity.Shipment;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Draws the Shipment with the model, texture and animations cube exported (assets/backrooms/cube/entity/shipment.json). */
public class ShipmentRenderer extends MobRenderer<Shipment, ShipmentRenderState, ShipmentModel> {
	public ShipmentRenderer(EntityRendererProvider.Context context) {
		super(context, new ShipmentModel(context.bakeLayer(ShipmentModel.LAYER)), 0.5F);
	}

	@Override
	public Identifier getTextureLocation(ShipmentRenderState state) {
		return ShipmentModel.TEXTURE;
	}

	@Override
	public ShipmentRenderState createRenderState() {
		return new ShipmentRenderState();
	}

	@Override
	public void extractRenderState(Shipment entity, ShipmentRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.boundAnimationState.copyFrom(entity.boundAnimationState);
		state.wakeAnimationState.copyFrom(entity.wakeAnimationState);
		state.idleAnimationState.copyFrom(entity.idleAnimationState);
		state.windupAnimationState.copyFrom(entity.windupAnimationState);
		state.strikeAnimationState.copyFrom(entity.strikeAnimationState);
	}
}
