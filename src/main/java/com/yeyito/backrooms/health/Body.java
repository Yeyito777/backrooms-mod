package com.yeyito.backrooms.health;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The whole body (design/health/HEALTH.md): six parts, four organs, blood, drugs in the blood, consciousness.
 * Saved with the player and synced to everyone tracking them (splints and dressings show on the model).
 * Readings like heart rate and pressure are worked out from it, the same on both sides.
 */
public final class Body {
	public static final float BLOOD_FULL = 5.0f, BLOOD_LETHAL = 2.5f;
	public static final int BRAIN = 0, HEART = 1, LUNGS = 2, STOMACH = 3;
	public static final String[] ORGAN_NAMES = {"brain", "heart", "lungs", "stomach"};

	public final Part[] parts = new Part[BodyPart.ALL.length];
	/** Organs 0-100: ok >= 70, strained >= 35, failing > 0, stopped at 0. */
	public final float[] organs = {100, 100, 100, 100};
	/** Causes of stopped organs, for the next health tick (even after a sync or save). */
	int[] stoppedBy;
	public float blood = BLOOD_FULL;
	/** Blood still to come in from a blood bag, litres. */
	public float transfusing;
	/** 0-100; builds while a limb rots; at 100 the wound has turned. */
	public float sepsis;
	/** 0-1, eased toward what the body allows; at 0 you pass out. */
	public float conscious = 1;
	public boolean unconscious;
	/** Drugs, ticks left. Adrenaline is followed by a crash. */
	public int painkillers, sedatives, adrenaline, crash;

	public Body() {
		for (int i = 0; i < parts.length; i++) parts[i] = new Part();
	}

	public Part part(BodyPart p) {
		return parts[p.ordinal()];
	}

	// ---------- readings ----------

	/** Blood above the lethal line, 0-1: ten hearts at 5.0 L, none at 2.5 L. */
	public float volume() {
		return Math.max(0, Math.min(1, (blood - BLOOD_LETHAL) / (BLOOD_FULL - BLOOD_LETHAL)));
	}

	/** Total bleeding, litres per minute (external + inside). */
	public float bleeding() {
		float b = 0;
		for (Part p : parts) b += p.effectiveBleed() + p.internal;
		return b;
	}

	public float externalBleeding() {
		float b = 0;
		for (Part p : parts) b += p.effectiveBleed();
		return b;
	}

	/** 0 none, 1 minor, 2 bleeding, 3 heavy, 4 catastrophic. */
	public int bleedStage() {
		float b = bleeding();
		return b < 0.004f ? 0 : b < 0.05f ? 1 : b < 0.15f ? 2 : b < 0.4f ? 3 : 4;
	}

	/** Pain felt, 0-100: the worst part plus a little of the rest, minus drugs. */
	public float pain() {
		float max = 0, sum = 0;
		for (Part p : parts) {
			float v = p.pain();
			max = Math.max(max, v);
			sum += v;
		}
		float pain = max + 0.15f * (sum - max);
		if (painkillers > 0) pain -= 40;
		if (sedatives > 0) pain -= 20;
		if (adrenaline > 0) pain *= 0.2f;
		return Math.max(0, Math.min(100, pain));
	}

	public int heartRate() {
		if (organs[HEART] <= 0) return 0;
		float v = volume();
		float bpm = 70 + 80 * (1 - v) + pain() * 0.3f + (adrenaline > 0 ? 40 : 0) - (sedatives > 0 ? 12 : 0) + sepsis * 0.3f;
		return Math.round(bpm);
	}

	public int systolic() {
		if (organs[HEART] <= 0) return 0;
		// a failing heart can't keep the pressure up
		float weak = organs[HEART] < 35 ? (35 - organs[HEART]) * 0.9f : 0;
		return Math.max(30, Math.round(62 + 58 * volume() + (adrenaline > 0 ? 12 : 0) + pain() * 0.08f - weak));
	}

	public int diastolic() {
		return Math.round(systolic() * 0.66f);
	}

	/** Blood oxygen 0-1 given the air left in the lungs (vanilla air supply fraction). */
	public float oxygen(float air) {
		return Math.max(0, Math.min(1, air * Math.min(1, organs[LUNGS] / 60f)));
	}

	/** What consciousness eases toward. */
	public float consciousTarget(float oxygen) {
		float v = volume();
		float c = 1;
		if (v < 0.6f) c -= (0.6f - v) * 1.6f;
		float pain = pain();
		if (pain > 75) c -= (pain - 75) / 60f;
		if (part(BodyPart.HEAD).concussion > 0) c -= 0.25f;
		if (oxygen < 0.7f) c -= (0.7f - oxygen) * 2;
		if (organs[BRAIN] < 70) c -= (70 - organs[BRAIN]) / 70f;
		if (organs[HEART] < 35) c -= (35 - organs[HEART]) / 35f * 0.5f;
		if (sedatives > 0) c -= 0.25f;
		if (crash > 0) c -= 0.1f;
		c = Math.max(0, Math.min(1, c));
		if (adrenaline > 0) c = Math.max(c, 0.6f);
		return c;
	}

	public static String organState(float v) {
		return v <= 0 ? "stopped" : v < 35 ? "failing" : v < 70 ? "strained" : "ok";
	}

	public Part worst() {
		Part w = parts[1];
		float s = -1;
		for (Part p : parts) {
			if (p.severity() > s) {
				s = p.severity();
				w = p;
			}
		}
		return w;
	}

	public BodyPart worstPart() {
		Part w = worst();
		for (BodyPart bp : BodyPart.ALL) if (parts[bp.ordinal()] == w) return bp;
		return BodyPart.TORSO;
	}

	// ---------- serialisation: a flat float list, versioned by length ----------

	private static final int HEAD = 13;

	public List<Float> toList() {
		int ext = HEAD + parts.length * Part.FIELDS;
		float[] a = new float[ext + parts.length * Part.EXT];
		a[0] = blood; a[1] = transfusing; a[2] = sepsis; a[3] = conscious; a[4] = unconscious ? 1 : 0;
		a[5] = painkillers; a[6] = sedatives; a[7] = adrenaline; a[8] = crash;
		for (int i = 0; i < 4; i++) a[9 + i] = organs[i];
		for (int i = 0; i < parts.length; i++) parts[i].write(a, HEAD + i * Part.FIELDS);
		for (int i = 0; i < parts.length; i++) parts[i].writeExt(a, ext + i * Part.EXT);
		List<Float> out = new ArrayList<>(a.length);
		for (float f : a) out.add(f);
		if (stoppedBy != null) for (int code : stoppedBy) out.add((float) code);
		return out;
	}

	public static Body fromList(List<Float> l) {
		Body b = new Body();
		if (l.size() < HEAD + BodyPart.ALL.length * Part.FIELDS) return b;
		float[] a = new float[l.size()];
		for (int i = 0; i < a.length; i++) a[i] = l.get(i);
		b.blood = a[0]; b.transfusing = a[1]; b.sepsis = a[2]; b.conscious = a[3]; b.unconscious = a[4] != 0;
		b.painkillers = (int) a[5]; b.sedatives = (int) a[6]; b.adrenaline = (int) a[7]; b.crash = (int) a[8];
		for (int i = 0; i < 4; i++) b.organs[i] = a[9 + i];
		for (int i = 0; i < b.parts.length; i++) b.parts[i].read(a, HEAD + i * Part.FIELDS);
		int ext = HEAD + b.parts.length * Part.FIELDS;
		if (a.length >= ext + b.parts.length * Part.EXT) {
			for (int i = 0; i < b.parts.length; i++) b.parts[i].readExt(a, ext + i * Part.EXT);
		}
		int causes = ext + b.parts.length * Part.EXT;
		if (a.length >= causes + b.organs.length) {
			b.stoppedBy = new int[b.organs.length];
			for (int i = 0; i < b.organs.length; i++) b.stoppedBy[i] = (int) a[causes + i];
		}
		return b;
	}

	public Body copy() {
		return fromList(toList());
	}

	public static final Codec<Body> CODEC = Codec.FLOAT.listOf().xmap(Body::fromList, Body::toList);
	public static final StreamCodec<ByteBuf, Body> STREAM = ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list()).map(Body::fromList, Body::toList);
}
