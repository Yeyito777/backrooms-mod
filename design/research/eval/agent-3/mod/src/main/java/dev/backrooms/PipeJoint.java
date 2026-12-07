package dev.backrooms;

import net.minecraft.util.StringRepresentable;

/** What sits at a pipe block's middle: nothing (plain length), a coupling collar, or a flanged fitting. */
public enum PipeJoint implements StringRepresentable {
	STRAIGHT("straight"), COLLAR("collar"), FITTING("fitting");

	private final String name;

	PipeJoint(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
