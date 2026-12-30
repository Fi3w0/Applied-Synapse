package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Registers the Anchor Checker game tests. */
final class AnchorGameTestRegistration {
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("anchor_checker_loaded", AnchorCheckerTests::detectsActiveSpatialAnchorAndOwner);
		TESTS.put("anchor_checker_unloaded", AnchorCheckerTests::reportsUnloadedWithoutAnchorAndAfterRemoval);
		TESTS.put("anchor_checker_unloaded_chunks", AnchorEdgeTests::unloadedChunksAndMultiChunkEdges);
	}

	static void tests() {
		TestSuite.tests("anchor", TESTS, 400, 0);
	}

	private AnchorGameTestRegistration() {
	}
}
