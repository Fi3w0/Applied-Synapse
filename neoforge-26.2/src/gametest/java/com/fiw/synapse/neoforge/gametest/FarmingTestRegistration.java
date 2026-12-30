package com.fiw.synapse.neoforge.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.gamerules.GameRules;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Game tests of the farming parts. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class FarmingTestRegistration {
	/** Free blocks around each test, so wide structures and harvest areas never touch neighbours. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harvest_crops", CropTests::harvestsOnlyMatureCrops);
		TESTS.put("harvest_replant", ReplantTests::replantsFromDropsAndNetwork);
		TESTS.put("harvest_no_replant_module", ReplantTests::staysEmptyWithoutTheModule);
		TESTS.put("harvest_no_module", CropTests::doesNothingWithoutAModule);
		TESTS.put("harvest_no_room", CropTests::leavesTheCropWhenThereIsNoRoom);
		TESTS.put("harvest_protected", CropTests::obeysProtection);
		TESTS.put("harvest_tree", TreeTests::fellsAWholeTree);
		TESTS.put("harvest_fallen_drops", FallenDropTests::picksUpWhatFellFromTrees);
		TESTS.put("harvest_fallen_drops_no_feller", FallenDropTests::leavesItWithoutTheTreeFeller);
		TESTS.put("harvest_log_building", TreeTests::leavesLogBuildingsAlone);
		TESTS.put("harvest_menu_recipes", TreeTests::menuAndRecipes);
		TESTS.put("harvest_reload_mid_fell", PlaneReloadTests::reloadMidFell);
		TESTS.put("harvest_planes_join", PlaneReloadTests::neighboursJoin);
		TESTS.put("harvest_stripped_and_wood", TreeEdgeTests::leavesStrippedAndWoodBuildsAlone);
		TESTS.put("harvest_wide_log_wall", TreeEdgeTests::leavesWideLogStructureAlone);
		TESTS.put("harvest_huge_log_tower", TreeEdgeTests::leavesCompactHugeLogStructureAlone);
		TESTS.put("harvest_mid_fell_swap", TreeEdgeTests::sparesBlocksSwappedInMidFell);
		TESTS.put("harvest_nether_fungi_match", TreeEdgeTests::netherFungiRequireMatchingWartBlocks);
		TESTS.put("harvest_false_gourd", CropEdgeTests::attachedStemNeverBreaksNonGourd);
		TESTS.put("harvest_tall_column_top", CropEdgeTests::cutsTallColumnFromTrueTop);
		TESTS.put("harvest_berry_tight_room", CropEdgeTests::waitsWhenSweetBerryDropsExceedRoom);
		TESTS.put("harvest_low_power_insert", CropEdgeTests::waitsWhenPowerCoversBreakButNotInsert);
		TESTS.put("harvest_save_reload_mid_fell", FarmingLifecycleTests::saveAndReloadMidFell);
		TESTS.put("harvest_part_removed_mid_fell", FarmingLifecycleTests::partRemovedMidFellConservesDrops);
		TESTS.put("harvest_feller_removed_mid_fell", FarmingLifecycleTests::fellerModuleRemovedMidFellStopsCleanly);
		TESTS.put("harvest_power_cut_mid_fell", FarmingLifecycleTests::powerCutMidFellResumesWithoutLossOrDupe);
		TESTS.put("harvest_type_limited_cell", FarmingBoundaryTests::fullAndTypeLimitedCellConserveDrops);
		TESTS.put("harvest_no_chunk_loading", FarmingBoundaryTests::neverLoadsUnloadedChunk);
		TESTS.put("harvest_all_vanilla_crops", CropCoverageTests::harvestsAllRemainingVanillaCrops);
		TESTS.put("harvest_non_crops_and_decor", CropCoverageTests::neverBreaksVanillaNonCropsAndDecorations);
		TESTS.put("harvest_sideways_range", CropCoverageTests::sidewaysPlaneWithRangeCardStaysInBounds);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		// No random growth: a crop that ripens by itself is rightly harvested, and the test fails.
		GameRuleMap rules = GameRuleMap.of();
		rules.set(GameRules.RANDOM_TICK_SPEED, 0);
		TestSuite.tests(event, "farming", TESTS, 1200, PADDING, new TestEnvironmentDefinition.SetGameRules(rules));
	}

	private FarmingTestRegistration() {
	}
}
