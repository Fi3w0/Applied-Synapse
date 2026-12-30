package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 48: gaps against DOCUMENTATION.md. */
final class HardeningRound48Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden48_grid_refill_logged", HardeningRound48Tests::craftingGridRefillIsLogged);
		TESTS.put("harden48_recipe_fill_logged", HardeningRound48Tests::recipeFillIsLogged);
		TESTS.put("harden48_providers_on_cable", HardeningRound48Tests::everyProviderOfACableIsNamed);
		TESTS.put("harden48_buses_on_cable", HardeningRound48Tests::busesOfACableWaitForThemselves);
		TESTS.put("harden48_plane_says_why", HardeningRound48Tests::fullNetworkShowsOnThePlane);
	}

	static void tests() {
		TestSuite.tests("hardening_round48", TESTS, 600, PADDING);
	}

	private HardeningRound48Registration() {
	}
}
