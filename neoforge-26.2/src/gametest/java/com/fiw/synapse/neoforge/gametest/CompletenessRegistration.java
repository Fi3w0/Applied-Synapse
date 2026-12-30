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

/** Hardening round 17: every promise of DOCUMENTATION.md, from the recipes to the admin switches. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class CompletenessRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden17_recipes_craft", RecipeCraftTests::everyRecipeCraftsItsItem);
		TESTS.put("harden17_toggle_autocrafting", FeatureSwitchTests::autocraftingStops);
		TESTS.put("harden17_toggle_lone_assembler", FeatureSwitchTests::loneAssemblerStops);
		TESTS.put("harden17_toggle_ring_features", FeatureSwitchTests::ringFeaturesStop);
		TESTS.put("harden17_toggle_map_and_alert", FeatureSwitchTests::mapAndAlertStop);
		TESTS.put("harden17_toggle_access_log", FeatureSwitchTests::accessLogStops);
		TESTS.put("harden17_toggle_pattern_check", FeatureSwitchTests::patternCheckStops);
		TESTS.put("harden17_toggle_keeper_unpacking", FeatureSwitchTests::keeperUnpackingStops);
		TESTS.put("harden17_queue_history", QueueHistoryTests::queuedCraftIsLogged);
		TESTS.put("harden17_loaded_data", LoadedDataTests::dataAndDrops);
		TESTS.put("harden17_loaded_advancements", LoadedDataTests::advancements);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_completeness", TESTS, 600, PADDING);
	}

	private CompletenessRegistration() {
	}
}
