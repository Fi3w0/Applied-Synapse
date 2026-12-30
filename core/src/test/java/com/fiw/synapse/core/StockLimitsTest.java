package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StockLimitsTest {
	@Test
	void refillUnpacksJustEnoughAndNoMoreThanThereIs() {
		assertEquals(0, StockLimits.refillCrafts(64, 64, 10, 9));
		assertEquals(1, StockLimits.refillCrafts(63, 64, 10, 9));
		assertEquals(8, StockLimits.refillCrafts(0, 64, 10, 9));
		assertEquals(3, StockLimits.refillCrafts(0, 64, 3, 9));
	}

	@Test
	void shortfallCountsBlocks() {
		assertEquals(0, StockLimits.shortfall(0, 8, 9, 64));
		assertEquals(10, StockLimits.shortfall(0, 6, 9, 64));
		assertEquals(64, StockLimits.shortfall(0, 0, 9, 64));
	}

	@Test
	void excessTakesLooseFirstThenWholeBlocks() {
		assertEquals(new StockLimits.Excess(100, 0), StockLimits.excess(300, 0, 9, 200, 80));
		assertEquals(new StockLimits.Excess(20, 8), StockLimits.excess(100, 20, 9, 188, 80));
		assertEquals(StockLimits.Excess.NONE, StockLimits.excess(100, 20, 9, 0, 80));
		assertEquals(StockLimits.Excess.NONE, StockLimits.excess(84, 24, 9, 300, 80));
	}

	@Test
	void aMaximumBelowTheFloorNeverEmptiesTheStock() {
		assertEquals(new StockLimits.Excess(20, 0), StockLimits.excess(100, 0, 9, 1, 80));
	}

	@Test
	void hugeCountsDoNotWrap() {
		assertEquals(Long.MAX_VALUE, StockLimits.total(5, Long.MAX_VALUE / 2, 9));
	}

	@Test
	void hugeTargetsDoNotWrap() {
		assertEquals(100, StockLimits.refillCrafts(0, Long.MAX_VALUE, 100, 9));
	}
}
