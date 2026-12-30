package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 45: numeric limits and odd input, sixth pass. */
final class HardeningRound45Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden45_parts_outlive_broken_value", HardeningRound45Tests::partsOutliveABrokenValue);
		TESTS.put("harden45_blocks_outlive_broken_value", HardeningRound45Tests::blocksOutliveABrokenValue);
		TESTS.put("harden45_blocks_run_with_broken_value", HardeningRound45LiveTests::blocks);
		TESTS.put("harden45_huge_usage_stays_taken", HardeningRound45Tests::hugeUsageStaysTaken);
	}

	static void tests() {
		TestSuite.tests("hardening_round45", TESTS, 600, PADDING);
	}

	private HardeningRound45Registration() {
	}
}
