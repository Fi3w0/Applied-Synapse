package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 41: every admin switch does what the docs say. */
final class HardeningRound41Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
	/** A group of its own, run apart from all others: each leaves a switch off for a few ticks. */
	private static final Map<String, Consumer<GameTestHelper>> ALONE = Map.of("harden41_station_on_again",
			HardeningRound41NetworkTests::stationSwitchedOnAgainCutsStrangers,
			"harden41_queue", HardeningRound41NetworkTests::queueSwitch);

	static {
		TESTS.put("harden41_items", HardeningRound41Tests::everySwitchStopsItsItem);
		TESTS.put("harden41_plane", HardeningRound41Tests::planeSwitches);
		TESTS.put("harden41_tree", HardeningRound41Tests::treeSwitchAndSettings);
		TESTS.put("harden41_import_bus", HardeningRound41Tests::importBusSwitches);
		TESTS.put("harden41_export_bus", HardeningRound41Tests::exportBusSwitches);
		TESTS.put("harden41_watchdog", HardeningRound41Tests::watchdogSwitch);
		TESTS.put("harden41_scanner_owner_only", HardeningRound41Tests::scannerOwnerOnly);
		TESTS.put("harden41_ring_supply", HardeningRound41NetworkTests::ringSupplyCards);
		TESTS.put("harden41_ring_cards", HardeningRound41NetworkTests::ringOtherCards);
		TESTS.put("harden41_pylon", HardeningRound41NetworkTests::pylonSwitch);
		TESTS.put("harden41_terminals", HardeningRound41NetworkTests::terminalAndToolSwitches);
		TESTS.put("harden41_lockdown", HardeningRound41NetworkTests::lockdownSwitch);
	}

	static void tests() {
		TestSuite.tests("hardening_round41", TESTS, 600, PADDING);
		TestSuite.tests("hardening_round41_alone", ALONE, 600, PADDING);
	}

	private HardeningRound41Registration() {
	}
}
