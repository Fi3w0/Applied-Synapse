package com.fiw.synapse.neoforge.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.gametest.framework.GameTestHelper;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Hardening round 32: gaps against DOCUMENTATION.md. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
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

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round32", TESTS, 600, PADDING);
	}

	private HardeningRound32Registration() {
	}
}
