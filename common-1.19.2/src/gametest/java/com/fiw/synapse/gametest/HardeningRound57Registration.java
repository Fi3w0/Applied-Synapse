package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 57: completeness. */
final class HardeningRound57Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden57_guide_tags_exist", HardeningRound57Tests::guideTagsExist);
		TESTS.put("harden57_cheat_sheet", HardeningRound57Tests::cheatSheetHoldsWhatItSays);
	}

	static void tests() {
		TestSuite.tests("hardening_round57", TESTS, 600, PADDING);
	}

	private HardeningRound57Registration() {
	}
}
