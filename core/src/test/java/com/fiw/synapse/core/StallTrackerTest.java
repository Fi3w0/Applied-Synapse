package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class StallTrackerTest {
	private static StallTracker.Snapshot<String> snap(long progress, String... waiting) {
		return new StallTracker.Snapshot<>(progress, Set.of(waiting), false);
	}

	@Test
	void unchangedJobCountsUp() {
		var tracker = new StallTracker<String, String>();
		tracker.update(Map.of("cpu", snap(0, "stone")), 20);
		tracker.update(Map.of("cpu", snap(0, "stone")), 20);
		tracker.update(Map.of("cpu", snap(0, "stone")), 20);
		var stall = tracker.longest().orElseThrow();
		assertEquals(40, stall.ticks());
		assertEquals(Set.of("stone"), stall.waitingFor());
	}

	@Test
	void progressOrANewInputResetsTheTimer() {
		var tracker = new StallTracker<String, String>();
		tracker.update(Map.of("cpu", snap(0, "stone")), 20);
		tracker.update(Map.of("cpu", snap(0, "stone")), 20);
		tracker.update(Map.of("cpu", snap(1, "stone")), 20);
		assertEquals(0, tracker.longest().orElseThrow().ticks());
		tracker.update(Map.of("cpu", snap(1, "glass")), 20);
		assertEquals(0, tracker.longest().orElseThrow().ticks());
	}

	@Test
	void pausedAndEndedJobsAreNotStuck() {
		var tracker = new StallTracker<String, String>();
		tracker.update(Map.of("cpu", snap(0, "stone")), 20);
		tracker.update(Map.of("cpu", snap(0, "stone")), 20);
		var paused = new StallTracker.Snapshot<>(0, Set.of("stone"), true);
		tracker.update(Map.of("cpu", paused), 20);
		tracker.update(Map.of("cpu", paused), 20);
		assertTrue(tracker.longest().isEmpty());
		tracker.update(Map.of(), 20);
		assertEquals(0, tracker.running());
	}

	@Test
	void longestOfSeveralJobs() {
		var tracker = new StallTracker<String, String>();
		tracker.update(Map.of("a", snap(0), "b", snap(0, "x")), 20);
		tracker.update(Map.of("a", snap(1), "b", snap(0, "x")), 20);
		assertEquals("b", tracker.longest().orElseThrow().job());
	}

	@Test
	void stuckAfterTheSetSeconds() {
		assertFalse(StallTracker.isStuck(19, 1));
		assertTrue(StallTracker.isStuck(20, 1));
		assertEquals(1, StallTracker.clampSeconds(0));
		assertEquals(3600, StallTracker.clampSeconds(100_000));
	}

	@Test
	void replacedJobOnSameCpuResetsTimer() {
		var tracker = new StallTracker<String, String>();
		tracker.update(Map.of("cpu", new StallTracker.Snapshot<>(0, Set.of("stone"), false, "stone:1", 1_000L)), 20);
		tracker.update(Map.of("cpu", new StallTracker.Snapshot<>(0, Set.of("stone"), false, "stone:1", 2_000L)), 20);
		tracker.update(Map.of("cpu", new StallTracker.Snapshot<>(0, Set.of("stone"), false, "stone:1", 3_000L)), 20);
		assertEquals(40, tracker.longest().orElseThrow().ticks());

		// Same output and wait set, but elapsed time dropped back (new job started on same CPU).
		tracker.update(Map.of("cpu", new StallTracker.Snapshot<>(0, Set.of("stone"), false, "stone:1", 500L)), 20);
		assertEquals(0, tracker.longest().orElseThrow().ticks());

		// Advance again, then switch jobKey even with higher elapsed time.
		tracker.update(Map.of("cpu", new StallTracker.Snapshot<>(0, Set.of("stone"), false, "stone:1", 1_500L)), 20);
		assertEquals(20, tracker.longest().orElseThrow().ticks());
		tracker.update(Map.of("cpu", new StallTracker.Snapshot<>(0, Set.of("stone"), false, "stone:2", 2_500L)), 20);
		assertEquals(0, tracker.longest().orElseThrow().ticks());
	}

	@Test
	void stallsListsEveryRunningJobButPausedOnes() {
		var tracker = new StallTracker<String, String>();
		tracker.update(Map.of("a", snap(0, "stone"), "b", new StallTracker.Snapshot<>(0, Set.of(), true)), 20);
		tracker.update(Map.of("a", snap(0, "stone"), "b", new StallTracker.Snapshot<>(0, Set.of(), true)), 20);
		var stalls = tracker.stalls();
		assertEquals(1, stalls.size());
		assertEquals("a", stalls.get(0).job());
		assertEquals(20, stalls.get(0).ticks());
	}
}
