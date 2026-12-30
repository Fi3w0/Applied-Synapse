package com.fiw.synapse.core.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class DailyLimitsTest {
	private static final UUID ANN = UUID.randomUUID();
	private static final UUID BOB = UUID.randomUUID();

	@Test
	void noLimitsAllowEverything() {
		var limits = new DailyLimits<String>();
		assertEquals(5000, limits.allowed(ANN, "iron", 5000, 1, 1, DailyLimits.Limits.NONE));
		assertFalse(DailyLimits.Limits.NONE.any());
	}

	@Test
	void perItemLimitCountsEachItemAndEachPlayer() {
		var limits = new DailyLimits<String>();
		var rule = new DailyLimits.Limits(16, 0);
		assertEquals(16, limits.allowed(ANN, "iron", 64, 1, 1, rule));
		limits.record(ANN, "iron", 10, 1, 1);
		assertEquals(6, limits.allowed(ANN, "iron", 64, 1, 1, rule));
		assertEquals(16, limits.allowed(ANN, "gold", 64, 1, 1, rule));
		assertEquals(16, limits.allowed(BOB, "iron", 64, 1, 1, rule));
		limits.record(ANN, "iron", 6, 1, 1);
		assertEquals(0, limits.allowed(ANN, "iron", 1, 1, 1, rule));
	}

	@Test
	void totalLimitSpansItemsAndFluidsCountInBuckets() {
		var limits = new DailyLimits<String>();
		var rule = new DailyLimits.Limits(0, 10);
		limits.record(ANN, "iron", 8, 1, 7);
		assertEquals(2, limits.allowed(ANN, "gold", 64, 1, 7, rule));
		assertEquals(2000, limits.allowed(ANN, "water", 5000, 1000, 7, rule));
		limits.record(ANN, "water", 250, 1000, 7);
		assertEquals(9, limits.totalToday(ANN, 7));
	}

	@Test
	void aNewDayResets() {
		var limits = new DailyLimits<String>();
		var rule = new DailyLimits.Limits(4, 4);
		limits.record(ANN, "iron", 4, 1, 1);
		assertEquals(0, limits.allowed(ANN, "iron", 4, 1, 1, rule));
		assertEquals(4, limits.allowed(ANN, "iron", 4, 1, 2, rule));
		var saved = limits.snapshot();
		var loaded = new DailyLimits<String>();
		loaded.load(saved, 1);
		assertEquals(0, loaded.allowed(ANN, "iron", 4, 1, 1, rule));
		loaded.load(saved, 2);
		assertEquals(4, loaded.allowed(ANN, "iron", 4, 1, 2, rule));
	}

	@Test
	void limitsAreClampedAndHugeUnitsDoNotOverflow() {
		var rule = new DailyLimits.Limits(-5, Long.MAX_VALUE);
		assertEquals(0, rule.perItem());
		assertEquals(DailyLimits.MAX_LIMIT, rule.total());
		var limits = new DailyLimits<String>();
		assertEquals(Long.MAX_VALUE, limits.allowed(ANN, "x", Long.MAX_VALUE, Long.MAX_VALUE, 1, rule));
	}

	@Test
	void hugeOrBrokenUsageNeverLiftsTheLimit() {
		var limits = new DailyLimits<String>();
		var rule = new DailyLimits.Limits(100, 100);
		for (int i = 0; i < 2; i++) {
			limits.record(ANN, "water", Long.MAX_VALUE - 5, 1, 1);
			assertEquals(0, limits.allowed(ANN, "water", 1000, 1, 1, rule));
		}
		limits.load(Map.of(ANN, new DailyLimits.Usage<>(1, -500, Map.of("iron", -500L))), 1);
		assertEquals(100, limits.allowed(ANN, "iron", 1000, 1, 1, rule));
	}
}
