package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CountFormatTest {
	@Test
	void shortensAndRoundsDown() {
		assertEquals("0", CountFormat.compact(0));
		assertEquals("999", CountFormat.compact(999));
		assertEquals("1k", CountFormat.compact(1999));
		assertEquals("999k", CountFormat.compact(999_999));
		assertEquals("1M", CountFormat.compact(1_000_000));
		assertEquals("9E", CountFormat.compact(Long.MAX_VALUE));
	}
}
