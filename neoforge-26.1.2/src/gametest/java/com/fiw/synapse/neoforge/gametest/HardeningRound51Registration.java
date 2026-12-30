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

/** Hardening round 51: save and reload, seventh pass. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound51Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden51_missing_mod_comes_back", HardeningRound51Tests::itemsOfAMissingModComeBack);
		TESTS.put("harden51_cell_outlives_broken_name", HardeningRound51Tests::cellOutlivesABrokenOwnerName);
		TESTS.put("harden51_guarded_network_saved", HardeningRound51SavingTests::guardedNetworkMarksTheChunk);
		TESTS.put("harden51_craft_saved", HardeningRound51SavingTests::craftMarksTheChunk);
		TESTS.put("harden51_failed_job_saved", HardeningRound51SavingTests::failedJobMarksTheChunk);
		TESTS.put("harden51_part_work_saved", HardeningRound51SavingTests::partsMarkTheChunk);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round51", TESTS, 600, PADDING);
	}

	private HardeningRound51Registration() {
	}
}
