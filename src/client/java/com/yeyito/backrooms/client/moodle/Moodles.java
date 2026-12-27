package com.yeyito.backrooms.client.moodle;

import com.yeyito.backrooms.effect.BackroomsEffects.MoodleEffect;
import com.yeyito.backrooms.effect.Moodle;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.player.Vitals;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.jspecify.annotations.Nullable;

/**
 * What the moodle row shows right now: every visible mob effect (the mod's own, vanilla ones folded into the
 * matching moodle, the rest as a generic moodle with vanilla's icon) plus states read off the player (hunger,
 * thirst, sanity, wet, cold, dark). One moodle per kind, the worst level wins. Worst first, good ones last.
 */
public final class Moodles {
	/** kind = null for a vanilla effect with no moodle of its own; then effect is set. timer &lt; 0 = untimed. */
	public record Shown(@Nullable Moodle kind, @Nullable Holder<MobEffect> effect, int level, float timer, boolean good,
			Component name, Component line) {
		/** Level 0 of a bad moodle is low importance: hidden in game, shown while the inventory is open. */
		public boolean important() {
			return good || level > 0;
		}
	}

	/** Vanilla effects that read as one of the moodles: {moodle, level at amplifier 0}. */
	private static final Map<MobEffect, Object[]> VANILLA = new IdentityHashMap<>();
	private static final Map<Holder<MobEffect>, int[]> DURATIONS = new HashMap<>();   // {longest seen, last seen}
	private static long lastWet = Long.MIN_VALUE / 2;

	private Moodles() {}

	public static void clear() {
		DURATIONS.clear();
		lastWet = Long.MIN_VALUE / 2;
	}

	private static void map(Holder<MobEffect> e, Moodle m, int base) {
		VANILLA.put(e.value(), new Object[] {m, base});
	}

	static {
		map(MobEffects.POISON, Moodle.INFECTED, 1);
		map(MobEffects.WITHER, Moodle.INFECTED, 2);
		map(MobEffects.NAUSEA, Moodle.NAUSEOUS, 1);
		map(MobEffects.HUNGER, Moodle.NAUSEOUS, 1);
		map(MobEffects.SLOWNESS, Moodle.TIRED, 1);
		map(MobEffects.MINING_FATIGUE, Moodle.TIRED, 1);
		map(MobEffects.WEAKNESS, Moodle.TIRED, 1);
		map(MobEffects.BLINDNESS, Moodle.DARK, 2);
		map(MobEffects.DARKNESS, Moodle.DARK, 2);
		map(MobEffects.SPEED, Moodle.ADRENALINE, 0);
		map(MobEffects.SATURATION, Moodle.FED, 1);
		map(MobEffects.FIRE_RESISTANCE, Moodle.WARM, 1);
	}

	public static List<Shown> current(Player p) {
		Map<Moodle, Shown> kinds = new EnumMap<>(Moodle.class);
		List<Shown> out = new ArrayList<>();
		java.util.Set<Holder<MobEffect>> live = new java.util.HashSet<>();
		for (MobEffectInstance e : p.getActiveEffects()) {
			if (!e.showIcon()) continue;
			Holder<MobEffect> h = e.getEffect();
			live.add(h);
			float timer = timer(e);
			MobEffect v = h.value();
			int amp = e.getAmplifier();
			Object[] mapped = VANILLA.get(v);
			if (v instanceof MoodleEffect me) put(kinds, me.moodle, amp, timer);
			else if (mapped != null) put(kinds, (Moodle) mapped[0], (int) mapped[1] + amp, timer);
			else {
				boolean good = v.isBeneficial();
				out.add(new Shown(null, h, good ? Math.min(amp, 1) : Math.min(1 + amp, 3), timer, good, v.getDisplayName(), Component.empty()));
			}
		}
		DURATIONS.keySet().retainAll(live);
		if (!p.isSpectator()) derived(p, kinds);
		out.addAll(kinds.values());
		out.sort(Comparator.<Shown>comparingInt(s -> s.good ? 1 : 0).thenComparingInt(s -> -s.level)
				.thenComparingInt(s -> s.kind == null ? 99 : s.kind.ordinal()));
		return out;
	}

	private static void put(Map<Moodle, Shown> kinds, Moodle m, int level, float timer) {
		int lv = m.clamp(level);
		Shown old = kinds.get(m);
		if (old != null && old.level >= lv) return;
		kinds.put(m, new Shown(m, null, lv, timer, m.good, m.name(lv), m.line()));
	}

	/** Fraction left of the longest duration seen for this effect; -1 when it has no end. */
	private static float timer(MobEffectInstance e) {
		if (e.isInfiniteDuration() || e.isAmbient()) return -1;
		int d = e.getDuration();
		int[] seen = DURATIONS.computeIfAbsent(e.getEffect(), k -> new int[] {d, d});
		if (d > seen[1] + 1 || d > seen[0]) seen[0] = d;   // reapplied: start a fresh ring
		seen[1] = d;
		return seen[0] <= 0 ? 0 : Math.min(1, (float) d / seen[0]);
	}

	/** -1 = none; thresholds follow Casualties: Unknown's hunger moodle (75 / 50-55 / 35 / 15%). */
	private static int need(int halves) {
		return halves <= 3 ? 3 : halves <= 7 ? 2 : halves <= 11 ? 1 : halves <= 15 ? 0 : -1;
	}

	private static void derived(Player p, Map<Moodle, Shown> kinds) {
		FoodData food = p.getFoodData();
		int hunger = need(food.getFoodLevel());
		if (hunger >= 0) put(kinds, Moodle.HUNGRY, hunger, -1);
		if (food.getFoodLevel() >= 20 && food.getSaturationLevel() >= 10) put(kinds, Moodle.FED, food.getSaturationLevel() >= 16 ? 1 : 0, -1);
		int thirst = need(Vitals.thirst(p));
		if (thirst >= 0) put(kinds, Moodle.THIRSTY, thirst, -1);
		float s = Vitals.sanity(p);
		int sanity = s < 0.12f ? 3 : s < 0.3f ? 2 : s < 0.5f ? 1 : s < 0.75f ? 0 : -1;
		if (sanity >= 0) put(kinds, Moodle.PARANOID, sanity, -1);
		int tired = com.yeyito.backrooms.health.Afflictions.tired(p);
		if (tired >= 0) put(kinds, Moodle.TIRED, tired, -1);

		long now = p.level().getGameTime();
		int wet = p.isUnderWater() ? 3 : p.isInWater() ? 2 : p.isInWaterOrRain() ? 1 : -1;
		if (wet >= 0) lastWet = now;
		else if (now - lastWet < 600) wet = 0;   // damp for 30 s after drying off
		if (wet >= 0) put(kinds, Moodle.WET, wet, -1);

		int cold = com.yeyito.backrooms.client.hud.AfflictionFx.cold();
		if (cold >= 0) put(kinds, Moodle.COLD, cold, -1);

		int light = p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
		if (light <= 5) put(kinds, Moodle.DARK, light <= 1 ? 2 : light <= 3 ? 1 : 0, -1);
		health(p, kinds);
	}

	/** The health system's states (design/health/HEALTH.md "Moodles this system drives"). */
	private static void health(Player p, Map<Moodle, Shown> kinds) {
		Body b = p.getAttached(Health.BODY);
		if (b == null || !Health.shown(p)) return;
		int bleed = b.bleedStage();
		if (bleed > 0) put(kinds, Moodle.BLEEDING, bleed - 1, -1);
		int broken = 0, splinted = 0, dislocated = 0;
		float infection = 0, tourniquet = -1;
		boolean rot = false, overdue = false;
		for (Part t : b.parts) {
			if (t.bone == Part.BROKEN) {
				broken++;
				if (t.splint) splinted++;
			}
			if (t.bone == Part.DISLOCATED) dislocated++;
			if (t.revealedInfection() && !t.lost()) infection = Math.max(infection, t.infection);
			rot |= t.rotting() && !t.lost();
			if (t.tourniquet > 0) {
				float left = Math.max(0, 1 - t.tourniquet / (float) Health.TOURNIQUET_SAFE);
				tourniquet = tourniquet < 0 ? left : Math.min(tourniquet, left);
				overdue |= t.tourniquetOverdue();
			}
		}
		if (broken > 0) put(kinds, Moodle.FRACTURE, broken >= 2 ? 3 : splinted == broken ? 1 : 2, -1);
		if (dislocated > 0) put(kinds, Moodle.DISLOCATED, dislocated >= 2 ? 2 : 1, -1);
		float pain = b.pain();
		if (pain >= 8) put(kinds, Moodle.PAIN, pain < 25 ? 0 : pain < 50 ? 1 : pain < 75 ? 2 : 3, -1);
		if (rot || b.sepsis > 40) put(kinds, Moodle.INFECTED, 3, -1);
		else if (infection > 0) put(kinds, Moodle.INFECTED, infection < 50 ? 1 : 2, -1);
		int concussion = b.part(BodyPart.HEAD).concussion;
		if (concussion > 0) put(kinds, Moodle.CONCUSSED, concussion > 2400 ? 2 : 1, -1);
		int sick = com.yeyito.backrooms.health.Afflictions.nauseous(b);
		if (sick >= 0) put(kinds, Moodle.NAUSEOUS, sick, -1);
		float c = Math.min(b.conscious, 0.3f + b.volume());
		if (c < 0.9f) put(kinds, Moodle.FAINT, c < 0.3f ? 3 : c < 0.5f ? 2 : c < 0.75f ? 1 : 0, -1);
		if (tourniquet >= 0) put(kinds, Moodle.TOURNIQUET, overdue ? 3 : tourniquet < 0.33f ? 2 : 1, overdue ? 0 : tourniquet);
		if (b.adrenaline > 0) put(kinds, Moodle.ADRENALINE, 1, b.adrenaline / 1800f);
		if (b.sedatives > 0) put(kinds, Moodle.CALM, 1, b.sedatives / 4800f);
		else if (b.painkillers > 0) put(kinds, Moodle.CALM, 0, b.painkillers / 6000f);
	}
}
