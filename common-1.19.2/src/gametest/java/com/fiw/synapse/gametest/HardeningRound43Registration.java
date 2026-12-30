package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 43: save and reload, sixth pass. */
final class HardeningRound43Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden43_part_settings_saved", HardeningRound43Tests::partSettingsMarkTheChunk);
		TESTS.put("harden43_block_settings_saved", HardeningRound43Tests::blockSettingsMarkTheChunk);
		TESTS.put("harden43_items_outlive_broken_value", HardeningRound43Tests::itemsOutliveABrokenValue);
	}

	static void tests() {
		TestSuite.tests("hardening_round43", TESTS, 600, PADDING);
	}

	private HardeningRound43Registration() {
	}
}
