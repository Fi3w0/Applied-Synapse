package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 58: item loss and duplication, seventh pass. */
final class HardeningRound58Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden58_plane_field_only", HardeningRound58Tests::planeRestsWhenOnlyItsFieldIsLoaded);
		for (int seed = 0; seed < 16; seed++) {
			int number = seed;
			TESTS.put("harden58_chaos_" + seed, helper -> HardeningRound58Tests.chaos(helper, number));
		}
	}

	static void tests() {
		TestSuite.tests("hardening_round58", TESTS, 12000, PADDING);
	}

	private HardeningRound58Registration() {
	}
}
