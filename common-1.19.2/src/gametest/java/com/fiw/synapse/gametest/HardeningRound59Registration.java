package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 59: save and reload, eighth pass. */
final class HardeningRound59Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden59_queue_says_why", HardeningRound59Tests::whyAJobFailedSurvives);
		TESTS.put("harden59_refusal_saved", HardeningRound59Tests::aRefusalMarksTheChunk);
	}

	static void tests() {
		TestSuite.tests("hardening_round59", TESTS, 600, PADDING);
	}

	private HardeningRound59Registration() {
	}
}
