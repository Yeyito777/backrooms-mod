package com.yeyito.backrooms.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * A hurt leg limps (HEALTH.md: other players see you limp). On the player model the bad leg swings short (a splinted or
 * pegged one stiff and swung out round the hip), the body dips and leans onto it on its step and the arms swing
 * unevenly; in first person the view dips on that step. Everything scales with how bad the leg is and how fast you walk.
 */
public final class Limp {
	/** Most the body drops (model px) and leans (radians) on a fully bad step. */
	private static final float DIP = 1.4f, LEAN = 0.13f;

	private Limp() {}

	/** How bad this leg is for walking, 0 (fine) to 1. A lost leg with no peg is 0: that is crawling, not limping. */
	public static float badness(Part t) {
		if (t.lost()) return t.peg ? 0.7f : 0;
		float s = 0;
		if (t.bone == Part.BROKEN) s = t.splint ? 0.75f : 1f;
		else if (t.bone == Part.DISLOCATED) s = 0.8f;
		if (t.muscle < 50) s = Math.max(s, 0.2f + 0.6f * (50 - t.muscle) / 50f);
		if (t.splintStiff()) s = Math.max(s, 0.45f);
		if (t.crooked) s = Math.max(s, 0.35f);
		return s;
	}

	/** Splinted or pegged: the leg stays straight and is swung from the hip. */
	public static boolean stiff(Part t) {
		return t.splint || t.lost() && t.peg;
	}

	/** At the end of HumanoidModel.setupAnim for a player with a body. */
	public static void apply(HumanoidModel<?> m, HumanoidRenderState s, Body b) {
		if (s.isPassenger || s.isFallFlying || s.swimAmount > 0 || s.isVisuallySwimming || s.hasPose(net.minecraft.world.entity.Pose.SLEEPING)) return;
		if (Health.crawling(b) || b.unconscious) return;
		Part rp = b.part(BodyPart.RIGHT_LEG), lp = b.part(BodyPart.LEFT_LEG);
		float sr = badness(rp), sl = badness(lp);
		if (sr <= 0 && sl <= 0) return;
		float w = Mth.clamp(s.walkAnimationSpeed / Math.max(0.01f, s.speedValue) * 2.2f, 0, 1);
		if (w < 0.01f) return;
		float phase = s.walkAnimationPos * 0.6662f, sin = Mth.sin(phase);
		// the right leg is planted (pushing back) while sin < 0, swinging forward while sin > 0; the left the other way
		float stanceR = stepShape(-sin), stanceL = stepShape(sin), swingR = stepShape(sin), swingL = stepShape(-sin);
		float swing = Mth.cos(phase) * 1.4f * s.walkAnimationSpeed / s.speedValue;

		// legs: a short swing; a stiff one swung out round the hip instead of through
		m.rightLeg.xRot -= swing * 0.65f * sr;
		m.leftLeg.xRot += swing * 0.65f * sl;
		if (stiff(rp)) m.rightLeg.zRot += 0.2f * sr * swingR * w;
		if (stiff(lp)) m.leftLeg.zRot -= 0.2f * sl * swingL * w;

		// the dip and lean onto the bad leg as it takes the weight; a stiff leg's swing hikes the hip the other way
		float dipR = sr * stanceR * w, dipL = sl * stanceL * w;
		float dip = DIP * (dipR + dipL);
		float lean = LEAN * (dipL - dipR);
		if (stiff(rp)) lean += 0.35f * LEAN * sr * swingR * w;
		if (stiff(lp)) lean -= 0.35f * LEAN * sl * swingL * w;

		// arms: the bad side's swings short and is held out for balance on its step; the good side's swings wider
		boolean freeR = free(s.rightArmPose), freeL = free(s.leftArmPose);
		float armSwing = Mth.cos(phase) * s.walkAnimationSpeed / s.speedValue;   // vanilla: right arm = -this, left = +this
		if (freeR) {
			m.rightArm.xRot += armSwing * (0.45f * sr - 0.3f * sl);
			m.rightArm.zRot += 0.22f * dipR;
		}
		if (freeL) {
			m.leftArm.xRot -= armSwing * (0.45f * sl - 0.3f * sr);
			m.leftArm.zRot -= 0.22f * dipL;
		}

		// everything above the hips leans about the hip joint and drops
		float hipY = 12, c = Mth.cos(lean), sn = Mth.sin(lean);
		for (ModelPart p : new ModelPart[]{m.body, m.head, m.rightArm, m.leftArm}) {
			float dx = p.x, dy = p.y - hipY;
			p.x = dx * c - dy * sn;
			p.y = hipY + dx * sn + dy * c + dip;
		}
		m.body.zRot += lean;
		m.head.zRot += lean * 0.5f;
		m.rightArm.zRot += lean;
		m.leftArm.zRot += lean;
	}

	private static boolean free(HumanoidModel.ArmPose pose) {
		return pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM;
	}

	/** 0 most of the step, rising to 1 at its middle: a dip that lands rather than a smooth sway. */
	private static float stepShape(float v) {
		return v <= 0 ? 0 : v * v;
	}

	/** First person: the view dips and tips a little on the bad leg's step (GameRenderer.bobHurt, before the view bob). */
	public static void view(float walkDist, float bob, PoseStack pose) {
		Minecraft mc = Minecraft.getInstance();
		if (!mc.options.getCameraType().isFirstPerson() || !(mc.getCameraEntity() instanceof Player p) || !Health.shown(p)) return;
		Body b = p.getAttached(Health.BODY);
		if (b == null || Health.crawling(b) || b.unconscious || p.isSwimming()) return;
		float sr = badness(b.part(BodyPart.RIGHT_LEG)), sl = badness(b.part(BodyPart.LEFT_LEG));
		if (sr <= 0 && sl <= 0) return;
		float w = Mth.clamp(bob / 0.1f, 0, 1);
		if (w < 0.01f) return;
		float sin = Mth.sin(walkDist * (float) Math.PI);
		float dipR = sr * stepShape(sin) * w, dipL = sl * stepShape(-sin) * w;
		pose.translate(0, -0.06f * (dipR + dipL), 0);
		pose.rotateDegrees(Axis.ZP, 1.4f * (dipR - dipL));
	}
}
