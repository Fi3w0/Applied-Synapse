package com.fiw.synapse.neoforge.gametest;

import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.gametest.framework.GameTestHelper;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Game tests of the automation parts, kept apart from the Stock Keeper's list. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class AutomationTestRegistration {
	private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
			Map.entry("analog_emitter_dust_and_lamps", EmitterRedstoneTests::dustAndLamps),
			Map.entry("analog_emitter_follows_stock", EmitterTests::followsStock),
			Map.entry("analog_emitter_ignores_others", EmitterTests::ignoresOtherItemsAndNoFilter),
			Map.entry("analog_emitter_bounds_edges", EmitterEdgeTests::boundsEdges),
			Map.entry("analog_emitter_offline_unpowered", EmitterEdgeTests::offlineAndUnpowered),
			Map.entry("analog_emitter_forged_packets", EmitterEdgeTests::forgedPackets),
			Map.entry("crafting_watchdog_fires", WatchdogTests::firesOnAStuckJob),
			Map.entry("crafting_watchdog_filter", WatchdogTests::filterIgnoresOtherJobs),
			Map.entry("crafting_watchdog_offline_and_forged", WatchdogEdgeTests::offlineAndForgedPackets),
			Map.entry("crafting_watchdog_several_and_cancelled", WatchdogEdgeTests::severalAndCancelledJobs),
			Map.entry("crafting_watchdog_reloaded_jobs", WatchdogEdgeTests::reloadedJobs));

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "automation", TESTS, 800, 0);
	}

	private AutomationTestRegistration() {
	}
}
