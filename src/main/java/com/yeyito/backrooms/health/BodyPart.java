package com.yeyito.backrooms.health;

import java.util.Locale;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/** The six body parts, matching the Minecraft player model and the doll (design/health/HEALTH.md). */
public enum BodyPart {
	HEAD, TORSO, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG;

	public static final BodyPart[] ALL = values();
	public final String id = name().toLowerCase(Locale.ROOT);

	public boolean limb() {
		return ordinal() >= 2;
	}

	public boolean arm() {
		return this == RIGHT_ARM || this == LEFT_ARM;
	}

	public boolean leg() {
		return this == RIGHT_LEG || this == LEFT_LEG;
	}

	public String title() {
		return switch (this) {
			case HEAD -> "Head";
			case TORSO -> "Torso";
			case RIGHT_ARM -> "Right Arm";
			case LEFT_ARM -> "Left Arm";
			case RIGHT_LEG -> "Right Leg";
			case LEFT_LEG -> "Left Leg";
		};
	}

	/** The arm holding the main hand (right unless the player is left-handed). */
	public static BodyPart mainArm(Player p) {
		return p.getMainArm() == HumanoidArm.LEFT ? LEFT_ARM : RIGHT_ARM;
	}

	public static BodyPart offArm(Player p) {
		return mainArm(p) == RIGHT_ARM ? LEFT_ARM : RIGHT_ARM;
	}

	public static BodyPart of(int i) {
		return i >= 0 && i < ALL.length ? ALL[i] : TORSO;
	}
}
