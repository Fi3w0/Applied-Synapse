package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Registers the Synapse Wrench game tests. */
final class SynapseWrenchTestRegistration {
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("synapse_wrench_wrenches", SynapseWrenchTests::wrenches);
		TESTS.put("synapse_wrench_fights", SynapseWrenchTests::fights);
		TESTS.put("synapse_wrench_mines", SynapseWrenchTests::mines);
		TESTS.put("synapse_wrench_enchants", SynapseWrenchTests::enchants);
		TESTS.put("synapse_wrench_strips", SynapseWrenchTests::strips);
		TESTS.put("synapse_wrench_efficiency_limit", SynapseWrenchTests::efficiencyLimit);
	}

	static void tests() {
		TestSuite.tests("synapse_wrench", TESTS, 400, 0);
	}

	private SynapseWrenchTestRegistration() {
	}
}
