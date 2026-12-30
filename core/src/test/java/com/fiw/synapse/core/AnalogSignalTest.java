package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AnalogSignalTest {
	@Test
	void zeroAtOrBelowLowerAndFullAtOrAboveUpper() {
		assertEquals(0, AnalogSignal.strength(0, 100, 1100));
		assertEquals(0, AnalogSignal.strength(100, 100, 1100));
		assertEquals(15, AnalogSignal.strength(1100, 100, 1100));
		assertEquals(15, AnalogSignal.strength(Long.MAX_VALUE, 100, 1100));
	}

	@Test
	void evenStepsInBetween() {
		assertEquals(1, AnalogSignal.strength(101, 100, 1100));
		assertEquals(8, AnalogSignal.strength(600, 100, 1100));
		assertEquals(14, AnalogSignal.strength(1099, 100, 1100));
		assertEquals(1, AnalogSignal.strength(1, 0, 15));
		assertEquals(14, AnalogSignal.strength(14, 0, 15));
	}

	@Test
	void boundsTheWrongWayRoundActLikeAPlainEmitter() {
		assertEquals(0, AnalogSignal.strength(499, 1000, 500));
		assertEquals(15, AnalogSignal.strength(500, 1000, 500));
		assertEquals(15, AnalogSignal.strength(64, 64, 64));
		assertEquals(0, AnalogSignal.strength(63, 64, 64));
	}

	@Test
	void hugeBoundsDoNotOverflow() {
		assertEquals(8, AnalogSignal.strength(Long.MAX_VALUE / 2, 0, Long.MAX_VALUE));
		assertEquals(14, AnalogSignal.strength(Long.MAX_VALUE - 1, 0, Long.MAX_VALUE));
		assertEquals(15, AnalogSignal.strength(Long.MAX_VALUE, 0, Long.MAX_VALUE));
		assertEquals(0, AnalogSignal.strength(Long.MAX_VALUE - 1, Long.MAX_VALUE - 1, Long.MAX_VALUE));
	}

	@Test
	void negativeValuesAndZeroBoundsAreClampedSafely() {
		assertEquals(15, AnalogSignal.strength(0, 0, 0));
		assertEquals(15, AnalogSignal.strength(-10, -50, -5));
		assertEquals(0, AnalogSignal.strength(0, Long.MIN_VALUE, Long.MAX_VALUE));
		assertEquals(1, AnalogSignal.strength(1, Long.MIN_VALUE, Long.MAX_VALUE));
		assertEquals(0, AnalogSignal.strength(-100, 0, 100));
	}
}
