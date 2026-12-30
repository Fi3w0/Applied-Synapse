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

/** Hardening round 49: completeness. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound49Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden49_config_file", HardeningRound49Tests::everyConfigValueReachesItsSetting);
		TESTS.put("harden49_ring_settings", HardeningRound49Tests::ringFollowsItsSettings);
		TESTS.put("harden49_pylon_settings", HardeningRound49Tests::pylonFollowsItsSettings);
		TESTS.put("harden49_log_settings", HardeningRound49Tests::logFollowsItsSettings);
		TESTS.put("harden49_useless_crop_override", HardeningRound49Tests::uselessCropOverrideIsNamed);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round49", TESTS, 600, PADDING);
	}

	private HardeningRound49Registration() {
	}
}
