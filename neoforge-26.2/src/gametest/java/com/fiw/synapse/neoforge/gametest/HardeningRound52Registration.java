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

/** Hardening round 52: several players in one screen, seventh pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound52Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final int SEEDS = 6;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		for (int seed = 0; seed < SEEDS; seed++) {
			int order = seed;
			TESTS.put("harden52_players_" + seed, helper -> HardeningRound52Tests.storm(helper, order));
		}
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round52", TESTS, 2000, PADDING);
	}

	private HardeningRound52Registration() {
	}
}
