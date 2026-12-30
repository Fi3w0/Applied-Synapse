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

/** Registers the game tests. This source set is part of dev runs only, never of the jar. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class GameTestRegistration {
	/** Every test by name: a new one is one line here. */
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("machine_lamps", MachineLampTests::lampsFollowPower);
		TESTS.put("stock_keeper_crafting", StockKeeperTests::compressesAndAutocraftsBack);
		TESTS.put("stock_keeper_menu", StockKeeperTests::menuRulesAndKeptContents);
		TESTS.put("stock_keeper_takes_time", StockCraftTests::takesTimeAndEnergy);
		TESTS.put("stock_keeper_reload_mid_craft", StockCraftTests::reloadMidCraft);
		TESTS.put("stock_keeper_unload_mid_craft", StockCraftTests::unloadMidCraft);
		TESTS.put("stock_keeper_break_mid_craft", StockCraftTests::breakMidCraft);
		TESTS.put("stock_keeper_uses_ae2", StockCraftTests::handsCraftToAe2);
		TESTS.put("stock_keeper_builtin_pattern", StockCraftTests::craftsPatternWithoutACpu);
		TESTS.put("stock_keeper_cap", StockRuleTests::maximumExportsThenVoids);
		TESTS.put("stock_keeper_refill", StockRuleTests::refillTopsUp);
		TESTS.put("stock_keeper_craft", StockRuleTests::craftsWhatIsShort);
		TESTS.put("stock_keeper_two", StockNetworkTests::twoKeepersShareOneNetwork);
		TESTS.put("stock_keeper_reload", StockNetworkTests::reloadDuringAJob);
		TESTS.put("stock_keeper_one_way", StockNetworkTests::oneWayRecipesStayLoose);
		TESTS.put("stock_keeper_access", StockNetworkTests::noAccessNoChanges);
		TESTS.put("stock_keeper_fluid_menu", StockFluidTests::fluidMenuAndSave);
		TESTS.put("stock_keeper_fluid_cap", StockFluidTests::fluidMaximumExportsThenVoids);
		TESTS.put("stock_keeper_fluid_partial", StockFluidTests::fluidPartialFillNeverLosesFluid);
		TESTS.put("stock_keeper_fluid_craft", StockFluidTests::fluidCraftsWhenShort);
		TESTS.put("rule_filter_addon_tags", AddonKeyTests::tagRules);
		TESTS.put("rule_filter_items", RuleFilterTests::rulesOnRealItems);
		TESTS.put("rule_filter_menu", RuleFilterTests::menuEditsTheHeldCard);
		TESTS.put("rule_bus_edit_cards", BusCardEditTests::editsInstalledCards);
		TESTS.put("rule_export_bus", RuleExportBusTests::exportsWhatTheRulesAllow);
		TESTS.put("rule_export_bus_no_filter", RuleExportBusTests::withoutFilterNothingMoves);
		TESTS.put("rule_export_bus_scan", RuleExportBusTests::scanLimitRotates);
		TESTS.put("rule_import_bus", RuleImportBusTests::importsWhatTheRulesAllow);
		TESTS.put("rule_import_bus_invert", RuleImportBusTests::invertImportsTheRestButNotTheDenied);
		TESTS.put("idle_export_bus_work", IdleCostTests::exportBusAtWork);
		TESTS.put("idle_export_bus_kinds", IdleCostTests::exportBusSameKinds);
		TESTS.put("idle_export_bus_full", IdleCostTests::exportBusFullTarget);
		TESTS.put("idle_import_bus_denied", IdleCostTests::importBusNothingAllowed);
		TESTS.put("idle_keeper_recipes", IdleCostTests::keeperPassKeepsRecipes);
		TESTS.put("idle_ring_packets", IdleCostTests::ringSendsOnlyChanges);
		TESTS.put("idle_device_lists", ManyDevices::listsStayCheap);
		TESTS.put("idle_plane_unripe", IdleCostTests::planeUnripeField);
		TESTS.put("rule_filter_reload", IdleCostTests::tagRulesFollowAReload);
		TESTS.put("rule_storage_bus", RuleStorageBusTests::partitionsTheChest);
		TESTS.put("rule_storage_bus_no_filter", RuleStorageBusTests::withoutFilterTheChestIsHidden);
		TESTS.put("fluid_import_bus", FluidBusTests::importFluidsAndRegulator);
		TESTS.put("fluid_export_bus", FluidBusTests::exportFluidsAndRegulator);
		TESTS.put("fluid_bus_priority_bounds", FluidBusTests::fluidPriorityBounds);
		TESTS.put("fluid_bus_negative_energy", FluidBusTests::fluidNoFilterAndBucketEnergy);
		TESTS.put("regulator_import", RegulatorTests::importLeavesN);
		TESTS.put("regulator_export", RegulatorTests::exportStopsAtN);
		TESTS.put("regulator_storage", RegulatorTests::storageFillsToN);
		TESTS.put("regulator_menu", RegulatorTests::menuSetsN);
		TESTS.put("priority_bound_jar", PriorityBoundTests::readsTheAe2Jar);
		TESTS.put("priority_bound_import", PriorityBoundTests::importStaysAtOrAboveTheBound);
		TESTS.put("priority_bound_export", PriorityBoundTests::exportStaysAtOrBelowTheBound);
		TESTS.put("rule_import_bus_held_back", HeldBackTests::importNeverVoids);
		TESTS.put("edge_tag_expressions", EdgeFilterTests::tagExpressionEdges);
		TESTS.put("edge_regulator_storage_external", EdgeRegulatorTests::storageRegulatorSeesExternalAdditions);
		TESTS.put("edge_storage_broken_target", EdgeRegulatorTests::storageBusBrokenTargetNeverVoids);
		TESTS.put("edge_regulator_storage_zero", EdgeRegulatorTests::storageRegulatorZeroAndOverCap);
		TESTS.put("edge_regulator_import_zero", EdgeRegulatorTests::ioRegulatorZeroAndOverCap);
		TESTS.put("edge_regulator_export_overcap", EdgeRegulatorTests::exportOverCapAndFluidUnits);
		TESTS.put("edge_regulator_storage_fluids", EdgeRegulatorTests::storageRegulatorFluidsCountBuckets);
		TESTS.put("edge_held_back_bound_dirty", EdgeTransferTests::heldBackRespectsBoundAndMarksDirty);
		TESTS.put("edge_held_back_drops_clear", EdgeTransferTests::heldBackDropsAndClear);
		TESTS.put("edge_part_removed_mid_op", EdgeTransferTests::partRemovedMidOperationDropsRemainder);
		TESTS.put("edge_nearly_full_cell", EdgeTransferTests::nearlyFullCellNeverLosesOrDupes);
		TESTS.put("edge_no_and_low_power", EdgeTransferTests::noPowerAndLowPowerSafe);
		TESTS.put("edge_furnace_output_import", EdgeTransferTests::furnaceOutputSlotImport);
		TESTS.put("edge_priority_negative_import", EdgePriorityTests::negativeImportBoundAndOrder);
		TESTS.put("edge_priority_negative_export", EdgePriorityTests::negativeExportBoundDrainsLowestFirst);
		TESTS.put("edge_priority_preferred_disabled", EdgePriorityTests::preferredStorageAndDisabledBound);
		TESTS.put("emitter_terminal_lists", EmitterTerminalTests::listsAndIsolates);
		TESTS.put("emitter_terminal_edit", EmitterTerminalTests::renameAndBulkEdit);
		TESTS.put("emitter_terminal_bulk_fluid", EmitterTerminalTests::bulkCountsFluidsInBuckets);
		TESTS.put("emitter_terminal_order", EmitterTerminalTests::sortsByItemAndThreshold);
		TESTS.put("p2p_manager_lists", P2PManagerTests::listsAndIsolates);
		TESTS.put("p2p_manager_edit", P2PManagerTests::setFrequencyMoveInputAndNegative);
		TESTS.put("p2p_manager_two_networks", P2PManagerTests::cardTellsAboutAnotherNetwork);
		TESTS.put("p2p_manager_rows", P2PManagerTests::sortsAndFindsRows);
		TESTS.put("creative_tab_items", CreativeTabTests::holdsEveryItem);
		TESTS.put("crafting_queue_waits", CraftingQueueTests::waitsAndStartsWhenCpuFrees);
		TESTS.put("crafting_queue_confirm", QueueConfirmTests::startQueuesWhenNoCpuIsFree);
		TESTS.put("crafting_queue_negative", CraftingQueueTests::rejectsUncraftableStaleAndOversized);
		TESTS.put("network_scanner_channels", ScannerTests::findsDevicesWithoutChannels);
		TESTS.put("network_scanner_no_power", ScannerTests::reportWithoutPower);
		TESTS.put("network_scanner_patterns", ScannerTests::findsBrokenPatterns);
		TESTS.put("network_scanner_access", ScannerTests::onlyOwnersSeeANetwork);
		TESTS.put("network_scanner_energy", ScannerTests::scansCostEnergy);
		TESTS.put("network_scanner_command", ScannerTests::commandReportsForOperators);
		TESTS.put("network_scanner_stuck", ScannerStuckTests::stuckJobAndWaitingProvider);
		TESTS.put("network_scanner_bus_stuck", ScannerStuckTests::stuckRuleBus);
		TESTS.put("tooltip_stock_keeper", TooltipTests::stockKeeperTooltipAndRingDetail);
		TESTS.put("tooltip_cards", TooltipTests::cardsSayWhatTheyDo);
		TESTS.put("tooltip_rule_bus", TooltipTests::ruleBusTooltipStates);
		TESTS.put("tooltip_security_trust", TooltipTests::securityStationTooltipRespectsTrust);
		TESTS.put("tooltip_harvest_plane_replant", TooltipTests::harvestPlaneTooltipShowsReplant);
		TESTS.put("tooltip_holo_terminal", TooltipTests::holoTerminalTooltipAndPrivacy);
		TESTS.put("integration_network_map", IntegrationTests::networkMapMarkersAndCodec);
		TESTS.put("integration_intrusion_alert", IntegrationTests::intrusionAlertAndNegatives);
		TESTS.put("integration_changed_addon", IntegrationTests::changedAddonTurnsOffItsAdapter);
		TESTS.put("plush_pufferfish", PlushTests::pufferfishPuffsAndDeflates);
		TESTS.put("plush_recipes_fi3w0", PlushTests::recipesAndFi3w0Plush);
		TESTS.put("plush_fi3w0_directions", PlushTests::fi3w0FacesThePlayer);
		TESTS.put("holo_terminal_works", HoloTerminalTests::worksAsTerminalAndSyncsPreview);
		TESTS.put("holo_terminal_negative", HoloTerminalTests::offlineAndGuardedDenied);
		TESTS.put("admin_toggles_craft_use", AdminToggleTests::blocksCraftingAndUsageLive);
		TESTS.put("admin_toggles_negative", AdminToggleTests::rejectsNonOpsAndUnknownIds);
		TESTS.put("admin_toggles_placed_emitter", AdminTogglePartTests::placedEmitterStops);
		TESTS.put("admin_toggles_placed_bus", AdminTogglePartTests::placedStorageBusAndCardsStop);
		TESTS.put("admin_toggles_open_menus", AdminTogglePartTests::openMenusCloseWhenDisabled);
		TESTS.put("part_menus_reach_the_player", PartMenuTests::menusReachThePlayer);
		TESTS.put("standstill_import_bus", StandstillTests::importBus);
		TESTS.put("standstill_zero_limit", StandstillTests::exportLimitOfZero);
		TESTS.put("standstill_plane", StandstillTests::plane);
		TESTS.put("standstill_keeper", StandstillTests::keeper);
		TESTS.put("completeness_items", CompletenessTests::everyItemIsComplete);
		TESTS.put("completeness_card_isolation", CompletenessChecks::cardsAreIsolated);
		TESTS.put("card_install", CardInstallTests::sneakClickAndShiftClick);
		TESTS.put("harden_storage_bus_removed_target", HardeningStorageTests::storageBusRemovedBeAndDoubleChest);
		TESTS.put("harden_storage_bus_insert_only_regulator",
				HardeningStorageTests::storageBusInsertOnlyRegulatorCapsAtN);
		TESTS.put("harden_stock_keeper_unloaded_chunk",
				HardeningStorageTests::stockKeeperExportNeverLoadsUnloadedChunk);
		TESTS.put("harden_faulty_handler_clamping", HardeningClampTests::faultyHandlersNeverDuplicateOrWedge);
		TESTS.put("harden_no_channel_conservation", HardeningChannelTests::noChannelConservesItemsUntilRestored);
		TESTS.put("harden_one_way_neighbours", HardeningChannelTests::oneWayNeighboursConserveAll);
		TESTS.put("harden_stock_keeper_full_and_outbox", HardeningFullNetTests::stockKeeperFullNetAndBreakMidOutbox);
		TESTS.put("harden_ring_full_net_and_offline", HardeningFullNetTests::ringFullNetworkAndOfflineConservesItems);
		TESTS.put("harden10_bus_simulate_and_bounded",
				HardeningBusRound10Tests::busSimulateAndBoundedClamping);
		TESTS.put("harden10_bus_mutual_loop_bound",
				HardeningBusRound10Tests::mutualStorageBusLoopRespectsBound);
		TESTS.put("harden10_stock_power_drop_and_refund",
				HardeningStockRound10Tests::stockKeeperPowerDropAndFaultyRefund);
		TESTS.put("harden10_farm_replant_exact_room",
				HardeningFarmRound10Tests::replantDeductsSeedBeforeRoomCheck);
		TESTS.put("harden10_farm_faulty_insert_clamp",
				HardeningFarmRound10Tests::faultyInsertNeverDuplicatesHarvestDrops);
		TESTS.put("harden10_ring_and_nested_cell",
				HardeningRingCellRound10Tests::ringFaultyDepositAndEncryptedCellPersistence);
		TESTS.put("harden10_encrypted_cell_break",
				HardeningRingCellRound10Tests::encryptedCellSurvivesStationAndDriveBreak);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "default", TESTS, 1200, 0);
	}

	private GameTestRegistration() {
	}
}
