package com.fiw.synapse.core.ring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class FreeNameTest {
	@Test
	void neverRepeatsANameAfterOneWasRemoved() {
		assertEquals("Waypoint 1", next());
		assertEquals("Waypoint 2", next("Waypoint 1"));
		assertEquals("Waypoint 1", next("Waypoint 2", "Waypoint 3"));
		assertEquals("Waypoint 2", next("Base", "Waypoint 1", "Waypoint 3"));
		assertEquals("Waypoint 3", next("Waypoint 1", "Waypoint 2"));
	}

	private static String next(String... taken) {
		return FreeName.next(List.of(taken), number -> "Waypoint " + number);
	}
}
