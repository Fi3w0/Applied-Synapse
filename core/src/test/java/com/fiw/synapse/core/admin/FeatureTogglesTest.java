package com.fiw.synapse.core.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

final class FeatureTogglesTest {
	@Test
	void defaultsAllEnabledAndTogglesCleanly() {
		FeatureToggles toggles = new FeatureToggles();
		assertFalse(toggles.hasAnyDisabled());
		assertTrue(toggles.disabled().isEmpty());
		assertTrue(toggles.isEnabled("me_ring"));
		assertTrue(toggles.isEnabled("holo_terminal"));

		assertTrue(toggles.setEnabled("me_ring", false));
		assertTrue(toggles.hasAnyDisabled());
		assertFalse(toggles.isEnabled("me_ring"));
		assertEquals(List.of("me_ring"), toggles.disabled());

		assertTrue(toggles.setEnabled("me_ring", true));
		assertFalse(toggles.hasAnyDisabled());
		assertTrue(toggles.isEnabled("me_ring"));
	}

	/** Remembered answers are thrown away when the version moves, so every way to change must move it. */
	@Test
	void versionMovesOnEveryChange() {
		FeatureToggles toggles = new FeatureToggles();
		int start = toggles.version();
		toggles.setEnabled("me_ring", false);
		int edited = toggles.version();
		assertTrue(edited > start);
		toggles.loadJson("{\"me_ring\": true}");
		int loaded = toggles.version();
		assertTrue(loaded > edited);
		toggles.resetAllEnabled();
		assertTrue(toggles.version() > loaded);
	}

	@Test
	void rejectsUnknownIds() {
		FeatureToggles toggles = new FeatureToggles();
		assertFalse(toggles.setEnabled("nonexistent_part", false));
		assertFalse(toggles.hasAnyDisabled());
		assertTrue(toggles.isEnabled("nonexistent_part"));
	}

	@Test
	void roundTripsJsonAndIgnoresUnknownKeys() {
		FeatureToggles toggles = new FeatureToggles();
		toggles.setEnabled("holo_terminal", false);
		toggles.setEnabled("pufferfish_plush", false);
		String json = toggles.toJson();

		FeatureToggles loaded = new FeatureToggles();
		loaded.loadJson(json);
		assertFalse(loaded.isEnabled("holo_terminal"));
		assertFalse(loaded.isEnabled("pufferfish_plush"));
		assertTrue(loaded.isEnabled("fi3w0_plush"));
		assertEquals(List.of("holo_terminal", "pufferfish_plush"), loaded.disabled());

		loaded.loadJson("{\"unknown_thing\": false, \"me_stock_keeper\": false}");
		assertFalse(loaded.isEnabled("me_stock_keeper"));
		assertTrue(loaded.isEnabled("holo_terminal"));
		assertEquals(List.of("me_stock_keeper"), loaded.disabled());
	}

	@Test
	void rejectsMalformedJson() {
		FeatureToggles toggles = new FeatureToggles();
		assertThrows(IllegalArgumentException.class, () -> toggles.loadJson("not json"));
		assertThrows(IllegalArgumentException.class, () -> toggles.loadJson("[]"));
	}

	@Test
	void refusesValuesThatAreNotTrueOrFalse() {
		FeatureToggles toggles = new FeatureToggles();
		toggles.setEnabled("holo_terminal", false);
		for (String bad : List.of("{\"me_ring\": False}", "{\"me_ring\": \"false\"}", "{\"me_ring\": 0}",
				"{\"me_ring\": false \"holo_terminal\": false}", "{\"me_ring\": false,}", "{\"me_ring\" false}",
				"{\"me_ring\": false} trailing", "{\"me_ring\": falsey}", "{\"me_ring\": false, \"me_ring\": true}")) {
			assertThrows(IllegalArgumentException.class, () -> toggles.loadJson(bad), bad);
			// A file that cannot be read changes nothing: the admin's last good state stays.
			assertFalse(toggles.isEnabled("holo_terminal"), bad);
			assertTrue(toggles.isEnabled("me_ring"), bad);
		}
	}

	@Test
	void reportsUnknownKeysAndAcceptsEmptyObject() {
		FeatureToggles toggles = new FeatureToggles();
		assertEquals(List.of("me_rnig"), toggles.loadJson("{ \"me_rnig\" : false , \"holo_terminal\":false }"));
		assertFalse(toggles.isEnabled("holo_terminal"));
		assertEquals(List.of(), toggles.loadJson(" {\n} "));
		assertEquals(List.of(), toggles.loadJson("\uFEFF{\"me_ring\": true}"));
		assertFalse(toggles.hasAnyDisabled());
	}
}
