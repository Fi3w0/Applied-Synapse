package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** What open screens and worn rings cost on a busy network. */
final class SteadyCostRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("steady_cost_ring_count", SteadyCostTests::ringWearersShareOneCount);
		TESTS.put("steady_cost_ring_cards", SteadyCostTests::ringReadsItsCardsWithoutGarbage);
		TESTS.put("steady_cost_scan", SteadyCostTests::unchangedNetworkIsScannedWithoutGarbage);
		TESTS.put("steady_cost_storage_bus", SteadyCostTests::storageBusKeepsItsList);
		TESTS.put("steady_cost_station_log", SteadyCostTests::stationScreenWaitsWithTheLog);
		TESTS.put("steady_cost_community_log", SteadyCostTests::communityLogWaitsToo);
		TESTS.put("steady_cost_stock_screen", SteadyCostTests::stockScreenKeepsItsPictures);
	}

	static void tests() {
		TestSuite.tests("steady_cost", TESTS, 600, PADDING);
	}

	private SteadyCostRegistration() {
	}
}
