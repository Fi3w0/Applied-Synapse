package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class DeviceTextTest {
	@Test
	void cutsAndTrimsNames() {
		assertEquals("a".repeat(DeviceText.MAX_NAME_LENGTH), DeviceText.cleanName("  " + "a".repeat(80) + "  "));
		assertEquals("Iron Gate", DeviceText.cleanName(" Iron Gate "));
		assertEquals("", DeviceText.cleanName("   "));
		assertEquals("", DeviceText.cleanName(null));
	}

	@Test
	void findsAnyOfTheTexts() {
		assertTrue(DeviceText.matches("iron", "Smelter", "Iron Ingot"));
		assertTrue(DeviceText.matches(" SMELT ", "Smelter", "Iron Ingot"));
		assertTrue(DeviceText.matches("", "Smelter"));
		assertTrue(DeviceText.matches("  "));
		assertFalse(DeviceText.matches("diamond", "Smelter", "Iron Ingot"));
	}
}
