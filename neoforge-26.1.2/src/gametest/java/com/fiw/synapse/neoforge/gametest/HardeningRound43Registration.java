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

/** Hardening round 43: save and reload, sixth pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound43Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden43_part_settings_saved", HardeningRound43Tests::partSettingsMarkTheChunk);
		TESTS.put("harden43_block_settings_saved", HardeningRound43Tests::blockSettingsMarkTheChunk);
		TESTS.put("harden43_items_outlive_broken_value", HardeningRound43Tests::itemsOutliveABrokenValue);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round43", TESTS, 600, PADDING);
	}

	private HardeningRound43Registration() {
	}
}
