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

/** Hardening rounds 5, 13, 21 and 29: numeric limits and unreadable values in saved items, blocks and datapacks. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class OddInputTestRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("odd_rule_filter_unknown_kind", OddInputTests::ruleFilterUnknownKind);
		TESTS.put("odd_regulator_over_max", OddInputTests::regulatorOverMax);
		TESTS.put("odd_ring_waypoints_over_limits", OddInputTests::ringWaypointsOverLimits);
		TESTS.put("odd_ring_options_wrong_types", OddInputTests::ringOptionsWrongTypes);
		TESTS.put("odd_stock_keeper_amounts", OddInputTests::stockKeeperOddAmounts);
		TESTS.put("odd_crop_override_minimum", OddInputTests::cropOverrideMinimum);
		TESTS.put("odd_packet_unknown_button", OddInputTests::packetUnknownButton);
		TESTS.put("odd_rule_text_packet", OddInputSavesTests::ruleTextFitsItsPacket);
		TESTS.put("odd_longest_log_packet", OddInputSavesTests::longestLogFitsItsPacket);
		TESTS.put("odd_cell_owner_no_name", OddInputSavesTests::cellOwnerWithoutName);
		TESTS.put("odd_queue_jobs", OddInputSavesTests::queueOddJobs);
		TESTS.put("odd_queue_over_max", OddInputSavesTests::queueNotOfferedOverItsMaximum);
		TESTS.put("odd_stock_keeper_endless_craft", OddInputSavesTests::stockKeeperEndlessCraft);
		TESTS.put("odd_stock_keeper_full_progress", OddInputSavesTests::stockKeeperFullProgress);
		TESTS.put("odd_totem_far_cooldown", OddInputLimitsTests::totemCooldownFarAhead);
		TESTS.put("odd_export_bottomless", OddInputLimitsTests::exportToBottomless);
		TESTS.put("odd_import_bottomless", OddInputLimitsTests::importFromBottomless);
		TESTS.put("odd_storage_bottomless", OddInputLimitsTests::storageBusOnBottomless);
		TESTS.put("odd_tag_reload", OddInputSavesTests::tagRulesFollowAReload);
		TESTS.put("odd_toggle_file_kept", OddInputSavesTests::brokenToggleFileIsKept);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "odd_input", TESTS, 400, PADDING);
	}

	private OddInputTestRegistration() {
	}
}
