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

/** Tests next to other AE2 add-ons (-Paddons=true). Each needs its mod, so without it there is no test. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class AddonTestRegistration {
	private static final List<String> GRAVES = List.of("fiwgraves", "gravestone", "corpse", "tombstone",
			"youritemsaresafe", "corpsegraves", "yigd");
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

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
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "addons", TESTS, 400, 2);
	}

	private AddonTestRegistration() {
	}
}
