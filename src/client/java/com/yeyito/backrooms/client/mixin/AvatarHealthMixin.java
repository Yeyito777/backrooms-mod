package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.render.HealthLayer;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.client.render.Limp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The health system on the player model: the body rides on the render state; lost limbs are not drawn; a bad leg limps. */
public final class AvatarHealthMixin {
	private AvatarHealthMixin() {}

	@Mixin(AvatarRenderer.class)
	public abstract static class Renderer {
		@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
		private void backrooms$body(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
			Body b = entity instanceof Player p && Health.active(p) ? p.getAttached(Health.BODY) : null;
			state.setData(HealthLayer.BODY, b);
		}

		@Inject(method = "renderRightHand", at = @At("HEAD"), cancellable = true)
		private void backrooms$rightHand(CallbackInfo ci) {
			if (lost(BodyPart.RIGHT_ARM)) ci.cancel();
		}

		@Inject(method = "renderLeftHand", at = @At("HEAD"), cancellable = true)
		private void backrooms$leftHand(CallbackInfo ci) {
			if (lost(BodyPart.LEFT_ARM)) ci.cancel();
		}

		private static boolean lost(BodyPart part) {
			Player p = Minecraft.getInstance().player;
			Body b = p == null ? null : p.getAttached(Health.BODY);
			return b != null && Health.active(p) && b.part(part).lost();
		}
	}

	@Mixin(PlayerModel.class)
	public abstract static class Model {
		@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
		private void backrooms$lost(AvatarRenderState state, CallbackInfo ci) {
			Body b = state.getData(HealthLayer.BODY);
			if (b == null) return;
			PlayerModel m = (PlayerModel) (Object) this;
			if (b.part(BodyPart.RIGHT_ARM).lost()) m.rightArm.visible = false;
			if (b.part(BodyPart.LEFT_ARM).lost()) m.leftArm.visible = false;
			if (b.part(BodyPart.RIGHT_LEG).lost()) m.rightLeg.visible = false;
			if (b.part(BodyPart.LEFT_LEG).lost()) m.leftLeg.visible = false;
		}
	}

	/** The limp, on the player model and on armour worn over it (both are humanoid models posed from the same state). */
	@Mixin(HumanoidModel.class)
	public abstract static class Humanoid {
		@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
		private void backrooms$limp(HumanoidRenderState state, CallbackInfo ci) {
			Body b = state.getData(HealthLayer.BODY);
			if (b != null) Limp.apply((HumanoidModel<?>) (Object) this, state, b);
		}
	}
}
