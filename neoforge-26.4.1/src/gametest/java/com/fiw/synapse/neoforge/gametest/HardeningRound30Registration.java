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

/** Hardening round 30: idle and blocked devices cost next to nothing. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound30Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden30_export_bus_full_chest", HardeningRound30Tests::exportBusFullChest);
		TESTS.put("harden30_refusals_forgotten", HardeningRound30Tests::refusalsAreForgotten);
		TESTS.put("harden30_import_bus_nothing_allowed", HardeningRound30Tests::importBusNothingAllowed);
		TESTS.put("harden30_keeper_full_network", HardeningRound30Tests::keeperFullNetworkWaits);
		TESTS.put("harden30_aim_at_tree", HardeningRound30Tests::aimAtTree);
		TESTS.put("harden30_ring_sends_changes", HardeningRound30RingTests::sendsOnlyChanges);
		TESTS.put("harden30_device_lists", ManyDevices::listsStayCheap);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round30", TESTS, 600, PADDING);
	}

	private HardeningRound30Registration() {
	}
}
