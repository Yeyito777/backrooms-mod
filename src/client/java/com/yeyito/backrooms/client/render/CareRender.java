package com.yeyito.backrooms.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yeyito.backrooms.health.Corpses;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Bodies and carrying on the player model (design/health/CARE.md). Someone carried lies face down over the carrier's
 * right shoulder, hips on it, legs hanging down in front and arms and head hanging down the back. A body lies on its
 * back where it fell, centred on its box.
 */
public final class CareRender {
	/** Carried: {carrier's feet minus the rider's position (x, y, z), carrier's body yaw}. */
	public static final RenderStateDataKey<float[]> CARRIED = RenderStateDataKey.create(() -> "backrooms:carried");
	public static final RenderStateDataKey<Boolean> BODY = RenderStateDataKey.create(() -> "backrooms:corpse");

	/** Where the hips rest: right of the carrier's neck, on the shoulder. */
	private static final float SHOULDER_X = 0.45f, SHOULDER_Y = 1.55f;
	/** Model hips above the feet, and the middle of the body (player model at 15/16). */
	private static final float HIPS = 0.70f, MIDDLE = 0.84f;

	private CareRender() {}

	/** From AvatarRenderer.extractRenderState: carried or a body. */
	public static void extract(Avatar entity, AvatarRenderState state, float partial) {
		state.setData(CARRIED, null);
		state.setData(BODY, null);
		if (entity.getVehicle() instanceof Player carrier) {
			double x = Mth.lerp(partial, carrier.xOld, carrier.getX()) - Mth.lerp(partial, entity.xOld, entity.getX());
			double y = Mth.lerp(partial, carrier.yOld, carrier.getY()) - Mth.lerp(partial, entity.yOld, entity.getY());
			double z = Mth.lerp(partial, carrier.zOld, carrier.getZ()) - Mth.lerp(partial, entity.zOld, entity.getZ());
			float yaw = Mth.rotLerp(partial, carrier.yBodyRotO, carrier.yBodyRot);
			state.setData(CARRIED, new float[]{(float) x, (float) y, (float) z, yaw});
		} else if (Corpses.is(entity) || entity instanceof net.minecraft.world.entity.decoration.Mannequin && entity.getPose() == net.minecraft.world.entity.Pose.SLEEPING) {
			state.setData(BODY, true);
		}
		if (Corpses.is(entity)) {
			Corpses.Data d = Corpses.data(entity);
			if (d != null) state.setData(HealthLayer.BODY, d.body);
		}
	}

	/** The inventory doll stands, whoever it shows. */
	public static void standing(EntityRenderState state) {
		state.setData(CARRIED, null);
		state.setData(BODY, null);
	}

	/** AvatarRenderer.setupRotations: true when this placed the model (vanilla's rotations are skipped). */
	public static boolean rotate(AvatarRenderState state, PoseStack pose) {
		float[] c = state.getData(CARRIED);
		if (c != null) {
			pose.translate(c[0], c[1], c[2]);
			pose.rotateDegrees(Axis.YP, 180 - c[3]);
			pose.translate(SHOULDER_X, SHOULDER_Y, 0);
			pose.rotateDegrees(Axis.XP, 90);
			pose.rotateDegrees(Axis.YP, 180);
			pose.translate(0, -HIPS, 0);
			return true;
		}
		if (state.getData(BODY) != null) {
			pose.translate(0, 0.13f, 0);
			pose.rotateDegrees(Axis.YP, 180 - state.bodyRot);
			pose.rotateDegrees(Axis.XP, 90);
			pose.translate(0, -MIDDLE, 0);
			return true;
		}
		return false;
	}

	/** HumanoidModel.setupAnim: a carried body hangs (legs down in front, arms and head down the back); a body lies slack. */
	public static void pose(HumanoidModel<?> m, HumanoidRenderState state) {
		if (state.getData(CARRIED) != null) {
			float sway = Mth.sin(state.ageInTicks * 0.18f) * 0.06f;
			m.rightLeg.xRot = -1.35f + sway;
			m.leftLeg.xRot = -1.25f - sway;
			m.rightLeg.yRot = 0.08f;
			m.leftLeg.yRot = -0.08f;
			m.rightLeg.zRot = m.leftLeg.zRot = 0;
			m.rightArm.xRot = -1.65f - sway;
			m.leftArm.xRot = -1.5f + sway;
			m.rightArm.yRot = m.leftArm.yRot = 0;
			m.rightArm.zRot = 0.1f;
			m.leftArm.zRot = -0.1f;
			m.head.xRot = 0.9f;
			m.head.yRot = 0.3f;
		} else if (state.getData(BODY) != null) {
			m.rightArm.xRot = m.leftArm.xRot = 0;
			m.rightArm.yRot = m.leftArm.yRot = 0;
			m.rightArm.zRot = 0.12f;
			m.leftArm.zRot = -0.12f;
			m.rightLeg.xRot = m.leftLeg.xRot = 0;
			m.rightLeg.zRot = 0.05f;
			m.leftLeg.zRot = -0.05f;
			m.head.xRot = 0;
			m.head.yRot = 0.35f;
		}
	}

	/** The dying vanilla player isn't drawn: their body (a mannequin) lies there instead. */
	public static boolean hideDying(LivingEntity e) {
		return e instanceof Player p && p.isDeadOrDying() && !p.isCreative() && !p.isSpectator();
	}

}
