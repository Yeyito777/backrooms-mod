package com.yeyito.backrooms.gametest.server;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * A headless test that takes game ticks: steps run in order, one tick at a time, then the checks finish the test.
 * {@link #waitFor} polls a condition every tick up to a limit and hands on whether it came true (like the client QA's
 * waits, but the server runs flat out, so 1400 ticks take seconds). An exception in a step fails it and ends the test.
 * Give the test a {@code maxTicks} above the sum of the waits.
 */
public final class Steps {
	private interface Step {
		/** Called once per tick with the ticks spent in this step; true when it is done. */
		boolean tick(int t);
	}

	private final GameTestHelper helper;
	private final Checks checks;
	private final List<Step> steps = new ArrayList<>();
	private int at, ticks;
	private boolean finished;

	public Steps(GameTestHelper helper, Checks checks) {
		this.helper = helper;
		this.checks = checks;
	}

	public Steps then(Runnable r) {
		steps.add(t -> {
			r.run();
			return true;
		});
		return this;
	}

	public Steps idle(int n) {
		steps.add(t -> t >= n);
		return this;
	}

	public Steps waitFor(int maxTicks, BooleanSupplier until, Consumer<Boolean> then) {
		steps.add(t -> {
			boolean ok = until.getAsBoolean();
			if (ok || t >= maxTicks) {
				then.accept(ok);
				return true;
			}
			return false;
		});
		return this;
	}

	/** Starts ticking; the last step done, the checks pass or fail the test. Runs {@code cleanup} either way. */
	public void run(Runnable cleanup) {
		helper.onEachTick(() -> {
			if (finished) return;
			try {
				while (at < steps.size() && steps.get(at).tick(ticks)) {
					at++;
					ticks = 0;
				}
				ticks++;
			} catch (Throwable e) {
				e.printStackTrace();
				checks.check(false, "step " + at + " threw " + e);
				at = steps.size();
			}
			if (at >= steps.size()) {
				finished = true;
				try {
					cleanup.run();
				} finally {
					checks.done();
				}
			}
		});
	}
}
