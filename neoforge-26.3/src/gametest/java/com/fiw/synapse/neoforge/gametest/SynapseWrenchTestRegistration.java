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

/** Registers the Synapse Wrench game tests. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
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

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "synapse_wrench", TESTS, 400, 0);
	}

	private SynapseWrenchTestRegistration() {
	}
}
