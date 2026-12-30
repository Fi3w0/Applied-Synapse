package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class ScanWindowTest {
	private final ScanWindow window = new ScanWindow();

	private List<Integer> look(int size, int limit) {
		window.move(size, limit);
		return IntStream.range(0, size).takeWhile(i -> !window.endsBefore(i)).filter(window::covers).boxed().toList();
	}

	@Test
	void aShortListIsCoveredWhole() {
		assertEquals(List.of(0, 1, 2), look(3, 3));
		assertFalse(window.rotates());
		assertEquals(List.of(0, 1, 2), look(3, 3));
		assertEquals(List.of(), look(0, 3));
	}

	@Test
	void aLongListIsCoveredInTurns() {
		assertEquals(List.of(0, 1, 2), look(8, 3));
		assertTrue(window.rotates());
		assertEquals(List.of(3, 4, 5), look(8, 3));
		assertEquals(List.of(0, 6, 7), look(8, 3));
		assertEquals(List.of(1, 2, 3), look(8, 3));
	}

	@Test
	void theWalkEndsWhereNothingFollows() {
		look(8, 3);
		assertFalse(window.endsBefore(2));
		assertTrue(window.endsBefore(3));
		look(8, 3);
		look(8, 3);
		assertFalse(window.endsBefore(5), "6 and 7 are still to come");
	}

	@Test
	void aShrunkListStartsInside() {
		look(100, 60);
		assertEquals(List.of(0, 1, 2, 3, 4), look(6, 5), "60 % 6 is the start");
		look(100, 60);
		assertEquals(List.of(0, 1, 2), look(3, 5));
		assertFalse(window.rotates());
	}
}
