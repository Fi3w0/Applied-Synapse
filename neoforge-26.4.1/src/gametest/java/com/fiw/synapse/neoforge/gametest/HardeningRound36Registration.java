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

/** Hardening round 36: two players on one card or emitter, late second clicks and floods of packets. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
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

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round36", TESTS, 600, PADDING);
	}

	private HardeningRound36Registration() {
	}
}
