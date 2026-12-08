package com.yeyito.backrooms.health;

/** Who a treatment is for (design/health/CARE.md): yourself, someone awake, someone out cold (passed out or asleep), or a body. */
public enum Patient {
	SELF, AWAKE, OUT, BODY;

	/** Someone who isn't you. */
	public boolean other() {
		return this != SELF;
	}
}
