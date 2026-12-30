package com.fiw.synapse.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;

/** The generator runs once after every suite has registered its tests on the mod bus. */
public final class TestSuite {
	private static final List<TestFunction> ALL = new ArrayList<>();
	private static final String FILTER = System.getProperty("applied_synapse.tests", "*");
	private static final Pattern MATCH = Pattern.compile(Pattern.quote(FILTER).replace("*", "\\E.*\\Q"));

	static void tests(String suite, Map<String, Consumer<GameTestHelper>> tests,
			int maxTicks, int padding) {
		if (!inShare(suite)) {
			return;
		}
		String template = AppliedSynapse.id("empty_" + padding).toString();
		tests.forEach((name, test) -> {
			String id = AppliedSynapse.id(name).toString();
			if (MATCH.matcher(id).matches()) {
				ALL.add(new TestFunction(suite, id, template, maxTicks, 0, true, helper -> {
					// Tells which test a crash report's block belongs to.
					AppliedSynapse.LOGGER.info("Test {} at {}", name, helper.absolutePos(BlockPos.ZERO).toShortString());
					test.accept(helper);
				}));
			}
		});
	}

	@GameTestGenerator
	public static List<TestFunction> generate() {
		if (ALL.isEmpty()) {
			throw new IllegalArgumentException("No tests matched " + FILTER);
		}
		return List.copyOf(ALL);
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
