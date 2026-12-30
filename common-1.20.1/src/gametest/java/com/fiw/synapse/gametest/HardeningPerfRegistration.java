package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 14: performance, idle sleep, scan costs and cache thrashing on large networks. */
final class HardeningPerfRegistration {
	/** Keeps sibling test networks from merging or competing for channels. */
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden14_stock_keeper_idle_and_sleep", HardeningPerfIdleTests::stockKeeperIdleAndSleep);
		TESTS.put("harden14_cell_binder_no_idle_scans", HardeningPerfIdleTests::cellBinderNoIdleScans);
		TESTS.put("harden14_harvest_plane_sleep_and_cabin", HardeningPerfIdleTests::harvestPlaneSleepAndCabin);
		TESTS.put("harden14_bus_filter_lru_tags_and_storage_sleep",
				HardeningPerfScaleTests::busFilterLruTagsAndStorageSleep);
		TESTS.put("harden14_map_holo_pylon_watchdog_perf", HardeningPerfScaleTests::mapHoloPylonWatchdogPerf);
	}

	static void tests() {
		TestSuite.tests("hardening_perf", TESTS, 600, PADDING);
	}

	private HardeningPerfRegistration() {
	}
}
