package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 17: every promise of DOCUMENTATION.md, from the recipes to the admin switches. */
final class CompletenessRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden17_recipes_craft", RecipeCraftTests::everyRecipeCraftsItsItem);
		TESTS.put("harden17_toggle_autocrafting", FeatureSwitchTests::autocraftingStops);
		TESTS.put("harden17_toggle_lone_assembler", FeatureSwitchTests::loneAssemblerStops);
		TESTS.put("harden17_toggle_ring_features", FeatureSwitchTests::ringFeaturesStop);
		TESTS.put("harden17_toggle_map_and_alert", FeatureSwitchTests::mapAndAlertStop);
		TESTS.put("harden17_toggle_access_log", FeatureSwitchTests::accessLogStops);
		TESTS.put("harden17_toggle_pattern_check", FeatureSwitchTests::patternCheckStops);
		TESTS.put("harden17_toggle_keeper_unpacking", FeatureSwitchTests::keeperUnpackingStops);
		TESTS.put("harden17_queue_history", QueueHistoryTests::queuedCraftIsLogged);
	}

	static void tests() {
		TestSuite.tests("hardening_completeness", TESTS, 600, PADDING);
	}

	private CompletenessRegistration() {
	}
}
