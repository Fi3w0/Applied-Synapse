package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 30: idle and blocked devices cost next to nothing. */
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

	static void tests() {
		TestSuite.tests("hardening_round30", TESTS, 600, PADDING);
	}

	private HardeningRound30Registration() {
	}
}
