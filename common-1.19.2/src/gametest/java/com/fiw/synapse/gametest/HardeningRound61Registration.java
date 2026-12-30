package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 61: numeric limits and odd input, eighth pass. */
final class HardeningRound61Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden61_rule_ids_are_ids", HardeningRound61Tests::everyRuleThatReadsNamesAnId);
		TESTS.put("harden61_bus_tiny_energy_price", HardeningRound61Tests::aTinyPriceStopsNoBus);
		TESTS.put("harden61_keeper_shows_wrapped_stock", HardeningRound61Tests::keeperScreenShowsAWrappedStock);
	}

	static void tests() {
		TestSuite.tests("hardening_round61", TESTS, 600, PADDING);
	}

	private HardeningRound61Registration() {
	}
}
