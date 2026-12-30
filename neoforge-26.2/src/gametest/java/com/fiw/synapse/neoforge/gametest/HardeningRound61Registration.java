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

/** Hardening round 61: numeric limits and odd input, eighth pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound61Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden61_rule_ids_are_ids", HardeningRound61Tests::everyRuleThatReadsNamesAnId);
		TESTS.put("harden61_bus_tiny_energy_price", HardeningRound61Tests::aTinyPriceStopsNoBus);
		TESTS.put("harden61_keeper_shows_wrapped_stock", HardeningRound61Tests::keeperScreenShowsAWrappedStock);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round61", TESTS, 600, PADDING);
	}

	private HardeningRound61Registration() {
	}
}
