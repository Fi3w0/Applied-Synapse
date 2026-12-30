package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 50: item loss and duplication, sixth pass. */
final class HardeningRound50Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden50_keeper_waits_to_unload", HardeningRound50WaitingTests::keeperRestsWhileItsChunkWaitsToUnload);
		TESTS.put("harden50_queue_waits_to_unload", HardeningRound50WaitingTests::queueRestsWhileItsChunkWaitsToUnload);
		for (int seed = 0; seed < 24; seed++) {
			int number = seed;
			TESTS.put("harden50_chaos_" + seed, helper -> HardeningRound50Tests.chaos(helper, number));
		}
	}

	static void tests() {
		TestSuite.tests("hardening_round50", TESTS, 6000, PADDING);
	}

	private HardeningRound50Registration() {
	}
}
