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

/** Game tests that try to break a feature: a network, player or world that changes at the wrong moment. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class BreakTestRegistration {
	/** Room around each test, so no two networks touch and no ring finds the wrong access point. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("break_queue_network", BreakCraftTests::queueChangesNetwork);
		TESTS.put("break_keeper_network", BreakCraftTests::keeperChangesNetwork);
		TESTS.put("break_queue_cpu", BreakCraftTests::queueLosesCpuWhilePlanning);
		TESTS.put("break_queue_load_order", BreakCraftTests::queueLoadsBeforeTheDrive);
		TESTS.put("break_queue_moved_ingredients", BreakCraftTests::ingredientsMoveWhilePlanning);
		TESTS.put("break_keeper_substitutes", BreakStockTests::usesSubstitutes);
		TESTS.put("break_keeper_no_substitutes", BreakStockTests::leavesOtherItems);
		TESTS.put("break_keeper_two_patterns", BreakStockTests::usesThePatternThatCanRun);
		TESTS.put("break_keeper_small_cpu", BreakStockTests::fitsTheJobToTheCpu);
		TESTS.put("break_tooltip_name", BreakStockTests::namesThatShowAnItem);
		TESTS.put("break_plane_cactus_flower", BreakPlantTests::cactusFlowers);
		TESTS.put("break_plane_cocoa_tree", BreakPlantTests::cocoaOnAFelledTree);
		TESTS.put("break_plane_other_crops", BreakFullTests::otherCrops);
		TESTS.put("break_plane_many_other_crops", BreakFullTests::manyOtherCrops);
		TESTS.put("break_plane_crops_by_tree", BreakFullTests::cropsBesideATree);
		TESTS.put("break_tunnel_other_type", BreakTunnelTests::inputOfAnotherType);
		TESTS.put("break_spatial_network", BreakSpatialTests::wholeNetwork);
		TESTS.put("break_spatial_lamp", BreakSpatialTests::lampTellsNoNeighbour);
		TESTS.put("break_spatial_station", BreakSpatialTests::stationAlone);
		TESTS.put("break_plane_moved", BreakWorldTests::movedPlaneForgetsItsTree);
		TESTS.put("break_plane_handed_fruit", BreakWorldTests::pickedFruitGivenToThePlayer);
		TESTS.put("break_ring_dead_spectator", BreakWorldTests::deadAndSpectatorsDoNothing);
		TESTS.put("break_ring_uneatable", BreakWorldTests::skipsFoodNobodyCanEat);
		TESTS.put("break_ring_deadly_meal", BreakRingTests::deadlyMeal);
		TESTS.put("break_ring_deadly_meal_flying", BreakRingTests::deadlyMealInFlight);
		TESTS.put("break_ring_other_ammo", BreakRingTests::weaponWithoutArrows);
		TESTS.put("break_ring_listed_only", BreakRingTests::listedOnly);
		TESTS.put("break_ring_tipped_listed_only", BreakRingTests::tippedListedOnly);
		TESTS.put("break_pylon_stack", BreakRingTests::pylonStackOfCells);
		TESTS.put("break_last_bit_of_charge", BreakRingTests::lastBitOfCharge);
		TESTS.put("break_count_emitter", BreakCountTests::emitter);
		TESTS.put("break_count_community", BreakCountTests::communityTerminal);
		TESTS.put("break_count_ring_holo", BreakCountTests::ringAndHolo);
		TESTS.put("break_log_heavy_items", BreakLogTests::heavyItems);
		TESTS.put("break_holo_heavy_items", BreakLogTests::hologram);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "break", TESTS, 600, PADDING);
	}

	private BreakTestRegistration() {
	}
}
