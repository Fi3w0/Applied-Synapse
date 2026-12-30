package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** What must not get slower the longer a server runs. */
final class LongRunRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("long_run_storage_bus", LongRunTests::storageBusForgetsWhatLeft);
		TESTS.put("long_run_import_bus", LongRunTests::importBusForgetsWhatLeft);
		TESTS.put("long_run_export_bus", LongRunTests::exportBusForgetsWhatLeft);
	}

	static void tests() {
		TestSuite.tests("long_run", TESTS, 600, PADDING);
	}

	private LongRunRegistration() {
	}
}
