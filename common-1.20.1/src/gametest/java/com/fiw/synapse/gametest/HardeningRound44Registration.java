package com.fiw.synapse.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.gametest.framework.GameTestHelper;

/** Hardening round 44: what strangers and locked out players reach on a guarded network without a screen. */
final class HardeningRound44Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden44_stranger_left_click", HardeningRound44Tests::leftClickOnMonitor);
		TESTS.put("harden44_stranger_wrench", HardeningRound44Tests::strangerWrench);
		TESTS.put("harden44_lockdown_no_intruder", HardeningRound44Tests::lockedOutFriendIsNoIntruder);
	}

	static void tests() {
		TestSuite.tests("hardening_round44", TESTS, 600, PADDING);
	}

	private HardeningRound44Registration() {
	}
}
