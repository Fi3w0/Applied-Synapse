package com.fiw.synapse.neoforge.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.gametest.framework.GameTestHelper;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers the network census game tests. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class CensusGameTestRegistration {
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("census_reports_networks", CensusCommandTests::reportsNetworkMetricsAndRunsCommand);
		TESTS.put("census_requires_admin", CensusCommandTests::rejectsNonAdminCaller);
		TESTS.put("census_empty_and_invalid", CensusEdgeTests::emptyGridsAndInvalidArgs);
		TESTS.put("census_large_grid", CensusEdgeTests::largeMultiChunkGrid);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "census", TESTS, 400, 0);
	}

	private CensusGameTestRegistration() {
	}
}
