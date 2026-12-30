package com.fiw.synapse.core.scanner;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

class ProblemListTest {
	private static final Function<ProblemBox, ProblemBox> SELF = Function.identity();

	@Test
	void nearestFiltersByRangeAndSortsByDistance() {
		var far = ProblemBox.block(ProblemKind.NO_CHANNEL, 100, 0, 0);
		var near = ProblemBox.block(ProblemKind.UNLOADED, 3, 0, 0);
		var mid = ProblemBox.block(ProblemKind.BROKEN_PATTERN, 10, 0, 0);
		assertEquals(List.of(near, mid), ProblemList.nearest(List.of(far, mid, near), SELF, 0, 0, 0, 64, 10));
		assertEquals(List.of(near), ProblemList.nearest(List.of(far, mid, near), SELF, 0, 0, 0, 64, 1));
	}

	@Test
	void distanceIsToTheBoxEdgeSoALargeCpuCounts() {
		var cpu = new ProblemBox(ProblemKind.CRAFTING_STUCK, 10, 0, 0, 20, 2, 2);
		assertEquals(0, cpu.distanceSq(15, 1, 1));
		assertEquals(25, cpu.distanceSq(5, 1, 1));
		assertEquals(1, ProblemList.nearest(List.of(cpu), SELF, 5, 1, 1, 5, 10).size());
	}

	@Test
	void urgencyPutsChannelsBeforeUnloaded() {
		var unloaded = ProblemBox.block(ProblemKind.UNLOADED, 1, 0, 0);
		var channel = ProblemBox.block(ProblemKind.NO_CHANNEL, 50, 0, 0);
		assertEquals(List.of(channel, unloaded), ProblemList.byUrgency(List.of(unloaded, channel), SELF, 0, 0, 0));
	}

	@Test
	void countsByKind() {
		var a = ProblemBox.block(ProblemKind.NO_CHANNEL, 0, 0, 0);
		var b = ProblemBox.block(ProblemKind.NO_CHANNEL, 1, 0, 0);
		var c = ProblemBox.block(ProblemKind.UNLOADED, 2, 0, 0);
		assertEquals(Map.of(ProblemKind.NO_CHANNEL, 2, ProblemKind.UNLOADED, 1),
				ProblemList.counts(List.of(a, b, c), SELF));
	}

	@Test
	void unknownKindIdFallsBackAndBadBoxesFail() {
		assertEquals(ProblemKind.UNLOADED, ProblemKind.byId(99));
		assertThrows(IllegalArgumentException.class,
				() -> new ProblemBox(ProblemKind.NO_CHANNEL, 1, 0, 0, 0, 0, 0));
	}

	@Test
	void aBoxContainsItsCornersAndNothingPastThem() {
		ProblemBox box = new ProblemBox(ProblemKind.values()[0], -2, 0, 5, 1, 3, 5);
		assertTrue(box.contains(-2, 0, 5));
		assertTrue(box.contains(1, 3, 5));
		assertFalse(box.contains(-3, 0, 5));
		assertFalse(box.contains(2, 3, 5));
		assertFalse(box.contains(0, -1, 5));
		assertFalse(box.contains(0, 4, 5));
		assertFalse(box.contains(0, 1, 4));
		assertFalse(box.contains(0, 1, 6));
	}
}
