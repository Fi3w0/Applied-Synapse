package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 18: items that must survive a blast, a creative break, a refused export and a dead wearer. */
final class HardeningItemLossRegistration {
	/** Keeps the blast and the access points away from the other tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden18_keeper_blast", HardeningItemLossTests::keeperKeepsContentsInABlast);
		TESTS.put("harden18_keeper_creative_break", HardeningItemLossTests::keeperDropsWhenBrokenInCreative);
		TESTS.put("harden18_keeper_refused_export", HardeningItemLossTests::keeperLeavesWhatNobodyTakes);
		TESTS.put("harden18_keeper_returns_buckets", HardeningItemLossTests::keeperGivesBucketsBack);
		TESTS.put("harden18_ring_dead_wearer", HardeningItemLossTests::ringTakesNothingForTheDead);
		TESTS.put("harden18_ring_uneatable_food", HardeningItemLossTests::ringSkipsFoodNobodyCanEat);
	}

	static void tests() {
		TestSuite.tests("hardening_item_loss", TESTS, 600, PADDING);
	}

	private HardeningItemLossRegistration() {
	}
}
