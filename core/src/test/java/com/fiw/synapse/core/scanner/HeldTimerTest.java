package com.fiw.synapse.core.scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;

import org.junit.jupiter.api.Test;

class HeldTimerTest {
	@Test
	void countsWhileHeldAndResetsWhenItStops() {
		var timer = new HeldTimer<String>();
		timer.update(Set.of("p"), 20);
		assertEquals(0, timer.held("p"));
		timer.update(Set.of("p"), 20);
		timer.update(Set.of("p"), 20);
		assertEquals(40, timer.held("p"));
		timer.update(Set.of(), 20);
		assertEquals(0, timer.held("p"));
		timer.update(Set.of("p"), 20);
		assertEquals(0, timer.held("p"));
	}
}
