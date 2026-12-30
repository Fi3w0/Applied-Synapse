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

/** What several parts of the mod share, tested once at the shared place. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class SharedCodeRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("shared_job_identity", SharedCodeTests::anotherJobIsNotTheSameStall);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "shared_code", TESTS, 600, PADDING);
	}

	private SharedCodeRegistration() {
	}
}
