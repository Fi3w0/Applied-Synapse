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

/** Hardening round 33: documented behaviour that no test had ever run. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound33Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden33_redstone_card_level", HardeningRound33Tests::redstoneCardFollowsLevel);
		TESTS.put("harden33_redstone_card_pulse", HardeningRound33Tests::redstoneCardOneMovePerPulse);
		TESTS.put("harden33_ring_in_charger", HardeningRound33Tests::ringFillsInCharger);
		TESTS.put("harden33_pylon_carried_items", HardeningRound33Tests::pylonCarriedItemsRateAndTrust);
		TESTS.put("harden33_rules_books_and_animal_armor", HardeningRound33Tests::rulesTakeBooksAndAnimalArmor);
		TESTS.put("harden33_device_costs", HardeningRound33Tests::deviceCostsAsDocumented);
		TESTS.put("harden33_queued_craft_notices", HardeningRound33SecurityTests::queuedCraftNotices);
		TESTS.put("harden33_access_log_file", HardeningRound33SecurityTests::accessLogReachesTheDailyFile);
		TESTS.put("harden33_community_no_tools", HardeningRound33SecurityTests::strangerUsesCommunityWithoutTools);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round33", TESTS, 600, PADDING);
	}

	private HardeningRound33Registration() {
	}
}
