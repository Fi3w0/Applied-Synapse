package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 54: what grows with the number of patterns, buses and wearers on a network. */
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

	static void tests() {
		TestSuite.tests("hardening_round54", TESTS, 600, PADDING);
	}

	private HardeningRound54Registration() {
	}
}
