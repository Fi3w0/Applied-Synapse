package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StockKeeperMathTest {
	@Test
	void compressesWholeBatchesOfTheSurplus() {
		// 100 loose, target 20, margin 0, 9 per block: 80 surplus gives 8 blocks (72 used).
		assertEquals(8, StockKeeperMath.compressCount(100, 20, 0, 9));
	}

	@Test
	void marginIsNeverCompressed() {
		// Target 20 plus margin 10 keeps 30: 70 surplus gives 7 blocks, 37 stay loose.
		assertEquals(7, StockKeeperMath.compressCount(100, 20, 10, 9));
		// A margin of 75 leaves 5 surplus, less than one block.
		assertEquals(0, StockKeeperMath.compressCount(100, 20, 75, 9));
		assertEquals(1, StockKeeperMath.compressCount(100, 20, 71, 9));
	}

	@Test
	void nothingToCompressAtOrBelowTargetPlusMargin() {
		assertEquals(0, StockKeeperMath.compressCount(20, 20, 0, 9));
		assertEquals(0, StockKeeperMath.compressCount(5, 20, 0, 9));
		assertEquals(0, StockKeeperMath.compressCount(28, 20, 8, 9));
		assertEquals(0, StockKeeperMath.compressCount(0, 0, 0, 9));
	}

	@Test
	void ratioOfOneCompressesTheWholeSurplus() {
		assertEquals(30, StockKeeperMath.compressCount(50, 20, 0, 1));
	}

	@Test
	void leftoverStaysWithinOneBatchAboveTargetPlusMargin() {
		long target = 64;
		long margin = 16;
		for (int ratio : new int[] { 1, 4, 9 }) {
			for (long loose = 0; loose <= 500; loose++) {
				long left = loose - StockKeeperMath.compressCount(loose, target, margin, ratio) * ratio;
				if (loose <= target + margin) {
					assertEquals(loose, left, "nothing compressed at " + loose);
				} else {
					assertTrue(left >= target + margin && left < target + margin + ratio,
							"loose " + loose + ", ratio " + ratio + ", left " + left);
				}
			}
		}
	}

	@Test
	void hugeCountsDoNotWrapAround() {
		// Plain loose - target - margin would wrap to 12 here.
		assertEquals(0, StockKeeperMath.compressCount(10, Long.MAX_VALUE, Long.MAX_VALUE, 1));
		assertEquals(0, StockKeeperMath.compressCount(Long.MAX_VALUE, Long.MAX_VALUE - 1, 5, 1));
		assertEquals(Long.MAX_VALUE / 9, StockKeeperMath.compressCount(Long.MAX_VALUE, 0, 0, 9));
	}

	@Test
	void rejectsBadInput() {
		assertThrows(IllegalArgumentException.class, () -> StockKeeperMath.compressCount(10, 0, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> StockKeeperMath.compressCount(10, -1, 0, 9));
		assertThrows(IllegalArgumentException.class, () -> StockKeeperMath.compressCount(10, 0, -1, 9));
		assertThrows(IllegalArgumentException.class, () -> StockKeeperMath.compressCount(-1, 0, 0, 9));
	}
}
