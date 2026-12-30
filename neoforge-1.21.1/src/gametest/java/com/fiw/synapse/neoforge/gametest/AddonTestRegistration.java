package com.fiw.synapse.neoforge.gametest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.gametest.framework.GameTestHelper;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.pedroksl.advanced_ae.common.definitions.AAEBlocks;

/** Tests next to other AE2 add-ons (-Paddons=true). Each needs its mod, so without it there is no test. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
final class AddonTestRegistration {
	private static final List<String> GRAVES = List.of("fiwgraves", "gravestone", "corpse", "tombstone",
			"youritemsaresafe", "corpsegraves", "yigd");
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		if (ModList.get().isLoaded("extendedae")) {
			TESTS.put("addon_threshold_emitter", ExtendedAeTests::thresholdEmitterInTheTerminal);
			TESTS.put("addon_matrix_patterns", ExtendedAeTests::brokenPatternInTheAssemblerMatrix);
			TESTS.put("addon_tool_public_terminal", ExtendedAeTests::addonToolOnAPublicTerminal);
			TESTS.put("addon_packed_part_guarded", ExtendedAeTests::packedPartNextToAGuardedNetwork);
			TESTS.put("addon_wireless_connector_trusted", helper -> ExtendedAeLinkTests.trustedLinkJoins(helper,
					"wireless_connect"));
			TESTS.put("addon_wireless_hub_trusted", helper -> ExtendedAeLinkTests.trustedLinkJoins(helper,
					"wireless_hub"));
		}
		if (ModList.get().isLoaded("advanced_ae")) {
			TESTS.put("addon_quantum_queue", AdvancedAeTests::queueWaitsForSharedStorage);
			TESTS.put("addon_quantum_capacity", AdvancedAeTests::everyJobSeesTheWholeComputer);
			TESTS.put("addon_quantum_watchdog", AdvancedAeTests::watchdogKnowsWhatIsMissing);
			TESTS.put("addon_quantum_history",
					helper -> CraftHistoryTests.playerCraftIsLogged(helper, AAEBlocks.QUANTUM_CORE.block()));
			TESTS.put("addon_adv_provider_patterns", AdvancedAeTests::brokenPatternInTheAdvancedProvider);
			TESTS.put("addon_adv_provider_waiting", AdvancedAeTests::waitingAdvancedProvider);
			TESTS.put("addon_quantum_crafter_patterns", AdvancedAeTests::brokenPatternInTheQuantumCrafter);
			TESTS.put("addon_quantum_crafter_switch", AdvancedAeTests::crafterStopsWithTheSwitch);
			TESTS.put("addon_import_export_bus_refused", AdvancedAeBusTests::importExportBusRefused);
			TESTS.put("addon_advanced_bus_refused", AdvancedAeBusTests::advancedBusRefused);
			TESTS.put("addon_import_export_bus_filter", AdvancedAeBusTests::filteredItemsStay);
			TESTS.put("addon_advanced_bus_surplus", AdvancedAeBusTests::surplusRefused);
			TESTS.put("addon_quantum_aim", AdvancedAeTests::aimKnowsABusyComputer);
		}
	}

	static {
		if (ModList.get().isLoaded("aeinfinitybooster")) {
			TESTS.put("addon_range_cards", RangeCardTests::ringReachesAsFarAsATerminal);
		}
		if (ModList.get().isLoaded("ae2omnicells")) {
			sealedCell("omni", "ae2omnicells:omni_cell_1k");
			sealedCell("big_integer", "ae2omnicells:creative_ae_cell_biginteger");
		}
		if (ModList.get().isLoaded("bigger_ae2")) {
			sealedCell("singularity", "bigger_ae2:digital_singularity_item_storage_cell");
		}
		if (GRAVES.stream().anyMatch(ModList.get()::isLoaded)) {
			TESTS.put("addon_graves_ring", RingDeathTests::besideGraveMod);
		}
		if (ModList.get().isLoaded("farmersdelight")) {
			TESTS.put("addon_crops_rice", ModdedCropTests::riceKeepsItsRoot);
			TESTS.put("addon_crops_tomatoes", ModdedCropTests::tomatoesArePicked);
			TESTS.put("addon_crops_replant", ModdedCropTests::cabbagesAndMushroomsAreReplanted);
		}
		if (ModList.get().isLoaded("immersiveengineering")) {
			TESTS.put("addon_crops_hemp", TallCropTests::hempKeepsItsRoot);
		}
		if (ModList.get().isLoaded("corn_delight")) {
			TESTS.put("addon_crops_corn", TallCropTests::cornWaitsForItsTop);
		}
		if (ModList.get().isLoaded("vinery")) {
			TESTS.put("addon_crops_fruit_leaves", TallCropTests::fruitLeavesStay);
		}
		if (ModList.get().isLoaded("ae2wtlib")) {
			TESTS.put("addon_wireless_restock", WirelessLibTests::restockFollowsTheTrustList);
			TESTS.put("addon_wireless_in_ring", WirelessLibTests::universalTerminalInRing);
		}
	}

	private static void sealedCell(String name, String cell) {
		TESTS.put("addon_sealed_" + name + "_empty", helper -> AddonCellTests.sealedCellKeepsItems(helper, cell, 0));
		TESTS.put("addon_sealed_" + name + "_filled", helper -> AddonCellTests.sealedCellKeepsItems(helper, cell, 100));
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "addons", TESTS, 400, 2);
	}

	private AddonTestRegistration() {
	}
}
