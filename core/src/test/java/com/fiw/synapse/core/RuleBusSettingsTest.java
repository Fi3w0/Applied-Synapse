package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RuleBusSettingsTest {
	@Test
	void operationsFollowSpeedCardsTimesTheMultiplier() {
		RuleBusSettings settings = RuleBusSettings.DEFAULT;
		assertEquals(8, settings.operations(0));
		assertEquals(64, settings.operations(1));
		assertEquals(768, settings.operations(4));
		assertEquals(768, settings.operations(9));
	}

	@Test
	void outOfRangeValuesAreClamped() {
		RuleBusSettings settings = new RuleBusSettings(99, -5, -1, -3);
		assertEquals(RuleBusSettings.MAX_MULTIPLIER, settings.operationsMultiplier());
		assertEquals(1, settings.scanLimit());
		assertEquals(0, settings.energyPerItem());
		assertEquals(0, settings.regulatorDefault());
		assertEquals(1, new RuleBusSettings(0, 1, 0, 0).operations(0));
	}
}
