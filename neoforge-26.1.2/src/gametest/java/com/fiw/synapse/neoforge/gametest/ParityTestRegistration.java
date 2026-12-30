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

/** Game tests for what players expect of any AE2 machine: links, memory cards, wrenches, quiet screens. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class ParityTestRegistration {
	/**
	 * Room around each test, so no sibling test's blocks touch these networks: a network without a
	 * controller has 8 channels, and a merge takes them from the parts under test.
	 */
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("parity_storage_bus_interface", FacedNetworkTests::linksToAnInterfacesNetwork);
		TESTS.put("parity_storage_bus_capability", FacedNetworkTests::noticesChangedCapabilities);
		TESTS.put("parity_storage_bus_capability_early", FacedNetworkTests::noticesCapabilitiesBeforeFirstTick);
		TESTS.put("parity_storage_bus_sleeps", FacedNetworkTests::sleepsWithNothingToWatch);
		TESTS.put("parity_memory_card_emitter", MemoryCardTests::copiesAnalogEmitter);
		TESTS.put("parity_memory_card_watchdog", MemoryCardTests::copiesWatchdog);
		TESTS.put("parity_memory_card_bound", MemoryCardTests::copiesPriorityBound);
		TESTS.put("parity_memory_card_keeper", MemoryCardTests::copiesStockKeeper);
		TESTS.put("parity_memory_card_holo", MemoryCardTests::copiesHoloTerminal);
		TESTS.put("parity_wrench_turn", WrenchTests::turnsTheHoloTerminal);
		TESTS.put("parity_block_names", WrenchTests::keepsAnvilNames);
		TESTS.put("parity_wrench_blocks", WrenchTests::dismantlesEveryBlock);
		TESTS.put("parity_wrench_contents", WrenchTests::keepsStockKeeperContents);
		TESTS.put("parity_wrench_guard", WrenchTests::respectsTheGuard);
		TESTS.put("parity_sync_queue", MenuSyncTests::craftingQueueSendsChanges);
		TESTS.put("parity_sync_emitters", MenuSyncTests::emitterTerminalSendsChanges);
		TESTS.put("parity_sync_p2p", MenuSyncTests::p2pManagerSendsChanges);
		TESTS.put("parity_recipes_unlock", CompletenessTests::everyRecipeUnlocks);
		TESTS.put("parity_milestones_load", MilestoneTests::allLoad);
		TESTS.put("parity_milestones_earned", MilestoneTests::areEarned);
		TESTS.put("parity_milestones_decayed_tree", MilestoneTests::decayedTreeCounts);
		TESTS.put("parity_ring_energy", RingTests::chargesThroughTheEnergyCapability);
		TESTS.put("parity_keeper_double_chest", SharedStorageTests::keeperSeesAChestTwice);
		TESTS.put("parity_keeper_part_double", SharedStorageTests::keeperSeesPartOfItTwice);
		TESTS.put("parity_keeper_two_chests", SharedStorageTests::keeperSeesTwoChests);
		TESTS.put("parity_real_above_max", RealStockTests::sharedAboveTheMaximum);
		TESTS.put("parity_real_double_chest", RealStockTests::bothHalvesOfAChest);
		TESTS.put("parity_real_interface", RealStockTests::twiceBehindAnInterface);
		TESTS.put("parity_real_mutual", RealStockTests::networksShowEachOther);
		TESTS.put("parity_real_two_ways", RealStockTests::oneNetworkOnTwoWays);
		TESTS.put("parity_real_compress", RealStockTests::packsNothingThatIsNotThere);
		TESTS.put("parity_real_look", RealStockTests::lookingTakesNothing);
		TESTS.put("parity_real_half_bucket", RealStockTests::halfABucketStays);
		TESTS.put("parity_plan_double_chest", SharedStorageTests::planCountsAChestTwice);
		TESTS.put("parity_plan_no_emitter", StalePlanTests::planWithoutItsEmitter);
		TESTS.put("parity_plan_short", StalePlanTests::planShortOfIngredients);
		TESTS.put("parity_plan_no_pattern", StalePlanTests::planWithoutItsPattern);
		TESTS.put("parity_queue_reorder", StalePlanTests::queueOrderChangesWhilePlanning);
		TESTS.put("parity_plane_other_dimension", PlaneMemoryTests::copiedToAnotherDimension);
		TESTS.put("parity_plane_unloaded_tree", PlaneMemoryTests::remembersTheUnloadedTree);
		TESTS.put("parity_plane_offline_thrower", PlaneMemoryTests::sparesDropsOfPlayersWhoLeft);
		TESTS.put("parity_bus_both_prices", BusPriceTests::busPaysBothPrices);
		TESTS.put("parity_tooltip_names", TooltipTests::namesAreTranslatedByTheClient);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "parity", TESTS, 600, PADDING);
	}

	private ParityTestRegistration() {
	}
}
