package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Tests next to other AE2 add-ons (-Paddons=true). Each needs its mod, so without it there is no test. */
final class AddonTestRegistration {
	private static final List<String> GRAVES = List.of("fiwgraves", "gravestone", "corpse", "tombstone",
			"universal-graves", "yigd", "forgottengraves", "gravestones");
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		Loader.addonTests(TESTS);
	}

	static {
		if (Loader.loaded("aeinfinitybooster")) {
			TESTS.put("addon_range_cards", RangeCardTests::ringReachesAsFarAsATerminal);
		}
		if (Loader.loaded("ae2omnicells")) {
			sealedCell("omni", "ae2omnicells:omni_cell_1k");
			sealedCell("big_integer", "ae2omnicells:creative_ae_cell_biginteger");
		}
		if (Loader.loaded("bigger_ae2")) {
			sealedCell("singularity", "bigger_ae2:digital_singularity_item_storage_cell");
		}
		if (GRAVES.stream().anyMatch(Loader::loaded)) {
			TESTS.put("addon_graves_ring", RingDeathTests::besideGraveMod);
		}
		if (Loader.loaded("farmersdelight")) {
			TESTS.put("addon_crops_rice", ModdedCropTests::riceKeepsItsRoot);
			TESTS.put("addon_crops_tomatoes", ModdedCropTests::tomatoesArePicked);
			TESTS.put("addon_crops_replant", ModdedCropTests::cabbagesAndMushroomsAreReplanted);
		}
		if (Loader.loaded("immersiveengineering")) {
			TESTS.put("addon_crops_hemp", TallCropTests::hempKeepsItsRoot);
		}
		if (Loader.loaded("corn_delight")) {
			TESTS.put("addon_crops_corn", TallCropTests::cornWaitsForItsTop);
		}
		if (Loader.loaded("vinery")) {
			TESTS.put("addon_crops_fruit_leaves", TallCropTests::fruitLeavesStay);
		}
		if (Loader.loaded("ae2wtlib")) {
			TESTS.put("addon_wireless_restock", WirelessLibTests::restockFollowsTheTrustList);
			TESTS.put("addon_wireless_in_ring", WirelessLibTests::universalTerminalInRing);
		}
	}

	private static void sealedCell(String name, String cell) {
		TESTS.put("addon_sealed_" + name + "_empty", helper -> AddonCellTests.sealedCellKeepsItems(helper, cell, 0));
		TESTS.put("addon_sealed_" + name + "_filled", helper -> AddonCellTests.sealedCellKeepsItems(helper, cell, 100));
	}

	static void tests() {
		TestSuite.tests("addons", TESTS, 400, 2);
	}

	private AddonTestRegistration() {
	}
}
