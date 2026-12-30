package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 36: two players on one card or emitter, late second clicks and floods of packets. */
final class HardeningRound36Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden36_two_players_one_filter", HardeningRound36Tests::twoPlayersOneFilter);
		TESTS.put("harden36_forged_rule_kind", HardeningRound36Tests::forgedRuleKindIsRefused);
		TESTS.put("harden36_two_players_one_emitter", HardeningRound36Tests::twoPlayersOneEmitter);
		TESTS.put("harden36_waypoint_double_click", HardeningRound36Tests::waypointDoubleClick);
		TESTS.put("harden36_refresh_flood", HardeningRound36Tests::refreshFloodLooksOnce);
		TESTS.put("harden36_ring_key_flood", HardeningRound36Tests::ringKeyFloodAnswersOnce);
	}

	static void tests() {
		TestSuite.tests("hardening_round36", TESTS, 600, PADDING);
	}

	private HardeningRound36Registration() {
	}
}
