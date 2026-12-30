package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 60: multiplayer and permissions, eighth pass. */
final class HardeningRound60Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden60_numbers_shared", HardeningRound60Tests::everyViewerSeesTheNumber);
	}

	static void tests() {
		TestSuite.tests("hardening_round60", TESTS, 600, PADDING);
	}

	private HardeningRound60Registration() {
	}
}
