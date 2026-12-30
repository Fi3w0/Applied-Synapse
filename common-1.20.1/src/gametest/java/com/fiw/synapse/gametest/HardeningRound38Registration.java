package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 38: many devices on a large network. */
final class HardeningRound38Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden38_idle_export_buses", HardeningRound38Tests::idleExportBusesShareOneList);
		TESTS.put("harden38_woken_export_bus", HardeningRound38Tests::wokenExportBusReadsAnew);
		TESTS.put("harden38_ring_wearers", HardeningRound38Tests::ringWearersShareOneList);
		TESTS.put("harden38_community_public_check", HardeningRound38Tests::publicCheckMakesNoCopies);
		TESTS.put("harden38_plane_many_rejected_logs", HardeningRound38Tests::planeRemembersEveryPillar);
	}

	static void tests() {
		TestSuite.tests("hardening_round38", TESTS, 600, PADDING);
	}

	private HardeningRound38Registration() {
	}
}
