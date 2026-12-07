package com.yeyito.backrooms.client.inventory;

import net.minecraft.world.entity.player.Player;

/**
 * What the Health tab shows. Blood, oxygen and hunger come from vanilla state; sanity, thirst, fatigue, warmth,
 * heart rate and pressure have no systems yet and read their resting values until those land.
 */
record Vitals(float bloodLitres, float sanity, int bpm, int systolic, int diastolic, float oxygen, float conscious,
		float hunger, float thirst, float fatigue, float warmthC) {
	static final float BLOOD_MAX = 5.0f;

	static Vitals of(Player p) {
		float health = p.getMaxHealth() > 0 ? p.getHealth() / p.getMaxHealth() : 0;
		float blood = BLOOD_MAX * health;
		int bpm = Math.round(72 + 48 * (1 - health));
		int sys = Math.round(118 - 30 * (1 - health)), dia = Math.round(78 - 20 * (1 - health));
		float oxygen = p.getMaxAirSupply() > 0 ? Math.max(0, p.getAirSupply()) / (float) p.getMaxAirSupply() : 1;
		float hunger = p.getFoodData().getFoodLevel() / 20f;
		return new Vitals(blood, 1f, bpm, sys, dia, oxygen, 1f, hunger, 1f, 0f, 36.6f);
	}
}
