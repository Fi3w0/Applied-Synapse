package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 22: idle tick elimination, multi-part scaling and hot-path allocation fixes. */
final class HardeningRound22Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden22_emitter_sleeps_and_toggle_wakes",
				HardeningRound22IdleTests::emitterSleepsAndToggleWakes);
		TESTS.put("harden22_rule_buses_idle_and_filter_fastpath",
				HardeningRound22IdleTests::ruleBusesIdleAndFilterFastpath);
		TESTS.put("harden22_stock_keeper_single_count_per_row",
				HardeningRound22IdleTests::stockKeeperSingleCountPerRow);
		TESTS.put("harden22_scanner_and_ring_scale",
				HardeningRound22ScaleTests::scannerAndRingScale);
		TESTS.put("harden22_holo_terminals_share_grid_preview",
				HardeningRound22ScaleTests::holoTerminalsShareGridPreview);
	}

	static void tests() {
		TestSuite.tests("hardening_round22", TESTS, 600, PADDING);
	}

	private HardeningRound22Registration() {
	}
}
