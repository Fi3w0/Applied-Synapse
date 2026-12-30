package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fiw.synapse.core.ElapsedTime.Unit;

import org.junit.jupiter.api.Test;

class ElapsedTimeTest {
	@Test
	void picksTheTwoLargestUnits() {
		assertEquals(new ElapsedTime(Unit.SECONDS, 0, 0), ElapsedTime.ofSeconds(-5));
		assertEquals(new ElapsedTime(Unit.SECONDS, 59, 0), ElapsedTime.ofSeconds(59));
		assertEquals(new ElapsedTime(Unit.MINUTES, 1, 0), ElapsedTime.ofSeconds(60));
		assertEquals(new ElapsedTime(Unit.MINUTES, 59, 59), ElapsedTime.ofSeconds(3599));
		assertEquals(new ElapsedTime(Unit.HOURS, 9, 59), ElapsedTime.ofSeconds(35_999));
		assertEquals(new ElapsedTime(Unit.HOURS, 23, 59), ElapsedTime.ofSeconds(86_399));
		assertEquals(new ElapsedTime(Unit.DAYS, 14, 6), ElapsedTime.ofSeconds(1_234_567));
	}
}
