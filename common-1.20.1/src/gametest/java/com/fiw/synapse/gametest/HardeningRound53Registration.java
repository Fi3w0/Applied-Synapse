package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 53: numeric limits and odd input, seventh pass. */
final class HardeningRound53Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden53_items_outlive_broken_value", HardeningRound53ItemTests::itemsOutliveABrokenValue);
		TESTS.put("harden53_cell_broken_owner_locked", HardeningRound53ItemTests::cellWithBrokenOwnerStaysLocked);
		TESTS.put("harden53_wrapped_blocks_refill", HardeningRound53Tests::wrappedBlocksStillRefill);
		TESTS.put("harden53_wrapped_blocks_delete_nothing", HardeningRound53Tests::wrappedBlocksDeleteNothing);
		TESTS.put("harden53_tree_at_world_top", HardeningRound53Tests::treeAtTheTopOfTheWorld);
	}

	static void tests() {
		TestSuite.tests("hardening_round53", TESTS, 600, PADDING);
	}

	private HardeningRound53Registration() {
	}
}
