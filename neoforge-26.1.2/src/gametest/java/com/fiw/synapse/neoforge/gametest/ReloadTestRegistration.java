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

/** Game tests that save and load block entities and parts, and read old or broken saved data. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class ReloadTestRegistration {
	/**
	 * Room around each test, so no sibling test's blocks touch these networks: a network without a
	 * controller has 8 channels, and a merge takes them from the parts under test.
	 */
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("reload_stock_keeper_legacy", ReloadDataTests::stockKeeperLegacyContents);
		TESTS.put("reload_stock_keeper_craft_gaps", ReloadDataTests::stockKeeperCraftWithGaps);
		TESTS.put("reload_empty_and_wrong_data", ReloadDataTests::emptyAndWrongData);
		TESTS.put("reload_holo_terminal_settings", ReloadDataTests::holoTerminalSettings);
		TESTS.put("reload_rule_bus_held_back", ReloadBusTests::heldBackAndSettings);
		TESTS.put("reload_crafting_queue", ReloadQueueTests::waitingJobsSurvive);
		TESTS.put("reload_security_station", ReloadSecurityTests::stationAndAdmissionSurvive);
		TESTS.put("reload_community_limits", ReloadSecurityTests::communityLimitsSurvive);
		TESTS.put("reload_ring_look", ReloadStateTests::ringLookAfterRespawn);
		TESTS.put("reload_emitter_signal", ReloadStateTests::emitterSignalHolds);
		TESTS.put("reload_lamps", ReloadStateTests::lampsGoDark);
		TESTS.put("reload_craft_log", ReloadStateTests::craftLogFinishesAfterReload);
		TESTS.put("reload_encrypted_cell", ReloadStateTests::encryptedCellReopens);
		TESTS.put("reload_station_gaps", ReloadStateTests::stationKeepsOwnerWithGaps);
		TESTS.put("reload_watchdog_signal", ReloadJobsTests::watchdogSignalEnds);
		TESTS.put("reload_keeper_late_drive", ReloadJobsTests::keeperWaitsForItsDrives);
		TESTS.put("reload_keeper_late_cpu", ReloadJobsTests::keeperWaitsForTheCpu);
		TESTS.put("reload_totem_cooldown", ReloadJobsTests::totemCooldownSurvivesRelog);
		TESTS.put("reload_tree_late_chunk", ReloadJobsTests::treeWaitsForItsChunk);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "reload", TESTS, 600, PADDING);
	}

	private ReloadTestRegistration() {
	}
}
