package dev.backrooms;

import net.minecraft.util.StringRepresentable;

public enum PipeSide implements StringRepresentable {
	NONE("none"), PIPE("pipe"), WALL("wall");

	private final String name;

	PipeSide(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
