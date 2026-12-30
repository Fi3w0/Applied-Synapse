package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 64: gaps against DOCUMENTATION.md, eighth pass. */
final class HardeningRound64Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden64_marks_outlive_rewiring", HardeningRound64Tests::marksOutliveRewiring);
	}

	static void tests() {
		TestSuite.tests("hardening_round64", TESTS, 600, PADDING);
	}

	private HardeningRound64Registration() {
	}
}
