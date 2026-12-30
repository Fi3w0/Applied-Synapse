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

/** Hardening round 45: numeric limits and odd input, sixth pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound45Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden45_parts_outlive_broken_value", HardeningRound45Tests::partsOutliveABrokenValue);
		TESTS.put("harden45_blocks_outlive_broken_value", HardeningRound45Tests::blocksOutliveABrokenValue);
		TESTS.put("harden45_blocks_run_with_broken_value", HardeningRound45LiveTests::blocks);
		TESTS.put("harden45_huge_usage_stays_taken", HardeningRound45Tests::hugeUsageStaysTaken);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round45", TESTS, 600, PADDING);
	}

	private HardeningRound45Registration() {
	}
}
