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

/** Hardening round 54: what grows with the number of patterns, buses and wearers on a network. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound54Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden54_craftables_keeper_off", HardeningRound54Tests::craftablesWithTheKeeperOff);
		TESTS.put("harden54_stuck_buses_share_answers", HardeningRound54Tests::stuckBusesShareTheAnswers);
		TESTS.put("harden54_bounded_bus_asks_itself", HardeningRound54Tests::boundedBusAsksItsOwnPart);
		TESTS.put("harden54_regulated_network_filling", HardeningRound54Tests::fillingRegulatedBusListsOnceATick);
		TESTS.put("harden54_regulated_sink_stops_at_n", HardeningRound54Tests::regulatedSinkStopsAtN);
		TESTS.put("harden54_wearers_in_two_dimensions", HardeningRound54Tests::wearersInTwoDimensions);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round54", TESTS, 600, PADDING);
	}

	private HardeningRound54Registration() {
	}
}
