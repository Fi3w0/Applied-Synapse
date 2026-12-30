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

/** Hardening round 48: gaps against DOCUMENTATION.md. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound48Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden48_grid_refill_logged", HardeningRound48Tests::craftingGridRefillIsLogged);
		TESTS.put("harden48_recipe_fill_logged", HardeningRound48Tests::recipeFillIsLogged);
		TESTS.put("harden48_providers_on_cable", HardeningRound48Tests::everyProviderOfACableIsNamed);
		TESTS.put("harden48_buses_on_cable", HardeningRound48Tests::busesOfACableWaitForThemselves);
		TESTS.put("harden48_plane_says_why", HardeningRound48Tests::fullNetworkShowsOnThePlane);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round48", TESTS, 600, PADDING);
	}

	private HardeningRound48Registration() {
	}
}
