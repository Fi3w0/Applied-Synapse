package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** What several parts of the mod share, tested once at the shared place. */
final class SharedCodeRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("shared_job_identity", SharedCodeTests::anotherJobIsNotTheSameStall);
	}

	static void tests() {
		TestSuite.tests("shared_code", TESTS, 600, PADDING);
	}

	private SharedCodeRegistration() {
	}
}
