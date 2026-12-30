package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 34: item loss and duplication under mid-operation removal, deadly meals and storages that misreport. */
final class HardeningRound34Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden34_deadly_meal_ring_and_rockets",
				HardeningRound34RingTests::deadlyMealDropsRingAndSkipsRockets);
		TESTS.put("harden34_deadly_meal_leftover_full_net",
				HardeningRound34RingTests::deadlyMealLeftoverDropsWhenNetworkFull);
		TESTS.put("harden34_held_back_break_mid_deliver",
				HardeningRound34Tests::heldBackBreakMidDeliverConservesItems);
		TESTS.put("harden34_keeper_broken_while_delivering", HardeningRound34KeeperTests::brokenWhileDelivering);
		TESTS.put("harden34_keeper_broken_while_taking", HardeningRound34KeeperTests::brokenWhileTaking);
		TESTS.put("harden34_bus_over_reported_extract", HardeningRound34Tests::busesClampOverReportedExtract);
		TESTS.put("harden34_keeper_over_reported_extract", HardeningRound34Tests::keeperClampsOverReportedExtract);
	}

	static void tests() {
		TestSuite.tests("hardening_round34", TESTS, 600, PADDING);
	}

	private HardeningRound34Registration() {
	}
}
