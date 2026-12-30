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

/** Hardening round 22: idle tick elimination, multi-part scaling and hot-path allocation fixes. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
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

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round22", TESTS, 600, PADDING);
	}

	private HardeningRound22Registration() {
	}
}
