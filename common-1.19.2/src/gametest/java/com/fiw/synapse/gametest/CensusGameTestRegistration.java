package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Registers the network census game tests. */
final class CensusGameTestRegistration {
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("census_reports_networks", CensusCommandTests::reportsNetworkMetricsAndRunsCommand);
		TESTS.put("census_requires_admin", CensusCommandTests::rejectsNonAdminCaller);
		TESTS.put("census_empty_and_invalid", CensusEdgeTests::emptyGridsAndInvalidArgs);
		TESTS.put("census_large_grid", CensusEdgeTests::largeMultiChunkGrid);
	}

	static void tests() {
		TestSuite.tests("census", TESTS, 400, 0);
	}

	private CensusGameTestRegistration() {
	}
}
