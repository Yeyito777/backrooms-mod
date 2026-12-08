package com.yeyito.backrooms.client.inventory;

import net.minecraft.world.entity.player.Player;

/**
 * What the Health tab shows. Blood, heart, pressure, oxygen and consciousness come from the body (health system),
 * sanity and thirst from the player's Backrooms stats, fatigue from sleep, warmth = how warm it feels where they stand.
 */
record Vitals(float bloodLitres, float sanity, int bpm, int systolic, int diastolic, float oxygen, float conscious,
		float hunger, float thirst, float fatigue, float warmthC) {
	static final float BLOOD_MAX = 5.0f;

	static Vitals of(Player p) {
		com.yeyito.backrooms.health.Body b = HealthCard.body(p);
		float air = p.getMaxAirSupply() > 0 ? Math.max(0, p.getAirSupply()) / (float) p.getMaxAirSupply() : 1;
		float hunger = p.getFoodData().getFoodLevel() / 20f;
		return new Vitals(b.blood, com.yeyito.backrooms.player.Vitals.sanity(p), b.heartRate(), b.systolic(), b.diastolic(), b.oxygen(air),
				b.conscious, hunger, com.yeyito.backrooms.player.Vitals.thirst(p) / 20f,
				com.yeyito.backrooms.sleep.Sleep.rest(p).fatigue, com.yeyito.backrooms.sleep.Warmth.feelsLike(p));
	}
}
