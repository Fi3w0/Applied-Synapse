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

/** Registers the Anchor Checker game tests. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class AnchorGameTestRegistration {
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("anchor_checker_loaded", AnchorCheckerTests::detectsActiveSpatialAnchorAndOwner);
		TESTS.put("anchor_checker_unloaded", AnchorCheckerTests::reportsUnloadedWithoutAnchorAndAfterRemoval);
		TESTS.put("anchor_checker_unloaded_chunks", AnchorEdgeTests::unloadedChunksAndMultiChunkEdges);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "anchor", TESTS, 400, 0);
	}

	private AnchorGameTestRegistration() {
	}
}
