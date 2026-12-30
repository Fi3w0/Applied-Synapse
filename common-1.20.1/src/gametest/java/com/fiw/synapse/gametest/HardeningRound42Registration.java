package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 42: item loss and duplication, fifth pass. */
final class HardeningRound42Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden42_bound_import_broken_drive", HardeningRound42Tests::boundedImportSkipsBrokenDrive);
		TESTS.put("harden42_bound_export_broken_drive", HardeningRound42Tests::boundedExportSkipsBrokenDrive);
		TESTS.put("harden42_keeper_broken_by_rule", HardeningRound42Tests::brokenKeeperStopsItsRules);
		TESTS.put("harden42_deposit_open_screen", HardeningRound42Tests::depositClosesScreensOfDepositedItems);
	}

	static void tests() {
		TestSuite.tests("hardening_round42", TESTS, 600, PADDING);
	}

	private HardeningRound42Registration() {
	}
}
