package dev.backrooms;

import net.minecraft.util.StringRepresentable;

/**
 * How one side of a pipe block is joined: to nothing, to another pipe in a plain straight run (PIPE), to another pipe
 * through a bolted flange pair (JOINT: wherever a fitting, valve, gauge or leaking section is involved), or into a
 * solid wall through a wall plate (WALL).
 */
public enum PipeConnection implements StringRepresentable {
	NONE("none"), PIPE("pipe"), JOINT("joint"), WALL("wall");

	private final String name;

	PipeConnection(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public boolean connected() {
		return this != NONE;
	}
}
