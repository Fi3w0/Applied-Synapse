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

/** Hardening round 58: item loss and duplication, seventh pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound58Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden58_plane_field_only", HardeningRound58Tests::planeRestsWhenOnlyItsFieldIsLoaded);
		for (int seed = 0; seed < 16; seed++) {
			int number = seed;
			TESTS.put("harden58_chaos_" + seed, helper -> HardeningRound58Tests.chaos(helper, number));
		}
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round58", TESTS, 12000, PADDING);
	}

	private HardeningRound58Registration() {
	}
}
