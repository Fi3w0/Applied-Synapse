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

/** Hardening round 18: items that must survive a blast, a creative break, a refused export and a dead wearer. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningItemLossRegistration {
	/** Keeps the blast and the access points away from the other tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden18_keeper_blast", HardeningItemLossTests::keeperKeepsContentsInABlast);
		TESTS.put("harden18_keeper_creative_break", HardeningItemLossTests::keeperDropsWhenBrokenInCreative);
		TESTS.put("harden18_keeper_refused_export", HardeningItemLossTests::keeperLeavesWhatNobodyTakes);
		TESTS.put("harden18_keeper_returns_buckets", HardeningItemLossTests::keeperGivesBucketsBack);
		TESTS.put("harden18_ring_dead_wearer", HardeningItemLossTests::ringTakesNothingForTheDead);
		TESTS.put("harden18_ring_uneatable_food", HardeningItemLossTests::ringSkipsFoodNobodyCanEat);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_item_loss", TESTS, 600, PADDING);
	}

	private HardeningItemLossRegistration() {
	}
}
