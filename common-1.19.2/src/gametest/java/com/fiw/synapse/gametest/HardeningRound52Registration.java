package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 52: several players in one screen, seventh pass. */
final class HardeningRound52Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final int SEEDS = 6;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		for (int seed = 0; seed < SEEDS; seed++) {
			int order = seed;
			TESTS.put("harden52_players_" + seed, helper -> HardeningRound52Tests.storm(helper, order));
		}
	}

	static void tests() {
		TestSuite.tests("hardening_round52", TESTS, 2000, PADDING);
	}

	private HardeningRound52Registration() {
	}
}
