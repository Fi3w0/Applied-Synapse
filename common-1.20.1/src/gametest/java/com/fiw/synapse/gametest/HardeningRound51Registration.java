package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 51: save and reload, seventh pass. */
final class HardeningRound51Registration {
	/** Keeps access points and item drops away from sibling tests. */
	private static final int PADDING = 20;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden51_missing_mod_comes_back", HardeningRound51Tests::aMissingModCostsNothingElse);
		TESTS.put("harden51_cell_outlives_broken_name", HardeningRound51Tests::cellOutlivesABrokenOwnerName);
		TESTS.put("harden51_guarded_network_saved", HardeningRound51SavingTests::guardedNetworkMarksTheChunk);
		TESTS.put("harden51_craft_saved", HardeningRound51SavingTests::craftMarksTheChunk);
		TESTS.put("harden51_failed_job_saved", HardeningRound51SavingTests::failedJobMarksTheChunk);
		TESTS.put("harden51_part_work_saved", HardeningRound51SavingTests::partsMarkTheChunk);
	}

	static void tests() {
		TestSuite.tests("hardening_round51", TESTS, 600, PADDING);
	}

	private HardeningRound51Registration() {
	}
}
