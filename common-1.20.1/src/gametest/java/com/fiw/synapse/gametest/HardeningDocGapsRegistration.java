package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 16: DOCUMENTATION.md gaps and half-done features. */
final class HardeningDocGapsRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden16_queue_player_only_cpu_not_trapped", HardeningDocGapsTests::queuePlayerOnlyCpuNotTrapped);
		TESTS.put("harden16_scanner_lists_broken_pattern_recipes",
				HardeningDocGapsTests::scannerListsBrokenPatternRecipes);
		TESTS.put("harden16_scanner_import_bus_refused", ScannerImportBusTests::ae2ImportBusRefused);
		TESTS.put("harden16_scanner_rule_import_bus_refused", ScannerImportBusTests::ruleImportBusRefused);
		TESTS.put("harden16_scanner_import_bus_idle", ScannerImportBusTests::importBusWithNothingToDo);
		TESTS.put("harden16_harvest_replant_power_budget", HardeningDocGapsTests::harvestReplantPowerBudget);
		TESTS.put("harden16_holo_and_pylon_anvil_names", HardeningDocGapsTests::holoAndPylonAnvilNames);
		TESTS.put("harden16_community_per_item_usage_message", HardeningDocGapsTests::communityPerItemUsageMessage);
		TESTS.put("harden16_ring_pulse_and_marks_without_hud", RingWithoutHudCardTests::pulseAndMarksWithoutHudCard);
		TESTS.put("harden16_cross_dimension_emitter_and_p2p",
				HardeningDocGapsCrossDimTests::crossDimensionEmitterAndP2P);
	}

	static void tests() {
		TestSuite.tests("hardening_doc_gaps", TESTS, 600, PADDING);
	}

	private HardeningDocGapsRegistration() {
	}
}
