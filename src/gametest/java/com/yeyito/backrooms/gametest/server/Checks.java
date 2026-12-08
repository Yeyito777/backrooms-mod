package com.yeyito.backrooms.gametest.server;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Named checks inside one headless test. Every check runs and prints "[headless] PASS|FAIL what" (scripts/test shows
 * these lines); {@link #done} then passes the test, or fails it listing every failed check.
 */
public final class Checks {
	private final GameTestHelper helper;
	private final List<String> failed = new ArrayList<>();

	public Checks(GameTestHelper helper) {
		this.helper = helper;
	}

	public void check(boolean ok, String what) {
		System.out.println("[headless] " + (ok ? "PASS " : "FAIL ") + what);
		if (!ok) failed.add(what);
	}

	/** Runs a block of checks; an exception in it fails the block instead of ending the test. */
	public void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			t.printStackTrace();
			check(false, name + " threw " + t);
		}
	}

	public void done() {
		if (failed.isEmpty()) helper.succeed();
		else helper.fail(failed.size() + " failed: " + String.join("; ", failed));
	}
}
