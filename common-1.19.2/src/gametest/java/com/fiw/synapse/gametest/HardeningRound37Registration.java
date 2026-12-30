package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 37: counts, amounts and bounds outside their range. */
final class HardeningRound37Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden37_wrapped_count_deletes_nothing", HardeningRound37Tests::wrappedCountDeletesNothing);
		TESTS.put("harden37_wrapped_count_compresses_nothing", HardeningRound37Tests::wrappedCountCompressesNothing);
		TESTS.put("harden37_huge_held_back", HardeningRound37Tests::hugeHeldBackAmounts);
		TESTS.put("harden37_emitter_odd_bounds", EmitterTerminalTests::oddBounds);
	}

	static void tests() {
		TestSuite.tests("hardening_round37", TESTS, 600, PADDING);
	}

	private HardeningRound37Registration() {
	}
}
