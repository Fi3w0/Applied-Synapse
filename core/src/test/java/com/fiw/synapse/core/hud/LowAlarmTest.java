package com.fiw.synapse.core.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LowAlarmTest {
	@Test
	void ringsOnceUntilTheLevelRecovers() {
		LowAlarm alarm = new LowAlarm(0.15, 0.25);
		assertFalse(alarm.update(0.9));
		assertFalse(alarm.update(0.16));
		assertTrue(alarm.update(0.14));
		assertFalse(alarm.update(0.05));
		assertFalse(alarm.update(0.2));
		assertFalse(alarm.update(0.1));
		assertFalse(alarm.update(0.3));
		assertTrue(alarm.update(0.1));
	}

	@Test
	void ringsWhenItStartsBetweenTheLimits() {
		LowAlarm alarm = new LowAlarm(0.15, 0.25);
		assertFalse(alarm.update(0.2));
		assertTrue(alarm.update(0.1));
	}

	@Test
	void staysQuietWhenItStartsLow() {
		LowAlarm alarm = new LowAlarm(0.15, 0.25);
		assertFalse(alarm.update(0.1));
		assertFalse(alarm.update(0.05));
	}
}
