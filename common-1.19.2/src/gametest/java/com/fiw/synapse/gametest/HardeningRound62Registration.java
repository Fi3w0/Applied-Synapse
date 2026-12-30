package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 62: performance, eighth pass. */
final class HardeningRound62Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden62_scan_many_import_buses", HardeningRound62Tests::scanLooksAtSomeBuses);
		TESTS.put("harden62_aim_past_far_planes", HardeningRound62Tests::aimPassesFarPlanes);
	}

	static void tests() {
		TestSuite.tests("hardening_round62", TESTS, 600, PADDING);
	}

	private HardeningRound62Registration() {
	}
}
