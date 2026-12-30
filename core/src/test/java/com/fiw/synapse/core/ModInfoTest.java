package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ModInfoTest {
	@Test
	void modIdMatchesGradleProperties() {
		assertEquals(System.getProperty("synapse.mod_id"), ModInfo.MOD_ID);
	}

	@Test
	void nameMatchesGradleProperties() {
		assertEquals(System.getProperty("synapse.mod_name"), ModInfo.NAME);
	}

	@Test
	void modIdIsValid() {
		// NeoForge allows [a-z][a-z0-9_]{1,63}.
		assertTrue(ModInfo.MOD_ID.matches("[a-z][a-z0-9_]{1,63}"));
	}
}
