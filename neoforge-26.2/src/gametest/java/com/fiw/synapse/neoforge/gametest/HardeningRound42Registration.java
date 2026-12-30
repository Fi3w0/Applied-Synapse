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

/** Hardening round 42: item loss and duplication, fifth pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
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

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round42", TESTS, 600, PADDING);
	}

	private HardeningRound42Registration() {
	}
}
