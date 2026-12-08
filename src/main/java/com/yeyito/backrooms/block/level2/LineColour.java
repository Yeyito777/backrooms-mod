package com.yeyito.backrooms.block.level2;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** The paint on Level 2's pipes: the three steam lines, and grey for dead pipe (on a door: all three lines). */
public enum LineColour implements StringRepresentable {
	RED, YELLOW, BLUE, GREY;

	public static final EnumProperty<LineColour> PROPERTY = EnumProperty.create("colour", LineColour.class);
	public static final EnumProperty<LineColour> LINES = EnumProperty.create("colour", LineColour.class, RED, YELLOW, BLUE);

	/** Level2Layout's colour index (RED 0, YELLOW 1, BLUE 2, GREY 3). */
	public static LineColour of(int index) {
		return values()[index];
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase();
	}
}
