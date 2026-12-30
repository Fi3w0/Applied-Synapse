package com.fiw.synapse.neoforge.gametest;

import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers a named group of game tests. The game runs the tests of one group side by side. */
final class TestSuite {
	static void functions(RegisterEvent event, Map<String, Consumer<GameTestHelper>> tests) {
		tests.forEach((name, test) -> event.register(Registries.TEST_FUNCTION, AppliedSynapse.id(name), () -> test));
	}

	/**
	 * @param maxTicks when a test counts as failed
	 * @param padding  blocks kept free around each test, for those that reach out of their own space
	 */
	static void tests(RegisterGameTestsEvent event, String suite, Map<String, Consumer<GameTestHelper>> tests,
			int maxTicks, int padding) {
		tests(event, suite, tests, maxTicks, padding, new TestEnvironmentDefinition.AllOf());
	}

	static void tests(RegisterGameTestsEvent event, String suite, Map<String, Consumer<GameTestHelper>> tests,
			int maxTicks, int padding, TestEnvironmentDefinition<?> world) {
		if (!inShare(suite)) {
			return;
		}
		var environment = event.registerEnvironment(AppliedSynapse.id(suite), world);
		for (String name : tests.keySet()) {
			Identifier id = AppliedSynapse.id(name);
			ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id);
			event.registerTest(id, data -> new FunctionGameTestInstance(function, data),
					new TestData<>(environment, Level.OVERWORLD, Identifier.withDefaultNamespace("empty"), maxTicks, 0, true,
							Rotation.NONE, false, 1, 1, false, padding));
		}
	}

	/** False when another test server of scripts/gametest-shards runs this suite: "2/3" is the second of three. */
	private static boolean inShare(String suite) {
		String[] share = System.getProperty("applied_synapse.gametest.share", "").split("/");
		return share.length != 2
				|| Math.floorMod(suite.hashCode(), Integer.parseInt(share[1])) == Integer.parseInt(share[0]) - 1;
	}

	private TestSuite() {
	}
}
