package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.OptionalLong;

import org.junit.jupiter.api.Test;

class UnitAmountTest {
	@Test
	void showsFluidsInBuckets() {
		assertEquals("16", UnitAmount.show(16_000, 1000));
		assertEquals("1.5", UnitAmount.show(1500, 1000));
		assertEquals("0.001", UnitAmount.show(1, 1000));
		assertEquals("0", UnitAmount.show(0, 1000));
		assertEquals("1000", UnitAmount.show(1_000_000, 1000));
		assertEquals("16000", UnitAmount.show(16_000, 1));
	}

	@Test
	void readsWhatItShows() {
		for (long stored : new long[] { 0, 1, 999, 1000, 1234, Long.MAX_VALUE }) {
			assertEquals(OptionalLong.of(stored), UnitAmount.stored(new BigDecimal(UnitAmount.show(stored, 1000)), 1000));
			assertEquals(OptionalLong.of(stored), UnitAmount.stored(new BigDecimal(UnitAmount.show(stored, 1)), 1));
		}
	}

	@Test
	void showsShortNumbersForFabricsBuckets() {
		assertEquals("0.75", UnitAmount.show(60_750, 81_000));
		assertEquals("0.00001", UnitAmount.show(1, 81_000).substring(0, 7));
		for (long stored : new long[] { 0, 1, 5, 80, 81, 27_000, 80_999, 81_001, 123_456_789, Long.MAX_VALUE - 1, Long.MAX_VALUE }) {
			String shown = UnitAmount.show(stored, 81_000);
			assertEquals(OptionalLong.of(stored), UnitAmount.stored(new BigDecimal(shown), 81_000), shown);
		}
	}

	@Test
	void refusesWhatCannotBeStored() {
		assertEquals(OptionalLong.empty(), UnitAmount.stored(new BigDecimal("1.5"), 1));
		assertEquals(OptionalLong.empty(), UnitAmount.stored(new BigDecimal("-1"), 1000));
		assertEquals(OptionalLong.empty(), UnitAmount.stored(BigDecimal.valueOf(Long.MAX_VALUE), 1000));
		assertEquals(OptionalLong.of(1), UnitAmount.stored(new BigDecimal("0.0001"), 1000));
	}
}
