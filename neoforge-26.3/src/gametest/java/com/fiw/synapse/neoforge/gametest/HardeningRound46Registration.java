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

/** Hardening round 46: open screens and many players on a large network. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound46Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden46_stock_keeper_screen", HardeningRound46Tests::openKeeperScreenSharesTheList);
		TESTS.put("harden46_wearers_share_survey", HardeningRound46Tests::wearersShareOneSurvey);
		TESTS.put("harden46_regulated_network", HardeningRound46Tests::fullRegulatedBusDoesNotListTheNetwork);
		TESTS.put("harden46_queue_without_power", HardeningRound46Tests::queueWithoutPowerMakesNoPlans);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round46", TESTS, 600, PADDING);
	}

	private HardeningRound46Registration() {
	}
}
