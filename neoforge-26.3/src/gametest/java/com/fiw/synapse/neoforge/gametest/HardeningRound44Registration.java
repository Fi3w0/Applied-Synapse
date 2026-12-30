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

/** Hardening round 44: what strangers and locked out players reach on a guarded network without a screen. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class HardeningRound44Registration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("harden44_stranger_left_click", HardeningRound44Tests::leftClickOnMonitor);
		TESTS.put("harden44_stranger_wrench", HardeningRound44Tests::strangerWrench);
		TESTS.put("harden44_lockdown_no_intruder", HardeningRound44Tests::lockedOutFriendIsNoIntruder);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "hardening_round44", TESTS, 600, PADDING);
	}

	private HardeningRound44Registration() {
	}
}
