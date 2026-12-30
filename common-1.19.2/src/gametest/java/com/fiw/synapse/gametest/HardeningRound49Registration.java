package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 49: completeness. */
final class HardeningRound49Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden49_config_file", HardeningRound49Tests::everyConfigValueReachesItsSetting);
		TESTS.put("harden49_ring_settings", HardeningRound49Tests::ringFollowsItsSettings);
		TESTS.put("harden49_pylon_settings", HardeningRound49Tests::pylonFollowsItsSettings);
		TESTS.put("harden49_log_settings", HardeningRound49Tests::logFollowsItsSettings);
		TESTS.put("harden49_useless_crop_override", HardeningRound49Tests::uselessCropOverrideIsNamed);
	}

	static void tests() {
		TestSuite.tests("hardening_round49", TESTS, 600, PADDING);
	}

	private HardeningRound49Registration() {
	}
}
