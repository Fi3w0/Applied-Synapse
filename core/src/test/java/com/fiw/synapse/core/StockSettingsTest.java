package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class StockSettingsTest {
	@Test
	void speedCardsShortenACraft() {
		assertEquals(20, StockSettings.DEFAULT.craftTime(0));
		assertEquals(4, StockSettings.DEFAULT.craftTime(4));
		assertEquals(1, new StockSettings(1, 0, 0, 2).craftTime(4));
	}

	@Test
	void badSettingsAreRefused() {
		assertThrows(IllegalArgumentException.class, () -> new StockSettings(0, 16, 1, 20));
		assertThrows(IllegalArgumentException.class, () -> new StockSettings(100, -1, 1, 20));
		assertThrows(IllegalArgumentException.class, () -> new StockSettings(100, 16, 1, 0));
	}
}
