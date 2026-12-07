package com.yeyito.backrooms.effect;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The moodle set (design/effects/moodles.png, design/tools/effects.py): status shown Casualties: Unknown style.
 * Bad ones have four levels (0 = low importance, hidden in game until the inventory is open); good ones have two.
 * Each kind is also a mob effect, backrooms:&lt;id&gt;, whose amplifier is the level.
 */
public enum Moodle {
	BLEEDING(false, 0xB8161C), FRACTURE(false, 0xE8E6E0), PAIN(false, 0xEE801E), HUNGRY(false, 0x966A46),
	THIRSTY(false, 0x468EEB), TIRED(false, 0x6E6A78), COLD(false, 0xBEE6FA), WET(false, 0x3C8CE6),
	NAUSEOUS(false, 0x8CC846), PARANOID(false, 0x8E6CE8), INFECTED(false, 0x5A7828), DARK(false, 0x202024),
	DISLOCATED(false, 0xE8D2A0), CONCUSSED(false, 0xFAD23C), FAINT(false, 0x9AA4B4), TOURNIQUET(false, 0xD6241E),
	CALM(true, 0xECDEAA), ADRENALINE(true, 0xD6241E), FED(true, 0xB4844E), WARM(true, 0xFAD23C);

	public final boolean good;
	public final int color;
	public final String id;

	Moodle(boolean good, int color) {
		this.good = good;
		this.color = color;
		this.id = name().toLowerCase(Locale.ROOT);
	}

	public int levels() {
		return good ? 2 : 4;
	}

	public int clamp(int level) {
		return Math.max(0, Math.min(levels() - 1, level));
	}

	/** The pictogram sprite drawn inside the shape. */
	public Identifier sprite() {
		return Identifier.fromNamespaceAndPath("backrooms", "moodle/" + id);
	}

	public Component name(int level) {
		return Component.translatable("moodle.backrooms." + id + "." + clamp(level));
	}

	public Component line() {
		return Component.translatable("moodle.backrooms." + id + ".line");
	}
}
