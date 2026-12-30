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

/** Hardening round 28: AE2's own screens on our devices, and two players pressing the same switch. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound28Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden28_sub_screen_closes_when_far", HardeningRound28Tests::subScreenClosesWhenFar);
		TESTS.put("harden28_sub_screen_closes_for_spectator", HardeningRound28Tests::subScreenClosesForSpectator);
		TESTS.put("harden28_sub_screens_follow_device", HardeningRound28Tests::subScreensFollowDevice);
		TESTS.put("harden28_forged_terminal_on_community", HardeningRound28Tests::forgedTerminalOnCommunity);
		TESTS.put("harden28_two_players_same_switch", HardeningRound28Tests::twoPlayersSameSwitch);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round28", TESTS, 600, PADDING);
	}

	private HardeningRound28Registration() {
	}
}
