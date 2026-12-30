package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 32: gaps against DOCUMENTATION.md. */
final class HardeningRound32Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden32_community_shift_deposit",
				HardeningRound32SecurityTests::communityShiftClickDepositsNonPublic);
		TESTS.put("harden32_standby_station_cuts_stranger",
				HardeningRound32SecurityTests::standbyStationPromotionCutsStranger);
		TESTS.put("harden32_encrypted_cell_cache_and_status",
				HardeningRound32SecurityTests::encryptedCellCacheAndStatusSync);
		TESTS.put("harden32_stock_keeper_busy_row_value_eq",
				HardeningRound32Tests::stockKeeperBusyRowValueEquality);
		TESTS.put("harden32_p2p_plain_click_keeps_binding",
				HardeningRound32Tests::p2pPlainClickKeepsExistingBinding);
		TESTS.put("harden32_queue_waits_for_prereq_while_cpu_busy",
				HardeningRound32Tests::queueWaitsForPrereqWhileCpuBusy);
		TESTS.put("harden32_queue_ingredient_arrives_while_planning",
				QueueStalePlanTests::ingredientArrivesWhilePlanning);
		TESTS.put("harden32_toggle_ring_tooltip_and_storage_bus",
				HardeningRound32Tests::toggleRingTooltipAndStorageBusRemount);
		TESTS.put("harden32_aim_reader_problem_without_map",
				HardeningRound32Tests::aimReaderProblemWithoutNetworkMap);
	}

	static void tests() {
		TestSuite.tests("hardening_round32", TESTS, 600, PADDING);
	}

	private HardeningRound32Registration() {
	}
}
