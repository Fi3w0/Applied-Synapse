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

/** Hardening round 35: save and reload, fifth pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound35Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden35_long_craft_ordered_once", HardeningRound35Tests::longCraftIsOrderedOnce);
		TESTS.put("harden35_keeper_settings", HardeningRound35Tests::keeperSettingsComeBack);
		TESTS.put("harden35_keeper_outgoing_items", HardeningRound35Tests::keeperOutgoingItemsComeBack);
		TESTS.put("harden35_owner_after_load", HardeningRound35Tests::blocksKeepTheirOwner);
		TESTS.put("harden35_first_station_guards", HardeningRound35Tests::firstStationStillGuards);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round35", TESTS, 600, PADDING);
	}

	private HardeningRound35Registration() {
	}
}
