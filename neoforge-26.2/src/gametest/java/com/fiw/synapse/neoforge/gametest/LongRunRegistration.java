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

/** What must not get slower the longer a server runs. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class LongRunRegistration {
	private static final int PADDING = 8;
	private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("long_run_storage_bus", LongRunTests::storageBusForgetsWhatLeft);
		TESTS.put("long_run_import_bus", LongRunTests::importBusForgetsWhatLeft);
		TESTS.put("long_run_export_bus", LongRunTests::exportBusForgetsWhatLeft);
	}

	@SubscribeEvent
	static void functions(RegisterEvent event) {
		TestSuite.functions(event, TESTS);
	}

	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		TestSuite.tests(event, "long_run", TESTS, 600, PADDING);
	}

	private LongRunRegistration() {
	}
}
