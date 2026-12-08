package com.yeyito.backrooms.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.yeyito.backrooms.world.Level0Landmarks.Kind;
import com.yeyito.backrooms.world.Level0Landmarks.Site;
import org.junit.jupiter.api.Test;

/** Level0Landmarks is a pure function of the seed: placement rules hold for a spread of seeds. */
class Level0LandmarksTest {
	private static final long[] SEEDS = {1, 2, 42, 12345, -7, 99999999L, 0x5EEDL, 314159, 271828, 8};

	@Test
	void aStairwellIsFindableAndNothingIsAtTheSpawn() {
		for (long seed : SEEDS) {
			Level0Landmarks m = new Level0Landmarks(new Level0Layout(seed));
			Site nearest = m.find(Kind.STAIRWELL, 0, 0, 4);
			assertNotNull(nearest, "seed " + seed + ": no stairwell");
			double d = Math.hypot(nearest.centreX(), nearest.centreZ());
			assertTrue(d >= Level0Landmarks.STAIRWELL_MIN && d <= Level0Landmarks.STAIRWELL_MAX + 40, "seed " + seed + ": nearest stairwell " + d + " out");
			for (int i = -4; i <= 3; i++) {
				for (int j = -4; j <= 3; j++) {
					Site s = m.site(i, j);
					if (s == null) continue;
					assertTrue(Math.hypot(s.centreX(), s.centreZ()) >= Level0Landmarks.SPAWN_CLEAR, "seed " + seed + ": " + s + " near the spawn");
					assertTrue(Math.floorDiv(s.x0(), Level0Landmarks.CELL) == i && Math.floorDiv(s.x0() + s.xl(), Level0Landmarks.CELL) == i, s + " leaves its cell");
					assertTrue(Math.floorDiv(s.z0(), Level0Landmarks.CELL) == j && Math.floorDiv(s.z0() + s.zl(), Level0Landmarks.CELL) == j, s + " leaves its cell");
				}
			}
			Level0Props props = new Level0Props(new Level0Layout(seed));
			int[] spawn = props.layout().findSpawn(props::clear);
			assertFalse(m.claims(spawn[0], spawn[1]));
		}
	}

	@Test
	void everyKindTurnsUpAndPlacementRepeats() {
		for (long seed : SEEDS) {
			Level0Landmarks a = new Level0Landmarks(new Level0Layout(seed)), b = new Level0Landmarks(new Level0Layout(seed));
			for (Kind k : Kind.values()) {
				Site s = a.find(k, 0, 0, 6);
				assertNotNull(s, "seed " + seed + ": no " + k);
				assertEquals(s, b.find(k, 0, 0, 6));
			}
		}
	}

	@Test
	void stairwellCoreSitsInItsRoomWithAWayIn() {
		for (long seed : SEEDS) {
			Level0Layout l = new Level0Layout(seed);
			Level0Landmarks m = new Level0Landmarks(l);
			Site s = m.find(Kind.STAIRWELL, 0, 0, 4);
			for (int u = -1; u <= Level0Landmarks.CORE_U; u++) for (int v = -3; v <= Level0Landmarks.CORE_V; v++) {
				int[] w = s.world(u, v);
				assertTrue(s.interior(w[0], w[1]));
				assertEquals(u, s.local(w[0], w[1])[0]);
				assertEquals(v, s.local(w[0], w[1])[1]);
			}
			int[] front = s.world(0, -2);
			assertFalse(l.wall(front[0], front[1]));
		}
	}
}
